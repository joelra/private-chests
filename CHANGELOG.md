# Changelog

## 1.6.1 (unreleased)

<!-- modrinth
- Locks are no longer lost when a server moves from Minecraft 1.21.11 to 26.x. Servers that already upgraded get their old locks back automatically
- Locked containers are now also protected from copper golems, crafters, the wither, and the ender dragon
- Fixed several ways a lock could be lost, bypassed, or left behind, such as when extending or breaking double chests
- `/private_chests list` no longer freezes the server when there are many locks
- Refusal messages no longer fill the chat (new setting `denialMessageCooldownSeconds`)

Existing configs and locks keep working. Minecraft 26.4.x needs Fabric Loader 0.20.0+.
-->

If you moved a server from Minecraft 1.21.11 to 26.x, install this update: it brings back the locks that went missing. It also closes several ways around a lock.

### Security fixes

- Copper golems no longer take items out of locked chests or put items into them.
- Crafters can no longer push items into locked containers.
- The wither and the ender dragon can no longer destroy locked containers or their signs.
- Modified clients can no longer lock a container by sending text for a sign they are not allowed to edit, such as a waxed one.
- `/lock info` and breaking blocks can no longer be used to make the server load far-away chunks.

### Fixes

- **Locks are no longer lost when a server moves from Minecraft 1.21.11 to 26.x.** Minecraft 26.x keeps mod data in a different folder and does not bring the old lock file along, so every chest came up unlocked. Locks are now carried over automatically the first time the server starts, including on servers that already upgraded: the old locks come back, and any locks made since the upgrade are kept.
- Placing a chest next to a locked one no longer removes the lock when the new chest joins a different neighbour.
- Breaking one half of a locked double chest no longer unlocks the other half while its sign is still there.
- Breaking an extra (inactive) protection sign now fully removes it. Previously the next player to place a sign in that spot could not edit or break it.
- When protection is suspended because the owner is banned, the owner's signs can now be broken, not just the containers. Protection also returns as soon as a temporary ban runs out.
- A container whose sign is gone is now treated as unlocked everywhere. Previously anyone could open it, but breaking it was still refused.
- After you are refused a break on someone else's sign, the server now sends the sign's text again so it does not stay blank.

### Changes

- Repeatedly clicking, editing, or breaking something you have no access to no longer fills your chat: the same message is shown at most once every 3 seconds. Change the delay with the new `denialMessageCooldownSeconds` setting, or set it to 0 to show every message.
- New settings are now added to your existing config file automatically when the server starts. Your own values are kept.
- `/lock list` and `/private_chests list` no longer load chunks, so they no longer freeze the server when there are many locks. A lock from an earlier version is listed as "Container" until someone has been near it.
- `/lock list` and `/lock info` now show the dimension for locks outside the overworld.
- Hoppers, droppers, crafters, and copper golems are blocked for everyone's locks, including your own: automation cannot tell who built it.

### Compatibility notes

- Five jars — install the one matching your server:
  - `private-chests-1.6.1+1.21.11.jar` — Minecraft 1.21.11, Java 21+
  - `private-chests-1.6.1+26.1.1.jar` — Minecraft 26.1.x, Java 25+
  - `private-chests-1.6.1+26.2.jar` — Minecraft 26.2, Java 25+
  - `private-chests-1.6.1+26.3.jar` — Minecraft 26.3, Java 25+
  - `private-chests-1.6.1+26.4.1.jar` — Minecraft 26.4.x, Java 25+
- Requires Fabric API and Fabric Loader 0.19.3+, or 0.20.0+ on Minecraft 26.4.x. Server-side only — players do not need to install anything.
- Existing configs keep working; the new setting is added on first start.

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
