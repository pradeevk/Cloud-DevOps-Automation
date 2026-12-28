package com.devops.platform.integration.jenkins.entity;

import com.devops.platform.integration.jenkins.enums.BuildStatus;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "jenkins_builds")
public class JenkinsBuild {

    @Id
    private String id;

    private String userId;
    private String userEmail;
    private String repositoryUrl;
    private String branch;
    private String queueUrl;
    private String queueId;
    private Integer buildNumber;
    private String buildUrl;
    private BuildStatus status;
    private String result;
    private Instant createdAt;
    private Instant startedAt;
    private Instant completedAt;
    private Long duration;
    private String webhookDeliveryId;
    private String commitSha;
    private String failureDetails;

    public JenkinsBuild() {
    }

    public String getId() {
        return id;
    }

    public String getUserId() {
        return userId;
    }

    public String getUserEmail() {
        return userEmail;
    }

    public String getRepositoryUrl() {
        return repositoryUrl;
    }

    public String getBranch() {
        return branch;
    }

    public String getQueueUrl() {
        return queueUrl;
    }

    public String getQueueId() {
        return queueId;
    }

    public Integer getBuildNumber() {
        return buildNumber;
    }

    public String getBuildUrl() {
        return buildUrl;
    }

    public BuildStatus getStatus() {
        return status;
    }

    public String getResult() {
        return result;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public Long getDuration() {
        return duration;
    }

    public String getWebhookDeliveryId() {
        return webhookDeliveryId;
    }

    public String getCommitSha() {
        return commitSha;
    }

    public String getFailureDetails() {
        return failureDetails;
    }

    public void setId(String id) {
        this.id = id;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public void setUserEmail(String userEmail) {
        this.userEmail = userEmail;
    }

    public void setRepositoryUrl(String repositoryUrl) {
        this.repositoryUrl = repositoryUrl;
    }

    public void setBranch(String branch) {
        this.branch = branch;
    }

    public void setQueueUrl(String queueUrl) {
        this.queueUrl = queueUrl;
    }

    public void setQueueId(String queueId) {
        this.queueId = queueId;
    }

    public void setBuildNumber(Integer buildNumber) {
        this.buildNumber = buildNumber;
    }

    public void setBuildUrl(String buildUrl) {
        this.buildUrl = buildUrl;
    }

    public void setStatus(BuildStatus status) {
        this.status = status;
    }

    public void setResult(String result) {
        this.result = result;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public void setDuration(Long duration) {
        this.duration = duration;
    }

    public void setWebhookDeliveryId(String webhookDeliveryId) {
        this.webhookDeliveryId = webhookDeliveryId;
    }

    public void setCommitSha(String commitSha) {
        this.commitSha = commitSha;
    }

    public void setFailureDetails(String failureDetails) {
        this.failureDetails = failureDetails;
    }
}