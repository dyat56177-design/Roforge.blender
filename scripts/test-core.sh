#!/usr/bin/env sh
# Runs the unit tests of the pure Kotlin modules (needs a JDK 17+ and internet access for dependencies).
set -e
cd "$(dirname "$0")/.."
exec sh ./gradlew :core:math:test :core:json:test :core:project:test \
    :engine:mesh:test :engine:scene:test :engine:editor:test
