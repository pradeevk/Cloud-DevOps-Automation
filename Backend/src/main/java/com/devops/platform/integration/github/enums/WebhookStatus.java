package com.devops.platform.integration.github.enums;

public enum WebhookStatus {
    RECEIVED,
    QUEUED,
    RUNNING,
    SUCCESS,
    FAILURE,
    UNSTABLE,
    ABORTED,
    IGNORED,
    FAILED
}