package com.devops.platform.integration.github.entity;

import com.devops.platform.integration.github.enums.WebhookStatus;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "github_webhook_events")
public class GitHubWebhookEvent {

    @Id
    private String id;

    @Indexed(unique = true)
    private String deliveryId;

    private String eventType;
    private String repositoryName;
    private String repositoryUrl;
    private String owner;
    private String branch;
    private String commitSha;
    private String userId;
    private String userEmail;
    private String queueUrl;
    private String buildRecordId;
    private Integer buildNumber;
    private String buildUrl;
    private Long duration;
    private String failureDetails;
    private WebhookStatus status;
    private String message;
    private Instant receivedAt;
    private Instant processedAt;

    public GitHubWebhookEvent() {
    }

    public String getId() { return id; }
    public String getDeliveryId() { return deliveryId; }
    public String getEventType() { return eventType; }
    public String getRepositoryName() { return repositoryName; }
    public String getRepositoryUrl() { return repositoryUrl; }
    public String getOwner() { return owner; }
    public String getBranch() { return branch; }
    public String getCommitSha() { return commitSha; }
    public String getUserId() { return userId; }
    public String getUserEmail() { return userEmail; }
    public String getQueueUrl() { return queueUrl; }
    public String getBuildRecordId() { return buildRecordId; }
    public Integer getBuildNumber() { return buildNumber; }
    public String getBuildUrl() { return buildUrl; }
    public Long getDuration() { return duration; }
    public String getFailureDetails() { return failureDetails; }
    public WebhookStatus getStatus() { return status; }
    public String getMessage() { return message; }
    public Instant getReceivedAt() { return receivedAt; }
    public Instant getProcessedAt() { return processedAt; }

    public void setId(String id) { this.id = id; }
    public void setDeliveryId(String deliveryId) { this.deliveryId = deliveryId; }
    public void setEventType(String eventType) { this.eventType = eventType; }
    public void setRepositoryName(String repositoryName) { this.repositoryName = repositoryName; }
    public void setRepositoryUrl(String repositoryUrl) { this.repositoryUrl = repositoryUrl; }
    public void setOwner(String owner) { this.owner = owner; }
    public void setBranch(String branch) { this.branch = branch; }
    public void setCommitSha(String commitSha) { this.commitSha = commitSha; }
    public void setUserId(String userId) { this.userId = userId; }
    public void setUserEmail(String userEmail) { this.userEmail = userEmail; }
    public void setQueueUrl(String queueUrl) { this.queueUrl = queueUrl; }
    public void setBuildRecordId(String buildRecordId) { this.buildRecordId = buildRecordId; }
    public void setBuildNumber(Integer buildNumber) { this.buildNumber = buildNumber; }
    public void setBuildUrl(String buildUrl) { this.buildUrl = buildUrl; }
    public void setDuration(Long duration) { this.duration = duration; }
    public void setFailureDetails(String failureDetails) { this.failureDetails = failureDetails; }
    public void setStatus(WebhookStatus status) { this.status = status; }
    public void setMessage(String message) { this.message = message; }
    public void setReceivedAt(Instant receivedAt) { this.receivedAt = receivedAt; }
    public void setProcessedAt(Instant processedAt) { this.processedAt = processedAt; }
}