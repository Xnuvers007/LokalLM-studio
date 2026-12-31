#!/bin/sh
# Gradle wrapper launcher for LokalLM Studio.
# The wrapper JAR downloads and runs the Gradle version declared in
# gradle/wrapper/gradle-wrapper.properties.

set -eu

APP_HOME=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd -P)

if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then
    JAVA_CMD="$JAVA_HOME/bin/java"
elif command -v java >/dev/null 2>&1; then
    JAVA_CMD=$(command -v java)
else
    echo "ERROR: Java tidak ditemukan. Install JDK 17 lalu set JAVA_HOME atau tambahkan java ke PATH." >&2
    exit 1
fi

CLASSPATH="$APP_HOME/gradle/wrapper/gradle-wrapper.jar"
DEFAULT_JVM_OPTS='"-Xmx64m" "-Xms64m"'

# GRADLE_OPTS and JAVA_OPTS are intentionally split by the shell, matching
# the behaviour expected by Gradle wrapper launchers.
eval "exec \"$JAVA_CMD\" $DEFAULT_JVM_OPTS ${GRADLE_OPTS:-} ${JAVA_OPTS:-} \
    -classpath \"$CLASSPATH\" \
    org.gradle.wrapper.GradleWrapperMain \"\$@\""
