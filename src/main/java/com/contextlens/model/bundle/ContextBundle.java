package com.contextlens.model.bundle;

import java.util.List;

public class ContextBundle {

    private MethodContext targetMethod;
    private ClassContext enclosingClass;
    private List<MethodContext> callers;
    private List<MethodContext> callees;
    private BundleMetadata metadata;
    private boolean truncated;
    private List<DroppedItem> droppedItems;
    private List<String> warnings;

    public ContextBundle() {}

    public MethodContext getTargetMethod() {
        return targetMethod;
    }

    public void setTargetMethod(MethodContext targetMethod) {
        this.targetMethod = targetMethod;
    }

    public ClassContext getEnclosingClass() {
        return enclosingClass;
    }

    public void setEnclosingClass(ClassContext enclosingClass) {
        this.enclosingClass = enclosingClass;
    }

    public List<MethodContext> getCallers() {
        return callers;
    }

    public void setCallers(List<MethodContext> callers) {
        this.callers = callers;
    }

    public List<MethodContext> getCallees() {
        return callees;
    }

    public void setCallees(List<MethodContext> callees) {
        this.callees = callees;
    }

    public BundleMetadata getMetadata() {
        return metadata;
    }

    public void setMetadata(BundleMetadata metadata) {
        this.metadata = metadata;
    }

    public boolean isTruncated() {
        return truncated;
    }

    public void setTruncated(boolean truncated) {
        this.truncated = truncated;
    }

    public List<DroppedItem> getDroppedItems() {
        return droppedItems;
    }

    public void setDroppedItems(List<DroppedItem> droppedItems) {
        this.droppedItems = droppedItems;
    }

    public List<String> getWarnings() {
        return warnings;
    }

    public void setWarnings(List<String> warnings) {
        this.warnings = warnings;
    }
}
