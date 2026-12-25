package com.contextlens.service;

import com.contextlens.config.RepoLensConfig;
import com.contextlens.model.bundle.ContextBundle;
import com.contextlens.model.bundle.MethodContext;
import com.contextlens.model.repomaps.RepoMap;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class RepoLensIntegrationTest {

    private static final String SNAPSHOT_PATH = "repolens.json";

    private static RepoMapIndex index;
    private static ContextBuilder contextBuilder;

    @BeforeAll
    static void loadRealSnapshot() throws IOException {
        File snapshot = new File(SNAPSHOT_PATH);
        assumeTrue(snapshot.isFile(), "Skipping integration test: repolens.json not found");

        RepoLensConfig config = new RepoLensConfig();
        config.setRepoMapPath(snapshot.getAbsolutePath());
        config.setMaxBundleChars(50_000);

        RepoMapLoader loader = new RepoMapLoader(config, new ObjectMapper());
        RepoMap repoMap = loader.load();
        assumeTrue(new File(repoMap.getRepoRoot()).isDirectory(),
                "Skipping integration test: repo_root not present on disk");

        index = new RepoMapIndex(repoMap);
        contextBuilder = new ContextBuilder(index, config);
    }

    @Test
    @DisplayName("Normalizes Windows backslashes in repo_root and file.path")
    void normalizesPaths() {
        assertFalse(index.getRepoRoot().contains("\\"), "repo_root should use forward slashes");

        ContextBundle bundle = contextBuilder.getContext(
                "org.springframework.samples.petclinic.owner.OwnerController#findPaginatedForOwnersLastName(int,String)", 1);
        assertFalse(bundle.getMetadata().getRepoRoot().contains("\\"));
        assertFalse(bundle.getMetadata().getFilePath().contains("\\"));
    }

    @Test
    @DisplayName("OwnerController#findPaginatedForOwnersLastName resolves caller, internal callee, and external callees")
    void testOwnerControllerFindPaginated() {
        String target = "org.springframework.samples.petclinic.owner.OwnerController#findPaginatedForOwnersLastName(int,String)";
        ContextBundle bundle = contextBuilder.getContext(target, 1);

        assertFalse(bundle.getTargetMethod().isSignatureOnly());
        assertNotNull(bundle.getTargetMethod().getCode());
        assertTrue(bundle.getWarnings().isEmpty());

        assertTrue(ids(bundle.getCallers()).contains(
                "org.springframework.samples.petclinic.owner.OwnerController#processFindForm(int,Owner,BindingResult,Model,RedirectAttributes)"));

        MethodContext repoCallee = findById(bundle.getCallees(),
                "org.springframework.samples.petclinic.owner.OwnerRepository#findByLastNameStartingWith(String,Pageable)");
        assertNotNull(repoCallee);
        assertFalse(repoCallee.isSignatureOnly());

        MethodContext mathMax = findById(bundle.getCallees(), "Math#max");
        assertNotNull(mathMax);
        assertTrue(mathMax.isSignatureOnly());
        assertNull(mathMax.getCode());

        MethodContext pageRequest = findById(bundle.getCallees(), "org.springframework.data.domain.PageRequest#of");
        assertNotNull(pageRequest);
        assertTrue(pageRequest.isSignatureOnly());
        assertNull(pageRequest.getCode());
    }

    @Test
    @DisplayName("VetController#findPaginated resolves both overloaded VetRepository#findAll methods")
    void testVetControllerFindPaginated() {
        String target = "org.springframework.samples.petclinic.vet.VetController#findPaginated(int)";
        ContextBundle bundle = contextBuilder.getContext(target, 1);

        assertFalse(bundle.getTargetMethod().isSignatureOnly());
        assertTrue(bundle.getWarnings().isEmpty());
        assertTrue(ids(bundle.getCallers()).contains(
                "org.springframework.samples.petclinic.vet.VetController#showVetList(int,Model,RedirectAttributes)"));

        List<String> calleeIds = ids(bundle.getCallees());
        assertTrue(calleeIds.contains("org.springframework.samples.petclinic.vet.VetRepository#findAll()"));
        assertTrue(calleeIds.contains("org.springframework.samples.petclinic.vet.VetRepository#findAll(Pageable)"));
    }

    @Test
    @DisplayName("Owner#getPet(Integer) resolves callers, internal callee, and local-variable external callee")
    void testOwnerGetPet() {
        String target = "org.springframework.samples.petclinic.owner.Owner#getPet(Integer)";
        ContextBundle bundle = contextBuilder.getContext(target, 1);

        assertFalse(bundle.getTargetMethod().isSignatureOnly());
        assertTrue(bundle.getWarnings().isEmpty());
        assertTrue(ids(bundle.getCallers()).contains(
                "org.springframework.samples.petclinic.owner.Owner#addVisit(Integer,Visit)"));

        MethodContext getPets = findById(bundle.getCallees(),
                "org.springframework.samples.petclinic.owner.Owner#getPets()");
        assertNotNull(getPets);
        assertFalse(getPets.isSignatureOnly());

        MethodContext petIsNew = findById(bundle.getCallees(), "pet#isNew");
        assertNotNull(petIsNew);
        assertTrue(petIsNew.isSignatureOnly());
        assertNull(petIsNew.getCode());
    }

    private List<String> ids(List<MethodContext> methods) {
        return methods.stream().map(MethodContext::getMethodId).toList();
    }

    private MethodContext findById(List<MethodContext> methods, String id) {
        return methods.stream()
                .filter(m -> id.equals(m.getMethodId()))
                .findFirst()
                .orElse(null);
    }
}
