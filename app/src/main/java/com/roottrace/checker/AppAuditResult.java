package com.roottrace.checker;

import java.util.List;

public class AppAuditResult {
    public final String appName;
    public final String packageName;
    public final int score;
    public final boolean systemApp;
    public final List<String> methods;

    public AppAuditResult(String appName, String packageName, int score,
                          boolean systemApp, List<String> methods) {
        this.appName = appName;
        this.packageName = packageName;
        this.score = score;
        this.systemApp = systemApp;
        this.methods = methods;
    }
}
