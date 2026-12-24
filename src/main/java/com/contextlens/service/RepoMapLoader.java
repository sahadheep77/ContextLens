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
    // TODO: Check repoMap != null and repoMap.getRepoRoot()
    // is not null/blank before calling new File(...)
    public RepoMap load() throws IOException {
        // TODO: Check config.getRepoMapPath() is not null/blank before calling new File(...).
        File jsonFile = new File(config.getRepoMapPath());

        if (!jsonFile.exists() || !jsonFile.isFile()) {
            throw new IOException("RepoLens JSON file not found: " + config.getRepoMapPath());
        }

        RepoMap repoMap = objectMapper.readValue(jsonFile, RepoMap.class);

        File repoRoot = new File(repoMap.getRepoRoot());
        if (!repoRoot.exists() || !repoRoot.isDirectory()) {
            throw new IllegalStateException("repo_root in RepoLens JSON does not exist on disk: " + repoMap.getRepoRoot());
        }

        return repoMap;
    }
}
