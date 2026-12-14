# Kata 5 — Dynamic Load Balancing with NGINX and Consul

## Overview

This project implements a dynamic load-balancing system using **NGINX** and **Consul** for service discovery.

The system exposes two independent Fibonacci services, each with two replicas. NGINX distributes incoming HTTP requests between the available replicas and dynamically updates its upstream targets using Consul DNS SRV records.

The objective is to demonstrate service discovery, load balancing, health checks, and automatic handling of service failures and recoveries without restarting or reloading NGINX.

## Technologies

| Technology | Version / Configuration |
|---|---|
| Java | 27 |
| Maven | Multi-module project |
| Javalin | 7.2.4 |
| Gson | 2.14.0 |
| NGINX | 1.27.3 |
| Consul | 2.1.0 |
| Docker Compose | Container orchestration |

## Project Structure

```text
kata5/
├── fibonacci-client/
│   ├── src/
│   │   └── main/
│   │       └── java/
│   │           └── software/
│   │               └── ulpgc/
│   │                   └── kata5/
│   │                       └── client/
│   │                           └── Main.java
│   └── pom.xml
│
├── fibonacci-service/
│   ├── src/
│   │   └── main/
│   │       └── java/
│   │           └── software/
│   │               └── ulpgc/
│   │                   └── kata5/
│   │                       ├── Main.java
│   │                       └── Webservice.java
│   └── pom.xml
│
├── load-balancer/
│   ├── compose.yaml
│   ├── start.sh
│   └── webservice.conf
│
├── .gitignore
└── pom.xml
```

## Architecture

The system consists of two independent Fibonacci services. Each service has two replicas registered in Consul under a shared service name.

### Service instances

| Replica | Consul service name | Port |
|---|---|---:|
| fibonacci-v1-1 | fibonacci_service_v1 | 8081 |
| fibonacci-v1-2 | fibonacci_service_v1 | 8082 |
| fibonacci-v2-1 | fibonacci_service_v2 | 8083 |
| fibonacci-v2-2 | fibonacci_service_v2 | 8084 |

### Request routing

NGINX exposes two public endpoints:

| Public route | NGINX upstream | Consul service |
|---|---|---|
| `/api/v1/fibonacci/` | fibonacci_v1 | fibonacci_service_v1 |
| `/api/v2/fibonacci/` | fibonacci_v2 | fibonacci_service_v2 |

Both upstreams use Consul DNS SRV discovery to resolve their available service instances.

The NGINX configuration uses `resolver`, `zone`, `service` and `resolve` to update backend targets dynamically, without modifying the configuration or reloading NGINX.

### Service registration and health checks

Each Java replica registers itself in Consul with:

- A unique service ID.
- Its advertised address and listening port.
- An HTTP health-check endpoint at `/health`.
- A health-check interval of 5 seconds.
- A timeout of 2 seconds.
- Automatic deregistration after remaining critical for 10 minutes.

The services include the `X-Node` response header to identify the replica that handled each request.

## Network Ports

| Component | Port | Purpose |
|---|---:|---|
| NGINX | 8080 | Public HTTP entry point |
| Consul | 8500 | HTTP API and web interface |
| fibonacci-v1-1 | 8081 | Fibonacci V1 replica |
| fibonacci-v1-2 | 8082 | Fibonacci V1 replica |
| fibonacci-v2-1 | 8083 | Fibonacci V2 replica |
| fibonacci-v2-2 | 8084 | Fibonacci V2 replica |

## Getting Started

### Prerequisites

Make sure the following software is installed:

- JDK 27.
- IntelliJ IDEA with Maven support, or Maven CLI.
- Docker Desktop with Docker Compose.
- WSL with Bash support when using the provided startup script on Windows.

### 1. Build the project

From the project root, build both Maven modules:

```bash
mvn clean package
```

Alternatively, open the root `pom.xml` in IntelliJ IDEA and execute the `clean` and `package` Maven lifecycle phases.

The build generates the following JAR files:

```text
fibonacci-service/target/fibonacci-service-1.0-SNAPSHOT.jar
fibonacci-client/target/fibonacci-client-1.0-SNAPSHOT.jar
```

### 2. Start Consul and NGINX

From the project root, execute:

```bash
docker compose -f load-balancer/compose.yaml up -d
```

Check the container status:

```bash
docker compose -f load-balancer/compose.yaml ps
```

Consul must be healthy and NGINX must be running before starting the Java replicas.

The Consul web interface is available at:

http://localhost:8500

### 3. Start the service replicas

The provided `start.sh` script is designed for the Windows and WSL environment used by this project.

Open a WSL terminal, navigate to the project directory and configure `JAVA_HOME` to point to the Windows JDK installation. For example:

```bash
export JAVA_HOME="/mnt/c/Users/<WINDOWS_USER>/.jdks/openjdk-27"
```

Then execute:

```bash
bash load-balancer/start.sh
```

The script starts four Java service instances:

- Two replicas of Fibonacci V1.
- Two replicas of Fibonacci V2.

Each instance registers itself automatically with Consul.

### 4. Run the client

In a separate PowerShell terminal, execute:

```powershell
& "$env:JAVA_HOME\bin\java.exe" -jar "fibonacci-client\target\fibonacci-client-1.0-SNAPSHOT.jar"
```

The client continuously sends requests to both public routes.

For each successful response, it displays:

- The requested route.
- The responding replica through `X-Node`.
- The Fibonacci result.

If NGINX refuses the connection, the client reports that it is unavailable and retries after a short delay.

Example output:

```text
Route: /api/v1/fibonacci/ | Node: fibonacci-v1-1 | Body: 55
Route: /api/v2/fibonacci/ | Node: fibonacci-v2-2 | Body: 55
```

## Testing Dynamic Load Balancing

### 1. Distribution between replicas

Send multiple requests to the V1 public route:

```powershell
1..10 | ForEach-Object {
    curl.exe -s -i "http://localhost:8080/api/v1/fibonacci/?n=10" |
        Select-String "X-Node"
}
```

Repeat for V2:

```powershell
1..10 | ForEach-Object {
    curl.exe -s -i "http://localhost:8080/api/v2/fibonacci/?n=10" |
        Select-String "X-Node"
}
```

Both replicas of each service should receive requests.

### 2. Simulate a replica failure

For example, stop the V1 replica listening on port 8081.

From a separate PowerShell terminal:

```powershell
$pid8081 = (Get-NetTCPConnection -LocalPort 8081 -State Listen).OwningProcess
Stop-Process -Id $pid8081
```

Wait for Consul to detect the failed health check and for NGINX to update its DNS resolution.

Send multiple requests to V1 again:

```powershell
1..10 | ForEach-Object {
    curl.exe -s -i "http://localhost:8080/api/v1/fibonacci/?n=10" |
        Select-String "X-Node"
}
```

Successful requests should now be handled by the remaining healthy V1 replica.

NGINX continues running throughout the process.

### 3. Recover the failed replica

Restart the stopped instance using the service JAR:

```powershell
& "$env:JAVA_HOME\bin\java.exe" -jar "fibonacci-service\target\fibonacci-service-1.0-SNAPSHOT.jar" "fibonacci-v1-1" "localhost" "8081" "http://localhost:8500" "fibonacci_service_v1"
```

Once the instance registers again and passes its health check, send more requests to V1.

Both replicas should receive requests again without restarting or reloading NGINX.

## Service Validation

The Fibonacci service accepts the `n` query parameter.

- Valid values are integers between 0 and 92.
- Missing, invalid or out-of-range values return HTTP 400.
- The `/health` endpoint returns HTTP 200 when the instance is available.

Examples:

```text
/api/v1/fibonacci/?n=10
/api/v2/fibonacci/?n=10
```

## Stopping the Environment

Stop the Consul and NGINX containers from the project root:

```bash
docker compose -f load-balancer/compose.yaml down
```

Stop the Java service processes separately from their respective terminals.

## Repetitions

The exercise is maintained in three separate Git branches:

| Repetition | Branch |
|---|---|
| First implementation | `master` |
| Second implementation | `iteration2` |
| Third implementation | `iteration3` |

Each branch has its own commit history, allowing the development of the exercise to be reviewed independently.

## Video Demonstration

The video demonstrates the system architecture, service registration, request distribution, replica failure and recovery, and dynamic NGINX updates without restarting the load balancer.

**[Watch the Kata 5 demonstration](https://youtu.be/5mOI4GnGuUk)**

