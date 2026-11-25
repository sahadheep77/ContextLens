package com.contextlens.util;

import com.contextlens.model.repomaps.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class TestRepoMapBuilder {

    private long repoId = 1L;
    private String repoRoot = "/tmp/test-repo";

    private final List<FileEntry> files = new ArrayList<>();
    private final List<CallEdge> callGraph = new ArrayList<>();

    private FileEntry currentFile;
    private Symbol currentSymbol;
    private List<Symbol> currentFileSymbols;
    private List<String> currentSymbolCalls;

    private TestRepoMapBuilder() {}

    public static TestRepoMapBuilder builder() {
        return new TestRepoMapBuilder();
    }

    public TestRepoMapBuilder repoRoot(String path) {
        this.repoRoot = path;
        return this;
    }

    public TestRepoMapBuilder repoId(long id) {
        this.repoId = id;
        return this;
    }

    public TestRepoMapBuilder addFile(String relativePath) {
        flushCurrentSymbol();
        flushCurrentFile();
        currentFileSymbols = new ArrayList<>();
        currentFile = new FileEntry();
        currentFile.setPath(relativePath);
        currentFile.setLanguage("java");
        currentFile.setSymbols(currentFileSymbols);
        currentFile.setImports(new ArrayList<>());
        return this;
    }

    public TestRepoMapBuilder addClassSymbol(String id, String name, int startLine, int endLine) {
        flushCurrentSymbol();
        currentSymbol = new Symbol();
        currentSymbol.setId(id);
        currentSymbol.setKind("class");
        currentSymbol.setName(name);
        currentSymbol.setStartLine(startLine);
        currentSymbol.setEndLine(endLine);
        currentSymbol.setFields(new ArrayList<>());
        return this;
    }

    public TestRepoMapBuilder withField(String field) {
        if (currentSymbol != null && currentSymbol.getFields() != null) {
            currentSymbol.getFields().add(field);
        }
        return this;
    }

    public TestRepoMapBuilder addMethodSymbol(String id, String enclosingClass, String name,
                                               String signature, int startLine, int endLine) {
        flushCurrentSymbol();
        currentSymbolCalls = new ArrayList<>();
        currentSymbol = new Symbol();
        currentSymbol.setId(id);
        currentSymbol.setKind("method");
        currentSymbol.setName(name);
        currentSymbol.setEnclosingClass(enclosingClass);
        currentSymbol.setSignature(signature);
        currentSymbol.setStartLine(startLine);
        currentSymbol.setEndLine(endLine);
        currentSymbol.setCalls(currentSymbolCalls);
        return this;
    }

    public TestRepoMapBuilder calls(String... calleeIds) {
        if (currentSymbolCalls != null) {
            currentSymbolCalls.addAll(Arrays.asList(calleeIds));
        }
        return this;
    }

    public TestRepoMapBuilder addCallEdge(String caller, String callee) {
        CallEdge edge = new CallEdge();
        edge.setCaller(caller);
        edge.setCallee(callee);
        callGraph.add(edge);
        return this;
    }

    public RepoMap build() {
        flushCurrentSymbol();
        flushCurrentFile();
        RepoMap map = new RepoMap();
        map.setRepoId(repoId);
        map.setRepoRoot(repoRoot);
        map.setFiles(files);
        map.setCallGraph(callGraph);
        return map;
    }

    private void flushCurrentSymbol() {
        if (currentSymbol != null && currentFileSymbols != null) {
            currentFileSymbols.add(currentSymbol);
        }
        currentSymbol = null;
        currentSymbolCalls = null;
    }

    private void flushCurrentFile() {
        if (currentFile != null) {
            files.add(currentFile);
        }
        currentFile = null;
        currentFileSymbols = null;
    }
}
