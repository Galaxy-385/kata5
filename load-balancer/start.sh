#!/bin/bash

set -e

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
JAR="$ROOT_DIR/fibonacci-service/target/fibonacci-service-1.0-SNAPSHOT.jar"

if [ ! -f "$JAR" ]; then
    echo "Fibonacci service JAR not found: $JAR" >&2
    exit 1
fi

if [ -n "$JAVA_HOME" ] && [ -x "$JAVA_HOME/bin/java" ]; then
    JAVA="$JAVA_HOME/bin/java"
    JAR_PATH="$JAR"
elif command -v java >/dev/null 2>&1; then
    JAVA="$(command -v java)"
    JAR_PATH="$JAR"
elif [ -n "$JAVA_HOME" ] && [ -x "$JAVA_HOME/bin/java.exe" ] && command -v wslpath >/dev/null 2>&1; then
    JAVA="$JAVA_HOME/bin/java.exe"
    JAR_PATH="$(wslpath -w "$JAR")"
else
    echo "Java was not found. Configure JAVA_HOME or add Java to PATH." >&2
    exit 1
fi

start_service() {
    local id="$1"
    local port="$2"
    local service="$3"

    "$JAVA" -jar "$JAR_PATH" "$id" "localhost" "$port" "http://localhost:8500" "$service" &

    echo "Started $id on port $port"
}

start_service "fibonacci-v1-1" 8081 "fibonacci_service_v1"
start_service "fibonacci-v1-2" 8082 "fibonacci_service_v1"
start_service "fibonacci-v2-1" 8083 "fibonacci_service_v2"
start_service "fibonacci-v2-2" 8084 "fibonacci_service_v2"

wait
