# ContextLens — Design Decisions

Each entry follows the format: **Decision → Rationale → Alternative Rejected → Trade-off**.

---

## D1: v1 supports method targets only

**Decision:** `getContext()` only accepts method ids (containing `#`). Class ids are rejected.

**Rationale:** A class can contain dozens of methods; it's unclear which call edges to include.
Focusing on a single method produces a coherent, bounded context for LLM question generation.

**Alternative rejected:** Accept class ids and include all methods of the class.
Rejected because it produces an unbounded context that could exceed any reasonable size limit
and gives the LLM too broad a scope.

**Trade-off:** Part 3 must always pick a specific method, not a class.
A future v2 could add class targets with an explicit policy (e.g. include only public methods).

---

## D2: call_graph is authoritative; Symbol.calls is fallback

**Decision:** `RepoMapIndex` builds `calleesOf` from `call_graph` first.
Any edge in `Symbol.calls` that is absent from `call_graph` is added as a fallback.

**Rationale:** `call_graph` is the result of a whole-program analysis pass in RepoLens;
`Symbol.calls` is a local parse artifact and may be incomplete (e.g. missing inherited calls).
Using `call_graph` as the primary source avoids duplicates and inconsistencies.

**Alternative rejected:** Use only `Symbol.calls`, ignore `call_graph`.
Rejected because `Symbol.calls` is less reliable — it reflects what the parser saw per-file,
not what actually appears in the cross-file call graph.

**Trade-off:** A tiny overhead: we scan both sources and deduplicate into a Set.
The Set operations are O(1), so this is negligible.

---

## D3: depth N = N hops of callers upward AND N hops of callees downward, separately

**Decision:** Callers are followed upward independently of callees.
At depth 2, you get: callers-of-callers upward, and callees-of-callees downward.

**Rationale:** Callers and callees give different context: callers show how the method is used;
callees show what it depends on. Mixing them in a single BFS would conflate the two directions.

**Alternative rejected:** A single BFS in both directions simultaneously (undirected graph traversal).
Rejected because it conflates the semantic direction of edges and makes the depth meaning ambiguous.

**Trade-off:** Two separate BFS passes instead of one. At depth N the worst-case node count
doubles, but this is bounded by the size limit.

---

## D4: in-memory index built once at startup

**Decision:** `RepoMapIndex` is built by `@PostConstruct` from one JSON file, cached in memory.
It is not rebuilt per-request or on file change.

**Rationale:** The JSON file is large but static during a session. Rebuilding it on every request
would be wasteful. Failing fast at startup (bad path, missing repo_root) is better than failing
on the first HTTP request.

**Alternative rejected:** Lazy loading (build index on first request, cache thereafter).
Rejected because startup failure is cleaner than a 500 error on the first request.

**Trade-off:** Changing the JSON file requires restarting the app. Acceptable for v1 (one repo
at a time). A future v2 could add a reload endpoint.

---

## D5: size limit enforced by dropping farthest hops first

**Decision:** When the bundle exceeds `maxBundleChars`:
1. The target method and its enclosing class are never dropped.
2. Remaining nodes are sorted by hop distance (farthest first).
3. Tie-break: drop callees before callers (at equal distance).
4. If the target method alone exceeds the limit, its code is truncated and the truncated flag is set.

**Rationale:** Farthest nodes contribute least context for the target method.
Dropping callees before callers on a tie gives priority to usage context (callers)
over dependency context (callees), which is more useful for interview questions about design intent.

**Alternative rejected:** Drop the smallest methods first (to fit the most nodes).
Rejected because a small but nearby method can be more relevant than a large but distant one.

**Trade-off:** A large caller at hop 1 might be dropped before a small callee at hop 3.
This is acceptable; the size limit is a last resort, not an everyday scenario.

---

## D6: each method appears at most once in the bundle

**Decision:** A visited set (starting with the target id) is maintained across both BFS passes.
If a method is reachable as both a caller and a callee, the first encounter wins.

**Rationale:** Duplicate entries would inflate the character count, confuse Part 3, and make
the bundle harder to reason about.

**Alternative rejected:** Allow duplicates and deduplicate at display time.
Rejected because it complicates size-limit accounting (you'd count characters twice).

**Trade-off:** The order in which callers/callees BFS runs determines which direction "wins"
when a method is reachable both ways. The spec says to run callers first (upward BFS),
so a method reachable as both gets classified as a caller.

---

## D7: missing source file → signature-only + warning, request still succeeds

**Decision:** If a source file listed in the RepoLens map is not on disk,
`ContextBuilder` logs a warning to `bundle.warnings` and continues with a signature-only node.

**Rationale:** A missing file is a data integrity issue, not a programming error.
Failing the entire request would make the API unusable whenever a repo is partially cloned
or a file is deleted after the RepoLens scan.

**Alternative rejected:** Return 500 for a missing file.
Rejected because the caller (Part 3) can still generate questions about what it has.

**Trade-off:** Part 3 must check `bundle.warnings` and `methodContext.isSignatureOnly()`
to know the context is partial.

---

## D8: enclosing class — raw source lines read from disk

**Decision:** `ClassContext.sourceCode` is populated by reading the class's `start_line` to
`end_line` from the source file, not by reconstructing from JSON fields.

**Rationale:** Raw source is unambiguous and includes Javadoc, annotations, and formatting
that the RepoLens parser may not have captured in `fields[]`.

**Alternative rejected:** Reconstruct the class body from `Symbol.fields` + method signatures.
Rejected because it produces a synthetic, incomplete representation that lacks annotations,
Javadoc, and constructors.

**Trade-off:** A missing source file means `enclosingClass.sourceCode` is null.
The `fields[]` and `methodSignatures` lists are still populated from the JSON, so Part 3
still has minimal class context even when the file is missing.

---

## D9: ContextBuilder is a plain @Service, controller is a thin wrapper

**Decision:** `ContextBuilder` has zero dependency on `jakarta.servlet` or any HTTP class.
The controller handles HTTP concerns: decoding, validation, response codes.

**Rationale:** Services that depend on the web layer cannot be unit-tested without an HTTP server.
Keeping them separate allows fast, simple JUnit tests (no `@SpringBootTest` needed).

**Alternative rejected:** Put all logic in the controller.
Rejected because it makes the core logic untestable without starting Spring MVC.

**Trade-off:** One extra class. Worth it for testability.

---

## D10: URL encoding of `#` in target ids

**Decision:** Callers must send `#` as `%23` in the query string.
Spring's `@RequestParam` decodes it automatically.

**Rationale:** `#` is a URL fragment delimiter; browsers and HTTP clients strip everything after
the first unencoded `#` before sending the request. Requiring `%23` avoids silent truncation.

**Alternative rejected:** Accept a different separator (e.g. `::` or `.`) in the endpoint.
Rejected because it would diverge from the RepoLens id format and require a translation layer.

**Trade-off:** The API is slightly less human-friendly to type by hand, but all HTTP clients
(curl with `--data-urlencode`, Postman, fetch API) handle percent-encoding trivially.
