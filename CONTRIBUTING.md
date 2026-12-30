# Contributing

Pull requests are welcome.

## Development

One codebase builds a jar for each supported Minecraft version, using [Stonecutter](https://stonecutter.kikugie.dev/). The versions are listed in `settings.gradle.kts`, and their dependencies in `versions/<version>/gradle.properties`. Gradle needs Java 25, and Java 21 for the 1.21.11 build.

| Task | Command |
|---|---|
| Build every version | `./gradlew build` (jars land in `versions/<version>/build/libs/`) |
| Run unit tests | `./gradlew test` |
| Run in-world tests | `./gradlew runGametest` |
| Start a dev server | `./gradlew :26.4.1:runServer` |

Put a version in front to run a task for that version only, such as `./gradlew :26.2:runGametest`.

The in-world tests are in `src/gametest` and `src/overlaytest` and are not part of the released jars. On the dev server, run them with `/test run private-chests-gametest:*`.

To edit against another Minecraft version in your IDE, use the `stonecutterSwitchTo...` Gradle tasks. Run `./gradlew "Reset active project"` before committing, or CI fails.

## Jade, WTHIT, and The One Probe

Support for these overlay mods is in `integration/`. They are only needed to compile and test: a server doesn't need them, and `fabric.mod.json` must not depend on them. The tests in `src/overlaytest` run with the real mods as part of `runGametest`. The dev server doesn't have them by default, because The One Probe adds items and would turn away players who don't have it.

To look at locks with a real client, start the dev server with one of them, and install the same mod in your client:

```
./gradlew :26.4.1:runServer -Poverlay=jade
```

`wthit` and `theoneprobe` work too. Operators see the contents of every container, so use a player who isn't one.

Their versions are set per Minecraft version in `versions/<version>/gradle.properties`, as version numbers or IDs from Modrinth:

| Property | Meaning |
|---|---|
| `jade_version`, `wthit_version`, `theoneprobe_version` | The version to build against. Leave it out and that jar has no support for the mod |
| `badpackets_version`, `forgeconfigapiport_version` | What WTHIT and The One Probe need to run in the tests |
| `<mod>_tested=false` | Builds support but skips its tests, for a release that doesn't run on this exact Minecraft version |

**When adding a Minecraft version,** set these for the overlay mods that already support it and leave out the others. Add them in a later release once they are available.

**When updating an overlay mod,** a changed API shows up as a compile error, and changed behavior as a failing test. Two things are not part of the mods' APIs, so check them first: where WTHIT keeps the container's name (`customName`), and the order in which WTHIT asks its plugins for data. Also look at a locked chest with a real client as described above, since the tests only check what the server sends.

## Releasing

1. Set `mod_version` in `gradle.properties`.
2. Add a `## <version>` section to `CHANGELOG.md`. It becomes the release notes. For shorter notes on Modrinth, start the section with a comment:

   ```
   <!-- modrinth
   - What changed, in a few lines
   -->
   ```

3. Commit to `main`, then push a tag: `git tag v<version> && git push origin v<version>`

The [release workflow](.github/workflows/release.yml) then builds and tests every version, creates the GitHub release, and uploads the jars to [Modrinth](https://modrinth.com/mod/private-chests). It stops if the tag doesn't match `mod_version` or the changelog section is missing.

Uploading needs the `MODRINTH_TOKEN` repository secret, a Modrinth token that may create versions. If only the upload fails, start the [Modrinth workflow](.github/workflows/modrinth.yml) by hand with the release tag. Versions already uploaded are skipped, and it can do a dry run.
