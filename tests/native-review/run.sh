#!/usr/bin/env sh
# Standalone JVM policy checks; no Gradle, Android runtime, Google Play, or network.
set -eu
ROOT=$(CDPATH='' cd -- "$(dirname -- "$0")/../.." && pwd)
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT
javac -d "$OUT" "$ROOT/app/src/play/java/ua/osvald/svitlo/NativeReviewPolicy.java" "$ROOT/tests/native-review/NativeReviewPolicySmoke.java"
java -cp "$OUT" ua.osvald.svitlo.NativeReviewPolicySmoke
