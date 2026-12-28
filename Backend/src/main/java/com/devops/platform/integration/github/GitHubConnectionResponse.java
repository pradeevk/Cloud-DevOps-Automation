
package com.devops.platform.integration.github.dto;

public record GitHubConnectionResponse(
        boolean connected,
        String username,
        Long githubId
) {
}
