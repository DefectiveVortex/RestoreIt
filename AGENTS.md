# Repository Guidelines

## Project Structure & Module Organization
`src/main/java/com/restoreit` contains the plugin code. Keep packages aligned with their current roles: `command` for command handlers, `core` for arena/snapshot/restore orchestration, `storage` for persistence, `integration` for WorldEdit hooks, `config` for configuration loading, `model` for data objects, and `util` for shared helpers. Runtime resources live in `src/main/resources`, especially `plugin.yml`, `config.yml`, and `lang/en.yml`. Build output goes to `target/`; treat it as generated and do not edit it by hand. Add tests under `src/test/java/com/restoreit/...`, mirroring the production package layout.

## Build, Test, and Development Commands
Use Maven from the repository root:

- `mvn clean package` builds the plugin JAR and runs the test suite. The packaged artifact is written to `target/RestoreIt-1.0.jar`.
- `mvn test` runs unit tests only.
- `mvn clean test jacoco:report` runs tests and refreshes coverage output with JaCoCo.

The project targets Java 17 and Paper `1.20.4-R0.1-SNAPSHOT`; keep your local JDK aligned.

## Coding Style & Naming Conventions
Follow the existing Java style: 4-space indentation, braces on the same line, `PascalCase` for classes, `camelCase` for methods and fields, and lowercase package names under `com.restoreit`. Prefer constructor-based dependency passing and instance methods over new static helpers; the codebase already leans on dependency containers and manager classes. Use JetBrains nullability annotations (`@NotNull`, `@Nullable`) on public APIs and keep command/resource keys descriptive and lowercase, for example `restoreit.snapshot.restore`.

## Testing Guidelines
JUnit 5 and Mockito are already configured in `pom.xml`, with Surefire set to run `*Test.java`. Name tests after the class under test, such as `ArenaManagerTest`, and keep test packages parallel to `src/main/java`. Focus coverage on manager logic, storage edge cases, and command validation paths. There is no committed `src/test` tree yet, so new features should add it rather than relying on manual server testing alone.

## Commit & Pull Request Guidelines
History is minimal (`Initial commit`, `v1.0`), so keep commit subjects short, specific, and imperative, for example `Add snapshot overlap validation`. Reserve version-style subjects for release commits. Pull requests should describe the gameplay/admin impact, list changed commands or config keys, link any issue, and include console output or screenshots when behavior changes are user-visible.
