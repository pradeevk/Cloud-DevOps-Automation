package com.devops.platform.integration.github.service;

import com.devops.platform.entity.User;
import com.devops.platform.integration.github.dto.GitHubWebhookResponse;
import com.devops.platform.integration.github.entity.GitHubWebhookEvent;
import com.devops.platform.integration.github.enums.WebhookStatus;
import com.devops.platform.integration.github.repository.GitHubWebhookEventRepository;
import com.devops.platform.integration.jenkins.dto.JenkinsBuildRequest;
import com.devops.platform.integration.jenkins.dto.JenkinsBuildResponse;
import com.devops.platform.integration.jenkins.service.JenkinsIntegrationService;
import com.devops.platform.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

@Service
public class GitHubWebhookService {

    private final GitHubWebhookEventRepository eventRepository;
    private final UserRepository userRepository;
    private final JenkinsIntegrationService jenkinsIntegrationService;
    private final ObjectMapper objectMapper;
    private final String webhookSecret;
    private static final Logger log = LoggerFactory.getLogger(GitHubWebhookService.class);

    public GitHubWebhookService(
            GitHubWebhookEventRepository eventRepository,
            UserRepository userRepository,
            JenkinsIntegrationService jenkinsIntegrationService,
            ObjectMapper objectMapper,
            @Value("${app.github.webhook-secret:}") String webhookSecret
    ) {
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
        this.jenkinsIntegrationService = jenkinsIntegrationService;
        this.objectMapper = objectMapper;
        this.webhookSecret = webhookSecret;
    }

    public GitHubWebhookResponse processWebhook(
            String payload,
            String signature,
            String eventType,
            String deliveryId
    ) {
        validateConfiguration();
        validateSignature(payload, signature);

        if (deliveryId == null || deliveryId.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "GitHub delivery ID is required"
            );
        }

        if (eventRepository.findByDeliveryId(deliveryId).isPresent()) {
            return new GitHubWebhookResponse(
                    "Webhook delivery already processed",
                    deliveryId,
                    "DUPLICATE",
                    null
            );
        }

        GitHubWebhookEvent event = new GitHubWebhookEvent();
        event.setDeliveryId(deliveryId);
        event.setEventType(eventType);
        event.setStatus(WebhookStatus.RECEIVED);
        event.setReceivedAt(Instant.now());

        try {
            eventRepository.save(event);
        } catch (DuplicateKeyException exception) {
            return new GitHubWebhookResponse(
                    "Webhook delivery already processed",
                    deliveryId,
                    "DUPLICATE",
                    null
            );
        }

        try {
            if (!"push".equalsIgnoreCase(eventType)) {
                return ignoreEvent(event, "Event type is not supported");
            }

            JsonNode body = objectMapper.readTree(payload);

            JsonNode repository = body.path("repository");
            JsonNode ownerNode = repository.path("owner");

            String owner = ownerNode.path("login").asString(null);
            String repositoryName = repository.path("name").asString(null);
            String repositoryUrl = repository.path("clone_url").asString(null);
            String reference = body.path("ref").asString(null);
            String commitSha = body.path("after").asString(null);
            boolean deleted = body.path("deleted").asBoolean(false);

            if (owner == null
                    || repositoryName == null
                    || repositoryUrl == null
                    || reference == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid GitHub push payload"
                );
            }

            event.setOwner(owner);
            event.setRepositoryName(repositoryName);
            event.setRepositoryUrl(repositoryUrl);
            event.setCommitSha(commitSha);

            if (deleted) {
                return ignoreEvent(event, "Deleted branch pushes are ignored");
            }

            if (!reference.startsWith("refs/heads/")) {
                return ignoreEvent(event, "Only branch pushes are supported");
            }

            String branch = reference.substring("refs/heads/".length());

            if (branch.isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid branch reference"
                );
            }

            event.setBranch(branch);

            User user = userRepository.findByGithubUsernameIgnoreCase(owner)
                    .orElse(null);

            if (user == null || user.getGithubAccessToken() == null) {
                return ignoreEvent(
                        event,
                        "No connected GitHub account found for repository owner"
                );
            }

            event.setUserId(user.getId());
            event.setUserEmail(user.getEmail());

            JenkinsBuildRequest request = new JenkinsBuildRequest(
                    repositoryUrl,
                    branch
            );

            JenkinsBuildResponse buildResponse =
                    jenkinsIntegrationService.triggerBuildForWebhook(
                            request,
                            user,
                            deliveryId,
                            commitSha
                    );

            event.setQueueUrl(buildResponse.queueUrl());
            event.setBuildRecordId(buildResponse.buildRecordId());
            event.setStatus(WebhookStatus.QUEUED);
            event.setMessage("GitHub push received and Jenkins build triggered");
            event.setProcessedAt(Instant.now());

            eventRepository.save(event);

            return toResponse(event);

        } catch (ResponseStatusException exception) {
            event.setStatus(WebhookStatus.FAILED);
            event.setMessage(exception.getReason());
            event.setProcessedAt(Instant.now());
            eventRepository.save(event);
            throw exception;

        } catch (Exception exception) {
            event.setStatus(WebhookStatus.FAILED);
            event.setMessage("Webhook processing failed");
            event.setProcessedAt(Instant.now());
            eventRepository.save(event);

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Webhook processing failed. Check execution history."
            );
        }
    }

    public List<GitHubWebhookEvent> getExecutionHistory() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        User user = userRepository.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Authenticated user not found"
                ));

        return eventRepository.findAllByUserIdOrderByReceivedAtDesc(user.getId());
    }

    private GitHubWebhookResponse ignoreEvent(
            GitHubWebhookEvent event,
            String message
    ) {
        event.setStatus(WebhookStatus.IGNORED);
        event.setMessage(message);
        event.setProcessedAt(Instant.now());

        eventRepository.save(event);

        return toResponse(event);
    }

    private GitHubWebhookResponse toResponse(GitHubWebhookEvent event) {
        return new GitHubWebhookResponse(
                event.getMessage(),
                event.getDeliveryId(),
                event.getStatus().name(),
                event.getQueueUrl()
        );
    }

    private void validateConfiguration() {
        if (webhookSecret == null || webhookSecret.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "GitHub webhook secret is not configured"
            );
        }
    }

    private void validateSignature(String payload, String signature) {
        if (payload == null || signature == null
                || !signature.startsWith("sha256=")) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid GitHub webhook signature"
            );
        }

        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec key = new SecretKeySpec(
                    webhookSecret.getBytes(StandardCharsets.UTF_8),
                    "HmacSHA256"
            );

            mac.init(key);

            byte[] calculated = mac.doFinal(
                    payload.getBytes(StandardCharsets.UTF_8)
            );

            byte[] received = HexFormat.of().parseHex(
                    signature.substring("sha256=".length())
            );

            if (!MessageDigest.isEqual(calculated, received)) {
                throw new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Invalid GitHub webhook signature"
                );
            }

        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid GitHub webhook signature"
            );
        }
    }
}