package com.contextlens.model.bundle;

public class DroppedItem {

    private String methodId;
    private String reason;
    private int hopDistance;

    public DroppedItem() {}

    public DroppedItem(String methodId, String reason, int hopDistance) {
        this.methodId = methodId;
        this.reason = reason;
        this.hopDistance = hopDistance;
    }

    public String getMethodId() {
        return methodId;
    }

    public void setMethodId(String methodId) {
        this.methodId = methodId;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public int getHopDistance() {
        return hopDistance;
    }

    public void setHopDistance(int hopDistance) {
        this.hopDistance = hopDistance;
    }
}
