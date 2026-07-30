# Smart Notification Platform

[![CI Pipeline](https://github.com/smartnotification/smart-notification-platform/actions/workflows/ci.yml/badge.svg)](https://github.com/smartnotification/smart-notification-platform/actions/workflows/ci.yml)
[![Java 21](https://img.shields.io/badge/Java-21%2B-blue)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-brightgreen)](https://spring.io/projects/spring-boot)
[![Kafka](https://img.shields.io/badge/Kafka-3.6-blueviolet)](https://kafka.apache.org/)
[![Resilience4j](https://img.shields.io/badge/Resilience4j-2.2.0-orange)](https://resilience4j.readme.io/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-blue)](https://www.postgresql.org/)
[![License](https://img.shields.io/badge/License-MIT-green)](LICENSE)

A resilient, event-driven notification platform built with **Java 21**, **Spring Boot 3.3.5**, **Apache Kafka**, **Resilience4j**, and **PostgreSQL**. Supports Email, SMS, and Push notification channels with circuit breaker, retry, and dead-letter queue patterns.

---

## Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                        Clients                              │
│  (REST API / Kafka Producers)                               │
└───────────────────┬─────────────────────────────────────────┘
                    │
                    ▼
┌─────────────────────────────────────────────────────────────┐
│                 REST Controller (API Layer)                  │
│         POST /api/notifications/send                        │
│         POST /api/notifications/sendAsync                   │
└───────────────────┬─────────────────────────────────────────┘
                    │
                    ▼
┌─────────────────────────────────────────────────────────────┐
│               SendNotificationUseCase (Application)         │
│  ┌─────────────┬──────────────┬─────────────────┐           │
│  │ Channel     │  Virtual     │  CircuitBreaker │           │
│  │ Selector    │  Threads     │  + Retry        │           │
│  └─────────────┴──────────────┴─────────────────┘           │
└───────┬─────────────────────────────────────────┬───────────┘
        │                                         │
        ▼                                         ▼
┌───────────────┐                    ┌────────────────────────┐
│  Domain       │                    │   Infrastructure       │
│  Entities     │◄──────────────────►│  ● Kafka (Producer/    │
│  Services     │                    │    Consumer/DLQ)       │
└───────────────┘                    │  ● JPA (PostgreSQL)    │
                                     │  ● Providers (Email/   │
        ▲                            │    SMS/Push)           │
        │                            └────────────────────────┘
┌───────┴──────────┐
│  Notification    │
│  Providers       │
│  (Email/SMS/Push)│
└──────────────────┘
```

### Clean Architecture Layers

| Layer | Package | Responsibility |
|-------|---------|----------------|
| **Domain** | `domain/` | Entities, value objects, domain services (ChannelSelector) |
| **Application** | `application/` | Use cases, port interfaces (input/output), orchestration |
| **Infrastructure** | `infrastructure/` | Kafka, JPA, REST, Providers, Config |

---

## Features

- **Multi-channel**: Email, SMS, and Push notification support
- **Smart Channel Selection**: Picks best channel based on user preferences, priority, time of day, and historical success rates
- **Circuit Breaker**: Resilience4j circuit breakers per provider with automatic recovery
- **Retry with Backoff**: Configurable retry with exponential backoff per provider
- **Virtual Threads**: Java 21 virtual threads for concurrent provider dispatch
- **Kafka**: Event-driven architecture with Kafka topics and dead-letter queue
- **DLQ**: Automatic dead-letter queuing for failed notifications
- **Flyway**: Database migrations with PostgreSQL
- **Actuator**: Health checks, circuit breaker metrics, Prometheus-ready
- **Validation**: Request validation with detailed error responses

---

## Tech Stack

| Technology | Version |
|------------|---------|
| Java | 21 (Virtual Threads, Pattern Matching, Sealed Classes) |
| Spring Boot | 3.3.5 |
| Apache Kafka | 3.6+ |
| Resilience4j | 2.2.0 |
| PostgreSQL | 16 |
| Flyway | 10.x |
| Testcontainers | 1.19.8 |
| Docker | Compose V2 |

---

## Prerequisites

- Java 21+
- Docker & Docker Compose
- Maven 3.9+

---

## Quick Start

### 1. Clone & Build

```bash
git clone https://github.com/your-org/smart-notification-platform.git
cd smart-notification-platform

# Build without tests
mvn clean package -DskipTests
```

### 2. Start Infrastructure (Docker)

```bash
docker compose up -d postgres zookeeper kafka
```

### 3. Run Application

```bash
mvn spring-boot:run
```

Or using Docker Compose (full stack):

```bash
docker compose up --build
```

### 4. Verify

```bash
# Health check
curl http://localhost:8080/actuator/health

# Circuit breaker metrics
curl http://localhost:8080/actuator/circuitbreakers
```

---

## API Reference

### Send Notification (Synchronous)

```http
POST /api/notifications/send
Content-Type: application/json

{
  "userId": "user-123",
  "title": "Welcome!",
  "body": "Thank you for joining our platform.",
  "channel": "EMAIL",
  "priority": "HIGH",
  "maxRetries": 3
}
```

**Response (200 - Sent):**
```json
{
  "id": "a1b2c3d4-...",
  "status": "SENT",
  "channel": "EMAIL",
  "userId": "user-123",
  "sent": true,
  "createdAt": "2024-01-15T10:30:00Z"
}
```

**Response (202 - Queued/Failed with retry):**
```json
{
  "id": "a1b2c3d4-...",
  "status": "QUEUED",
  "channel": "EMAIL",
  "userId": "user-123",
  "sent": false,
  "createdAt": "2024-01-15T10:30:00Z"
}
```

### Send Notification (Asynchronous)

```http
POST /api/notifications/sendAsync
Content-Type: application/json

{
  "userId": "user-456",
  "title": "Order Confirmed",
  "body": "Your order #12345 has been confirmed.",
  "channel": "SMS",
  "priority": "MEDIUM"
}
```

**Response (202 - Accepted):**
```json
{
  "id": "e5f6g7h8-...",
  "status": "QUEUED",
  "message": "Notification queued for async processing",
  "userId": "user-456"
}
```

### Request Fields

| Field | Type | Required | Default | Description |
|-------|------|----------|---------|-------------|
| `userId` | String | Yes | - | User identifier |
| `title` | String | Yes | - | Notification title |
| `body` | String | Yes | - | Notification body content |
| `channel` | String | No | `EMAIL` | `EMAIL`, `SMS`, or `PUSH` |
| `priority` | String | No | `MEDIUM` | `LOW`, `MEDIUM`, `HIGH`, `CRITICAL` |
| `maxRetries` | Integer | No | `3` | Max delivery retry attempts (1-10) |

### Error Responses

**400 Bad Request:**
```json
{
  "timestamp": "2024-01-15T10:30:00Z",
  "status": 400,
  "error": "Validation Failed",
  "details": [
    { "field": "userId", "message": "userId is required" }
  ]
}
```

**503 Service Unavailable:**
```json
{
  "timestamp": "2024-01-15T10:30:00Z",
  "status": 503,
  "error": "Messaging Service Unavailable",
  "message": "Notification queue is temporarily unavailable."
}
```

---

## Channel Support

| Channel | Type | Description |
|---------|------|-------------|
| **Email** | `Channel.Email(to, subject, body)` | Traditional email with subject line |
| **SMS** | `Channel.SMS(phone, message, senderId)` | Text messages with 160-char limit |
| **Push** | `Channel.Push(deviceToken, title, body, appId)` | Push notifications for mobile apps |

### Channel Selection Strategy

The `ChannelSelector` domain service evaluates:

1. **User Preferences**: Ordered list of preferred channels
2. **Quiet Hours**: Skips non-critical notifications during quiet hours
3. **Priority**: CRITICAL/HIGH priority bypasses quiet hour restrictions
4. **Success Rate**: Tracks historical success rate per user per channel
5. **Weighted Scoring**: Composite score = (base * 0.4) + (successRate * 0.4) + (randomFactor * 0.2)

---

## Configuration

### Application Properties

See `.env.example` for all configurable environment variables.

Key configurations in `application.yml`:

```yaml
resilience4j:
  circuitbreaker:
    instances:
      email-provider:
        sliding-window-size: 10
        failure-rate-threshold: 50
        wait-duration-in-open-state: 30s

spring:
  kafka:
    bootstrap-servers: ${KAFKA_BOOTSTRAP_SERVERS:localhost:9092}
```

### Provider Configuration

```yaml
app:
  providers:
    email:
      enabled: true
      base-url: https://api.email-service.com
      timeout-ms: 5000
    sms:
      enabled: true
      base-url: https://api.sms-service.com
      timeout-ms: 3000
    push:
      enabled: true
      base-url: https://api.push-service.com
      timeout-ms: 2000
```

---

## Resilience Patterns

### Circuit Breaker

- **State transitions**: CLOSED → OPEN (on 50% failure rate in 10 calls)
- **Wait**: 30s in OPEN state before transitioning to HALF_OPEN
- **Threshold**: 5 minimum calls before evaluation
- **Per-provider**: Independent circuit breakers for Email, SMS, Push

### Retry with Backoff

- **Max attempts**: 3 (configurable)
- **Wait duration**: 500ms between retries
- **Retryable exceptions**: `ConnectException`, `SocketTimeoutException`, `IOException`

### Dead Letter Queue

- Kafka DLQ topic: `notification-events-dlq`
- Exponential backoff: 1s initial → 2x multiplier → 30s max → 2min elapsed
- Non-retryable: `IllegalArgumentException`, `RecordTooLargeException`

---

## Development

### Running Tests

```bash
# All tests
mvn test

# With coverage
mvn verify

# Specific test
mvn test -Dtest=SendNotificationServiceTest
```

### Code Quality

```bash
# Checkstyle
mvn checkstyle:check

# PMD
mvn pmd:check pmd:cpd-check

# Full quality gate
mvn verify
```

### Database Migrations

```bash
# Apply migrations
mvn flyway:migrate

# Check migration status
mvn flyway:info

# Repair migrations
mvn flyway:repair
```

---

## Monitoring

| Endpoint | Description |
|----------|-------------|
| `/actuator/health` | Health check with DB, Kafka, CircuitBreaker status |
| `/actuator/circuitbreakers` | Circuit breaker states and metrics |
| `/actuator/metrics` | Application metrics |
| `/actuator/info` | Application info |

---

## Project Structure

```
src/main/java/com/smartnotification/
├── SmartNotificationApplication.java
├── domain/
│   ├── entity/
│   │   ├── Channel.java            # Sealed interface (Email/SMS/Push)
│   │   ├── Notification.java        # Core domain record
│   │   ├── NotificationStatus.java  # Sealed interface (Pending/Sent/Failed)
│   │   ├── Priority.java           # Enum (LOW/MEDIUM/HIGH/CRITICAL)
│   │   └── UserPreference.java     # User preferences record
│   └── service/
│       └── ChannelSelector.java    # Smart channel selection algorithm
├── application/
│   ├── port/
│   │   ├── input/
│   │   │   └── SendNotificationUseCase.java
│   │   └── output/
│   │       ├── NotificationRepository.java
│   │       ├── UserPreferenceRepository.java
│   │       ├── NotificationProvider.java
│   │       └── DLQHandler.java
│   └── usecase/
│       ├── SendNotificationService.java  # Core use case with StructuredTaskScope
│       └── ProviderResult.java
└── infrastructure/
    ├── adapter/
    │   ├── kafka/
    │   │   ├── KafkaConfig.java
    │   │   ├── NotificationKafkaProducer.java
    │   │   ├── NotificationKafkaConsumer.java
    │   │   └── NotificationSerializer.java
    │   ├── persistence/
    │   │   ├── NotificationEntity.java
    │   │   ├── NotificationJpaRepository.java
    │   │   ├── NotificationRepositoryAdapter.java
    │   │   ├── UserPreferenceEntity.java
    │   │   ├── UserPreferenceJpaRepository.java
    │   │   └── UserPreferenceRepositoryAdapter.java
    │   ├── provider/
    │   │   ├── EmailNotificationProvider.java
    │   │   ├── SMSNotificationProvider.java
    │   │   ├── PushNotificationProvider.java
    │   │   └── ProviderResult.java
    │   └── rest/
    │       ├── NotificationController.java
    │       ├── dto/SendNotificationRequest.java
    │       └── GlobalExceptionHandler.java
    └── config/
        ├── Resilience4jConfig.java
        └── VirtualThreadConfig.java
```

---

## License

MIT License - see [LICENSE](LICENSE) for details.
