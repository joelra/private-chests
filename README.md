# Private Chests

Lock chests and barrels on your Fabric server with a sign. Write `[private]` on it and only you and the players you list can open the container.

Private Chests runs on the server only. Players join with an unmodified client, including Bedrock players through Geyser and Floodgate.

[![Modrinth](https://img.shields.io/badge/Modrinth-Private%20Chests-1bd96a.svg)](https://modrinth.com/mod/private-chests)
[![Minecraft](https://img.shields.io/badge/Minecraft-1.21.11%20%7C%2026.1%20%7C%2026.2%20%7C%2026.3%20%7C%2026.4-green.svg)](#installation)
[![License: LGPL v3](https://img.shields.io/badge/License-LGPL%20v3-blue.svg)](LICENSE)

## Quick start

1. Place a chest or barrel.
2. Put a wall sign on it.
3. Write `[private]` on the first line and the players who may open it below:

   ```
   [private]
   Alex
   Steve, Sam
   ```

You are the owner and always have access, so you don't need to list yourself.

## What a lock does

It works on chests (including double, trapped, and copper chests) and barrels, in every dimension.

| | `[private]` | `[public]` |
|---|---|---|
| Who can open it | Owner, listed players, admins | Everyone |
| Who can break it or change its sign | Owner, admins | Owner, admins |
| Protected from explosions, fire, the wither, and the ender dragon | Yes | Yes |
| Closed to hoppers and droppers | Yes | Yes |

- Hoppers and droppers are blocked on your own containers too.
- Copper golems and crafters can use locked containers unless you turn on `blockGolemsAndCrafters`. See [Good to know](#good-to-know).
- Other players can't put a sign on your locked container or place a chest next to your locked chest.
- **Admins bypass all locks.** By default that includes server operators, so test with a player who isn't one.

## Using signs

- The marker goes on the first line of the front or back, in upper or lower case.
- Names go on the remaining lines of either side, one per line or separated by commas. A side without a marker has room for names on all four lines.
- The sign must be a wall sign attached to the container. Standing and hanging signs don't work.
- One sign can't mix `[private]` and `[public]`.

**Change access:** edit the sign.

**Add more players than fit on the sign:** look at the container and use `/lock add <player>`. The sign's text stays as it is, and editing it later doesn't affect the players you added this way. `/lock remove <player>` takes their access back. Removing the lock removes them too.

**Remove a lock:** break the sign or the container, or remove the marker from the sign.

**Double chests:** add a chest to your locked one and the lock covers both halves. Break one half and the other stays locked if the sign is on it.

**Extra signs:** a second `[private]` or `[public]` sign on a locked container does nothing at first. Once the original lock is gone, the owner of the second sign can right-click it to activate it.

## Commands

Coordinates refer to the dimension you are in.

### For players

| Command | What it does |
|---|---|
| `/lock list` | Lists your locks, with their mode and allowed players |
| `/lock info <x> <y> <z>` | Shows the details of one of your locks |
| `/lock add <player>` | Gives a player access to the container you are looking at, without using space on the sign |
| `/lock remove <player>` | Takes back access given with `/lock add` |
| `/lock transfer <player> <x> <y> <z>` | Gives one of your locks to a player who is online |

### For admins

These need permission level 3 by default. `/pchests` is a shorter alias for `/private_chests`.

| Command | What it does |
|---|---|
| `/private_chests list [public\|private]` | Lists all locks |
| `/private_chests list_in_area [radius] [public\|private]` | Lists locks around you. The radius is 0–10 chunks; the default of 1 covers 3x3 chunks |
| `/private_chests info <x> <y> <z>` | Shows a lock's owner, allowed players, and dates |
| `/private_chests limits` | Shows how many locks each player has |
| `/private_chests unlock <x> <y> <z>` | Removes a lock |
| `/private_chests unlock_player <player>` | Removes all locks of a player, who may be offline |
| `/private_chests cleanup` | Removes leftover records of signs that no longer exist, in loaded chunks |

## Jade, WTHIT, and The One Probe

If one of these mods is on both the server and a player's client, looking at a locked container shows whose it is, such as "Locked by Alex" or "Public, owned by Alex". Players who can't open the container don't see what is inside.

- None of them is required, and Private Chests doesn't ask for a specific version, so you can update them freely. If an update changes something this relies on, the lock info or the hiding of contents can stop working for that mod until Private Chests is updated. The locks themselves are not affected.
- The One Probe has no Fabric version for Minecraft 1.21.11.

## Installation

You need [Fabric Loader](https://fabricmc.net/use/server/) and [Fabric API](https://modrinth.com/mod/fabric-api).

1. Download the jar for your Minecraft version from [Modrinth](https://modrinth.com/mod/private-chests/versions) or [GitHub](https://github.com/joelra/private-chests/releases).
2. Put it in the server's `mods` folder.
3. Restart the server.

| Minecraft | Jar ends in | Java | Fabric Loader |
|---|---|---|---|
| 26.4.x | `+26.4.1.jar` | 25+ | 0.20.0+ |
| 26.3 | `+26.3.jar` | 25+ | 0.19.3+ |
| 26.2 | `+26.2.jar` | 25+ | 0.19.3+ |
| 26.1.x | `+26.1.1.jar` | 25+ | 0.19.3+ |
| 1.21.11 | `+1.21.11.jar` | 21+ | 0.19.3+ |

**To update**, replace the old jar. Locks and settings are kept, and signs keep working. When moving a server from Minecraft 1.21.11 to 26.x, use version 1.6.1 or newer: it brings the existing locks along.

## Configuration

Settings are in `config/private-chests.json`, which is created on first start. Restart the server after changing it.

| Setting | Default | Meaning |
|---|---|---|
| `adminPermissionLevel` | `3` | Permission level (1–4) that bypasses locks and may use the admin commands |
| `maxLocksPerPlayer` | `0` | How many containers a player may lock; `0` is unlimited. Admins are exempt |
| `disableProtectionIfOwnerBanned` | `true` | Suspends a player's locks while they are banned |
| `floodgatePrefix` | `"."` | Prefix of Bedrock player names; must match your Floodgate config |
| `denialMessageCooldownSeconds` | `3` | Seconds before a player sees the same refusal message again; `0` always shows it |
| `blockGolemsAndCrafters` | `false` | Keeps copper golems and crafters away from locked containers, including the owner's own |
| `listMaxEntries` | `50` | `/private_chests list` is shortened when there are more locks than this |
| `listPreviewEntries` | `20` | How many locks the shortened list shows |

Invalid values are reset to their defaults. Settings added by an update are written into your file, and your own values are kept.

### Where locks are saved

Locks are part of the world, so world backups include them:

- Minecraft 26.x: `<world>/dimensions/minecraft/overworld/data/private-chests/private_chests.dat` (covers every dimension)
- Minecraft 1.21.11: `<world>/data/private_chests.dat`

## Good to know

- **Copper golems and crafters ignore locks by default.** Minecraft doesn't record who made them, so the mod can't tell yours from someone else's. A golem can carry items out of a locked copper chest into an unlocked chest nearby. Keep valuables in a normal chest, which golems only add items to, or a barrel, which they don't use. Admins can set `blockGolemsAndCrafters` to `true` to block them all, but then owners can't use their own on locked containers either.
- **Names stay with the player.** The mod remembers which account a name on a sign or in `/lock add` belongs to, from the moment you add it if they are online, or else from the first time they open the container. They keep access if they rename, and whoever takes the old name is refused.
- **Until then, anyone with that name gets in.** The same goes for servers in offline mode, where players have nothing but their name.
- **To give a name to a different account,** remove it from the sign, save, and add it again. For a player added by command, use `/lock remove` and then `/lock add`.
- **Linking a Bedrock account to a Java account changes who the server sees.** If a listed player does this, put their Java name on the sign. If an owner does, an admin has to transfer their locks to them.
- **Java and Bedrock players with the same name share access.** Listing `Steve` or `.Steve` lets in both.
- **Underscores and spaces count as the same,** because Bedrock names can contain spaces. `John_Doe` and `John Doe` can't be told apart.
- **A refused item may seem to vanish.** When you aren't allowed to place a block, it can disappear from your hotbar for a moment. Nothing is lost; switch to that slot to see it again.

## Help and contributing

Found a bug? [Open an issue](https://github.com/joelra/private-chests/issues) with your Minecraft and mod versions, the steps to reproduce it, and any server log.

To build the mod or send a change, see [CONTRIBUTING.md](CONTRIBUTING.md). What changed in each version is in the [changelog](CHANGELOG.md).

Licensed under the [LGPL-3.0](LICENSE).
