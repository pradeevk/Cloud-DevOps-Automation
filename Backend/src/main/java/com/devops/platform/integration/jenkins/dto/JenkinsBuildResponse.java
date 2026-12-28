
package com.devops.platform.integration.jenkins.dto;

public record JenkinsBuildResponse(
        String message,
        String queueUrl,
        String buildRecordId
) {
}
