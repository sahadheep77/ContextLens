package com.contextlens.service;

import com.contextlens.model.repomaps.CallEdge;
import com.contextlens.model.repomaps.FileEntry;
import com.contextlens.model.repomaps.RepoMap;
import com.contextlens.model.repomaps.Symbol;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;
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
    private final Map<String, Set<String>> methodIdsByShortKey = new HashMap<>();
    private String repoRoot;

    @Autowired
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

        this.repoRoot = repoMap.getRepoRoot() != null
                ? repoMap.getRepoRoot().replace('\\', '/')
                : null;
        symbolById.clear();
        fileBySymbolId.clear();
        calleesOf.clear();
        callersOf.clear();
        methodIdsByShortKey.clear();

        if (repoMap.getFiles() != null) {
            for (FileEntry file : repoMap.getFiles()) {
                if (file == null || file.getSymbols() == null) {
                    continue;
                }
                if (file.getPath() != null) {
                    file.setPath(file.getPath().replace('\\', '/'));
                }
                for (Symbol symbol : file.getSymbols()) {
                    if (symbol == null || symbol.getId() == null || symbol.getId().isBlank()) {
                        continue;
                    }
                    symbolById.put(symbol.getId(), symbol);
                    fileBySymbolId.put(symbol.getId(), file);
                    if ("method".equals(symbol.getKind())) {
                        methodIdsByShortKey
                                .computeIfAbsent(shortKey(symbol.getId()), k -> new LinkedHashSet<>())
                                .add(symbol.getId());
                    }
                }
            }
        }

        if (repoMap.getCallGraph() != null) {
            for (CallEdge edge : repoMap.getCallGraph()) {
                if (edge != null
                        && edge.getCaller() != null && !edge.getCaller().isBlank()
                        && edge.getCallee() != null && !edge.getCallee().isBlank()) {
                    calleesOf
                            .computeIfAbsent(edge.getCaller(), k -> new LinkedHashSet<>())
                            .addAll(resolveCalleeIds(edge.getCallee()));
                }
            }
        }

        for (Symbol symbol : symbolById.values()) {
            if ("method".equals(symbol.getKind()) && symbol.getCalls() != null) {
                for (String calleeId : symbol.getCalls()) {
                    if (calleeId != null && !calleeId.isBlank()) {
                        calleesOf
                                .computeIfAbsent(symbol.getId(), k -> new LinkedHashSet<>())
                                .addAll(resolveCalleeIds(calleeId));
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
        return Collections.unmodifiableSet(calleesOf.getOrDefault(methodId, Collections.emptySet()));
    }

    public Set<String> getCallers(String methodId) {
        return Collections.unmodifiableSet(callersOf.getOrDefault(methodId, Collections.emptySet()));
    }

    public String getRepoRoot() {
        return repoRoot;
    }

    public boolean hasSymbol(String id) {
        return symbolById.containsKey(id);
    }

    private String shortKey(String id) {
        int parenIndex = id.indexOf('(');
        return parenIndex >= 0 ? id.substring(0, parenIndex) : id;
    }

    private Set<String> resolveCalleeIds(String calleeId) {
        if (symbolById.containsKey(calleeId)) {
            return Set.of(calleeId);
        }
        Set<String> matches = methodIdsByShortKey.get(calleeId);
        if (matches != null && !matches.isEmpty()) {
            return matches;
        }
        return Set.of(calleeId);
    }
}
