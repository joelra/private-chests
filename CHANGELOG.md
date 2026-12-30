# Changelog

## 1.8.0 (unreleased)

<!-- modrinth
- New `/lock add <player>` and `/lock remove <player>` for when a sign has no room for more names
- Jade, WTHIT and The One Probe now show who locked a container, and no longer show its contents to players who can't open it

Existing signs, configs and locks keep working.
-->

### Add players without using the sign

- Look at your locked container and use `/lock add <player>` to give someone access. There is no limit to how many players you can add, and the sign's text stays as it is.
- `/lock remove <player>` takes that access back. Players who are on the sign are still removed by editing the sign.
- Editing the sign doesn't affect players added by command. Removing the lock does remove them, and the message tells you who they were.
- `/lock info` and `/lock list` show who was added by command.

### Lock info in Jade, WTHIT, and The One Probe

- Looking at a locked container now shows whose it is. The mod has to be on both the server and the player's client.
- **Fixed:** with one of these mods on the server, players could see what was inside containers they can't open.

## 1.7.0 — 2026-12-30

<!-- modrinth
- Names on signs now stay with the player: someone who renames keeps access, and whoever takes the old name doesn't get in

Existing signs, configs and locks keep working.
-->

### Names on signs now stay with the player

You still write player names on the sign, but the mod now remembers which account each name belongs to. It learns this when you write the sign if the player is online, or else the first time they open the container.

- A listed player who changes their name keeps access.
- Someone who takes over a listed player's old name is refused, with a message that says why.
- To give a name to a different account, remove it from the sign and save, then add it again.

### Good to know

- Until a listed player has been seen, anyone with that name can get in, as before. If someone else has already taken over a name on your sign, remove that name.
- On servers in offline mode, access still goes by name.

### Compatibility notes

- Existing configs and locks keep working, and you don't have to change any signs. If you go back to an older version, access goes by name again.
- Install the jar that matches your server:
  - `private-chests-1.7.0+1.21.11.jar`: Minecraft 1.21.11, Java 21+
  - `private-chests-1.7.0+26.1.1.jar`: Minecraft 26.1.x, Java 25+
  - `private-chests-1.7.0+26.2.jar`: Minecraft 26.2, Java 25+
  - `private-chests-1.7.0+26.3.jar`: Minecraft 26.3, Java 25+
  - `private-chests-1.7.0+26.4.1.jar`: Minecraft 26.4.x, Java 25+
- Requires Fabric API and Fabric Loader 0.19.3+, or 0.20.0+ on Minecraft 26.4.x. Players don't need to install anything.

## 1.6.1 — 2026-12-30

<!-- modrinth
- Locks are no longer lost when a server moves from Minecraft 1.21.11 to 26.x. If you already moved, your old locks come back on the next start
- The wither and the ender dragon can no longer destroy locked containers
- Fixed locks being lost or left behind when chests are extended, half broken, or have a second sign
- `/private_chests list` no longer freezes the server when there are many locks
- Clicking a locked chest over and over no longer fills the chat
- New `blockGolemsAndCrafters` setting to keep copper golems and crafters away from locked containers. It is off by default

Existing configs and locks keep working. Minecraft 26.4.x needs Fabric Loader 0.20.0+.
-->

If you moved a server from Minecraft 1.21.11 to 26.x, install this update. It brings back the locks that went missing.

### Lost locks after moving to 26.x

Minecraft 26.x keeps mod data in a different folder and leaves the old lock file behind, so every container came up unlocked. The old locks are now imported the first time the server starts. This also works if you already moved: the old locks come back, and any made since then are kept.

### Security fixes

- The wither and the ender dragon can no longer destroy locked containers or their signs.
- Modified clients can no longer lock a container through a sign they aren't allowed to edit, such as a waxed one.
- Players can no longer make the server load far-away chunks with `/lock info` or by breaking blocks.

### Fixes

- Placing a chest next to a locked one no longer removes the lock when the new chest joins a different neighbour.
- Breaking one half of a locked double chest no longer unlocks the other half while its sign is still there.
- Breaking an extra, inactive protection sign now fully removes it. Before, the next player to place a sign there couldn't edit or break it.
- While an owner is banned, their signs can now be broken as well as their containers. Protection returns as soon as a temporary ban runs out.
- A container whose sign is gone no longer refuses to be broken.
- A sign's text no longer stays blank after you try to break someone else's sign.

### Changes

- The same refusal message is shown at most once every 3 seconds, so clicking a locked chest over and over no longer fills the chat. Change this with the new `denialMessageCooldownSeconds` setting; 0 shows every message.
- New `blockGolemsAndCrafters` setting: set it to `true` to keep copper golems and crafters away from locked containers. It is off by default, because it also blocks the owner's own.
- Settings added by an update are now written into your existing config file when the server starts. Your own values are kept.
- `/lock list` and `/private_chests list` no longer load chunks, so they don't freeze the server when there are many locks. Locks from earlier versions are listed as "Container" until someone has been near them.
- `/lock list` and `/lock info` now show the dimension for locks outside the overworld.

### Known limitation

- Unless you turn on `blockGolemsAndCrafters`, copper golems and crafters can use locked containers, as before. Minecraft doesn't record who made them, so the mod can't tell yours from someone else's. A golem can carry items out of a locked copper chest, so keep valuables in a normal chest or a barrel.

### Compatibility notes

- Install the jar that matches your server:
  - `private-chests-1.6.1+1.21.11.jar`: Minecraft 1.21.11, Java 21+
  - `private-chests-1.6.1+26.1.1.jar`: Minecraft 26.1.x, Java 25+
  - `private-chests-1.6.1+26.2.jar`: Minecraft 26.2, Java 25+
  - `private-chests-1.6.1+26.3.jar`: Minecraft 26.3, Java 25+
  - `private-chests-1.6.1+26.4.1.jar`: Minecraft 26.4.x, Java 25+
- Requires Fabric API and Fabric Loader 0.19.3+, or 0.20.0+ on Minecraft 26.4.x. Players don't need to install anything.
- Existing configs and locks keep working.

## 1.6.0 — 2026-12-28

- Added support for Minecraft 26.4 and 26.4.1, with one jar for both.

Nothing else changed: the 1.21.11, 26.1.x, 26.2, and 26.3 jars behave exactly like 1.5.0, so servers on those versions only need to update when they move to 26.4.

### Compatibility notes

- Five jars — install the one matching your server:
  - `private-chests-1.6.0+1.21.11.jar` — Minecraft 1.21.11, Java 21+
  - `private-chests-1.6.0+26.1.1.jar` — Minecraft 26.1.x, Java 25+
  - `private-chests-1.6.0+26.2.jar` — Minecraft 26.2, Java 25+
  - `private-chests-1.6.0+26.3.jar` — Minecraft 26.3, Java 25+
  - `private-chests-1.6.0+26.4.1.jar` — Minecraft 26.4.x, Java 25+
- Requires Fabric API and Fabric Loader 0.19.3+, or **0.20.0+ on Minecraft 26.4.x** — update the loader when you move to 26.4. Server-side only — players do not need to install anything.
- Existing configs and locks work unchanged; the lock save format is the same on every jar.

## 1.5.0 — 2026-10-29

- Added support for Minecraft 26.3.

Nothing else changed: the 1.21.11, 26.1.x, and 26.2 jars behave exactly like 1.4.0, so servers on those versions only need to update when they move to 26.3.

### Compatibility notes

- Four jars, one per Minecraft version — install the one matching your server:
  - `private-chests-1.5.0+1.21.11.jar` — Minecraft 1.21.11, Java 21+
  - `private-chests-1.5.0+26.1.1.jar` — Minecraft 26.1.x, Java 25+
  - `private-chests-1.5.0+26.2.jar` — Minecraft 26.2, Java 25+
  - `private-chests-1.5.0+26.3.jar` — Minecraft 26.3, Java 25+
- Requires Fabric Loader 0.19.3+ and Fabric API. Server-side only — players do not need to install anything.
- Existing configs and locks work unchanged; the lock save format is the same on every jar.

## 1.4.0 — 2026-08-17

This release closes an exploit that let players remove other players' locks, fixes several protection gaps, and — for the first time — ships jars for Minecraft 1.21.11 and 26.1.x alongside 26.2.

### Security fixes

- **Closed an exploit that could remove someone else's lock from another dimension.** A chest placed at the same coordinates in the Nether or End previously shared the lock with the overworld chest, and interacting with it could delete the real lock entirely. Locks now only apply in their own dimension; existing locks migrate automatically.
- Sneak-placing from the off-hand no longer bypasses the rules against placing signs on, or chests next to, someone else's locked container.
- Setting `adminPermissionLevel` to 0 no longer makes every player an admin. The valid range is now 1-4; out-of-range values reset to the default of 3 on startup.
- A broken or empty config file no longer crashes the server on startup — defaults are used instead.

### Fixes

- Breaking your own protection sign, or a banned player's container, now fully removes the lock. Previously a leftover record kept silently protecting that spot from explosions.
- Extending a locked single chest into a double chest now correctly extends the protection to the new half.

### Changes

- Locked containers can no longer be filled through droppers (hoppers and hopper minecarts were already blocked).

### Compatibility notes

- Three jars, one per Minecraft version — install the one matching your server:
  - `private-chests-1.4.0+1.21.11.jar` — Minecraft 1.21.11, Java 21+
  - `private-chests-1.4.0+26.1.1.jar` — Minecraft 26.1.x, Java 25+
  - `private-chests-1.4.0+26.2.jar` — Minecraft 26.2, Java 25+
- Requires Fabric Loader 0.19.3+ and Fabric API. Server-side only — players do not need to install anything.
- Existing configs and lock data work unchanged. Locks created before 1.4.0 are treated as overworld locks (the only place they could have been created).
- If your config intentionally set `adminPermissionLevel: 0`, note it will be reset to 3 — every player having admin bypass is no longer supported.

## 1.3.0

- Ported to Minecraft 26.2.
- Added `[public]` sign support: anyone can open, only the owner or an admin can manage.
- Added dormant protection signs that reactivate when the primary protection is removed.

## 1.1.0

- Ported to Minecraft 26.1.1.
- Consolidated banned-owner handling; offline owners' ban status is now checked correctly.

## 1.0.0

- Initial release for Minecraft 1.21.11: sign-based chest and barrel protection with owner-based access control, double chest support, hopper blocking, and explosion/fire protection.
