package com.contextlens.service;

import com.contextlens.config.RepoLensConfig;
import com.contextlens.model.repomaps.RepoMap;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;

@Service
public class RepoMapLoader {

    private final RepoLensConfig config;
    private final ObjectMapper objectMapper;

    public RepoMapLoader(RepoLensConfig config, ObjectMapper objectMapper) {
        this.config = config;
        this.objectMapper = objectMapper;
    }

    public RepoMap load() throws IOException {
        String repoMapPath = config.getRepoMapPath();
        if (repoMapPath == null || repoMapPath.isBlank()) {
            throw new IllegalStateException("RepoLens JSON file path not configured");
        }
        File jsonFile = new File(repoMapPath);

        if (!jsonFile.exists() || !jsonFile.isFile()) {
            throw new IOException("RepoLens JSON file not found: " + repoMapPath);
        }

        RepoMap repoMap = objectMapper.readValue(jsonFile, RepoMap.class);
        if (repoMap == null) {
            throw new IllegalStateException("repoLens JSON is empty or null : " + repoMapPath);
        }
        String repoRootPath = repoMap.getRepoRoot();
        if (repoRootPath == null || repoRootPath.isBlank()) {
            throw new IllegalStateException("repo_root is not present in RepoLens JSON : " + repoMapPath);
        }

        File repoRoot = new File(repoRootPath);
        if (!repoRoot.exists() || !repoRoot.isDirectory()) {
            throw new IllegalStateException("repo_root in RepoLens JSON does not exist on disk: " + repoRootPath);
        }

        return repoMap;
    }
}
