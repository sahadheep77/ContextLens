package com.contextlens.controller;

import com.contextlens.model.bundle.ContextBundle;
import com.contextlens.service.ContextBuilder;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ContextController {

    private final ContextBuilder contextBuilder;

    public ContextController(ContextBuilder contextBuilder) {
        this.contextBuilder = contextBuilder;
    }

    @GetMapping("/context")
    public ResponseEntity<ContextBundle> getContext(
            @RequestParam("target") String target,
            @RequestParam(value = "depth", defaultValue = "1") int depth) {

        if (depth < 0) {
            throw new IllegalArgumentException("depth must be >= 0, got: " + depth);
        }

        ContextBundle bundle = contextBuilder.getContext(target, depth);
        return ResponseEntity.ok(bundle);
    }
}
