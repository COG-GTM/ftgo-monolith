# 0003. Decompose FTGO incrementally into four services behind an API gateway

- **Status:** Proposed
- **Date:** 2026-12-01
- **ARB ticket:** [AB-668](https://cog-gtm.atlassian.net/browse/AB-668) (under the [FTGO migration epic, AB-585](https://cog-gtm.atlassian.net/browse/AB-585))
- **Authors:** Devin (for Abhay Aggarwal)
- **Owning team:** TBD — owner to confirm before ARB
- **Related ADRs:** [0001 Sentry browser monitoring](0001-sentry-browser-monitoring-for-dashboard.md); proposed Java 21 / Spring Boot 3.5 ADR 0002 ([AB-561](https://cog-gtm.atlassian.net/browse/AB-561), not the `master` baseline)

## Context

FTGO runs as one `ftgo-application` deployment against the Flyway-managed `ftgo` MySQL schema. On `master` it uses Java 8, Spring Boot 2.0 and a MySQL 5.7 Compose image. `FtgoApplicationMain` loads the four service modules into one Spring context, and `DomainConfiguration` scans their shared `ftgo-domain` entities and repositories. These modules cannot release or scale independently. `OrderService` reads the restaurant repository, validates the consumer in-process and updates the courier plan within the order transaction. `Order.restaurant`, `Order.assignedCourier` and `Action.order` are cross-context JPA associations backed by foreign keys.

The [FTGO migration plan](https://devin-gtm.devinenterprise.com/attachments/98808998-029c-4c92-8381-ee0189067509/ftgo-migration-plan.md) calls for reviewing this decomposition in row 03, using the characterization tests from row 02 as the behavior baseline and gating rows 09–19 on ARB approval. This ADR revises the proposal from [PR #419](https://github.com/COG-GTM/ftgo-monolith/pull/419) for review independently of its implementation branch. The proposal targets a Java 21 / Boot 3.5-compatible service stack as in #419; its compatibility prerequisites must be verified before extracting deployables, not assumed to have landed here. No runtime change is part of this ADR.

**ARB_REQUIRED:** T1 (four service deployables and a gateway), T2 (four service-owned MySQL schemas and data migration), T4 (new cross-context REST contracts), T6 (gateway as ingress and new service network boundaries), T7 (Spring Cloud Gateway and its framework dependencies), T8 (shared `ftgo-service-runtime`). T3 is not triggered: no new SaaS or vendor. T5 has no proposed new cloud resource to assess in this ADR. T9 cannot be assessed until the cost estimate is available.

## Decision

We will extract Consumer, Restaurant, Courier and Order with a strangler migration. The API gateway defaults each context to the monolith and switches routes independently while preserving public paths, status codes and JSON shapes. Each service owns its MySQL schema, database credentials and Flyway history, and refers to other contexts by ID, not JPA associations. Callers use synchronous REST behind ports with in-process and remote adapters, so the monolith can keep serving Order while its dependencies move. Cut over Consumer → Restaurant → Courier → Order, with a single writer per context and a rehearsed data and routing rollback at each step.

## Alternatives considered

| Alternative | Trade-off and reason not chosen |
| --- | --- |
| Do nothing: keep the modular monolith | Lowest operational cost and no new network failure modes, but contexts remain coupled in release, scale and storage. Keep it as the migration starting point and fallback. |
| Big-bang rewrite | Removes legacy constraints sooner but requires replacing every route and data owner at once, making parity and rollback harder to prove. |
| Separate deployables sharing one schema | Avoids an initial data copy but leaves foreign keys and schema changes coupling releases and permits multiple writers. |
| Async-first with a message broker and outbox | Can reduce synchronous dependencies, but adds infrastructure and eventual-consistency semantics before current behavior is characterized. Revisit after extraction. |

## Architecture

```mermaid
C4Container
    title FTGO during incremental cutover
    Person(client, "Dashboard and API clients", "Existing public FTGO contract")
    System_Ext(sentry, "Sentry", "Existing browser monitoring; unchanged")
    System_Boundary(ftgo, "FTGO") {
        Container(gateway, "ftgo-api-gateway", "Spring Cloud Gateway", "Public route allowlist with per-context switch")
        Container(monolith, "ftgo-application", "Spring Boot", "Default backend, dashboard, Swagger and tracking")
        Container(consumer, "ftgo-consumer-service-main", "Spring Boot", "Consumer and order eligibility")
        Container(restaurant, "ftgo-restaurant-service-main", "Spring Boot", "Restaurant catalog and menus")
        Container(courier, "ftgo-courier-service-main", "Spring Boot", "Courier availability, location, plans and assignment")
        Container(order, "ftgo-order-service-main", "Spring Boot", "Order lifecycle")
        ContainerDb(mdb, "ftgo", "MySQL schema", "Legacy tables and API request log")
        ContainerDb(cdb, "ftgo_consumer", "MySQL schema", "Consumer data")
        ContainerDb(rdb, "ftgo_restaurant", "MySQL schema", "Restaurant catalog")
        ContainerDb(udb, "ftgo_courier", "MySQL schema", "Couriers and planned actions")
        ContainerDb(odb, "ftgo_order", "MySQL schema", "Orders and line items")
    }
    Rel(client, gateway, "Existing dashboard and API", "HTTP/JSON locally, legacy unauthenticated API")
    Rel(client, sentry, "Browser telemetry", "HTTPS, public DSN")
    Rel(gateway, monolith, "Default routes and dashboard, Swagger, tracking", "Private HTTP/JSON, no service auth in local demo")
    Rel(gateway, consumer, "Public consumer routes", "Private HTTP/JSON, no service auth in local demo")
    Rel(gateway, restaurant, "Public restaurant routes", "Private HTTP/JSON, no service auth in local demo")
    Rel(gateway, courier, "Public courier routes", "Private HTTP/JSON, no service auth in local demo")
    Rel(gateway, order, "Public order routes", "Private HTTP/JSON, no service auth in local demo")
    Rel(monolith, consumer, "Remote adapter after Consumer cutover", "Private HTTP/JSON, no service auth in local demo")
    Rel(monolith, restaurant, "Remote adapter after Restaurant cutover", "Private HTTP/JSON, no service auth in local demo")
    Rel(monolith, courier, "Remote adapter after Courier cutover", "Private HTTP/JSON, no service auth in local demo")
    Rel(order, consumer, "Validate order eligibility", "Private HTTP/JSON, no service auth in local demo")
    Rel(order, restaurant, "Read menu and restaurant details", "Private HTTP/JSON, no service auth in local demo")
    Rel(order, courier, "Assign or release a delivery", "Private HTTP/JSON, no service auth in local demo")
    Rel(monolith, mdb, "Read and write legacy data", "JDBC, monolith DB credentials")
    Rel(consumer, cdb, "Own data and migrations", "JDBC, Consumer DB credentials")
    Rel(restaurant, rdb, "Own data and migrations", "JDBC, Restaurant DB credentials")
    Rel(courier, udb, "Own data and migrations", "JDBC, Courier DB credentials")
    Rel(order, odb, "Own data and migrations", "JDBC, Order DB credentials")
```

The schemas share a MySQL server in the local topology; they do not share credentials or service-to-service queries. `ftgo-service-runtime` is a library, not another deployable: it supplies health, correlation IDs and compatible error/JSON handling. The gateway's `ftgo.routing.<context>=monolith|service` switch governs public routes; the monolith's `ftgo.integration.<context>=in-process|remote` switch governs calls from contexts still running there. Never send a write to the non-authoritative copy. Dashboard and Swagger assets, `/api/tracking/**` and the existing Sentry configuration stay on the monolith.

| Context | Tables owned after cutover | Boundary change |
| --- | --- | --- |
| Consumer | `consumers`, `hibernate_sequence` | Order validates eligibility through a Consumer port; initialize the target sequence beyond imported IDs. |
| Restaurant | `restaurants`, `restaurant_menu_items` | Order reads a menu through a Restaurant port and retains the order's restaurant name and pickup coordinates for the public read model and delivery scheduling. |
| Courier | `courier`, `courier_actions` | Assignment belongs to Courier; `Action.order` becomes `orderId` in the service schema. |
| Order | `orders`, `order_line_items` | Replace Restaurant and Courier associations with IDs in the service schema; consumer already uses an ID. |
| Monolith | `api_request_log` | Retain operational tracking for requests served by the monolith. The log does not represent all requests after cutover. |

Retain same-owner foreign keys and independent migration histories. Keep changes to the legacy schema backward-compatible; test copy and reverse-copy against its constraints, including when Courier is remote and Order still writes to `ftgo`. Explicitly exercise retries and reconciliation for a courier assignment that commits remotely but is not recorded by Order; a synchronous call is not a distributed transaction.

## Non-functional requirements

| Requirement | Target and evidence |
| --- | --- |
| Public behavior | Row 02 characterization tests and existing end-to-end tests must pass against the direct monolith, gateway in all-monolith mode, each mixed-mode cutover, and gateway in all-services mode. Verify dashboard, status and error semantics as well as success paths. |
| Availability SLO | TBD — owner to confirm before ARB. Measure availability and dependency failures for both serving paths. |
| Latency and peak load | TBD — owner to confirm before ARB. Compare measured p95 against the same monolith workload; budget gateway and bounded downstream call time separately. |
| RPO and RTO | TBD — owner to confirm before ARB. Cutover and rollback must prove no acknowledged writes disappear: quiesce writes, verify synchronization and record the full recovery duration, including reconciliation. |
| Scaling | Scale stateless services independently; the shared MySQL server remains a common capacity and failure limit. Establish database resource headroom before any hosted rollout. |

## Security & compliance

- **Data and residency:** No new data categories or destinations are proposed for the local demonstration. Names, addresses, coordinates and payment tokens already exist; do not treat them as public, or use live data for rehearsals. Confirm formal classification, retention, and any hosted residency requirements before deploying outside the demo.
- **Network and auth:** Preserve the existing public API behavior in the local demo. Keep backends on a private network; the gateway must not publish internal validation, courier assignment or management routes. Unauthenticated internal HTTP is a proposed local-demo limitation, not an approved exception or a hosted design. Require a reviewed TLS and service identity plan before hosted use.
- **Encryption and secrets:** Local MySQL volume encryption and enforced JDBC TLS are not guaranteed. Hosted encryption at rest/in transit and key ownership are unresolved. Scope DB users to their own schema, inject credentials through runtime configuration and exclude secrets from source, logs and artifacts.
- **Audit:** Propagate correlation IDs across gateway, services and database-migration runbooks. Preserve monolith API tracking in place; define gateway coverage, retention and redaction before relying on logs as a complete audit record.
- **Policy:** No new cloud resource or hosted region is selected here, so no specific infrastructure exception is requested. Reassess against approved infrastructure policy when hosting is proposed; no approval or policy waiver is assumed.

## Cost

**Monthly estimate:** TBD — owner to confirm before ARB. Estimate the extra gateway and service compute, database capacity and backup storage, CI matrix runs, and telemetry ingestion and retention. Local Compose reuses the MySQL server and open-source components, but is not evidence of zero incremental cost. Confirm hosting, utilization and pricing before deciding whether the $2,000/month threshold is triggered.

## Operations

- **Ownership and on-call:** TBD — owner to confirm before ARB. Assign owners for each context, gateway, MySQL, and the migration runbook.
- **Runbook and monitoring:** Runbook path: TBD — owner to confirm before ARB. The implementation must document health/readiness, gateway routing state, downstream errors/timeouts, latency, MySQL capacity and alerts. Record verification and rollback evidence per context.
- **Sequence and gates:** Use row 02's separately built behavior tests without waiting to draft row 03. Row 03 requires ARB approval before the work in rows 09–19 proceeds; merging this ADR also requires Abhay's approval. After prerequisites and approval, introduce routing and integration seams, validate the gateway with all routes on the monolith, then extract and cut over the three leaf contexts before Order. Validate each mixed state, then verify all-services parity and rehearse rollback before retiring any monolith capability.
- **Cutover and rollback:** Quiesce writes for the affected context (including indirect writes), drain in-flight requests, copy/reconcile rows, keys and sequences, verify parity and checksums, and switch routing and caller adapters together before reopening writes. To roll back, repeat the write freeze, reverse-copy and reconcile committed writes to the legacy schema, verify parity and switch both reads and writes back to the monolith. A routing flip alone is safe only before the service accepts writes. Rehearse reverse dependency order if rolling back multiple contexts.

## Policy exceptions requested

None.

## Consequences

- Contexts can be released and scaled independently without sharing write ownership; the monolith provides a staged fallback.
- Additional deployables, more network calls and temporarily duplicated data increase latency, failure modes and operating effort. A shared database host still limits failure isolation.
- Messaging/outbox, hosted traffic security, hosting and retirement of the legacy paths require separate decisions. The initial decomposition does not authorize those changes.

## Open questions

- Who owns and supports each new deployable and data store? What availability, p95 latency, peak load, RPO and RTO targets apply? TBD — owner to confirm before ARB.
- What topology, resource envelope, costs, data classification, retention, encryption and residency constraints apply outside local demos? TBD — owner to confirm before ARB.
- What contract for idempotency and reconciliation preserves order and courier behavior across partial failures? What legacy FK prerequisites must be met to run every mixed routing state without stale or dual writes?
- Which Java, Spring Cloud and MySQL versions will the extraction use once compatibility with the approved baseline is verified?
