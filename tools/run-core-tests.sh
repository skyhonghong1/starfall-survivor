#!/usr/bin/env bash
# 不需要 Android SDK：只用 JDK 和本机 JUnit 4 jar 运行核心单测。
# 用法：JUNIT_JAR=/path/junit-4.13.2.jar HAMCREST_JAR=/path/hamcrest-core-1.3.jar tools/run-core-tests.sh
set -euo pipefail
cd "$(dirname "$0")/.."
: "${JUNIT_JAR:?请设置 JUNIT_JAR}" "${HAMCREST_JAR:?请设置 HAMCREST_JAR}"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac --release 17 -encoding UTF-8 -cp "$JUNIT_JAR" -d "$out" \
    $(find core/src -name '*.java')
classes=$(cd "$out" && find . -name '*Test.class' | sed 's|^\./||; s|\.class$||; s|/|.|g' | sort)
java -Dstdout.encoding=UTF-8 -cp "$out:$JUNIT_JAR:$HAMCREST_JAR" org.junit.runner.JUnitCore $classes
