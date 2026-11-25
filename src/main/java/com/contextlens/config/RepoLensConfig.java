package com.contextlens.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "contextlens")
public class RepoLensConfig {

    @NotBlank(message = "contextlens.repo-map-path must not be blank")
    private String repoMapPath;

    @Positive(message = "contextlens.max-bundle-chars must be a positive integer")
    private int maxBundleChars;

    public String getRepoMapPath() {
        return repoMapPath;
    }

    public void setRepoMapPath(String repoMapPath) {
        this.repoMapPath = repoMapPath;
    }

    public int getMaxBundleChars() {
        return maxBundleChars;
    }

    public void setMaxBundleChars(int maxBundleChars) {
        this.maxBundleChars = maxBundleChars;
    }
}
