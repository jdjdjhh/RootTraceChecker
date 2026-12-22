package com.roottrace.checker;

public class TraceCheckResult {
    public final String category;
    public final String title;
    public final boolean detected;
    public final String statusLabel;
    public final String details;

    public TraceCheckResult(String category, String title, boolean detected, String statusLabel, String details) {
        this.category = category;
        this.title = title;
        this.detected = detected;
        this.statusLabel = statusLabel;
        this.details = details;
    }
}
