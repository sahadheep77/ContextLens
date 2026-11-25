package com.contextlens.service;

import com.contextlens.model.repomaps.CallEdge;
import com.contextlens.model.repomaps.FileEntry;
import com.contextlens.model.repomaps.RepoMap;
import com.contextlens.model.repomaps.Symbol;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.util.*;

@Component
public class RepoMapIndex {

    private final RepoMapLoader loader;

    private final Map<String, Symbol> symbolById = new HashMap<>();
    private final Map<String, FileEntry> fileBySymbolId = new HashMap<>();
    private final Map<String, Set<String>> calleesOf = new HashMap<>();
    private final Map<String, Set<String>> callersOf = new HashMap<>();

    private String repoRoot;

    public RepoMapIndex(RepoMapLoader loader) {
        this.loader = loader;
    }

    public RepoMapIndex(RepoMap repoMap) {
        this.loader = null;
        initFromRepoMap(repoMap);
    }

    @PostConstruct
    public void buildIndexes() throws IOException {
        if (loader != null) {
            RepoMap repoMap = loader.load();
            initFromRepoMap(repoMap);
        }
    }

    public void initFromRepoMap(RepoMap repoMap) {
        if (repoMap == null) {
            throw new IllegalArgumentException("repoMap must not be null");
        }

        this.repoRoot = repoMap.getRepoRoot();
        symbolById.clear();
        fileBySymbolId.clear();
        calleesOf.clear();
        callersOf.clear();

        if (repoMap.getFiles() != null) {
            for (FileEntry file : repoMap.getFiles()) {
                if (file.getSymbols() != null) {
                    for (Symbol symbol : file.getSymbols()) {
                        symbolById.put(symbol.getId(), symbol);
                        fileBySymbolId.put(symbol.getId(), file);
                    }
                }
            }
        }

        if (repoMap.getCallGraph() != null) {
            for (CallEdge edge : repoMap.getCallGraph()) {
                if (edge.getCaller() != null && edge.getCallee() != null) {
                    calleesOf
                        .computeIfAbsent(edge.getCaller(), k -> new LinkedHashSet<>())
                        .add(edge.getCallee());
                }
            }
        }

        for (Symbol symbol : symbolById.values()) {
            if ("method".equals(symbol.getKind()) && symbol.getCalls() != null) {
                Set<String> existingCallees = calleesOf.getOrDefault(symbol.getId(), Collections.emptySet());
                for (String calleeId : symbol.getCalls()) {
                    if (!existingCallees.contains(calleeId)) {
                        calleesOf
                            .computeIfAbsent(symbol.getId(), k -> new LinkedHashSet<>())
                            .add(calleeId);
                    }
                }
            }
        }

        for (Map.Entry<String, Set<String>> entry : calleesOf.entrySet()) {
            String caller = entry.getKey();
            for (String callee : entry.getValue()) {
                callersOf
                    .computeIfAbsent(callee, k -> new LinkedHashSet<>())
                    .add(caller);
            }
        }
    }

    public Symbol getSymbol(String id) {
        return symbolById.get(id);
    }

    public FileEntry getFile(String symbolId) {
        return fileBySymbolId.get(symbolId);
    }

    public Set<String> getCallees(String methodId) {
        return calleesOf.getOrDefault(methodId, Collections.emptySet());
    }

    public Set<String> getCallers(String methodId) {
        return callersOf.getOrDefault(methodId, Collections.emptySet());
    }

    public String getRepoRoot() {
        return repoRoot;
    }

    public boolean hasSymbol(String id) {
        return symbolById.containsKey(id);
    }
}
