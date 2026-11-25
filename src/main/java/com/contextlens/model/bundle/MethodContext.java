package com.contextlens.model.bundle;

public class MethodContext {

    private String methodId;
    private String signature;
    private String code;
    private boolean signatureOnly;
    private int hopDistance;
    private String direction;

    public MethodContext() {}

    public String getMethodId() {
        return methodId;
    }

    public void setMethodId(String methodId) {
        this.methodId = methodId;
    }

    public String getSignature() {
        return signature;
    }

    public void setSignature(String signature) {
        this.signature = signature;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public boolean isSignatureOnly() {
        return signatureOnly;
    }

    public void setSignatureOnly(boolean signatureOnly) {
        this.signatureOnly = signatureOnly;
    }

    public int getHopDistance() {
        return hopDistance;
    }

    public void setHopDistance(int hopDistance) {
        this.hopDistance = hopDistance;
    }

    public String getDirection() {
        return direction;
    }

    public void setDirection(String direction) {
        this.direction = direction;
    }
}
