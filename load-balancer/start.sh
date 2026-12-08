#!/bin/bash

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
JAR="$ROOT_DIR/fibonacci-service/target/fibonacci-service-1.0-SNAPSHOT.jar"

JAVA_HOME="${JAVA_HOME:-/mnt/c/Users/Usuario/.jdks/openjdk-27}"
JAVA="$JAVA_HOME/bin/java.exe"
JAR_WINDOWS="$(wslpath -w "$JAR")"

if [ ! -f "$JAR" ]; then
    echo "Fibonacci service JAR not found: $JAR" >&2
    exit 1
fi

if [ ! -f "$JAVA" ]; then
    echo "Java executable not found: $JAVA" >&2
    exit 1
fi

start_service() {
    local id="$1"
    local port="$2"
    local service="$3"

    "$JAVA" -jar "$JAR_WINDOWS" "$id" "localhost" "$port" "http://localhost:8500" "$service" &
    echo "Started $id on port $port"
}

start_service "fibonacci-v1-1" 8081 "fibonacci_service_v1"
start_service "fibonacci-v1-2" 8082 "fibonacci_service_v1"
start_service "fibonacci-v2-1" 8083 "fibonacci_service_v2"
start_service "fibonacci-v2-2" 8084 "fibonacci_service_v2"

wait
