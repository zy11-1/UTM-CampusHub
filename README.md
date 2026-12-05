# UTM CampusHub

A unified campus resource booking and scheduling platform built with **Spring Boot 3 (Java 21)**, **PostgreSQL**, **Redis**, and **React + TypeScript**.

> 📌 Project is currently in planning phase. Development guides, environment setup, migration scripts and deployment instructions will be added after implementation.

---

## 1. Background & Problem Analysis

During peak semester weeks at university (such as UTM), managing shared campus resources faces three recurring friction points:

1. **Fragmented Booking Channels:** Sports courts, library (PSZ) discussion rooms, club equipment, and workshop seats are scattered across separate portals, Google Forms, and WhatsApp/Telegram groups.
2. **Peak-Hour Contention & Double Booking:** When popular slots open at fixed hours, concurrent requests often cause slow responses or conflicting reservations.
3. **High No-Show Rates & Wasted Slots:** Students reserve slots in advance and fail to show up without cancelling, leaving resources idle while other students are locked out.

---

## 2. Design Thinking & Product Strategy

Before writing code, I defined three architectural principles to keep the project practical yet extensible:

* **Web-First MVP, Mobile-App Ready:** Instead of building native iOS/Android apps from day one, the backend exposes stateless RESTful APIs (with Bearer JWT rotation and OpenAPI docs). This allows a responsive Web portal to validate all workflows first, while keeping the backend 100% reusable for a future Flutter mobile client.
* **Generic Resource Abstraction:** Rather than creating separate database tables for venues, cameras, and event tickets, everything is modeled as a schedulable **`Resource`** with **`SlotInventory`** and flexible `JSONB` attributes. Adding new campus services (e.g., carpooling or lab gear rental) requires minimal schema changes.
* **Self-Regulating Fairness (Waitlist + Credit Score):** Cancelled or newly released slots automatically promote the earliest student in a FIFO waitlist, while a reputation ledger penalizes no-shows (`-15` pts) and rewards on-time QR check-ins (`+2` pts).

---

## 3. Product Features & Iteration Plan

### Phase 1: Core Backend & Responsive Web Portal (Current)
* **Student Portal:**
  * Filter and browse campus venues, equipment, and events with live quota counts.
  * Instant slot booking with duplicate-submission protection on unstable networks.
  * One-click FIFO waitlist enrollment with automatic promotion when spots open.
  * Dynamic QR pass generation and personal credit score audit history.
* **Club & Facility Admin Console:**
  * Publish new resources with custom attributes and automatic cache warm-up.
  * Release extra slot capacity on the fly (automatically triggering waitlist promotions).
  * On-site QR token check-in verification and no-show flagging.

### Phase 2: Stress Testing & Observability (Next)
* JMeter 500-concurrent-user load test benchmark to verify zero overselling and measure P99 latency.
* Integration test suite using Testcontainers (real PostgreSQL & Redis instances).
* Metrics visualization with Prometheus and Grafana.

### Phase 3: Cross-Platform Mobile App & Ecosystem Expansion (Planned)
* Flutter mobile app (Android/iOS) consuming the existing `/api/v1` endpoints.
* Push notifications for waitlist auto-promotions and check-in reminders.
* New pluggable modules: **Campus Carpool** and **Student Club Gear Loan**.

---

## 4. Architecture & Technical Implementation

Instead of premature microservices, the backend is structured as a **Modular Monolith** (`identity`, `resource`, `booking`, `credit`, `notification`) where modules communicate via domain events rather than tight cross-table dependencies.

```text
[ React Web Portal / Future Flutter App ]
                   │
                   ▼  (HTTPS + Bearer JWT + X-Idempotency-Key)
┌──────────────────────────────────────────────────────────┐
│              Spring Boot 3.4 (Java 21)                   │
│                                                          │
│  1. @Idempotent AOP Guard ──► Prevents duplicate clicks  │
│  2. BookingRuleChain      ──► Checks credit & user quota │
│  3. Redis Lua Script      ──► Atomic stock decrement     │
│  4. PostgreSQL + Outbox   ──► ACID booking + async event │
└──────────────────────────────────────────────────────────┘
