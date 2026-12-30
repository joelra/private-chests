# Private Chests

A server-side Minecraft mod for protecting chests and barrels using wall signs with `[private]` and `[public]` markers.

[![License: LGPL v3](https://img.shields.io/badge/License-LGPL%20v3-blue.svg)](LICENSE)
[![Minecraft](https://img.shields.io/badge/Minecraft-1.21.11%20%7C%2026.1%20%7C%2026.2%20%7C%2026.3%20%7C%2026.4-green.svg)](https://www.minecraft.net/)
[![Fabric](https://img.shields.io/badge/Mod%20Loader-Fabric-orange.svg)](https://fabricmc.net/)

## Features

- **Sign-Based Protection**: Place a wall sign on any chest or barrel with `[private]` or `[public]` on the first line (front or back)
- **Multi-User Access**: Add usernames on remaining lines to grant access (comma-separated or line-by-line)
- **Two-Sided Signs**: Use both front and back of signs
- **Double Chest Support**: Automatically handles double chests and chest expansion
- **Comprehensive Protection**:
  - Prevents unauthorized opening
  - Blocks chest placement next to locked containers (non-owners)
  - Prevents additional signs on locked containers
  - Blocks hopper and hopper-minecart extraction and insertion
  - Blocks dropper and crafter insertion
  - Keeps copper golems from taking or adding items
  - Protects against explosions, the wither, and the ender dragon
  - Prevents fire spread
- **Bedrock Compatible**: Full support for Bedrock players via Floodgate/Geyser
- **Admin Tools**: Commands for managing locks and viewing protection info
- **Server-Side Only**: No client mod required

## Installation

### Requirements
- Minecraft 1.21.11, 26.1.x, 26.2, 26.3, or 26.4.x (use the jar matching your server version)
- Fabric Loader 0.19.3+ (0.20.0+ for Minecraft 26.4.x)
- Fabric API
- Java 21+ for Minecraft 1.21.11, Java 25+ for 26.x

### Steps
1. Download the latest release from [Releases](https://github.com/joelra/private-chests/releases)
2. Place the `.jar` file in your server's `mods` folder
3. Start the server

## Usage

### Creating a Protected Container

1. Place a chest or barrel
2. Attach a wall sign to it
3. On the first line (front or back of the sign), write `[private]` or `[public]` (case-insensitive)
4. For `[private]`, add usernames on the remaining lines to grant access. For example:
   ```
   [private]
   PlayerName
   AnotherUser,User2
   ```

### Sign Format Rules

- `[private]` and `[public]` must be on line 1 only (exact match, case-insensitive)
- Can be on front OR back of sign
- Usernames on lines 2-4 of front and back
- Supports comma-separated names: `Player1, Player2` or `Player1,Player2`
- Owner automatically has access (don't need to list yourself)

### Managing Access

**Edit existing sign**: Only the owner or admin can edit the controlling protection sign

**Remove protection**: Remove the active protection marker from both sides of the sign

**Break chest**: Owners can break their locked chest directly (auto-removes lock). Breaking one half of a locked double chest keeps the other half locked, as long as the sign is on that other half.

### Public containers

- `[public]` lets anyone open the container
- `[public]` still keeps the container protected from block breaking, explosions, and fire, and from hoppers and other automation
- Only the sign owner or an admin can edit or remove a `[public]` sign
- Extra protection signs placed on an already-protected container stay dormant until the current protection is gone and that sign's owner reactivates it

## Player Commands

### `/lock`

Available to every player:

```
/lock list
```
List all containers you have locked, with their mode and allowed users.

```
/lock info <x> <y> <z>
```
Show details about a lock. Only the lock's owner (or an admin) may view it.

```
/lock transfer <player> <x> <y> <z>
```
Transfer ownership of one of your locks to another (online) player.

## Admin Commands

All commands require admin permission level 3 (configurable).

### `/private_chests` (alias: `/pchests`)

**List all locks:**
``` 
/private_chests list
/private_chests list public
/private_chests list private
```

**List locks in area:**
``` 
/private_chests list_in_area [radius]
/private_chests list_in_area [radius] public
/private_chests list_in_area [radius] private
```
Radius in chunks around the one you are in (default: 1 = 3x3 chunks). Max: 10.

**Get lock info:**
```
/private_chests info <x> <y> <z>
```
Shows owner, allowed users, and timestamps.

**Remove lock:**
```
/private_chests unlock <x> <y> <z>
```

**Remove all locks of a player:**
```
/private_chests unlock_player <player>
```
Also works for players who are offline.

**Show how many locks each player has:**
```
/private_chests limits
```

**Cleanup dangling records:**
```
/private_chests cleanup
```
Removes stale active locks and stale dormant protection-sign records in loaded chunks.

## Configuration

Config file: `config/private-chests.json`

```json
{
  "floodgatePrefix": ".",
  "adminPermissionLevel": 3,
  "listMaxEntries": 50,
  "listPreviewEntries": 20,
  "disableProtectionIfOwnerBanned": true,
  "maxLocksPerPlayer": 0,
  "denialMessageCooldownSeconds": 3
}
```

### Options

- **floodgatePrefix**: Prefix for Bedrock players (default: `.`)
- **adminPermissionLevel**: Permission level to bypass locks and use commands (1-4, default: 3)
- **listMaxEntries**: Max locks shown in `/list` before abbreviating (default: 50)
- **listPreviewEntries**: Number shown when abbreviated (default: 20)
- **disableProtectionIfOwnerBanned**: Remove protection if owner is banned (default: true)
- **maxLocksPerPlayer**: Maximum containers a single player may lock, 0 = unlimited (default: 0)
- **denialMessageCooldownSeconds**: Seconds before a player is shown the same refusal message again, e.g. when repeatedly clicking a locked chest; 0 = show it every time (default: 3)

The file is read when the server starts, so restart after changing it. Invalid values are auto-corrected, and settings added by an update are written into your existing file with their default values; your own values are kept.

## Bedrock Support

Fully compatible with Floodgate/Geyser for Bedrock players:
- Bedrock players can create and use private chests
- Configure `floodgatePrefix` to match your Floodgate settings
- Default prefix is `.` (e.g., `.BedrockPlayer`)

## Technical Details

- **Server-side only**: No client mod needed
- **Data persistence**: Locks are saved with the world
  - Minecraft 1.21.11: `world/data/private_chests.dat`
  - Minecraft 26.x: `world/dimensions/minecraft/overworld/data/private-chests/private_chests.dat` (covers all dimensions)
  - Locks from 1.21.11 are imported automatically the first time the world is opened on 26.x
- **Dimension-aware**: Locks are tracked per dimension; matching coordinates in another dimension are unrelated
- **Performance**: Packet-level interception and caching

## Known Limitations

- **Access is granted by username, not UUID.** If a listed player changes their Minecraft name and someone else later claims the old name, that person would match the sign entry. Review allowed-user lists after name changes.
- **Listing a Java player also lets in the Bedrock player of the same name.** The Floodgate prefix is ignored when matching sign entries, so that Bedrock players can be listed without it. A sign that lists either `Steve` or `.Steve` therefore admits both `Steve` (Java) and `.Steve` (Bedrock), who can be two different people.
- **Underscores match spaces.** To support Bedrock names (which may contain spaces), `_` and ` ` are treated as equal when matching sign entries, so `John_Doe` (Java) and `John Doe` (Bedrock) cannot be distinguished.

## Known Issues

Due to Minecraft's client-side prediction system, a visual glitch may occur when an unauthorized action is blocked:

### Item "Disappearing" When Placing Blocks
When attempting to place blocks on/near locked containers:
- The block placement is denied by the server
- The item may temporarily disappear from the hotbar
- **Fix**: Interact with that hotbar slot (switch to it, or move the item)
- The item is never lost; it's still in your inventory

This is a Minecraft client limitation and does not affect functionality or data integrity. I'm sure there's a way to solve this, but it requires further investigation.

## License

This project is licensed under the GNU Lesser General Public License v3.0 - see the [LICENSE](LICENSE) file for details.

## Contributing

Contributions are welcome! Please feel free to submit a Pull Request.

### Development Setup

The project uses [Stonecutter](https://stonecutter.kikugie.dev/) to build for multiple Minecraft versions from one codebase. Supported targets live in `settings.gradle.kts`; per-version dependencies live in `versions/<version>/gradle.properties`.

1. Clone the repository
2. Open in IntelliJ IDEA or your preferred IDE
3. Build every version: `./gradlew build` — jars land in `versions/<version>/build/libs/`
4. Run tests: `./gradlew test` (unit) and `./gradlew runGametest` (in-world), or per version, e.g. `./gradlew :26.4.1:runGametest`. The in-world tests live in `src/gametest` and are not part of the released jars
5. Start a dev server for the active version: `./gradlew :26.4.1:runServer`. The in-world tests are loaded there too: `/test run private-chests-gametest:*`
6. Switch the active version for IDE editing with the `stonecutterSwitchTo...` Gradle tasks (run `Reset active project` before committing)

### Releasing

Releases are published automatically by the [Release workflow](.github/workflows/release.yml) when a `v*` tag is pushed:

1. Bump `mod_version` in `gradle.properties`
2. Add a matching `## <version>` section to `CHANGELOG.md`
3. Commit, then tag and push: `git tag v<version> && git push origin v<version>`

CI rebuilds and game-tests every Minecraft version, then creates a GitHub release with that changelog section as the notes and every runtime jar (one per Minecraft version) attached. It then uploads the same jars to [Modrinth](https://modrinth.com/mod/private-chests), using the short notes from the `<!-- modrinth ... -->` comment in the changelog section, or the whole section if there is none. This needs the `MODRINTH_TOKEN` repository secret, a Modrinth token that may create versions. If only the upload fails, run the [Modrinth workflow](.github/workflows/modrinth.yml) by hand with the release tag; versions already uploaded are skipped. It can also do a dry run. The workflow fails if the tag doesn't match `mod_version` or the changelog section is missing.

### Reporting Issues

Found a bug? [Open an issue](https://github.com/joelra/private-chests/issues) with:
- Minecraft version
- Mod version
- Steps to reproduce
- Server logs (if applicable)

## Acknowledgments

Built with:
- [Fabric](https://fabricmc.net/) - Modding toolchain
- [Fabric API](https://github.com/FabricMC/fabric) - Essential hooks and API

---

**Server admins**: Secure your community's belongings with Private Chests!
