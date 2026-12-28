package com.devops.platform.integration.github.controller;

import com.devops.platform.integration.github.dto.GitHubWebhookResponse;
import com.devops.platform.integration.github.entity.GitHubWebhookEvent;
import com.devops.platform.integration.github.service.GitHubWebhookService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/webhooks/github")
@RequiredArgsConstructor
public class GitHubWebhookController {

    private final GitHubWebhookService webhookService;

    @PostMapping
    public ResponseEntity<GitHubWebhookResponse> receiveWebhook(
            @RequestBody String payload,
            @RequestHeader(value = "X-Hub-Signature-256", required = false)
            String signature,
            @RequestHeader(value = "X-GitHub-Event", required = false)
            String eventType,
            @RequestHeader(value = "X-GitHub-Delivery", required = false)
            String deliveryId
    ) {
        return ResponseEntity.ok(
                webhookService.processWebhook(
                        payload,
                        signature,
                        eventType,
                        deliveryId
                )
        );
    }

    @GetMapping("/events")
    public ResponseEntity<List<GitHubWebhookEvent>> getExecutionHistory() {
        return ResponseEntity.ok(
                webhookService.getExecutionHistory()
        );
    }
}