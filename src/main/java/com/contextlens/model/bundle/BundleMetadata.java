package com.contextlens.model.bundle;

public class BundleMetadata {

    private String filePath;
    private int startLine;
    private int endLine;
    private String repoRoot;

    public BundleMetadata() {}

    public BundleMetadata(String filePath, int startLine, int endLine, String repoRoot) {
        this.filePath = filePath;
        this.startLine = startLine;
        this.endLine = endLine;
        this.repoRoot = repoRoot;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public int getStartLine() {
        return startLine;
    }

    public void setStartLine(int startLine) {
        this.startLine = startLine;
    }

    public int getEndLine() {
        return endLine;
    }

    public void setEndLine(int endLine) {
        this.endLine = endLine;
    }

    public String getRepoRoot() {
        return repoRoot;
    }

    public void setRepoRoot(String repoRoot) {
        this.repoRoot = repoRoot;
    }
}
