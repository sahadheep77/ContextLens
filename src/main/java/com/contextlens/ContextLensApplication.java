package com.contextlens;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import com.contextlens.config.RepoLensConfig;

@SpringBootApplication
@EnableConfigurationProperties(RepoLensConfig.class)
public class ContextLensApplication {

    public static void main(String[] args) {
        SpringApplication.run(ContextLensApplication.class, args);
    }
}
