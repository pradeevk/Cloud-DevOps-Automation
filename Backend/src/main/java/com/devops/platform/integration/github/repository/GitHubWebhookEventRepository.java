package com.devops.platform.integration.github.repository;

import com.devops.platform.integration.github.entity.GitHubWebhookEvent;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface GitHubWebhookEventRepository
        extends MongoRepository<GitHubWebhookEvent, String> {

    Optional<GitHubWebhookEvent> findByDeliveryId(String deliveryId);

    List<GitHubWebhookEvent> findAllByUserIdOrderByReceivedAtDesc(String userId);
}