# Smart Notification Platform

![Java 21](https://img.shields.io/badge/Java-21%2B-blue?logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-brightgreen?logo=spring)
![Kafka](https://img.shields.io/badge/Kafka-3.6-blueviolet?logo=apachekafka)
![Resilience4j](https://img.shields.io/badge/Resilience4j-2.2.0-orange)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-blue?logo=postgresql)
![Flyway](https://img.shields.io/badge/Flyway-10-red?logo=flyway)
![License](https://img.shields.io/badge/License-MIT-green)
![Micrometer](https://img.shields.io/badge/Micrometer-1.13-brightgreen)
![Prometheus](https://img.shields.io/badge/Prometheus-2.53-E6522C)
![OpenTelemetry](https://img.shields.io/badge/OpenTelemetry-1.37-4A154B?logo=opentelemetry)
![Zipkin](https://img.shields.io/badge/Zipkin-3.4-FF6C37)
![Jaeger](https://img.shields.io/badge/Jaeger-1.60-60C5D4)

**Plataforma de notificações resiliente, multi-canal e orientada a eventos.** Envia notificações por Email, SMS e Push com circuit breaker, retry inteligente, dead-letter queue e seleção automática do melhor canal baseada em preferências do usuário.

---

## Sumário

- [Visão Geral](#visão-geral)
- [Arquitetura](#arquitetura)
- [Funcionalidades](#funcionalidades)
- [Stack Tecnológica](#stack-tecnológica)
- [Pré-requisitos](#pré-requisitos)
- [Início Rápido](#início-rápido)
- [Referência da API](#referência-da-api)
- [Canais Suportados](#canais-suportados)
- [Padrões de Resiliência](#padrões-de-resiliência)
- [Estrutura do Projeto](#estrutura-do-projeto)
- [Configuração](#configuração)
- [Desenvolvimento](#desenvolvimento)
- [Monitoramento](#monitoramento)
- [Contribuição](#contribuição)
- [Licença](#licença)

---

## Visão Geral

A Smart Notification Platform foi projetada para cenários onde a entrega de notificações é crítica. Ela combina **múltiplos canais** (Email, SMS, Push), **resiliência** (circuit breaker, retry com backoff, DLQ) e **seleção inteligente de canal** baseada em preferências do usuário, histórico de sucesso, prioridade e horário.

### Casos de Uso

- Notificações transacionais (confirmação de pedido, pagamento, etc.)
- Alertas de segurança e fraudes (prioridade CRITICAL)
- Campanhas de marketing multicanal
- Lembretes e notificações agendadas
- Sistemas de onboarding com Email + SMS + Push

---

## Arquitetura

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

### Camadas

| Camada | Pacote | Responsabilidade |
|--------|--------|-----------------|
| **Domain** | `domain/` | Entidades, value objects, algoritmo ChannelSelector |
| **Application** | `application/` | Use cases, port interfaces, orquestração |
| **Infrastructure** | `infrastructure/` | Kafka, JPA, REST, Providers de notificação, Config |

---

## Funcionalidades

- **Multi-canal**: Email, SMS e Push com provedores plugáveis
- **Seleção Inteligente**: Pontuação composta por preferências + sucesso histórico + prioridade + horário
- **Circuit Breaker**: Resilience4j com recuperação automática por provedor
- **Retry com Backoff**: Exponencial, configurável por provedor
- **Virtual Threads**: Concorrência massiva com Java 21
- **Kafka Event-Driven**: Produtor, consumidor e dead-letter queue
- **DLQ Automática**: Notificações com falha vão para DLQ com backoff exponencial
- **Flyway Migrations**: Versionamento do schema PostgreSQL
- **StructuredTaskScope**: Disparo concorrente entre provedores com tratamento de falhas
- **Actuator**: Health checks, métricas de circuit breaker, Prometheus-ready
- **Validação**: Request validation com mensagens de erro detalhadas

---

## Stack Tecnológica

| Tecnologia | Versão | Propósito |
|------------|--------|-----------|
| Java | 21 | Virtual Threads, Pattern Matching, Sealed Classes |
| Spring Boot | 3.3.5 | Web, JPA, Kafka, Validation, Actuator |
| Apache Kafka | 3.6+ | Event-driven messaging, DLQ |
| Resilience4j | 2.2.0 | Circuit Breaker, Retry, TimeLimiter |
| PostgreSQL | 16 | Persistência de notificações e preferências |
| Flyway | 10.x | Migrações de banco |
| Testcontainers | 1.19.8 | Testes de integração |
| Docker | Compose V2 | Infraestrutura |
| Prometheus | 2.53 | Métricas e monitoramento |
| OpenTelemetry | 1.37 | Distributed tracing |
| Zipkin | 3.4 | Trace visualization |
| Jaeger | 1.60 | Trace visualization (OTLP) |

---

## Pré-requisitos

- **JDK 21+**
- **Docker & Docker Compose**
- **Maven 3.9+**

---

## Início Rápido

### 1. Clone e Build

```bash
git clone https://github.com/amaralphp/smart-notification-platform.git
cd smart-notification-platform

# Build sem testes
mvn clean package -DskipTests
```

### 2. Iniciar Infraestrutura

```bash
docker compose up -d postgres zookeeper kafka
```

### 3. Executar Aplicação

```bash
mvn spring-boot:run
```

Ou stack completo com Docker:

```bash
docker compose up --build
```

### 4. Verificar

```bash
# Health check
curl http://localhost:8080/actuator/health

# Circuit breakers
curl http://localhost:8080/actuator/circuitbreakers
```

---

## Referência da API

### Enviar Notificação (Síncrono)

```http
POST /api/notifications/send
Content-Type: application/json

{
  "userId": "user-123",
  "title": "Bem-vindo!",
  "body": "Obrigado por se cadastrar em nossa plataforma.",
  "channel": "EMAIL",
  "priority": "HIGH",
  "maxRetries": 3
}
```

**Resposta (200 - Enviado):**
```json
{
  "id": "a1b2c3d4-...",
  "status": "SENT",
  "channel": "EMAIL",
  "userId": "user-123",
  "sent": true,
  "createdAt": "2026-07-28T22:00:00Z"
}
```

**Resposta (202 - Enfileirado / Falha com retry):**
```json
{
  "id": "a1b2c3d4-...",
  "status": "QUEUED",
  "channel": "EMAIL",
  "userId": "user-123",
  "sent": false,
  "createdAt": "2026-07-28T22:00:00Z"
}
```

### Enviar Notificação (Assíncrono)

```http
POST /api/notifications/sendAsync
Content-Type: application/json

{
  "userId": "user-456",
  "title": "Pedido Confirmado",
  "body": "Seu pedido #12345 foi confirmado.",
  "channel": "SMS",
  "priority": "MEDIUM"
}
```

**Resposta (202 - Aceito):**
```json
{
  "id": "e5f6g7h8-...",
  "status": "QUEUED",
  "message": "Notificação enfileirada para processamento assíncrono",
  "userId": "user-456"
}
```

### Campos da Requisição

| Campo | Tipo | Obrigatório | Default | Descrição |
|-------|------|:-----------:|---------|-----------|
| `userId` | String | Sim | - | Identificador do usuário |
| `title` | String | Sim | - | Título da notificação |
| `body` | String | Sim | - | Corpo da notificação |
| `channel` | String | Não | `EMAIL` | `EMAIL`, `SMS` ou `PUSH` |
| `priority` | String | Não | `MEDIUM` | `LOW`, `MEDIUM`, `HIGH`, `CRITICAL` |
| `maxRetries` | Integer | Não | `3` | Máx. tentativas de entrega (1-10) |

### Respostas de Erro

**400 Bad Request:**
```json
{
  "timestamp": "2026-07-28T22:00:00Z",
  "status": 400,
  "error": "Falha na Validação",
  "details": [
    { "field": "userId", "message": "userId é obrigatório" }
  ]
}
```

**503 Service Unavailable:**
```json
{
  "timestamp": "2026-07-28T22:00:00Z",
  "status": 503,
  "error": "Serviço de Mensageria Indisponível",
  "message": "Fila de notificações temporariamente indisponível."
}
```

---

## Canais Suportados

| Canal | Tipo | Descrição |
|-------|------|-----------|
| **Email** | `Channel.Email(to, subject, body)` | Email tradicional com assunto e corpo HTML |
| **SMS** | `Channel.SMS(phone, message, senderId)` | Mensagens de texto com limite de 160 caracteres |
| **Push** | `Channel.Push(deviceToken, title, body, appId)` | Notificações push para apps mobile (APNS/FCM) |

### Estratégia de Seleção de Canal

O `ChannelSelector` (serviço de domínio) avalia 5 fatores:

1. **Preferências do Usuário** — Lista ordenada de canais preferidos (ex: Push > Email > SMS)
2. **Horário de Silêncio** — Ignora notificações não-críticas entre 22h e 7h
3. **Prioridade** — CRITICAL/HIGH ignora restrições de horário
4. **Taxa de Sucesso** — Histórico de entregas bem-sucedidas por canal e usuário
5. **Pontuação Ponderada** — Score = (base * 0.4) + (successRate * 0.4) + (aleatoriedade * 0.2)

---

## Padrões de Resiliência

### Circuit Breaker

- Transições: `CLOSED → OPEN` (50% falha em 10 chamadas) → `HALF_OPEN` (após 30s)
- Mínimo 5 chamadas antes da avaliação
- Circuit breakers **independentes** por provedor (Email, SMS, Push)
- Métricas expostas via `/actuator/circuitbreakers`

### Retry com Backoff

- Máximo: 3 tentativas (configurável por provedor)
- Intervalo: 500ms entre tentativas
- Exceções retryáveis: `ConnectException`, `SocketTimeoutException`, `IOException`
- Exceções não retryáveis: `IllegalArgumentException`, `RecordTooLargeException`

### Dead Letter Queue

- Tópico: `notification-events-dlq`
- Backoff: 1s inicial → ×2 → máx 30s → 2min totais
- Reconciliação periódica da DLQ para reprocessamento

---

## Estrutura do Projeto

```
src/main/java/com/smartnotification/
├── SmartNotificationApplication.java
├── domain/
│   ├── entity/
│   │   ├── Channel.java              # Sealed interface (Email/SMS/Push)
│   │   ├── Notification.java         # Core domain record
│   │   ├── NotificationStatus.java   # Sealed interface
│   │   ├── Priority.java             # Enum (LOW/MEDIUM/HIGH/CRITICAL)
│   │   └── UserPreference.java       # Preferências do usuário
│   └── service/
│       └── ChannelSelector.java      # Algoritmo de seleção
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
│       ├── SendNotificationService.java  # StructuredTaskScope
│       └── ProviderResult.java
└── infrastructure/
    ├── adapter/
    │   ├── kafka/                     # Config, Producer, Consumer, Serializer
    │   ├── persistence/               # JPA entities + adapters
    │   ├── provider/                  # Email, SMS, Push providers
    │   └── rest/                      # Controller, DTOs, ExceptionHandler
    └── config/
        ├── Resilience4jConfig.java
        └── VirtualThreadConfig.java
```

---

## Configuração

### Application Properties

Veja `.env.example` para todas as variáveis.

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

### Provedores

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

## Desenvolvimento

### Testes

```bash
# Todos os testes
mvn test

# Com cobertura
mvn verify

# Teste específico
mvn test -Dtest=SendNotificationServiceTest
```

### Qualidade

```bash
# Checkstyle
mvn checkstyle:check

# PMD
mvn pmd:check pmd:cpd-check

# Quality gate completo
mvn verify
```

### Migrações de Banco

```bash
# Aplicar migrações
mvn flyway:migrate

# Status
mvn flyway:info

# Reparar
mvn flyway:repair
```

---

## Monitoramento

| Endpoint | Descrição |
|----------|-----------|
| `/actuator/health` | Health check (DB, Kafka, CircuitBreaker) |
| `/actuator/circuitbreakers` | Estados dos circuit breakers |
| `/actuator/retries` | Configurações de retry |
| `/actuator/metrics` | Métricas Micrometer |
| `/actuator/prometheus` | Métricas no formato Prometheus |
| `/actuator/info` | Informações da aplicação |
| `/actuator/zipkin` | Tracing via OpenTelemetry + Zipkin |
| `/actuator/otlp` | Tracing via OpenTelemetry + Jaeger |

### Tracing Distribuído

O projeto utiliza OpenTelemetry com exportadores para Zipkin e Jaeger:

```yaml
management:
  tracing:
    sampling:
      probability: 1.0
```

| Ferramenta | Endpoint | Visualização |
|------------|----------|-------------|
| **Zipkin** | `http://localhost:9411` | Traces e spans |
| **Jaeger** | `http://localhost:16686` | Traces e dependências |

---

## Contribuição

1. Fork o projeto
2. Crie sua branch (`git checkout -b feature/nova-funcionalidade`)
3. Commit suas mudanças (`git commit -m 'Adiciona nova funcionalidade'`)
4. Push para a branch (`git push origin feature/nova-funcionalidade`)
5. Abra um Pull Request

---

## Licença

MIT License - veja [LICENSE](LICENSE) para detalhes.
