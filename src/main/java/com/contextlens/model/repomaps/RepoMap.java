package com.contextlens.model.repomaps;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public class RepoMap {

    @JsonProperty("repo_id")
    private long repoId;

    @JsonProperty("repo_root")
    private String repoRoot;

    @JsonProperty("files")
    private List<FileEntry> files;

    @JsonProperty("call_graph")
    private List<CallEdge> callGraph;

    public long getRepoId() {
        return repoId;
    }

    public void setRepoId(long repoId) {
        this.repoId = repoId;
    }

    public String getRepoRoot() {
        return repoRoot;
    }

    public void setRepoRoot(String repoRoot) {
        this.repoRoot = repoRoot;
    }

    public List<FileEntry> getFiles() {
        return files;
    }

    public void setFiles(List<FileEntry> files) {
        this.files = files;
    }

    public List<CallEdge> getCallGraph() {
        return callGraph;
    }

    public void setCallGraph(List<CallEdge> callGraph) {
        this.callGraph = callGraph;
    }
}
