
package com.devops.platform.integration.github.controller;

import com.devops.platform.integration.github.dto.GitHubConnectionResponse;
import com.devops.platform.integration.github.dto.GitHubConnectUrlResponse;
import com.devops.platform.integration.github.service.GitHubIntegrationService;
import tools.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/integrations/github")
@RequiredArgsConstructor
public class GitHubIntegrationController {

    private final GitHubIntegrationService githubService;

    @GetMapping("/connect")
    public ResponseEntity<GitHubConnectUrlResponse> connect(
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                new GitHubConnectUrlResponse(
                        githubService.generateAuthorizationUrl(
                                authentication.getName()
                        )
                )
        );
    }

    @GetMapping("/callback")
    public ResponseEntity<GitHubConnectionResponse> callback(
            @RequestParam String code,
            @RequestParam String state
    ) {
        return ResponseEntity.ok(
                githubService.handleCallback(code, state)
        );
    }

    @GetMapping("/status")
    public ResponseEntity<GitHubConnectionResponse> status(
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                githubService.getConnectionStatus(authentication.getName())
        );
    }

    @GetMapping("/repositories")
    public ResponseEntity<JsonNode> repositories(
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                githubService.getRepositories(authentication.getName())
        );
    }

    @GetMapping("/repositories/{owner}/{repository}/branches")
    public ResponseEntity<JsonNode> branches(
            Authentication authentication,
            @PathVariable String owner,
            @PathVariable String repository
    ) {
        return ResponseEntity.ok(
                githubService.getBranches(
                        authentication.getName(),
                        owner,
                        repository
                )
        );
    }

    @GetMapping("/repositories/{owner}/{repository}/commits")
    public ResponseEntity<JsonNode> commits(
            Authentication authentication,
            @PathVariable String owner,
            @PathVariable String repository,
            @RequestParam(defaultValue = "main") String branch
    ) {
        return ResponseEntity.ok(
                githubService.getCommits(
                        authentication.getName(),
                        owner,
                        repository,
                        branch
                )
        );
    }

    @DeleteMapping("/disconnect")
    public ResponseEntity<Void> disconnect(
            Authentication authentication
    ) {
        githubService.disconnect(authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
