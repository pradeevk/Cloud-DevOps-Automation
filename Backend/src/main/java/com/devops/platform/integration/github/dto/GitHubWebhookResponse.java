package com.devops.platform.integration.github.dto;

public record GitHubWebhookResponse(
        String message,
        String deliveryId,
        String status,
        String queueUrl
) {
}