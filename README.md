# service-health-monitor

Lightweight HTTP/HTTPS availability and TLS/SSL certificate monitoring microservice built with **Java 25**, **Spring Boot 4**, Virtual Threads, and **Docker**.

It supports on-demand probing of HTTP endpoints and deep X.509 certificate inspection (SNI, protocol, cipher suite, SHA-256 fingerprint, SANs, trust chain validation, and configurable expiration warnings).

## Features

- **Concurrent HTTP + TLS Probing:** Runs HTTP availability checks and TLS/SSL inspections in parallel using Java Virtual Threads (`Executors.newVirtualThreadPerTaskExecutor`).
- **HTTP/HTTPS Probe:** Measures latency, captures final URL after redirects, HTTP status code, and `Content-Type`, supporting `GET` and `HEAD`.
- **TLS/SSL Inspection:**
  - Uses explicit **SNI** (`SNIHostName`) and HTTPS endpoint identification.
  - Reports TLS protocol, cipher suite, handshake status, trust chain status, and hostname match.
  - Extracts certificate chain details: subject, issuer, serial number, **SHA-256 fingerprint**, validity window, days remaining, expiration warning flag (`expiringSoon`), and SANs.
  - Attempts a fallback chain read when strict trust fails so you can still inspect expired or self-signed certificates.
- **Container-Ready:** Multi-stage `Dockerfile` using Eclipse Temurin 25 Alpine with a non-root user and built-in `HEALTHCHECK`.

## Tech Stack

- **Java 25** (Virtual Threads, `java.net.http.HttpClient`, Records, `HexFormat`)
- **Spring Boot 4** (`spring-boot-starter-webmvc`, `validation`, `actuator`)
- **Maven 3**
- **Docker & Docker Compose**

## Project Structure

```text
service-health-monitor/
├── pom.xml
├── Dockerfile
├── docker-compose.yml
└── src/
    └── main/
        ├── java/io/github/alfonsof/healthmonitor/
        │   ├── ServiceHealthMonitorApplication.java
        │   ├── api/
        │   │   ├── CheckController.java
        │   │   └── HealthController.java
        │   ├── model/
        │   │   ├── CheckRequest.java
        │   │   ├── UrlCheckResult.java
        │   │   ├── CertificateInfo.java
        │   │   ├── SslCheckResult.java
        │   │   └── ProbeResponse.java
        │   └── service/
        │       ├── UrlProbeService.java
        │       ├── SslInspectionService.java
        │       └── ProbeOrchestratorService.java
        └── resources/
            └── application.yml
```

## Quick Start

### With Docker Compose (Recommended)

```bash
docker compose up --build -d
```

Verify the container and health endpoint:

```bash
docker compose ps
docker compose logs -f service-health-monitor
curl -i http://127.0.0.1:8080/health
```


Stop the service:

```bash
docker compose down
```

### Local Development (Maven)

Requires **JDK 25** and Maven:

```bash
mvn spring-boot:run
```

## Configuration

Settings can be customized in `src/main/resources/application.yml` or via environment variables in `docker-compose.yml`:

| Property | Env Variable | Default | Description |
| :--- | :--- | :--- | :--- |
| `server.port` | `SERVER_PORT` | `8080` | HTTP port exposed by the service |
| `monitor.default-timeout-ms` | `MONITOR_DEFAULT_TIMEOUT_MS` | `5000` | Default connect/read timeout in milliseconds |
| `monitor.ssl-warning-days` | `MONITOR_SSL_WARNING_DAYS` | `30` | Days before expiration to flag `expiringSoon` |
| `monitor.max-response-bytes` | `MONITOR_MAX_RESPONSE_BYTES` | `1048576` | Max response size limit |

## API Endpoints

### `GET /health`

Returns service liveness status.

Bash / Shell
```bash
curl -s http://localhost:8080/health
```

PowerShell
```powershell
curl.exe -s http://localhost:8080/health
```

CMD
```batch
curl -s http://localhost:8080/health
```

### `POST /api/v1/checks/probe`

Executes both the HTTP availability probe and the TLS/SSL certificate inspection in parallel.

Bash / Shell
```bash
curl -s -X POST http://localhost:8080/api/v1/checks/probe \
  -H "Content-Type: application/json" \
  -d '{
    "url": "https://example.com",
    "method": "GET",
    "timeoutMs": 5000,
    "followRedirects": true,
    "sslWarningDays": 30
  }'
```

PowerShell
```powershell
curl.exe -sS -X POST http://localhost:8080/api/v1/checks/probe `
  -H "Content-Type: application/json" `
-d '{\"url\":\"https://example.com\",\"method\":\"GET\",\"timeoutMs\":5000,\"followRedirects\":true,\"sslWarningDays\":30}'
```

CMD
```batch
curl.exe -sS -X POST http://127.0.0.1:8080/api/v1/checks/probe -H "Content-Type: application/json" -d "{\"url\":\"https://example.com\",\"method\":\"GET\",\"timeoutMs\":5000,\"followRedirects\":true,\"sslWarningDays\":30}"
```

### `POST /api/v1/checks/http`

Runs only the HTTP/HTTPS availability check.

Bash / Shell
```bash
curl -s -X POST http://localhost:8080/api/v1/checks/http \
  -H "Content-Type: application/json" \
  -d '{"url":"https://example.com","method":"HEAD"}'
```

PowerShell
```powershell
curl.exe -sS -X POST http://localhost:8080/api/v1/checks/http `
  -H "Content-Type: application/json" `
-d '{\"url\":\"https://example.com\",\"method\":\"HEAD\"}'
```

CMD
```batch
curl.exe -sS -X POST http://127.0.0.1:8080/api/v1/checks/http -H "Content-Type: application/json" -d "{\"url\":\"https://example.com\",\"method\":\"HEAD\"}"
```

### `POST /api/v1/checks/tls`

Runs only the TLS/SSL certificate chain inspection.

```bash
curl -s -X POST http://localhost:8080/api/v1/checks/tls \
  -H "Content-Type: application/json" \
  -d '{"url":"https://example.com","sslWarningDays":15}'
```

PowerShell
```powershell
curl.exe -sS -X POST http://localhost:8080/api/v1/checks/tls `
  -H "Content-Type: application/json" `
  -d '{\"url\":\"https://example.com\",\"sslWarningDays\":15}'
```

CMD
```batch
curl.exe -sS -X POST http://127.0.0.1:8080/api/v1/checks/tls -H "Content-Type: application/json" -d "{\"url\":\"https://example.com\",\"sslWarningDays\":15}"
```

### Request Fields (`CheckRequest`)

| Field | Type | Required | Constraints / Default |
| :--- | :--- | :--- | :--- |
| `url` | `string` | Yes | Non-blank HTTP/HTTPS URL |
| `method` | `string` | No | `GET` (default) or `HEAD` |
| `timeoutMs` | `integer` | No | `500`–`30000` (defaults to `monitor.default-timeout-ms`) |
| `followRedirects` | `boolean` | No | `true` by default |
| `sslWarningDays` | `integer` | No | `1`–`365` (defaults to `monitor.ssl-warning-days`) |

## Roadmap (next versions)

- Global exception handling (`@ControllerAdvice` with RFC 9457 `ProblemDetail`)
- Anti-SSRF filtering (blocking private, loopback, and cloud metadata IPs)
- Unit and integration tests (JUnit 6, Mockito, JaCoCo)
- CI/CD pipeline (GitHub Actions)
- Persistent monitors, periodic scheduling, historical results, and alerting
- Micrometer metrics for certificate expiration (`daysRemaining`) and handshake health

## License

This code is released under the MIT License. See LICENSE file.