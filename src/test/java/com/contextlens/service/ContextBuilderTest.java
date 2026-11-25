package com.contextlens.service;

import com.contextlens.config.RepoLensConfig;
import com.contextlens.exception.TargetNotFoundException;
import com.contextlens.model.bundle.ContextBundle;
import com.contextlens.model.bundle.MethodContext;
import com.contextlens.model.repomaps.RepoMap;
import com.contextlens.util.TestRepoMapBuilder;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ContextBuilderTest {

    @TempDir
    static Path tempDir;

    private static Path alphaFile;
    private static Path betaFile;
    private static Path gammaFile;
    private static Path deltaFile;

    private static final String ALPHA_SOURCE =
        "package com.example;\n" +
        "\n" +
        "public class Alpha {\n" +
        "\n" +
        "    private int value;\n" +
        "\n" +
        "    public void helperA() {\n" +
        "        System.out.println(\"helperA\");\n" +
        "    }\n" +
        "\n" +
        "    public void target() {\n" +
        "        helperA();\n" +
        "    }\n" +
        "\n" +
        "    public void cycleA() {\n" +
        "        new com.example.Beta().cycleB();\n" +
        "    }\n" +
        "\n" +
        "    public int factorial(int n) {\n" +
        "        if (n <= 1) return 1;\n" +
        "        return n * factorial(n - 1);\n" +
        "    }\n" +
        "}\n";

    private static final String BETA_SOURCE =
        "package com.example;\n" +
        "\n" +
        "public class Beta {\n" +
        "\n" +
        "    public void callTarget() {\n" +
        "        new com.example.Alpha().target();\n" +
        "    }\n" +
        "\n" +
        "    public void cycleB() {\n" +
        "        new com.example.Alpha().cycleA();\n" +
        "    }\n" +
        "}\n";

    private static final String GAMMA_SOURCE =
        "package com.example;\n" +
        "\n" +
        "public class Gamma {\n" +
        "\n" +
        "    public void bigMethod() {\n" +
        "        String dummy = \"" + "X".repeat(500) + "\";\n" +
        "    }\n" +
        "}\n";

    private static final String DELTA_SOURCE =
        "package com.example;\n" +
        "\n" +
        "public class Delta {\n" +
        "\n" +
        "    public void shared() {\n" +
        "        System.out.println(\"shared\");\n" +
        "    }\n" +
        "}\n";

    @BeforeAll
    static void writeFixtureFiles() throws IOException {
        alphaFile = tempDir.resolve("Alpha.java");
        betaFile = tempDir.resolve("Beta.java");
        gammaFile = tempDir.resolve("Gamma.java");
        deltaFile = tempDir.resolve("Delta.java");

        Files.writeString(alphaFile, ALPHA_SOURCE);
        Files.writeString(betaFile, BETA_SOURCE);
        Files.writeString(gammaFile, GAMMA_SOURCE);
        Files.writeString(deltaFile, DELTA_SOURCE);
    }

    private ContextBuilder buildContextBuilder(RepoMap map, int maxChars) {
        RepoMapIndex index = new RepoMapIndex(map);
        RepoLensConfig config = new RepoLensConfig();
        config.setRepoMapPath("dummy");
        config.setMaxBundleChars(maxChars);
        return new ContextBuilder(index, config);
    }

    @Test
    @DisplayName("T1: target with no callers — callers list must be empty")
    void testNoCallers() {
        String repoRoot = tempDir.toString();
        RepoMap map = TestRepoMapBuilder.builder()
            .repoRoot(repoRoot)
            .addFile("Alpha.java")
                .addClassSymbol("com.example.Alpha", "Alpha", 1, 23)
                .addMethodSymbol("com.example.Alpha#helperA()", "com.example.Alpha",
                                 "helperA", "public void helperA()", 7, 9)
            .build();

        ContextBuilder builder = buildContextBuilder(map, 50_000);
        ContextBundle bundle = builder.getContext("com.example.Alpha#helperA()", 1);

        assertNotNull(bundle);
        assertNotNull(bundle.getTargetMethod());
        assertEquals("com.example.Alpha#helperA()", bundle.getTargetMethod().getMethodId());
        assertTrue(bundle.getCallers().isEmpty());
        assertTrue(bundle.getWarnings().isEmpty());
        assertNotNull(bundle.getEnclosingClass());
        assertEquals("com.example.Alpha", bundle.getEnclosingClass().getClassId());
    }

    @Test
    @DisplayName("T2: call cycle (A->B->A) — each method appears at most once and no infinite loop")
    void testCallCycle() {
        String repoRoot = tempDir.toString();
        RepoMap map = TestRepoMapBuilder.builder()
            .repoRoot(repoRoot)
            .addFile("Alpha.java")
                .addClassSymbol("com.example.Alpha", "Alpha", 1, 23)
                .addMethodSymbol("com.example.Alpha#cycleA()", "com.example.Alpha",
                                 "cycleA", "public void cycleA()", 15, 17)
                    .calls("com.example.Beta#cycleB()")
            .addFile("Beta.java")
                .addClassSymbol("com.example.Beta", "Beta", 1, 12)
                .addMethodSymbol("com.example.Beta#cycleB()", "com.example.Beta",
                                 "cycleB", "public void cycleB()", 9, 11)
                    .calls("com.example.Alpha#cycleA()")
            .addCallEdge("com.example.Alpha#cycleA()", "com.example.Beta#cycleB()")
            .addCallEdge("com.example.Beta#cycleB()", "com.example.Alpha#cycleA()")
            .build();

        ContextBuilder builder = buildContextBuilder(map, 50_000);
        ContextBundle bundle = builder.getContext("com.example.Alpha#cycleA()", 2);

        assertNotNull(bundle);
        assertEquals("com.example.Alpha#cycleA()", bundle.getTargetMethod().getMethodId());

        Set<String> seenIds = new HashSet<>();
        seenIds.add(bundle.getTargetMethod().getMethodId());

        for (MethodContext caller : bundle.getCallers()) {
            assertTrue(seenIds.add(caller.getMethodId()));
        }
        for (MethodContext callee : bundle.getCallees()) {
            assertTrue(seenIds.add(callee.getMethodId()));
        }

        assertTrue(bundle.getWarnings().isEmpty());
    }

    @Test
    @DisplayName("T3: recursive method — appears as target only, not duplicated in callees or callers")
    void testRecursiveMethod() {
        String repoRoot = tempDir.toString();
        RepoMap map = TestRepoMapBuilder.builder()
            .repoRoot(repoRoot)
            .addFile("Alpha.java")
                .addClassSymbol("com.example.Alpha", "Alpha", 1, 23)
                .addMethodSymbol("com.example.Alpha#factorial(int)", "com.example.Alpha",
                                 "factorial", "public int factorial(int n)", 19, 22)
                    .calls("com.example.Alpha#factorial(int)")
            .addCallEdge("com.example.Alpha#factorial(int)", "com.example.Alpha#factorial(int)")
            .build();

        ContextBuilder builder = buildContextBuilder(map, 50_000);
        ContextBundle bundle = builder.getContext("com.example.Alpha#factorial(int)", 1);

        assertNotNull(bundle);
        assertEquals("com.example.Alpha#factorial(int)", bundle.getTargetMethod().getMethodId());

        boolean inCallees = bundle.getCallees().stream()
            .anyMatch(c -> "com.example.Alpha#factorial(int)".equals(c.getMethodId()));
        boolean inCallers = bundle.getCallers().stream()
            .anyMatch(c -> "com.example.Alpha#factorial(int)".equals(c.getMethodId()));

        assertFalse(inCallees);
        assertFalse(inCallers);
    }

    @Test
    @DisplayName("T4: external callee — appears as signature-only node with no code")
    void testExternalCallee() {
        String repoRoot = tempDir.toString();
        RepoMap map = TestRepoMapBuilder.builder()
            .repoRoot(repoRoot)
            .addFile("Alpha.java")
                .addClassSymbol("com.example.Alpha", "Alpha", 1, 23)
                .addMethodSymbol("com.example.Alpha#helperA()", "com.example.Alpha",
                                 "helperA", "public void helperA()", 7, 9)
                    .calls("java.io.PrintStream#println(String)")
            .addCallEdge("com.example.Alpha#helperA()", "java.io.PrintStream#println(String)")
            .build();

        ContextBuilder builder = buildContextBuilder(map, 50_000);
        ContextBundle bundle = builder.getContext("com.example.Alpha#helperA()", 1);

        assertNotNull(bundle);
        assertEquals(1, bundle.getCallees().size());
        MethodContext callee = bundle.getCallees().get(0);
        assertEquals("java.io.PrintStream#println(String)", callee.getMethodId());
        assertTrue(callee.isSignatureOnly());
        assertNull(callee.getCode());
    }

    @Test
    @DisplayName("T5: target method exceeds size limit — code truncated, flag set")
    void testLargeMethodTruncated() {
        String repoRoot = tempDir.toString();
        RepoMap map = TestRepoMapBuilder.builder()
            .repoRoot(repoRoot)
            .addFile("Gamma.java")
                .addClassSymbol("com.example.Gamma", "Gamma", 1, 8)
                .addMethodSymbol("com.example.Gamma#bigMethod()", "com.example.Gamma",
                                 "bigMethod", "public void bigMethod()", 5, 7)
            .build();

        ContextBuilder builder = buildContextBuilder(map, 100);
        ContextBundle bundle = builder.getContext("com.example.Gamma#bigMethod()", 0);

        assertNotNull(bundle);
        assertTrue(bundle.isTruncated());
        assertNotNull(bundle.getTargetMethod().getCode());
        assertEquals(100, bundle.getTargetMethod().getCode().length());
        assertTrue(bundle.getDroppedItems().stream()
            .anyMatch(d -> "com.example.Gamma#bigMethod()".equals(d.getMethodId()) && "TRUNCATED".equals(d.getReason())));
    }

    @Test
    @DisplayName("T6: non-existent target — throws TargetNotFoundException")
    void testTargetNotFound() {
        String repoRoot = tempDir.toString();
        RepoMap map = TestRepoMapBuilder.builder()
            .repoRoot(repoRoot)
            .build();

        ContextBuilder builder = buildContextBuilder(map, 50_000);

        assertThrows(TargetNotFoundException.class,
            () -> builder.getContext("com.example.DoesNotExist#missing()", 1));
    }

    @Test
    @DisplayName("T7: depth 0 — only target method and enclosing class returned")
    void testDepthZero() {
        String repoRoot = tempDir.toString();
        RepoMap map = TestRepoMapBuilder.builder()
            .repoRoot(repoRoot)
            .addFile("Alpha.java")
                .addClassSymbol("com.example.Alpha", "Alpha", 1, 23)
                .addMethodSymbol("com.example.Alpha#target()", "com.example.Alpha",
                                 "target", "public void target()", 11, 13)
                    .calls("com.example.Alpha#helperA()")
                .addMethodSymbol("com.example.Alpha#helperA()", "com.example.Alpha",
                                 "helperA", "public void helperA()", 7, 9)
            .addCallEdge("com.example.Alpha#target()", "com.example.Alpha#helperA()")
            .build();

        ContextBuilder builder = buildContextBuilder(map, 50_000);
        ContextBundle bundle = builder.getContext("com.example.Alpha#target()", 0);

        assertNotNull(bundle);
        assertTrue(bundle.getCallers().isEmpty());
        assertTrue(bundle.getCallees().isEmpty());
        assertNotNull(bundle.getEnclosingClass());
        assertEquals("com.example.Alpha", bundle.getEnclosingClass().getClassId());
    }

    @Test
    @DisplayName("T8: source file missing on disk — falls back to signature-only, warning recorded")
    void testMissingSourceFile() {
        String repoRoot = tempDir.toString();
        RepoMap map = TestRepoMapBuilder.builder()
            .repoRoot(repoRoot)
            .addFile("Missing.java")
                .addClassSymbol("com.example.Missing", "Missing", 1, 20)
                .addMethodSymbol("com.example.Missing#gone()", "com.example.Missing",
                                 "gone", "public void gone()", 5, 10)
            .build();

        ContextBuilder builder = buildContextBuilder(map, 50_000);
        ContextBundle bundle = builder.getContext("com.example.Missing#gone()", 1);

        assertNotNull(bundle);
        assertTrue(bundle.getTargetMethod().isSignatureOnly());
        assertFalse(bundle.getWarnings().isEmpty());
        assertTrue(bundle.getWarnings().stream().anyMatch(w -> w.contains("Missing.java")));
    }

    @Test
    @DisplayName("T9: method reachable by multiple paths — appears exactly once in bundle")
    void testMultiplePathsDeduplication() {
        String repoRoot = tempDir.toString();
        RepoMap map = TestRepoMapBuilder.builder()
            .repoRoot(repoRoot)
            .addFile("Alpha.java")
                .addClassSymbol("com.example.Alpha", "Alpha", 1, 23)
                .addMethodSymbol("com.example.Alpha#target()", "com.example.Alpha",
                                 "target", "public void target()", 11, 13)
                    .calls("com.example.Alpha#helperA()", "com.example.Delta#shared()")
                .addMethodSymbol("com.example.Alpha#helperA()", "com.example.Alpha",
                                 "helperA", "public void helperA()", 7, 9)
                    .calls("com.example.Delta#shared()")
            .addFile("Delta.java")
                .addClassSymbol("com.example.Delta", "Delta", 1, 8)
                .addMethodSymbol("com.example.Delta#shared()", "com.example.Delta",
                                 "shared", "public void shared()", 5, 7)
            .addCallEdge("com.example.Alpha#target()", "com.example.Alpha#helperA()")
            .addCallEdge("com.example.Alpha#target()", "com.example.Delta#shared()")
            .addCallEdge("com.example.Alpha#helperA()", "com.example.Delta#shared()")
            .build();

        ContextBuilder builder = buildContextBuilder(map, 50_000);
        ContextBundle bundle = builder.getContext("com.example.Alpha#target()", 2);

        assertNotNull(bundle);
        long count = bundle.getCallees().stream()
            .filter(c -> "com.example.Delta#shared()".equals(c.getMethodId()))
            .count();

        assertEquals(1, count);
    }

    @Test
    @DisplayName("T10: tie-break at equal distance — drops callee before caller when budget runs out")
    void testTieBreakCalleeBeforeCaller() {
        String repoRoot = tempDir.toString();
        RepoMap map = TestRepoMapBuilder.builder()
            .repoRoot(repoRoot)
            .addFile("Alpha.java")
                .addClassSymbol("com.example.Alpha", "Alpha", 1, 23)
                .addMethodSymbol("com.example.Alpha#target()", "com.example.Alpha",
                                 "target", "public void target()", 11, 13)
                    .calls("com.example.Alpha#helperA()")
                .addMethodSymbol("com.example.Alpha#helperA()", "com.example.Alpha",
                                 "helperA", "public void helperA()", 7, 9)
            .addFile("Beta.java")
                .addClassSymbol("com.example.Beta", "Beta", 1, 12)
                .addMethodSymbol("com.example.Beta#callTarget()", "com.example.Beta",
                                 "callTarget", "public void callTarget()", 5, 7)
                    .calls("com.example.Alpha#target()")
            .addCallEdge("com.example.Beta#callTarget()", "com.example.Alpha#target()")
            .addCallEdge("com.example.Alpha#target()", "com.example.Alpha#helperA()")
            .build();

        ContextBuilder probe = buildContextBuilder(map, 100_000);
        ContextBundle fullBundle = probe.getContext("com.example.Alpha#target()", 1);
        int classChars = fullBundle.getEnclosingClass().getSourceCode().length();
        int targetChars = fullBundle.getTargetMethod().getCode().length();
        int callerChars = fullBundle.getCallers().get(0).getCode().length();

        int tightBudget = classChars + targetChars + callerChars;
        ContextBuilder builder = buildContextBuilder(map, tightBudget);
        ContextBundle bundle = builder.getContext("com.example.Alpha#target()", 1);

        assertNotNull(bundle);
        assertEquals(1, bundle.getCallers().size());
        assertTrue(bundle.getCallees().isEmpty());
        assertTrue(bundle.getDroppedItems().stream()
            .anyMatch(d -> "com.example.Alpha#helperA()".equals(d.getMethodId()) && "DROPPED_SIZE_LIMIT".equals(d.getReason())));
    }
}
