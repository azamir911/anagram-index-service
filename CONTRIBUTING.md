# Contributing

Focused issues and pull requests are welcome.

Before opening a pull request, run:

```bash
mvn verify
mvn -Pbenchmarks -DskipTests package
```

Public API changes should include tests and a changelog entry. Keep the core index free of runtime dependencies unless a dependency has a clear, measured benefit.
