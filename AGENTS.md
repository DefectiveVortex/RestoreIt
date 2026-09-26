# Working on RestoreIt

Notes for anyone (person or tool) changing this code.

## Layout

Everything lives under `src/main/java/com/restoreit`:

- `command/` parses `/restoreit` and its subcommands. `RestoreItCommand` is the only registered
  command; `ArenaCommand` and `SnapshotCommand` are helpers it hands work to.
- `core/` does the actual work: `ArenaManager`, `SnapshotManager` (copy blocks, write schematics),
  `RestoreManager` (read schematics, paste) and `AutoRestoreManager` (the timers).
- `storage/` reads and writes `arenas.yml` and `snapshots.yml`.
- `integration/WorldEditIntegration` is the one place that talks to WorldEdit's session API.
- `config/`, `model/` and `util/` are what they sound like. `util/Names` holds the naming rule.

Resources are `plugin.yml`, `config.yml` and `lang/en.yml`. `plugin.yml` takes its version from the pom.

## Threading

WorldEdit reads and writes the world on the main thread only. Snapshots copy blocks on the main
thread and hand the clipboard to a single IO thread, which writes the `.schem` and then
`snapshots.yml`. Restores work the other way round: read on an IO thread, paste on the main
thread. Keep it that way, and don't block the main thread waiting on a future.

## Building and testing

```
mvn package      # build + unit tests -> target/RestoreIt-<version>.jar
mvn test         # unit tests only
```

JDK 21 or newer. The code compiles to Java 21 against Paper 26.3 and WorldEdit 7.4, so don't use
APIs that only exist on newer servers without checking for them at runtime.

Unit tests live in `src/test/java`, mirroring the main packages, and use JUnit 5 and Mockito.
They cover names, regions, message formatting and storage. Anything involving WorldEdit or the
world needs a real server: test on Paper with WorldEdit installed before calling a change done,
and look at the console as well as the chat.

## Style

4 spaces, braces on the same line, `@NotNull`/`@Nullable` on public methods. Managers get their
dependencies through the constructor. Messages a player sees should say what went wrong and what
to do about it. Permissions follow `restoreit.<area>.<action>`.

## Commits

Short imperative subjects ("Delete snapshots with their arena"). Release commits are just the
version ("v1.2.0"). Update `CHANGELOG.md` with anything a server owner would notice.
