# RestoreIt

**A Minecraft plugin for arena snapshot creation and restoration**

RestoreIt allows server administrators to easily create snapshots of arenas and restore them back to previous states. Perfect for PvP servers, minigame servers, and build competitions where you need to quickly reset areas.

## Features

- **Arena Management**: Create and manage arenas using WorldEdit selections
- **Snapshot System**: Take snapshots of arenas and store them efficiently
- **Fast Restoration**: Restore arenas to any previous snapshot
- **Automatic Restore Schedules**: Reapply a snapshot on a fixed interval
- **Async Operations**: Non-blocking operations that won't lag your server
- **Compressed Storage**: Efficient storage using Sponge Schematic format

## Requirements

- **Minecraft**: 1.20+ (Paper/Purpur)
- **WorldEdit**: 7.2.0+ (Required)
- **Java**: 17+

## Installation

1. Download the latest release
2. Place the JAR file in your `plugins` folder
3. Make sure WorldEdit is installed
4. Restart your server
5. Configure settings in `plugins/RestoreIt/config.yml`

## Quick Start

1. **Select an area** with WorldEdit:
   ```
   //wand
   //pos1
   //pos2
   ```

2. **Create an arena**:
   ```
   /restoreit arena create <arena_name>
   ```

3. **Take a snapshot**:
   ```
   /restoreit snapshot <arena_name> <snapshot_name>
   ```

4. **Restore the arena**:
   ```
   /restoreit restore <arena_name> <snapshot_name>
   ```

## Commands

All commands start with `/restoreit` (aliases: `/ri`, `/restore`)

### Arena Commands
- `/restoreit arena create <name>` - Create arena from WorldEdit selection
- `/restoreit arena delete <name>` - Delete an arena
- `/restoreit arena list` - List all arenas
- `/restoreit arena info <name>` - Show arena details

### Snapshot Commands
- `/restoreit snapshot <arena> <name> [description]` - Create a snapshot
- `/restoreit list [arena]` - List snapshots
- `/restoreit info <arena> <snapshot>` - Show snapshot details

### Restoration Commands
- `/restoreit restore <arena> <snapshot>` - Restore arena to snapshot
- `/restoreit status` - Check active operations

### Automatic Restore Commands
- `/restoreit autorestore list` - Show configured restore schedules
- `/restoreit autorestore set <arena> <snapshot> <intervalSeconds>` - Schedule recurring restores
- `/restoreit autorestore remove <arena>` - Remove a recurring restore
- `/restoreit autorestore enable|disable` - Toggle all recurring restores

## Permissions

- `restoreit.use` - Basic command access (default: everyone)
- `restoreit.arena.create` - Create arenas (default: ops)
- `restoreit.arena.delete` - Delete arenas (default: ops)
- `restoreit.snapshot.create` - Create snapshots (default: ops)
- `restoreit.snapshot.restore` - Restore arenas (default: ops)
- `restoreit.autorestore.view` - View automatic restore schedules (default: everyone)
- `restoreit.autorestore.manage` - Manage automatic restore schedules (default: ops)
- `restoreit.*` - All permissions (default: ops)

## Configuration

Main settings in `plugins/RestoreIt/config.yml`:

```yaml
performance:
  max-arena-size: 1000000          # Max blocks per arena
  max-snapshots-per-arena: 10      # Max snapshots before cleanup
  async-operations: true           # Use async operations
  max-concurrent-restores: 5       # Max simultaneous restores

auto-restore:
  enabled: true
  arenas:
    duel:
      snapshot: "round_start"
      interval-seconds: 300

storage:
  compression-enabled: true        # Compress snapshots
  compression-level: 6             # Compression level (0-9)
```

## Support

- Report bugs and feature requests on GitHub Issues:
  `https://github.com/DefectiveVortex/RestoreIt/issues`

