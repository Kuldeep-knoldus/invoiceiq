package com.nashtech.invoiceiq.processing.domain;

public enum JobStatus {
    QUEUED,
    CLAIMED,
    RETRY_WAIT,
    COMPLETED,
    FAILED,
    DEAD_LETTER
}
