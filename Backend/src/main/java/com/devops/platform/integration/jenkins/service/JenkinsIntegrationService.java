package com.devops.platform.integration.jenkins.service;

import com.devops.platform.entity.User;
import com.devops.platform.integration.jenkins.dto.JenkinsBuildRequest;
import com.devops.platform.integration.jenkins.dto.JenkinsBuildResponse;
import com.devops.platform.integration.jenkins.entity.JenkinsBuild;
import com.devops.platform.integration.jenkins.enums.BuildStatus;
import com.devops.platform.integration.jenkins.repository.JenkinsBuildRepository;
import com.devops.platform.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import com.devops.platform.integration.github.entity.GitHubWebhookEvent;
import com.devops.platform.integration.github.enums.WebhookStatus;
import com.devops.platform.integration.github.repository.GitHubWebhookEventRepository;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class JenkinsIntegrationService {

    private final RestClient restClient;
    private final String jobName;
    private final UserRepository userRepository;
    private final JenkinsBuildRepository buildRepository;
    private final GitHubWebhookEventRepository webhookEventRepository;

    private static final Pattern REPOSITORY_PATTERN =
            Pattern.compile("^/[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+(?:\\.git)?/?$");

    private static final Pattern BRANCH_PATTERN =
            Pattern.compile("^[A-Za-z0-9._/-]+$");

    private static final Pattern QUEUE_PATTERN =
            Pattern.compile("/queue/item/(\\d+)/?");

    public JenkinsIntegrationService(
            RestClient jenkinsRestClient,
            @Value("${app.jenkins.job-name}") String jobName,
            UserRepository userRepository,
            JenkinsBuildRepository buildRepository,
            GitHubWebhookEventRepository webhookEventRepository
    ) {
        this.restClient = jenkinsRestClient;
        this.jobName = jobName;
        this.userRepository = userRepository;
        this.buildRepository = buildRepository;
        this.webhookEventRepository = webhookEventRepository;
    }

    public JenkinsBuildResponse triggerBuild(JenkinsBuildRequest request) {
        validateRepositoryUrl(request.repositoryUrl());
        validateBranch(request.branch());

        return triggerBuildForUser(
                request,
                getAuthenticatedUser(),
                null,
                null
        );
    }

    public JenkinsBuildResponse triggerBuildForWebhook(
            JenkinsBuildRequest request,
            User user,
            String deliveryId,
            String commitSha
    ) {
        validateRepositoryUrl(request.repositoryUrl());
        validateBranch(request.branch());

        return triggerBuildForUser(
                request,
                user,
                deliveryId,
                commitSha
        );
    }

    private JenkinsBuildResponse triggerBuildForUser(
            JenkinsBuildRequest request,
            User user,
            String deliveryId,
            String commitSha
    ) {
        ResponseEntity<Void> response = restClient.post()
                .uri(uriBuilder -> uriBuilder
                        .path(jobPath() + "/buildWithParameters")
                        .queryParam("REPOSITORY_URL", request.repositoryUrl())
                        .queryParam("BRANCH", request.branch())
                        .build())
                .retrieve()
                .toBodilessEntity();

        URI queueLocation = response.getHeaders().getLocation();

        JenkinsBuild build = new JenkinsBuild();
        build.setUserId(user.getId());
        build.setUserEmail(user.getEmail());
        build.setRepositoryUrl(request.repositoryUrl());
        build.setBranch(request.branch());
        build.setQueueUrl(queueLocation != null ? queueLocation.toString() : null);
        build.setQueueId(extractQueueId(queueLocation));
        build.setWebhookDeliveryId(deliveryId);
        build.setCommitSha(commitSha);
        build.setStatus(BuildStatus.QUEUED);
        build.setCreatedAt(Instant.now());

        JenkinsBuild savedBuild = buildRepository.save(build);

        return new JenkinsBuildResponse(
                "Jenkins build triggered and saved successfully",
                savedBuild.getQueueUrl(),
                savedBuild.getId()
        );
    }


    public List<JenkinsBuild> getMyBuildHistory() {
        User user = getAuthenticatedUser();

        return buildRepository.findAllByUserIdOrderByCreatedAtDesc(user.getId());
    }

    public JenkinsBuild getMyBuildRecord(String id) {
        User user = getAuthenticatedUser();

        return buildRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Build record not found"
                ));
    }

    public JenkinsBuild synchronizeBuild(String id) {
        JenkinsBuild build = getMyBuildRecord(id);
        synchronize(build);

        JenkinsBuild savedBuild = buildRepository.save(build);
        synchronizeWebhookEvent(savedBuild);

        return savedBuild;
    }

    @Scheduled(fixedDelay = 10000)
    public void synchronizeBuildStatuses() {
        List<JenkinsBuild> builds = buildRepository.findByStatusIn(
                List.of(BuildStatus.QUEUED, BuildStatus.RUNNING)
        );

        for (JenkinsBuild build : builds) {
            try {
                synchronize(build);

                JenkinsBuild savedBuild = buildRepository.save(build);
                synchronizeWebhookEvent(savedBuild);

            } catch (Exception ignored) {
            }
        }
    }

    private void synchronize(JenkinsBuild build) {
        if (build.getBuildNumber() == null) {
            synchronizeQueue(build);
        }

        if (build.getBuildNumber() != null) {
            synchronizeBuildDetails(build);
        }
    }

    private void synchronizeQueue(JenkinsBuild build) {
        if (build.getQueueId() == null) {
            return;
        }

        JsonNode queue = restClient.get()
                .uri("/queue/item/{queueId}/api/json", build.getQueueId())
                .retrieve()
                .body(JsonNode.class);

        if (queue == null) {
            return;
        }

        if (queue.path("cancelled").asBoolean()) {
            build.setStatus(BuildStatus.ABORTED);
            build.setResult("ABORTED");
            build.setCompletedAt(Instant.now());
            return;
        }

        JsonNode executable = queue.path("executable");

        if (executable.isObject() && executable.has("number")) {
            int buildNumber = executable.path("number").asInt();

            build.setBuildNumber(buildNumber);
            build.setBuildUrl(executable.path("url").asString(null));
            build.setStartedAt(Instant.now());
            build.setStatus(BuildStatus.RUNNING);
        }
    }

    private void synchronizeBuildDetails(JenkinsBuild build) {
        JsonNode details = restClient.get()
                .uri(jobPath() + "/" + build.getBuildNumber() + "/api/json")
                .retrieve()
                .body(JsonNode.class);

        if (details == null) {
            return;
        }

        boolean building = details.path("building").asBoolean();
        String result = details.path("result").asString(null);

        build.setBuildUrl(details.path("url").asString(build.getBuildUrl()));

        if (details.has("timestamp")) {
            build.setStartedAt(
                    Instant.ofEpochMilli(details.path("timestamp").asLong())
            );
        }

        if (details.has("duration")) {
            build.setDuration(details.path("duration").asLong());
        }

        if (building) {
            build.setStatus(BuildStatus.RUNNING);
            return;
        }

        if (result == null) {
            return;
        }

        build.setResult(result);

        if ("FAILURE".equals(result) && build.getFailureDetails() == null) {
            build.setFailureDetails(
                    getFailureDetails(build.getBuildNumber())
            );
        }
        build.setCompletedAt(Instant.now());

        switch (result) {
            case "SUCCESS" -> build.setStatus(BuildStatus.SUCCESS);
            case "FAILURE" -> build.setStatus(BuildStatus.FAILURE);
            case "UNSTABLE" -> build.setStatus(BuildStatus.UNSTABLE);
            case "ABORTED" -> build.setStatus(BuildStatus.ABORTED);
            default -> build.setStatus(BuildStatus.FAILURE);
        }
    }

    public JsonNode getBuildHistory() {
        return restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(jobPath() + "/api/json")
                        .queryParam(
                                "tree",
                                "builds[number,result,building,timestamp,duration,url,displayName]"
                        )
                        .build())
                .retrieve()
                .body(JsonNode.class);
    }

    public JsonNode getBuildDetails(int buildNumber) {
        validateBuildNumber(buildNumber);

        return restClient.get()
                .uri(jobPath() + "/" + buildNumber + "/api/json")
                .retrieve()
                .body(JsonNode.class);
    }

    public String getConsoleOutput(int buildNumber) {
        validateBuildNumber(buildNumber);

        return restClient.get()
                .uri(jobPath() + "/" + buildNumber + "/consoleText")
                .retrieve()
                .body(String.class);
    }

    private void synchronizeWebhookEvent(JenkinsBuild build) {
        if (build.getWebhookDeliveryId() == null) {
            return;
        }

        GitHubWebhookEvent event = webhookEventRepository
                .findByDeliveryId(build.getWebhookDeliveryId())
                .orElse(null);

        if (event == null) {
            return;
        }

        event.setBuildRecordId(build.getId());
        event.setBuildNumber(build.getBuildNumber());
        event.setBuildUrl(build.getBuildUrl());
        event.setQueueUrl(build.getQueueUrl());
        event.setDuration(build.getDuration());
        event.setFailureDetails(build.getFailureDetails());

        switch (build.getStatus()) {
            case QUEUED -> {
                event.setStatus(WebhookStatus.QUEUED);
                event.setMessage("Jenkins build is queued");
            }
            case RUNNING -> {
                event.setStatus(WebhookStatus.RUNNING);
                event.setMessage("Jenkins build is running");
            }
            case SUCCESS -> {
                event.setStatus(WebhookStatus.SUCCESS);
                event.setMessage("Jenkins build completed successfully");
            }
            case FAILURE -> {
                event.setStatus(WebhookStatus.FAILURE);
                event.setMessage("Jenkins build failed");
            }
            case UNSTABLE -> {
                event.setStatus(WebhookStatus.UNSTABLE);
                event.setMessage("Jenkins build completed with unstable status");
            }
            case ABORTED -> {
                event.setStatus(WebhookStatus.ABORTED);
                event.setMessage("Jenkins build was aborted");
            }
        }

        if (build.getCompletedAt() != null) {
            event.setProcessedAt(build.getCompletedAt());
        }

        webhookEventRepository.save(event);
    }

    private String getFailureDetails(int buildNumber) {
        try {
            String consoleOutput = getConsoleOutput(buildNumber);

            if (consoleOutput == null || consoleOutput.isBlank()) {
                return "No Jenkins console output available";
            }

            int maxLength = 10000;

            if (consoleOutput.length() > maxLength) {
                return consoleOutput.substring(
                        consoleOutput.length() - maxLength
                );
            }

            return consoleOutput;

        } catch (Exception exception) {
            return "Unable to retrieve Jenkins console output";
        }
    }

    public String stopBuild(int buildNumber) {
        validateBuildNumber(buildNumber);

        restClient.post()
                .uri(jobPath() + "/" + buildNumber + "/stop")
                .retrieve()
                .toBodilessEntity();

        return "Build stop request sent successfully";
    }

    private User getAuthenticatedUser() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        return userRepository.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Authenticated user not found"
                ));
    }

    private String extractQueueId(URI queueLocation) {
        if (queueLocation == null) {
            return null;
        }

        Matcher matcher = QUEUE_PATTERN.matcher(queueLocation.getPath());

        return matcher.find() ? matcher.group(1) : null;
    }

    private void validateRepositoryUrl(String repositoryUrl) {
        try {
            URI uri = URI.create(repositoryUrl);

            if (!"https".equalsIgnoreCase(uri.getScheme())
                    || !"github.com".equalsIgnoreCase(uri.getHost())
                    || uri.getQuery() != null
                    || uri.getFragment() != null
                    || !REPOSITORY_PATTERN.matcher(uri.getPath()).matches()) {
                throw new IllegalArgumentException();
            }
        } catch (Exception exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only valid HTTPS GitHub repository URLs are allowed"
            );
        }
    }

    private void validateBranch(String branch) {
        if (branch == null
                || !BRANCH_PATTERN.matcher(branch).matches()
                || branch.startsWith("/")
                || branch.endsWith("/")
                || branch.contains("..")
                || branch.contains("//")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid Git branch name"
            );
        }
    }

    private void validateBuildNumber(int buildNumber) {
        if (buildNumber <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Build number must be positive"
            );
        }
    }

    private String jobPath() {
        return "/job/" + jobName;
    }
}