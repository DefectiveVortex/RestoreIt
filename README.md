# RestoreIt

RestoreIt saves a copy of an arena and puts it back when you ask for it. You select the area
with WorldEdit, take a snapshot, and after a round of PvP, a build contest or a creeper
incident, `/ri restore` resets it. It can also reset an arena on a timer.

Under the hood a snapshot is an ordinary Sponge `.schem` file written through WorldEdit, so
you can also open it in WorldEdit, FAWE or any schematic viewer.

## Requirements

- Paper (or a fork like Purpur) **1.21 to 26.3**, on Java 21 or newer
- WorldEdit **7.3 or newer**. For 26.3 that currently means WorldEdit 7.4.6-beta-02 or later.

Tested on Paper 26.3 (build 32) and Paper 1.21.11 (build 132), both with WorldEdit 7.4.6-beta-02. FastAsyncWorldEdit implements the
same API, so it should work too, but I haven't tested it (and there's no FAWE build for 26.3 yet).

## Installing

1. Drop `RestoreIt-1.2.0.jar` into `plugins/` next to WorldEdit.
2. Restart the server (reloading plugins with `/reload` or PlugMan isn't supported).
3. If you like, adjust `plugins/RestoreIt/config.yml` and run `/ri reload`.

Upgrading from 1.1.0: just swap the jar. Your arenas, snapshots and schedules carry over, and
old snapshots still restore. See the [changelog](CHANGELOG.md) for what changed.

## Getting started

```
//wand                                  (or //pos1 and //pos2) to select the arena
/ri arena create duel
/ri snapshot duel start Clean map before round 1
... play, break things ...
/ri restore duel start
```

To reset it every five minutes without anyone typing anything:

```
/ri autorestore set duel start 300
```

`/ri` is short for `/restoreit`; `/restore` works too.

## Commands

| Command | What it does |
|---|---|
| `/ri arena create <name>` | Create an arena from your WorldEdit selection |
| `/ri arena validate <name>` | Check a selection and name before creating the arena |
| `/ri arena delete <name>` | Delete an arena, along with its snapshots and schedule |
| `/ri arena list [filter]` | List arenas (click one for details) |
| `/ri arena info <name>` | Size, location, creator and snapshot count |
| `/ri arena near [radius]` | Arenas close to where you're standing |
| `/ri arena stats` | Totals across all arenas |
| `/ri snapshot <arena> <name> [description]` | Save the arena as it is right now |
| `/ri restore <arena> <snapshot>` | Put the arena back the way the snapshot has it |
| `/ri list [arena]` | List snapshots |
| `/ri info <arena> <snapshot>` | Snapshot details |
| `/ri delete <arena> <snapshot>` | Delete a snapshot |
| `/ri status` | Snapshots being saved and restores in progress |
| `/ri autorestore list` | Show schedules |
| `/ri autorestore set <arena> <snapshot> <seconds>` | Restore an arena every N seconds (30 to 86400) |
| `/ri autorestore remove <arena>` | Drop an arena's schedule |
| `/ri autorestore enable\|disable` | Turn all schedules on or off |
| `/ri reload` | Reload `config.yml` and the schedules |
| `/ri version`, `/ri debug` | Version and a few diagnostics |

Arena and snapshot names can use letters, numbers, `-` and `_`, up to 32 characters. Names
aren't case-sensitive, so `Duel` and `duel` are the same arena.

Everything except `arena create`, `arena validate` and `arena near` also works from the
console and command blocks, so you can snapshot or restore from a script or another plugin's
command hook.

## Permissions

| Permission | Default | Allows |
|---|---|---|
| `restoreit.use` | everyone | Using `/ri` at all |
| `restoreit.arena.list`, `restoreit.arena.info` | everyone | Listing and inspecting arenas |
| `restoreit.snapshot.list`, `restoreit.snapshot.info` | everyone | Listing and inspecting snapshots, `/ri status` |
| `restoreit.autorestore.view` | everyone | `/ri autorestore list` |
| `restoreit.arena.create` | op | Creating and validating arenas |
| `restoreit.arena.delete` | op | Deleting arenas |
| `restoreit.snapshot.create` | op | Taking snapshots |
| `restoreit.snapshot.restore` | op | Restoring |
| `restoreit.snapshot.delete` | op | Deleting snapshots |
| `restoreit.autorestore.manage` | op | Changing schedules |
| `restoreit.reload`, `restoreit.debug` | op | `/ri reload`, `/ri debug` |
| `restoreit.*` | op | All of the above |

## Configuration

```yaml
general:
  debug-mode: false              # also log each automatic restore
  default-language: "en"

performance:
  max-arena-size: 1000000        # blocks; bigger selections are refused
  max-snapshots-per-arena: 10    # at the limit, delete one before taking another
  async-operations: true         # write snapshot files off the main thread
  max-concurrent-restores: 5

messages:
  prefix: "§8[§bRestoreIt§8]§r "
  date-format: "yyyy-MM-dd HH:mm:ss"

auto-restore:
  enabled: false
  arenas: {}                     # filled in by /ri autorestore set
```

1.1.0 had a few more settings (`storage.*`, `batch-size`, `auto-save-interval`, `advanced.*`)
that never actually did anything. They were dropped; if they're still in your config you can
delete them or leave them there, either way nothing happens.

## Things to know

- **Blocks only.** Snapshots hold blocks and block contents (chests, signs, banners and so on),
  not mobs, item frames, armour stands or dropped items. Those stay where they are when you restore.
- **Players aren't moved.** Anyone standing in the arena during a restore can end up inside a
  block. Clear it first, or teleport people out from your minigame plugin.
- **Big arenas pause the server briefly.** The restore itself runs on the main thread (WorldEdit
  needs that), so a million-block arena will lag for a moment. Reading and writing the files
  happens in the background.
- **Overlapping arenas are allowed.** RestoreIt warns you when you create one, since restoring
  either arena rewrites the blocks they share.
- Files live in `plugins/RestoreIt/`: `arenas.yml`, `snapshots.yml` and one folder of `.schem`
  files per arena under `snapshots/`.

## Building

```
mvn package
```

You need JDK 21+. The jar lands in `target/RestoreIt-<version>.jar`. `mvn test` runs the unit tests.

## Bugs and ideas

Open an issue at https://github.com/DefectiveVortex/RestoreIt/issues. Include your server and
WorldEdit versions and whatever the console printed.
