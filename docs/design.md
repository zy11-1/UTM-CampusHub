# UTM CampusHub — Software Design Document (SDD)

> **Project:** Unified Campus Resource Scheduling & High-Concurrency Booking Platform  
> **Scope:** Phase 1 (Core Backend + Responsive Web MVP)  
> **Stack:** Java 21, Spring Boot 3.4, PostgreSQL 16, Redis 7, RabbitMQ 3, React 18 + TypeScript  

---

## 1. Problem Statement & Scope Boundaries

### 1.1 Campus Pain Points
Managing shared campus resources (sports courts, PSZ library discussion rooms, club equipment, and workshop seats) currently suffers from three operational bottlenecks:
1. **Fragmented Channels:** Bookings are scattered across legacy portals, Google Forms, and messaging groups with no unified availability view.
2. **Peak-Hour Contention:** Concurrent requests during fixed slot release windows cause race conditions, slow responses, or double bookings.
3. **High No-Show Waste:** Students reserve slots without attending or cancelling, leaving facilities idle while waitlisted students are blocked.

### 1.2 Phase 1 Scope Boundaries
To ensure high reliability and depth rather than shallow feature bloat, Phase 1 strictly locks scope to the core booking lifecycle:

| In-Scope (Phase 1) | Out-of-Scope (Deferred to Phase 2/3) |
| :--- | :--- |
| Dual-JWT authentication & RBAC (`STUDENT` / `CLUB_ADMIN`) | Native Flutter iOS/Android mobile client (API-ready) |
| Polymorphic resource publishing (`VENUE`, `EQUIPMENT`, `EVENT`) | Payment gateway integration for paid rentals |
| Atomic high-concurrency slot reservation (`Redis + Lua`) | Campus carpool matching & peer-to-peer chat |
| FIFO waitlist queue with automatic slot promotion | Multi-university tenant isolation |
| Dynamic QR check-in verification & credit score ledger | Grafana alerting webhooks |

---

## 2. Architectural Decisions & Trade-Offs

Before writing code, three key architectural trade-offs were evaluated:

1. **Modular Monolith vs. Microservices**
   * *Decision:* Build a **Modular Monolith** (`identity`, `resource`, `booking`, `credit`, `notification`) communicating via Spring Application Events.
   * *Trade-off:* Microservices introduce network latency, distributed tracing overhead, and operational complexity unnecessary for a single-team deployment. Strict package boundaries and event-driven decoupling give clean separation of concerns today while allowing any module to be extracted later.
2. **Web-First MVP with Stateless REST Contract vs. Mobile-First**
   * *Decision:* Deliver a responsive React + TypeScript Web portal first, backed by stateless `Bearer JWT` APIs and OpenAPI 3 specs.
   * *Trade-off:* Building native mobile apps early slows down API iteration. A responsive Web client validates all workflows immediately while keeping the backend 100% reusable for a future Flutter app.
3. **Redis Lua Atomic Scripts vs. Database Pessimistic Locking (`SELECT ... FOR UPDATE`)**
   * *Decision:* Pre-warm slot quotas in Redis and execute stock checks + decrements inside a single atomic Lua script, backed by PostgreSQL optimistic locking (`@Version`) and `CHECK (available_quota >= 0)`.
   * *Trade-off:* Pessimistic row locks serialize database connections under burst traffic and risk lock-wait timeouts. Offloading hot-path contention to Redis keeps database transactions short and fast.

---

## 3. System Architecture & Module Responsibilities

```mermaid
flowchart TB
    Client["Responsive Web Portal\n(Future Flutter Mobile Client)"]

    subgraph Backend["Spring Boot 3.4 Modular Monolith (Java 21 Virtual Threads)"]
        Idem["@Idempotent AOP Aspect\n(X-Idempotency-Key)"]
        Chain["BookingRuleChain\n(Credit & Quota Validators)"]
        Identity["identity\nDual-JWT + Redis Blacklist"]
        Resource["resource\nJSONB Metadata + Stock Pre-warm"]
        Booking["booking\nLua Deduction + FIFO Waitlist"]
        Credit["credit\nEvent-Driven Reputation Ledger"]
        Notify["notification\nTransactional Outbox Relay"]
    end

    PG[("PostgreSQL 16\nFlyway + Optimistic Lock")]
    Redis[("Redis 7\nAtomic Lua + Idem Locks")]
    MQ[("RabbitMQ 3 / WebSocket\nAsync Dispatch")]

    Client -->|"HTTPS + Bearer JWT"| Idem
    Idem --> Chain
    Chain --> Booking
    Identity --- PG
    Resource --- PG
    Booking -->|"Atomic Check & Decr"| Redis
    Booking -->|"ACID Persist + Outbox"| PG
    Booking -.->|"Domain Events"| Credit
    Notify -->|"Poll PENDING Events"| PG
    Notify --> MQ
```

* **`identity`:** Handles registration, login, short-lived Access Tokens (30m), Refresh Token rotation (7d), and Redis-backed logout blacklisting.
* **`resource`:** Manages schedulable campus resources (`resources`) and time-slot inventories (`slot_inventories`), syncing stock counters into Redis on creation/restock.
* **`booking`:** Orchestrates rule validation, Redis Lua stock deduction, ACID booking persistence, QR token generation, and FIFO waitlist promotion.
* **`credit`:** Listens to check-in and no-show domain events to maintain an immutable audit trail (`credit_logs`) and update user reputation scores.
* **`notification`:** Implements the Transactional Outbox pattern to reliably relay booking confirmations and waitlist promotions to WebSocket and email channels.

---

## 4. Database Design (ERD)

Managed via **Flyway** (`V1__init_schema.sql`) on **PostgreSQL 16**:

```mermaid
erDiagram
    USERS ||--o{ BOOKINGS : "places"
    USERS ||--o{ WAITLIST_ENTRIES : "queues in"
    USERS ||--o{ CREDIT_LOGS : "accumulates"
    RESOURCES ||--o{ SLOT_INVENTORIES : "schedules"
    RESOURCES ||--o{ BOOKINGS : "reserved via"
    SLOT_INVENTORIES ||--o{ BOOKINGS : "allocates"
    SLOT_INVENTORIES ||--o{ WAITLIST_ENTRIES : "queues for"
    BOOKINGS ||--o| CREDIT_LOGS : "triggers"

    USERS {
        bigint id PK
        varchar matric_no UK
        varchar email UK
        varchar full_name
        varchar password_hash
        varchar role "STUDENT | CLUB_ADMIN | SUPER_ADMIN"
        bigint club_id
        int credit_score "Default 100 (0-100)"
        varchar status
    }

    RESOURCES {
        bigint id PK
        bigint club_id
        varchar resource_type "VENUE | EQUIPMENT | EVENT"
        varchar title
        varchar location
        int max_per_user
        int min_credit
        jsonb attributes "Polymorphic metadata"
        varchar status
    }

    SLOT_INVENTORIES {
        bigint id PK
        bigint resource_id FK
        date slot_date
        time start_time
        time end_time
        int total_quota
        int available_quota "CHECK (available_quota >= 0)"
        int version "Optimistic lock"
    }

    BOOKINGS {
        bigint id PK
        varchar booking_no UK
        bigint user_id FK
        bigint resource_id FK
        bigint slot_id FK
        varchar idempotency_key UK
        varchar status "CONFIRMED | CHECKED_IN | CANCELLED | NO_SHOW"
        varchar qr_token UK
        timestamptz checked_in_at
    }

    WAITLIST_ENTRIES {
        bigint id PK
        bigint user_id FK
        bigint slot_id FK
        varchar status "WAITING | PROMOTED | CANCELLED"
        timestamptz created_at
    }

    CREDIT_LOGS {
        bigint id PK
        bigint user_id FK
        bigint booking_id FK
        int delta
        int balance_after
        varchar reason
    }

    OUTBOX_EVENTS {
        bigint id PK
        varchar aggregate_type
        varchar aggregate_id
        varchar event_type
        jsonb payload
        varchar status "PENDING | SENT | FAILED"
        int retry_count
    }
```

### Schema Highlights
* **Dual Identifiers:** Internal foreign keys use sequential `BIGINT` to prevent B+ tree index fragmentation, while public APIs expose non-enumerable `booking_no` and `qr_token` values.
* **Extensible `JSONB` Attributes:** Resource-specific metadata (e.g., indoor court surface, equipment deposit, merit points) lives in `resources.attributes` with a `GIN` index, avoiding schema migrations when adding new resource categories.
* **Database Invariants:** `CHECK (available_quota >= 0)` and conditional updates (`WHERE available_quota > 0`) guarantee zero negative stock even under cache-miss fallback.

---

## 5. Core Workflows & State Machine

### 5.1 Booking & FIFO Waitlist Flow
1. **Validation Chain:** `BookingRuleChain` sequentially runs `CreditScoreRuleValidator` (`credit >= minCredit`) and `UserQuotaRuleValidator` (`activeBookings < maxPerUser`).
2. **Atomic Deduction:** `deduct_stock.lua` checks `campushub:stock:{slotId} > 0` and per-user counts in `campushub:user_booked:{slotId}` inside a single Redis command.
3. **Waitlist Enrollment:** If `availableQuota == 0`, students join `waitlist_entries` (`WAITING`). When a student cancels or an admin releases quota (`+1 Release`), `QuotaReleasedEvent` triggers FIFO lookup (`ORDER BY created_at ASC LIMIT 1`) and automatically promotes the earliest student to a `CONFIRMED` booking.

### 5.2 Booking Lifecycle State Machine

```mermaid
stateDiagram-v2
    [*] --> CONFIRMED : Slot Reserved / Waitlist Promoted
    CONFIRMED --> CHECKED_IN : Admin Verifies QR Token (+2 Credit)
    CONFIRMED --> CANCELLED : Student Cancels (+1 Quota Released)
    CONFIRMED --> NO_SHOW : Admin Flags No-Show (-15 Credit)
    CHECKED_IN --> [*]
    CANCELLED --> [*]
    NO_SHOW --> [*]
```

---

## 6. Concurrency, Idempotency & Reliability

### 6.1 Preventing Overselling (`Redis + Lua` + Compensation)
* **Atomic Script (`deduct_stock.lua`):** Returns `1` (success), `-1` (`STOCK_DEPLETED`), or `-2` (`USER_LIMIT_EXCEEDED`).
* **Failure Compensation:** If the subsequent PostgreSQL transaction fails, a `catch` block immediately restores Redis counters (`INCR` stock and `HINCRBY -1` user count) to prevent cache drift.

### 6.2 Multi-Layer Idempotency
* **AOP Edge Lock (`@Idempotent`):** Intercepts `X-Idempotency-Key` headers via `SET campushub:idem:{key} LOCKED NX EX 15`, rejecting concurrent double-clicks with `HTTP 409`.
* **Database Uniqueness:** `bookings.idempotency_key` carries a `UNIQUE` constraint so retried requests safely return the already-committed booking.

### 6.3 Transactional Outbox Sequence
Writing `outbox_events` inside the same local ACID transaction as `bookings` eliminates dual-write inconsistencies between PostgreSQL and downstream notification channels:

```mermaid
sequenceDiagram
    participant Client
    participant BookingService
    participant PostgreSQL
    participant OutboxScheduler
    participant Channels as WebSocket / Email

    Client->>BookingService: POST /api/v1/bookings (X-Idempotency-Key)
    BookingService->>PostgreSQL: BEGIN TX
    BookingService->>PostgreSQL: UPDATE slot_inventories SET available_quota = available_quota - 1
    BookingService->>PostgreSQL: INSERT INTO bookings & outbox_events (PENDING)
    BookingService->>PostgreSQL: COMMIT TX
    BookingService-->>Client: 200 OK (BookingResponse + qrToken)

    loop Every 3s
        OutboxScheduler->>PostgreSQL: Fetch PENDING outbox_events
        OutboxScheduler->>Channels: Dispatch notification payload
        OutboxScheduler->>PostgreSQL: Mark event SENT
    end
```

---

## 7. API Contract & Error Code Conventions

All endpoints under `/api/v1` return a unified `ApiResponse<T>` envelope (`code`, `message`, `data`, `timestamp`, `traceId`). Interactive documentation is served at `/swagger-ui.html`.

### Business Error Codes
* `4001` (`STOCK_DEPLETED`): Slot quota is `0`; client prompts user to join waitlist.
* `4002` (`USER_LIMIT_EXCEEDED`): User reached `maxPerUser` cap for this slot.
* `4003` (`CREDIT_SCORE_LOW`): User credit score is below `resource.minCredit`.
* `4004` (`INVALID_BOOKING_STATE`): Invalid state transition (e.g., cancelling after check-in).
* `4005` (`ALREADY_IN_WAITLIST`): User is already queued for this slot.

### Key Endpoints
* **Auth:** `POST /api/v1/auth/login`, `/register`, `/refresh`, `/logout`, `GET /me`
* **Resources:** `GET /api/v1/resources`, `POST /api/v1/resources` *(Admin)*, `POST /api/v1/resources/slots/{slotId}/restock` *(Admin)*
* **Bookings:** `POST /api/v1/bookings`, `POST /waitlist`, `GET /my`, `POST /{id}/cancel`, `POST /check-in/{qrToken}` *(Admin)*, `POST /{id}/no-show` *(Admin)*
* **Credits:** `GET /api/v1/credits/my`

---

## 8. Verification & Testing Plan

1. **Unit Tests:** Verify `BookingRuleChain` validators, JWT token parsing/expiration, and state transitions.
2. **Concurrency Integration Tests (Testcontainers):** Spin up real PostgreSQL 16 and Redis 7 Docker containers and fire 100 concurrent threads against a slot with `total_quota = 5`, asserting `confirmedBookings == 5` and `availableQuota == 0`.
3. **Load Benchmark (Apache JMeter):** Simulate 500 concurrent users during a peak release window to record throughput (RPS), P95/P99 latency, and zero overselling proof.