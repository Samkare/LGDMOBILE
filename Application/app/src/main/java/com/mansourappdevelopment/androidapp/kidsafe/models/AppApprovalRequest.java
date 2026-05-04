package com.mansourappdevelopment.androidapp.kidsafe.models;

public class AppApprovalRequest {
    private String packageName;
    private String appName;
    private String status;   // pending | approved | rejected
    private long requestedAt;
    private long respondedAt;

    public AppApprovalRequest() {
    }

    public AppApprovalRequest(String packageName, String appName) {
        this.packageName = packageName;
        this.appName = appName;
        this.status = "pending";
        this.requestedAt = System.currentTimeMillis();
        this.respondedAt = 0;
    }

    public String getPackageName() {
        return packageName;
    }

    public void setPackageName(String packageName) {
        this.packageName = packageName;
    }

    public String getAppName() {
        return appName;
    }

    public void setAppName(String appName) {
        this.appName = appName;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public long getRequestedAt() {
        return requestedAt;
    }

    public void setRequestedAt(long requestedAt) {
        this.requestedAt = requestedAt;
    }

    public long getRespondedAt() {
        return respondedAt;
    }

    public void setRespondedAt(long respondedAt) {
        this.respondedAt = respondedAt;
    }
}
