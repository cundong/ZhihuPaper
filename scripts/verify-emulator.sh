#!/usr/bin/env bash
set -euo pipefail
project_dir="$(cd "$(dirname "$0")/.." && pwd)"
cd "$project_dir"

case "${1:-feed}" in
    feed)
        set -- -Pandroid.testInstrumentationRunnerArguments.class=com.cundong.izhihu.fragment.NewsListFragmentTest
        ;;
    all)
        set --
        ;;
    *)
        printf 'Usage: bash scripts/verify-emulator.sh [feed|all]\n' >&2
        exit 2
        ;;
esac

# connectedDebugAndroidTest installs Debug APKs and executes tests. No signing secrets.
./gradlew --no-daemon :app:connectedDebugAndroidTest "$@"
