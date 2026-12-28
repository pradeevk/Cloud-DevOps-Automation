
package com.devops.platform.integration.jenkins.dto;

import jakarta.validation.constraints.NotBlank;

public record JenkinsBuildRequest(
        @NotBlank String repositoryUrl,
        @NotBlank String branch
) {
}
