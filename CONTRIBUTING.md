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

The in-world tests are in `src/gametest` and are not part of the released jars. On the dev server, run them with `/test run private-chests-gametest:*`.

To edit against another Minecraft version in your IDE, use the `stonecutterSwitchTo...` Gradle tasks. Run `./gradlew "Reset active project"` before committing, or CI fails.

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
