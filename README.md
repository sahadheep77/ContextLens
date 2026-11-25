# ContextLens

# What is this project?

I built ContextLens to solve a critical bottleneck when feeding code into Large Language Models. 

When you want an LLM to generate technical interview questions about a student project, you cannot dump the entire repository into the prompt. That wastes tokens, costs money, and introduces noise that makes the model hallucinate. 

ContextLens is the second service in a multi-part evaluation platform. Part 1, RepoLens, scans a repository and outputs a lightweight structural map of all classes, methods, and call connections. My service takes that map, receives a target method from an interviewer, explores the call graph in both directions, slices the exact source lines needed from disk, trims the result to fit a character budget, and packages it into a clean JSON bundle ready for an LLM prompt.

# The Architecture and Pipeline

Here is the exact data flow I designed:

1. Startup and In-Memory Indexing:
At startup, RepoMapLoader validates that the repository path exists and deserializes the RepoLens map. RepoMapIndex builds four bidirectional lookup tables in memory: symbolById, fileBySymbolId, calleesOf, and callersOf. This allows O(1) lookups during graph traversal without touching a database.

2. Receiving the Request:
A client makes a GET request to /context specifying the target method and the traversal depth. Because method identifiers contain hash characters, for example OrderService#processOrder(Long), the controller normalizes URL-encoded values and validates that depth is non-negative.

3. Target and Enclosing Class Extraction:
ContextBuilder locates the target method. It uses SourceReader to read only the lines between start_line and end_line from the actual file on disk. It also extracts the enclosing class, including its fields, sibling method signatures, and class body.

4. Bounded Bidirectional Graph Traversal:
ContextBuilder runs two separate Breadth-First Searches:
First, an upward search following callersOf to find who calls this method, up to the requested depth.
Second, a downward search following calleesOf to find what this method calls, up to the requested depth.
Both searches share a single visited set. This prevents infinite loops on recursive calls or circular dependencies (such as method A calling B and B calling A), and guarantees that every method appears at most once in the response.

5. External and Missing Symbols:
If a callee is an external library or JDK call, such as System.out.println, it has no file entry. ContextLens marks it as signature-only and includes it with zero code lines. If a local source file is missing from disk, ContextLens records a warning, falls back to signature-only, and continues serving the request rather than failing with a 500 error.

6. Knapsack Budget Trimming:
The bundle enforces a configurable character limit. The enclosing class and target method are anchor elements and are never dropped. If the target method alone exceeds the limit, its code is truncated and a truncated flag is set. For the remaining callers and callees, ContextLens sorts candidate nodes by hop distance ascending. On tie-breaks at the same distance, it drops callees before callers to preserve usage context. Dropped nodes are recorded in a droppedItems array so downstream LLM prompts know what was excluded.

7. Response Packaging:
The result is returned as a single JSON ContextBundle containing the target method, enclosing class, callers, callees, metadata, warnings, and dropped items.

# API Reference

Endpoint: GET /context

Query Parameters:
- target (required): The fully qualified method identifier, URL encoded if containing a hash. Example: com.example.service.OrderService%23processOrder(Long)
- depth (optional): Number of hops upward and downward. Defaults to 1. Must be greater than or equal to 0.

Example Request:
curl "http://localhost:8080/context?target=com.example.service.OrderService%23processOrder(Long)&depth=2"

HTTP Status Codes:
- 200 OK: ContextBundle successfully generated.
- 400 Bad Request: Missing target parameter or negative depth value.
- 404 Not Found: Target method identifier does not exist in the repository map.
- 500 Internal Server Error: Repository root missing or unreadable source files.

# Project Structure

src/main/java/com/contextlens/
  ContextLensApplication.java: Spring Boot entry point.
  config/
    RepoLensConfig.java: Typed configuration properties for repo path and character limits.
  controller/
    ContextController.java: REST controller exposing the GET /context endpoint.
  exception/
    TargetNotFoundException.java: Domain exception for unmapped methods.
    GlobalExceptionHandler.java: Controller advice mapping exceptions to clean JSON errors.
  model/
    repomaps/
      RepoMap.java: Root model for the RepoLens JSON format.
      FileEntry.java: File paths, languages, symbols, and imports.
      Symbol.java: Class and method symbols with line numbers and calls.
      CallEdge.java: Authoritative caller and callee pairs.
    bundle/
      ContextBundle.java: Complete response payload returned to callers.
      MethodContext.java: Sliced code and signatures for a method node.
      ClassContext.java: Enclosing class fields, signatures, and source.
      BundleMetadata.java: File path, line bounds, and root location.
      DroppedItem.java: Records any node dropped or truncated due to size limits.
  service/
    RepoMapLoader.java: Reads and validates the RepoLens JSON file.
    RepoMapIndex.java: Builds fast in-memory forward and reverse graph indexes.
    SourceReader.java: Uses Java NIO to slice specific line ranges from disk.
    ContextBuilder.java: Orchestrates BFS traversal, deduplication, and budget trimming.

src/test/java/com/contextlens/
  controller/
    ContextControllerTest.java: MockMvc tests covering status codes and query parameter validation.
  service/
    ContextBuilderTest.java: Full test suite covering all 10 edge cases.
  util/
    TestRepoMapBuilder.java: Fluent in-memory test fixture builder.

# Running the Application

Prerequisites:
- Java 21 SDK
- Maven 3.9+

Configuration:
Open src/main/resources/application.properties and point to your RepoLens JSON output:
contextlens.repo-map-path=/path/to/repolens.json
contextlens.max-bundle-chars=50000

Run with Maven:
mvn spring-boot:run

Run the Test Suite:
mvn test

The test suite executes 14 unit and integration tests covering call cycles, recursion, external library calls, character budget truncation, tie-breaking logic, and file fallback scenarios with zero external dependencies.
