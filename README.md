# UTM CampusHub

A unified campus resource booking and scheduling platform built with **Spring Boot 3.4 (Java 21)**, **PostgreSQL 16**, **Redis 7**, **RabbitMQ**, and **React 18 + TypeScript**.

> ✅ **Status:** Phase 1 core full-stack MVP is implemented and runnable locally, including authentication & self-registration, trilingual UI (**EN / BM / ZH**), atomic booking with Redis Lua, post-commit FIFO waitlist auto-promotion, credit score tracking, and unit test coverage.

---

## 1. Background & Problem Analysis

During peak semester weeks at university (such as UTM), managing shared campus resources faces three recurring friction points:

1. **Fragmented Booking Channels:** Sports courts, library (PSZ) discussion rooms, club equipment, and workshop seats are scattered across separate portals, Google Forms, and WhatsApp/Telegram groups.
2. **Peak-Hour Contention & Double Booking:** When popular slots open at fixed hours, concurrent requests often cause slow responses or conflicting reservations.
3. **High No-Show Rates & Wasted Slots:** Students reserve slots in advance and fail to show up without cancelling, leaving resources idle while other students are locked out.

---

## 2. Design Thinking & Product Strategy

* **Web-First MVP, Mobile-App Ready:** Stateless RESTful APIs (`/api/v1`) with Bearer JWT rotation and OpenAPI/Swagger documentation power the responsive Web portal while remaining directly reusable for a future Flutter mobile client.
* **Generic Resource Abstraction:** Venues, equipment, and events share a unified **`Resource`** + **`SlotInventory`** schema with flexible `JSONB` attributes (GIN-indexed), so adding new campus services requires minimal schema changes.
* **Self-Regulating Fairness (Waitlist + Credit Score):** Cancelled or newly restocked slots automatically promote the earliest student in a FIFO waitlist after transaction commit, while a credit ledger penalizes no-shows (`-15` pts) and rewards on-time QR check-ins (`+2` pts).

---

## 3. Product Features & Iteration Plan

### Phase 1: Core Backend & Responsive Web Portal (Implemented)
* **Authentication & Identity:**
  * JWT access/refresh token authentication with logout support.
  * UTM student self-registration (`POST /api/v1/auth/register`).
  * Role-based access control (`STUDENT`, `CLUB_ADMIN`, `SUPER_ADMIN`).
* **Student Portal:**
  * Trilingual UI switcher (**English / Bahasa Melayu / 中文**) persisted in `localStorage`.
  * Filter resources by category (`VENUE`, `EQUIPMENT`, `EVENT`) and live title/location search with live quota counts.
  * Instant slot booking protected by `@Idempotent` (scoped per HTTP method & URI) and `X-Idempotency-Key`.
  * One-click FIFO waitlist enrollment with automatic promotion when slots open.
  * Dynamic QR pass display, booking cancellation (with duplicate-click guard), and personal credit score audit history.
* **Club & Facility Admin Console:**
  * Publish new resources with custom attributes, time-range validation, and Redis cache warm-up.
  * Restock slot capacity on the fly (automatically triggering waitlist promotions).
  * On-site QR token check-in verification (`+2` pts) and no-show flagging (`-15` pts).

### Phase 2: Stress Testing & Observability (Planned)
* JMeter 500-concurrent-user load test benchmark to verify zero overselling and measure P99 latency.
* Integration test suite using Testcontainers (real PostgreSQL & Redis instances).
* Dashboards on top of the already-exposed Prometheus metrics endpoint (`/actuator/prometheus`) with Grafana.

### Phase 3: Cross-Platform Mobile App & Ecosystem Expansion (Planned)
* Flutter mobile app (Android/iOS) consuming the existing `/api/v1` endpoints.
* Push notifications for waitlist auto-promotions and check-in reminders.
* New pluggable modules: **Campus Carpool** and **Student Club Gear Loan**.

---

## 4. Architecture & Technical Implementation

The backend is structured as a **Modular Monolith** (`identity`, `resource`, `booking`, `credit`, `notification`) with Java 21 Virtual Threads enabled and Spring application events / transactional outbox decoupling cross-module side effects.

```text
[ React Web Portal (EN/BM/ZH) / Future Flutter App ]
                   │
                   ▼  (HTTP + Bearer JWT + X-Idempotency-Key)
┌──────────────────────────────────────────────────────────────┐
│                  Spring Boot 3.4.1 (Java 21)                 │
│                                                              │
│  1. @Idempotent AOP Guard     ──► Prevents duplicate clicks  │
│  2. BookingRuleChain          ──► Checks credit & user quota │
│  3. Redis Lua Script          ──► Atomic stock decrement     │
│  4. PostgreSQL + Flyway       ──► ACID booking & migrations  │
│  5. AFTER_COMMIT Listeners    ──► FIFO waitlist auto-promote │
│                                   & Redis quota sync         │
│  6. Outbox + WebSocket/Log    ──► Async notifications        │
└──────────────────────────────────────────────────────────────┘
```

### Reliability & Performance Highlights
* **Atomic Conditional State Transitions:** `cancelIfConfirmed`, `checkInIfConfirmed`, and `markNoShowIfConfirmed` prevent double cancel/check-in/no-show races and duplicate credit score changes.
* **Post-Commit Waitlist Promotion:** `WaitlistPromotionService` runs via `@TransactionalEventListener(AFTER_COMMIT)` so promoted bookings and Redis quota sync only happen after the triggering transaction commits.
* **N+1 Query Elimination:** Batch-loading via `findByResourceIdIn...` and `findAllById` removes N+1 queries across resource listings, booking listings, and waitlist listings.
* **Safe Rollback Compensation:** Redis user-booked counters are cleanly decremented on booking rollback to avoid leaving stale zero-count hash entries.

### Tech Stack
| Layer | Technologies |
| --- | --- |
| Backend | Java 21 (Virtual Threads), Spring Boot 3.4.1, Spring Security (JJWT 0.12.6), Spring Data JPA, Flyway, Spring AOP, WebSocket, Springdoc OpenAPI 2.7, Actuator + Micrometer Prometheus |
| Data & Messaging | PostgreSQL 16 (with `JSONB` & GIN index), Redis 7 (Lua scripts, idempotency, stock counters), RabbitMQ 3.13 |
| Frontend | React 18, TypeScript, Vite 6, Tailwind CSS 3, Axios, Lucide React |
| Containerization | Docker Compose (infra), multi-stage backend `Dockerfile` (Eclipse Temurin 21, ZGC) |

---

## 5. Project Structure

```text
utm-campushub-fullstack/
├── docker-compose.yml              # PostgreSQL 16, Redis 7, RabbitMQ 3.13
├── docs/
│   └── design.md                   # Detailed architecture & design notes
├── utm-campushub-backend/          # Spring Boot 3.4.1 (Java 21, Maven)
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/utm/campushub/
│       │   ├── booking/            # Bookings, rule chain, FIFO waitlist promotion
│       │   ├── common/             # @Idempotent AOP, API response, config, seed data
│       │   ├── credit/             # Credit score ledger & event listener
│       │   ├── identity/           # JWT auth, registration, users, security config
│       │   ├── notification/       # Outbox relay, WebSocket & email-log channels
│       │   └── resource/           # Generic resources & slot inventories
│       ├── main/resources/
│       │   ├── application.yml
│       │   ├── db/migration/       # V1__init_schema.sql (Flyway)
│       │   └── lua/                # deduct_stock.lua
│       └── test/java/              # Unit & consistency tests
└── utm-campushub-web/              # React 18 + TypeScript + Vite 6
    ├── package.json
    └── src/
        ├── api/                    # Axios client & API service wrappers
        ├── components/             # Shared UI (Navbar)
        ├── context/                # AuthContext
        ├── i18n/                   # LanguageContext & EN/BM/ZH translations
        ├── pages/                  # LoginPage, StudentPortalPage, AdminDashboardPage
        └── types/                  # Shared API TypeScript types
```

---

## 6. Getting Started (Local Development)

### Prerequisites
* **Docker & Docker Compose**
* **Java 21** and **Maven 3.9+**
* **Node.js 18+** and **npm**

### 1. Start Infrastructure Services
From the repository root, start PostgreSQL, Redis, and RabbitMQ:

```bash
docker compose up -d
```

| Service | Address | Credentials |
| --- | --- | --- |
| PostgreSQL 16 | `localhost:5432` (db: `campushub`) | `utm_admin` / `utm_secret_password` |
| Redis 7 | `localhost:6379` | — |
| RabbitMQ 3.13 | `localhost:5672` (UI: `http://localhost:15672`) | `utm_admin` / `utm_secret_password` |

### 2. Run the Backend
Flyway automatically applies `V1__init_schema.sql`, and `DataInitializer` seeds default users, resources, and Redis stock counters on first startup:

```bash
cd utm-campushub-backend
mvn spring-boot:run
```

* API Base URL: `http://localhost:8080/api/v1`
* Swagger UI: `http://localhost:8080/swagger-ui.html`
* Health Check: `http://localhost:8080/actuator/health`
* Prometheus Metrics: `http://localhost:8080/actuator/prometheus`

### 3. Run the Web Frontend

```bash
cd utm-campushub-web
npm install
npm run dev
```

Open `http://localhost:5173` in your browser.

### Demo Accounts (Seeded on First Run)
| Role | Matric No | Email | Password |
| --- | --- | --- | --- |
| `STUDENT` | `A21EC0001` | `a21ec0001@graduate.utm.my` | `password123` |
| `CLUB_ADMIN` | `ADM001` | `sports.admin@utm.my` | `password123` |

---

## 7. API Overview

| Group | Method | Endpoint | Access |
| --- | --- | --- | --- |
| Auth | `POST` | `/api/v1/auth/login` | Public |
| Auth | `POST` | `/api/v1/auth/register` | Public |
| Auth | `POST` | `/api/v1/auth/refresh` | Public |
| Auth | `POST` | `/api/v1/auth/logout` | Authenticated |
| Auth | `GET` | `/api/v1/auth/me` | Authenticated |
| Resources | `GET` | `/api/v1/resources?type=` | Public |
| Resources | `POST` | `/api/v1/resources` | `CLUB_ADMIN` / `SUPER_ADMIN` |
| Resources | `POST` | `/api/v1/resources/slots/{slotId}/restock?delta=` | `CLUB_ADMIN` / `SUPER_ADMIN` |
| Bookings | `POST` | `/api/v1/bookings` (`X-Idempotency-Key` optional) | Authenticated |
| Bookings | `POST` | `/api/v1/bookings/waitlist` | Authenticated |
| Bookings | `GET` | `/api/v1/bookings/my` | Authenticated |
| Bookings | `GET` | `/api/v1/bookings/waitlist/my` | Authenticated |
| Bookings | `GET` | `/api/v1/bookings/all` | `CLUB_ADMIN` / `SUPER_ADMIN` |
| Bookings | `POST` | `/api/v1/bookings/{bookingId}/cancel` | Authenticated |
| Bookings | `POST` | `/api/v1/bookings/check-in/{qrToken}` | `CLUB_ADMIN` / `SUPER_ADMIN` |
| Bookings | `POST` | `/api/v1/bookings/{bookingId}/no-show` | `CLUB_ADMIN` / `SUPER_ADMIN` |
| Credits | `GET` | `/api/v1/credits/my` | Authenticated |

---

## 8. Testing & Build

```bash
# Backend unit & consistency tests
cd utm-campushub-backend
mvn test

# Frontend TypeScript check & production build
cd utm-campushub-web
npm run build
```

Current backend test suites include:
* `BookingAndResourceOptimizationTest` — resource/booking N+1 batching and validation checks.
* `WaitlistAndQuotaConsistencyTest` — waitlist promotion, quota sync, and concurrency/consistency checks.
* `CampusHubApplicationTests` — Spring context smoke test.

### Build Backend Docker Image
```bash
docker build -t utm-campushub-backend ./utm-campushub-backend
```
