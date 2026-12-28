
package com.devops.platform.integration.github.service;

import com.devops.platform.entity.User;
import com.devops.platform.integration.github.dto.GitHubConnectionResponse;
import com.devops.platform.repository.UserRepository;
import tools.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.web.util.UriComponentsBuilder;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class GitHubIntegrationService {

    private final UserRepository userRepository;
    private final GitHubTokenEncryptionService encryptionService;
    private final RestClient restClient;

    private final String clientId;
    private final String clientSecret;
    private final String redirectUri;

    private final SecureRandom secureRandom = new SecureRandom();

    private final Map<String, PendingAuthorization> pendingAuthorizations =
            new ConcurrentHashMap<>();

    public GitHubIntegrationService(
            UserRepository userRepository,
            GitHubTokenEncryptionService encryptionService,
            @Value("${app.github.client-id}") String clientId,
            @Value("${app.github.client-secret}") String clientSecret,
            @Value("${app.github.redirect-uri}") String redirectUri
    ) {
        this.userRepository = userRepository;
        this.encryptionService = encryptionService;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.redirectUri = redirectUri;
        this.restClient = RestClient.create();
    }

    public String generateAuthorizationUrl(String email) {
        byte[] stateBytes = new byte[32];
        secureRandom.nextBytes(stateBytes);

        String state = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(stateBytes);

        pendingAuthorizations.put(
                state,
                new PendingAuthorization(email, Instant.now().plusSeconds(600))
        );

        return UriComponentsBuilder
                .fromUriString("https://github.com/login/oauth/authorize")
                .queryParam("client_id", clientId)
                .queryParam("redirect_uri", redirectUri)
                .queryParam("scope", "repo read:user")
                .queryParam("state", state)
                .build()
                .encode()
                .toUriString();
    }

    public GitHubConnectionResponse handleCallback(String code, String state) {
        PendingAuthorization pending = pendingAuthorizations.remove(state);

        if (pending == null || pending.expiresAt().isBefore(Instant.now())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid or expired OAuth state"
            );
        }

        LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        form.add("code", code);
        form.add("redirect_uri", redirectUri);
        form.add("state", state);

        JsonNode tokenResponse = restClient.post()
                .uri("https://github.com/login/oauth/access_token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .accept(MediaType.APPLICATION_JSON)
                .body(form)
                .retrieve()
                .body(JsonNode.class);

        if (tokenResponse == null || !tokenResponse.hasNonNull("access_token")) {
            String error = tokenResponse == null
                    ? "Empty response from GitHub"
                    : tokenResponse.path("error").asText("Unknown error");

            String description = tokenResponse == null
                    ? "No response body"
                    : tokenResponse.path("error_description").asText("No description provided");

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "GitHub OAuth error: " + error + " - " + description
            );
        }

        String accessToken = tokenResponse.get("access_token").asText();

        JsonNode githubUser = githubGet(accessToken, "/user");

        Long githubId = githubUser.get("id").asLong();
        String githubUsername = githubUser.get("login").asText();

        User user = userRepository.findByEmailIgnoreCase(pending.email())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));

        user.setGithubId(githubId);
        user.setGithubUsername(githubUsername);
        user.setGithubAccessToken(encryptionService.encrypt(accessToken));

        userRepository.save(user);

        return new GitHubConnectionResponse(
                true,
                githubUsername,
                githubId
        );
    }

    public JsonNode getRepositories(String email) {
        String token = getAccessToken(email);

        return githubGet(token, "/user/repos?sort=updated&per_page=100");
    }

    public JsonNode getBranches(String email, String owner, String repository) {
        String token = getAccessToken(email);

        return githubGet(
                token,
                "/repos/" + owner + "/" + repository + "/branches?per_page=100"
        );
    }

    public JsonNode getCommits(
            String email,
            String owner,
            String repository,
            String branch
    ) {
        String token = getAccessToken(email);

        return githubGet(
                token,
                "/repos/" + owner + "/" + repository
                        + "/commits?sha=" + branch + "&per_page=100"
        );
    }

    public GitHubConnectionResponse getConnectionStatus(String email) {
        User user = findUser(email);

        return new GitHubConnectionResponse(
                user.getGithubAccessToken() != null,
                user.getGithubUsername(),
                user.getGithubId()
        );
    }

    public void disconnect(String email) {
        User user = findUser(email);

        user.setGithubAccessToken(null);
        user.setGithubUsername(null);
        user.setGithubId(null);

        userRepository.save(user);
    }

    private String getAccessToken(String email) {
        User user = findUser(email);

        if (user.getGithubAccessToken() == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "GitHub account is not connected"
            );
        }

        return encryptionService.decrypt(user.getGithubAccessToken());
    }

    private User findUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));
    }

    private JsonNode githubGet(String token, String path) {
        return restClient.get()
                .uri("https://api.github.com" + path)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header(HttpHeaders.ACCEPT, "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .retrieve()
                .body(JsonNode.class);
    }

    private record PendingAuthorization(
            String email,
            Instant expiresAt
    ) {
    }
}
