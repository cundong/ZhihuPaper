# Contributing to ZhihuPaper

Start with [AGENTS.md](AGENTS.md) for code ownership and invariants. Use the
checked-in Gradle wrapper and JDK 21 (see [.java-version](.java-version)).
From a clean checkout, set `ANDROID_HOME` or put `sdk.dir` in the ignored
`local.properties`; install Android Platform 36, Build-Tools 35.0.0, and
platform-tools. Debug builds and tests do not need release signing material,
private APKs, or real reading records.

## Match the check to the change

| Change | Verify |
| --- | --- |
| Docs only | Compare claims with current code and run `git diff --check`. |
| Java, resources, or build logic | Run `./scripts/verify-ci.sh` for Debug and device-test APK builds, JVM tests, and both Lint variants. |
| Homepage scrolling, refresh, or append behavior | Run the `feed` device suite below. |
| Database, reader cache fallback, or reading queue | Run the `all` device suite below. The database tests use synthetic SQLite data; they do not replace an installed-APK upgrade check when shipping a migration. |
| Signed release | Follow the README release gate separately with the maintainer's own signing configuration. |

## Run device tests

In [GitHub Actions → Android 14 emulator checks](https://github.com/cundong/ZhihuPaper/actions/workflows/android-emulator.yml),
choose **Run workflow**, select your branch, and select `feed` (default) or
`all`. This debug-only check runs on demand, not on ordinary pushes or PRs.
It uploads the connected-device results when available.

On a disposable local emulator, run the same entry point:

```bash
ANDROID_SERIAL=emulator-5554 bash scripts/verify-emulator.sh feed
ANDROID_SERIAL=emulator-5554 bash scripts/verify-emulator.sh all
```

Use the serial from `adb devices`. The test fixtures are generated in code:
the feed suite creates synthetic rows and gestures; the full suite also
includes database fixtures, reader-cache behavior, and reading-queue tests.
Do not use personal app data or report a build-only check as a device run.

In a PR, say what changed, give exact commands or CI links, and distinguish
checks that ran from any manual or device coverage that is still missing.
