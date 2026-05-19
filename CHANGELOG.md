# Changelog

## 1.1.0 - 2026-05-19

### Added
- Added automatic restore schedules for arenas through `/restoreit autorestore`.
- Added commands to list, set, remove, enable, and disable recurring restores.
- Added `auto-restore` configuration with per-arena snapshot and interval settings.
- Added `restoreit.autorestore.view` and `restoreit.autorestore.manage` permissions.

### Changed
- Reloading the plugin now refreshes automatic restore schedules.
- Restore operations now enforce the configured maximum concurrent restore limit.
- Updated project links to the DefectiveVortex GitHub repository.

### Fixed
- Restore edit sessions are now closed with try-with-resources after WorldEdit paste operations complete.

