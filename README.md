# Kata 5 — Dynamic Load Balancing with NGINX and Consul

## Overview

This project implements a dynamic load-balancing system using **NGINX** and **Consul** for service discovery.

The system exposes two independent Fibonacci services, each with two replicas. NGINX distributes incoming HTTP requests between the available replicas and automatically updates its upstream targets through Consul DNS SRV records.

The main objective is to demonstrate dynamic service discovery, load balancing, and automatic handling of service failures and recoveries without restarting or reloading NGINX.

## Technologies

| Technology | Version / Configuration |
|---|---|
| Java | 27 |
| Maven | Project-based configuration |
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
│   │           └── kata5/
│   │               └── Main.java
│   └── pom.xml
│
├── fibonacci-service/
│   ├── src/
│   │   └── main/
│   │       └── java/
│   │           └── kata5/
│   │               ├── Main.java
│   │               └── Webservice.java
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

The system consists of two independent Fibonacci services, each registered in Consul under a different service name.

Each service has two replicas:

| Replica | Service name | Port |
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

NGINX uses dynamic upstream resolution with `resolver`, `zone`, `service` and `resolve`, allowing it to update its backend targets without configuration changes or reloads.

### Service registration and health checks

Each Java replica registers itself with Consul using its own unique service ID.

Every registered instance provides:

- A unique replica identifier.
- Its advertised address and listening port.
- A health-check endpoint at `/health`.
- An HTTP health check every 5 seconds.
- Automatic deregistration after remaining critical for 10 minutes.

The replicas expose their identifiers through the `X-Node` HTTP response header.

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

Make sure the following software is installed and available:

- JDK 27.
- Maven support through IntelliJ IDEA or Maven CLI.
- Docker Desktop with Docker Compose.
- WSL with Bash support on Windows.

### 1. Build the project

From the project root, build both Maven modules:

```bash
mvn clean package
```

Alternatively, execute the `clean` and `package` lifecycle phases for the root Maven project using IntelliJ IDEA.

The executable service JAR will be generated at:

```text
fibonacci-service/target/fibonacci-service-1.0-SNAPSHOT.jar
```

The client JAR will be generated at:

```text
fibonacci-client/target/fibonacci-client-1.0-SNAPSHOT.jar
```

### 2. Start Consul and NGINX

From the project root:

```bash
docker compose -f load-balancer/compose.yaml up -d
```

Check the container status:

```bash
docker compose -f load-balancer/compose.yaml ps
```

Consul must be healthy and NGINX must be running before starting the Java replicas.

### 3. Start the service replicas

From the project root, execute the startup script using WSL Bash:

```bash
bash load-balancer/start.sh
```

The script starts four Java service instances:

- Two replicas of Fibonacci V1.
- Two replicas of Fibonacci V2.

Each instance registers itself automatically with Consul.

The Consul web interface is available at:

http://localhost:8500

The interface can be used to inspect the registered services and their health status.

### 4. Run the client

In a separate PowerShell terminal, execute:

```powershell
& "C:\Users\Usuario\.jdks\openjdk-27\bin\java.exe" -jar "fibonacci-client\target\fibonacci-client-1.0-SNAPSHOT.jar"
```

The client continuously sends requests to both public routes and displays:

- The requested route.
- The responding replica through `X-Node`.
- The Fibonacci result.

Example output:

```text
Route: /api/v1/fibonacci/ | Node: fibonacci-v1-1 | Body: 55
Route: /api/v2/fibonacci/ | Node: fibonacci-v2-2 | Body: 55
```

## Testing Dynamic Load Balancing

### 1. Distribution between replicas

Send multiple requests to each public route:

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

All successful requests should be handled by the remaining healthy V1 replica.

NGINX continues running throughout the process.

### 3. Recover the failed replica

Restart the stopped instance:

```powershell
& "C:\Users\Usuario\.jdks\openjdk-27\bin\java.exe" -jar "C:\Users\Usuario\IdeaProjects\kata5\fibonacci-service\target\fibonacci-service-1.0-SNAPSHOT.jar" "fibonacci-v1-1" "localhost" "8081" "http://localhost:8500" "fibonacci_service_v1"
```

Once the instance registers again and passes its health check, send more requests to V1.

Both replicas should receive requests again without restarting or reloading NGINX.

## Stopping the Environment

Stop the Consul and NGINX containers from the project root:

```bash
docker compose -f load-balancer/compose.yaml down
```

Stop the Java service processes separately from their respective terminals.

## Repetitions

The assignment requires three equivalent implementations of the exercise.

| Repetition | Status |
|---|---|
| First implementation | Completed on `master` |
| Second implementation | Pending |
| Third implementation | Pending |

The remaining repetitions will be documented here once completed.

## Video Demonstration

The video demonstrates the complete system, including service registration, request distribution, replica failure and recovery, and dynamic NGINX updates without restarting the load balancer.

<div align="center">

### Kata 5 — Demonstration Video

**[WATCH THE VIDEO](https://youtu.be/5mOI4GnGuUk)**

*Replace `VIDEO_LINK_HERE` with the URL of the uploaded demonstration video.*

</div>
