# Java Change Impact Analyzer

Local CLI that estimates downstream Java source and test impact from changed files. It parses Java with [JavaParser](https://javaparser.org/) and builds a source-file dependency graph from imports and syntactic type/name references. It does **not** resolve Java symbols like javac or claim full semantic analysis.

## Requirements

- JDK 17 or newer
- Maven 3.9+
- Windows PowerShell, macOS, or Linux

## Build

```powershell
mvn test
mvn package
```

Runnable shaded jar: `target/java-change-impact-analyzer-1.0.0.jar`.

## Use

From the project root being analyzed:

```powershell
java -jar C:\path\to\java-change-impact-analyzer-1.0.0.jar --changed src/main/java/com/example/Order.java
```

Or pass root and multiple paths:

```powershell
java -jar target/java-change-impact-analyzer-1.0.0.jar --root examples/sample --changed src/main/java/demo/Account.java src/main/java/demo/AccountService.java
```

Output sorts results by graph distance and path, and gives an estimated confidence plus a source path explaining each result. Distance-one edges are marked high; longer inferred paths medium. These labels describe graph proximity, not calibrated probabilities. Exit status is 0 for successful analysis, 2 on analysis failure; Picocli handles invalid arguments.

## Design

JavaParser produces compilation units; top-level declarations map qualified type names to files. Imports, class/interface types, and name expressions create candidate edges. A breadth-first traversal of reverse edges finds transitive consumers. Java files under `target` are excluded. Test files are recognized by Maven/Gradle-style `test` path segments or `Test`/`Tests` names and explicitly identified in explanations.

## Demo fixture

`examples/sample` contains a small Maven-shaped account domain, service, and test chain. Try changing `Account.java` as shown above. The fixture is source input; build the analyzer itself from the repository root.

## Limitations

This is a fast source heuristic, not a compiler or build-tool integration. It does not use Maven/Gradle dependency models, resolve overloads or method calls, bind ambiguous/simple names across packages, or fully account for inheritance semantics. `NameExpr` matching can introduce false edges. Static/wildcard imports, reflection, generated sources, annotation processor output, resources, configuration, runtime wiring, and non-Java dependencies are not modeled. Parse failures are skipped. Review results before relying on them for test selection or release decisions.

## License

MIT; see [LICENSE](LICENSE).
