# Changelog

All notable changes to Smooth Camera are documented here.
The release workflow reads the section matching the version being released, so every release needs a `## [x.y.z]` heading.

## [1.1.0] - 2026-12-07

### Added
- **Open Settings keybind** in the Smooth Camera category. Default: not bound. Pressing it opens the settings screen directly, no Mod Menu needed.
- **Category-based settings screen** (General, Camera, Visual, Animations, Portals, Player) replacing the single long scrolling list. The last viewed category is remembered.
- **Circular Nether portal transition**: a rotating iris closes while standing in the portal, stays closed while the new dimension loads, then opens. Duration and smoothness are configurable.
- **End arrival falling transition**: fade-in plus a smooth camera descent with a downward look and a short FOV swell. Works for any arrival into the End (portal, commands, other mods).
- **Spear animation** (hold pose, charge, thrust), **crossbow animation** (load, charged hold, shot recoil), improved **bow** (draw, full-draw tremble, release recoil), refined **shield** block pose, and a **totem of undying pop effect** (burst + FOV punch + held-item pulse). A shared intensity slider scales them.
- **Update checker** using GitHub Releases: at most one request per 12 hours, cached result, notification only (chat message + General tab with a copy-link button). Only releases that ship a jar for the running Minecraft version count as an available update. Nothing is downloaded or installed automatically.
- **Compatibility layer**: auto-yield rules for Better Combat, Camera Overhaul and RealCamera (toggleable), skipping all camera effects when the camera entity is not the player (freecam/replay/spectate), and crash-safe mode that disables effects after repeated internal failures instead of crashing the game.
- Unit tests for interpolation math, dimension transitions, sleep blending and version handling.
- CI workflow and a tag/manual-only release workflow with jar verification.

### Fixed
- **Stuck Nether portal overlay.** The old code wrote a smoothed value back into the player's portal intensity and kept it across dimension changes, so the overlay lingered after arriving. Smooth Camera no longer writes any player state, and every transition has a hard time limit.
- **Sleeping animation.** Entering and leaving a bed now blends camera position and rotation (shortest-path yaw) from the previous frame to the vanilla camera over a fixed duration, and FOV smoothing and step smoothing are bypassed while it runs.
- Mouse smoothing now uses `@WrapOperation` instead of `@Redirect`, so another mod wrapping the same call no longer causes a hard mixin conflict.

### Changed
- Mixins apply with a late priority so other mods' camera changes are already in place.
- Version is now 1.1.0. Existing `config/smoothcamera.json` values are preserved; new options get defaults.
- The old workflow that created a public release on every push was replaced.

### Known limitations
- Player-model head positioning in third person while sleeping is vanilla/other-mod territory and is not modified.
- The vanilla floating totem render and vanilla portal swirl are not cancelled; the new effects are drawn in addition.

## [1.0.0]

- Initial release for Minecraft 1.21.11 (Fabric).
