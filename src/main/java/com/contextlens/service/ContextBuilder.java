package com.contextlens.service;

import com.contextlens.config.RepoLensConfig;
import com.contextlens.exception.TargetNotFoundException;
import com.contextlens.model.bundle.*;
import com.contextlens.model.repomaps.FileEntry;
import com.contextlens.model.repomaps.Symbol;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.*;

@Service
public class ContextBuilder {

    private final RepoMapIndex index;
    private final RepoLensConfig config;

    public ContextBuilder(RepoMapIndex index, RepoLensConfig config) {
        this.index = index;
        this.config = config;
    }

    public ContextBundle getContext(String targetId, int depth) {
        if (targetId == null || targetId.isBlank()) {
            throw new IllegalArgumentException("target must not be blank");
        }
        if (depth < 0) {
            throw new IllegalArgumentException("depth must be >= 0, got: " + depth);
        }

        Symbol targetSymbol = index.getSymbol(targetId);
        if (targetSymbol == null) {
            throw new TargetNotFoundException("Method not found in RepoLens map: " + targetId);
        }
        // TODO: Reject non-"method" targets (v1 supports method targets only).

        List<String> warnings = new ArrayList<>();
        List<DroppedItem> droppedItems = new ArrayList<>();

        MethodContext targetContext = buildMethodContext(targetSymbol, 0, "TARGET", warnings);
        ClassContext classContext = buildClassContext(targetSymbol.getEnclosingClass(), warnings);

        Set<String> visited = new HashSet<>();
        visited.add(targetId);

        List<MethodContext> rawCallers = new ArrayList<>();
        if (depth > 0) {
            Set<String> currentLevel = new LinkedHashSet<>();
            currentLevel.add(targetId);

            for (int hop = 1; hop <= depth && !currentLevel.isEmpty(); hop++) {
                Set<String> nextLevel = new LinkedHashSet<>();
                for (String currentId : currentLevel) {
                    Set<String> callers = index.getCallers(currentId);
                    for (String callerId : callers) {
                        if (visited.add(callerId)) {
                            Symbol callerSymbol = index.getSymbol(callerId);
                            if (callerSymbol != null) {
                                MethodContext ctx = buildMethodContext(callerSymbol, hop, "CALLER", warnings);
                                rawCallers.add(ctx);
                                nextLevel.add(callerId);
                            } else {
                                MethodContext ctx = buildExternalMethodContext(callerId, hop, "CALLER");
                                rawCallers.add(ctx);
                            }
                        }
                    }
                }
                currentLevel = nextLevel;
            }
        }

        List<MethodContext> rawCallees = new ArrayList<>();
        if (depth > 0) {
            Set<String> currentLevel = new LinkedHashSet<>();
            currentLevel.add(targetId);

            for (int hop = 1; hop <= depth && !currentLevel.isEmpty(); hop++) {
                Set<String> nextLevel = new LinkedHashSet<>();
                for (String currentId : currentLevel) {
                    Set<String> callees = index.getCallees(currentId);
                    for (String calleeId : callees) {
                        if (visited.add(calleeId)) {
                            Symbol calleeSymbol = index.getSymbol(calleeId);
                            if (calleeSymbol != null) {
                                MethodContext ctx = buildMethodContext(calleeSymbol, hop, "CALLEE", warnings);
                                rawCallees.add(ctx);
                                nextLevel.add(calleeId);
                            } else {
                                MethodContext ctx = buildExternalMethodContext(calleeId, hop, "CALLEE");
                                rawCallees.add(ctx);
                            }
                        }
                    }
                }
                currentLevel = nextLevel;
            }
        }

        List<MethodContext> finalCallers = new ArrayList<>();
        List<MethodContext> finalCallees = new ArrayList<>();
        boolean truncated = applyBudget(
                targetContext,
                classContext,
                rawCallers,
                rawCallees,
                finalCallers,
                finalCallees,
                droppedItems
        );

        BundleMetadata metadata = buildMetadata(targetSymbol);

        ContextBundle bundle = new ContextBundle();
        bundle.setTargetMethod(targetContext);
        bundle.setEnclosingClass(classContext);
        bundle.setCallers(finalCallers);
        bundle.setCallees(finalCallees);
        bundle.setMetadata(metadata);
        bundle.setTruncated(truncated);
        bundle.setDroppedItems(droppedItems);
        bundle.setWarnings(warnings);

        return bundle;
    }
    private boolean applyBudget(MethodContext targetContext,
                                ClassContext classContext,
                                List<MethodContext> rawCallers,
                                List<MethodContext> rawCallees,
                                List<MethodContext> finalCallers,
                                List<MethodContext> finalCallees,
                                List<DroppedItem> droppedItems) {
        int maxBudget = config.getMaxBundleChars();
        int classCodeLength = (classContext != null && classContext.getSourceCode() != null)
                ? classContext.getSourceCode().length()
                : 0;

        boolean truncated = false;

        // TODO: Check target length against remaining budget after classCodeLength (not maxBudget alone).
        if (targetContext.getCode() != null && targetContext.getCode().length() > maxBudget) {
            targetContext.setCode(targetContext.getCode().substring(0, maxBudget));
            truncated = true;
            droppedItems.add(new DroppedItem(targetContext.getMethodId(), "TRUNCATED", 0));
        }
        // TODO : duplicating (class code already has method code)
        int targetCodeLength = (targetContext.getCode() != null) ? targetContext.getCode().length() : 0;
        int remainingBudget = Math.max(0, maxBudget - classCodeLength - targetCodeLength);

        List<MethodContext> candidates = new ArrayList<>();
        candidates.addAll(rawCallers);
        candidates.addAll(rawCallees);

        candidates.sort(Comparator
                .comparingInt(MethodContext::getHopDistance)
                .thenComparing(ctx -> "CALLER".equals(ctx.getDirection()) ? 0 : 1)
        );

        Set<String> keptMethodIds = new HashSet<>();
        // TODO: Once one method with code exceeds remainingBudget, 
        // stop keeping later methods with code (use a budgetExhausted flag) 
        // so farther hops or callees aren't kept after a closer/higher-priority method is dropped.
        for (MethodContext candidate : candidates) {
            if (candidate.isSignatureOnly() || candidate.getCode() == null) {
                keptMethodIds.add(candidate.getMethodId());
            } else {
                int codeLength = candidate.getCode().length();
                if (codeLength <= remainingBudget) {
                    remainingBudget -= codeLength;
                    keptMethodIds.add(candidate.getMethodId());
                } else {
                    droppedItems.add(new DroppedItem(
                            candidate.getMethodId(),
                            "DROPPED_SIZE_LIMIT",
                            candidate.getHopDistance()
                    ));
                }
            }
        }

        for (MethodContext caller : rawCallers) {
            if (keptMethodIds.contains(caller.getMethodId())) {
                finalCallers.add(caller);
            }
        }

        for (MethodContext callee : rawCallees) {
            if (keptMethodIds.contains(callee.getMethodId())) {
                finalCallees.add(callee);
            }
        }

        return truncated;
    }
    private MethodContext buildMethodContext(Symbol symbol, int hopDistance,
                                             String direction, List<String> warnings) {
        MethodContext ctx = new MethodContext();
        ctx.setMethodId(symbol.getId());
        ctx.setSignature(symbol.getSignature());
        ctx.setHopDistance(hopDistance);
        ctx.setDirection(direction);

        FileEntry file = index.getFile(symbol.getId());
        if (file == null) {
            ctx.setSignatureOnly(true);
            return ctx;
        }

        String absolutePath = buildAbsolutePath(file.getPath());
        if (!SourceReader.exists(absolutePath)) {
            warnings.add("Source file missing on disk, falling back to signature-only: " + file.getPath());
            ctx.setSignatureOnly(true);
            return ctx;
        }

        try {
            String code = SourceReader.readLines(absolutePath, symbol.getStartLine(), symbol.getEndLine());
            ctx.setCode(code);
            ctx.setSignatureOnly(false);
        } catch (Exception e) {
            warnings.add("Could not read source file (" + e.getMessage() + "), falling back to signature-only: " + file.getPath());
            ctx.setSignatureOnly(true);
        }

        return ctx;
    }

    private MethodContext buildExternalMethodContext(String externalId, int hopDistance,
                                                     String direction) {
        MethodContext ctx = new MethodContext();
        ctx.setMethodId(externalId);
        ctx.setSignature(externalId);
        ctx.setCode(null);
        ctx.setSignatureOnly(true);
        ctx.setHopDistance(hopDistance);
        ctx.setDirection(direction);
        return ctx;
    }

    private ClassContext buildClassContext(String classId, List<String> warnings) {
        ClassContext ctx = new ClassContext();
        ctx.setClassId(classId);

        Symbol classSym = index.getSymbol(classId);
        if (classSym == null) {
            warnings.add("Enclosing class symbol not found in map: " + classId);
            return ctx;
        }

        ctx.setClassName(classSym.getName());
        ctx.setFields(classSym.getFields() != null ? classSym.getFields() : Collections.emptyList());

        List<String> signatures = new ArrayList<>();
        FileEntry file = index.getFile(classId);
        if (file != null && file.getSymbols() != null) {
            for (Symbol sibling : file.getSymbols()) {
                if ("method".equals(sibling.getKind())
                        && classId.equals(sibling.getEnclosingClass())
                        && sibling.getSignature() != null) {
                    signatures.add(sibling.getSignature());
                }
            }
        }
        ctx.setMethodSignatures(signatures);

        if (file != null) {
            String absolutePath = buildAbsolutePath(file.getPath());
            if (SourceReader.exists(absolutePath)) {
                try {
                    String classSource = SourceReader.readLines(
                            absolutePath, classSym.getStartLine(), classSym.getEndLine());
                    ctx.setSourceCode(classSource);
                } catch (Exception e) {
                    warnings.add("Could not read class source (" + e.getMessage() + "): " + file.getPath());
                }
            } else {
                warnings.add("Source file missing on disk for enclosing class: " + file.getPath());
            }
        }

        return ctx;
    }

    private BundleMetadata buildMetadata(Symbol targetSymbol) {
        FileEntry file = index.getFile(targetSymbol.getId());
        String filePath = file != null ? file.getPath() : "<unknown>";
        return new BundleMetadata(
                filePath,
                targetSymbol.getStartLine(),
                targetSymbol.getEndLine(),
                index.getRepoRoot()
        );
    }

    // TODO: Guard against null/blank relativePath and verify resolved path stays inside repo_root (path traversal).
    private String buildAbsolutePath(String relativePath) {
        return new File(index.getRepoRoot(), relativePath).getAbsolutePath();
    }
}
