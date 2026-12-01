# 0003. Decompose FTGO incrementally into four services behind an API gateway

- **Status:** Proposed
- **Date:** 2026-12-01
- **ARB ticket:** [AB-668](https://cog-gtm.atlassian.net/browse/AB-668) (under the [FTGO migration epic, AB-585](https://cog-gtm.atlassian.net/browse/AB-585))
- **Authors:** Devin (for Abhay Aggarwal)
- **Owning team:** TBD — owner to confirm before ARB
- **Related ADRs:** [0001 Sentry browser monitoring](0001-sentry-browser-monitoring-for-dashboard.md); proposed Java 21 / Spring Boot 3.5 ADR 0002 ([AB-561](https://cog-gtm.atlassian.net/browse/AB-561), not the `master` baseline)

## Context

FTGO runs as one `ftgo-application` deployment against the Flyway-managed `ftgo` MySQL schema. On `master` it uses Java 8, Spring Boot 2.0 and a MySQL 5.7 Compose image. `FtgoApplicationMain` loads the four service modules into one Spring context, and `DomainConfiguration` scans their shared `ftgo-domain` entities and repositories. These modules cannot release or scale independently. `OrderService` reads the restaurant repository, validates the consumer in-process and updates the courier plan within the order transaction. `Order.restaurant`, `Order.assignedCourier` and `Action.order` are cross-context JPA associations backed by foreign keys.

This ADR is row 03 of the [FTGO migration plan](https://devin-gtm.devinenterprise.com/attachments/3e75eae1-46da-49ca-a4d8-025957bc2ad0/ftgo-migration-plan.md). It revises the proposal from [PR #419](https://github.com/COG-GTM/ftgo-monolith/pull/419) for review independently of its implementation branch. Use the current `master` stack for internal slices unless the separately reviewed [Java 21 / Spring Boot 3.5 upgrade (#408)](https://github.com/COG-GTM/ftgo-monolith/pull/408) lands; if it does, verify parity on the new baseline. Confirm a supported deployable stack at the architecture gate rather than importing the upgrade with an extraction branch. No runtime change is part of this ADR.

**ARB_REQUIRED:** T1 (four service deployables and a gateway), T2 (four service-owned MySQL schemas and data migration), T4 (new cross-context REST contracts), T6 (gateway ingress, private service endpoints and identities). T7 applies if Spring Cloud Gateway is selected; T8 applies if a shared `ftgo-service-runtime` is extracted. No new vendor (T3), cloud resource (T5) or recurring spend (T9) is proposed in this scope; validate at implementation triage once stack, topology and costs are known.

## Decision

We will extract Consumer, Restaurant, Courier and Order with a strangler migration. The monolith remains the only default runtime; an opt-in gateway profile routes each context to the monolith until separately authorized switches preserve public paths, status codes and JSON shapes. Each service owns its MySQL schema, database credentials and Flyway history, and refers to other contexts by ID, not JPA associations. Callers use synchronous REST behind ports with in-process and remote adapters, so the monolith can keep serving Order while its dependencies move. Cut over Consumer → Restaurant → Courier → Order, with a single writer per context and a rehearsed data and routing rollback at each step.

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
        Container(gateway, "ftgo-api-gateway", "Spring Cloud Gateway candidate", "Opt-in profile; public route allowlist with per-context switch")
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
    Rel(client, gateway, "Existing dashboard and API", "HTTP/JSON locally, caller authorization or ARB-approved demo exception")
    Rel(client, sentry, "Browser telemetry", "HTTPS, public DSN")
    Rel(gateway, monolith, "Default routes and dashboard, Swagger, tracking", "Private HTTP/JSON, scoped service identity")
    Rel(gateway, consumer, "Public consumer routes", "Private HTTP/JSON, scoped service identity")
    Rel(gateway, restaurant, "Public restaurant routes", "Private HTTP/JSON, scoped service identity")
    Rel(gateway, courier, "Public courier routes", "Private HTTP/JSON, scoped service identity")
    Rel(gateway, order, "Public order routes", "Private HTTP/JSON, scoped service identity")
    Rel(monolith, consumer, "Remote adapter after Consumer cutover", "Private HTTP/JSON, scoped service identity")
    Rel(monolith, restaurant, "Remote adapter after Restaurant cutover", "Private HTTP/JSON, scoped service identity")
    Rel(monolith, courier, "Assign deliveries and reconcile order actions after Courier cutover", "Private HTTP/JSON, scoped service identity")
    Rel(order, consumer, "Validate order eligibility", "Private HTTP/JSON, scoped service identity")
    Rel(order, restaurant, "Read menu and restaurant details", "Private HTTP/JSON, scoped service identity")
    Rel(order, courier, "Assign or release deliveries and reconcile order actions", "Private HTTP/JSON, scoped service identity")
    Rel(monolith, mdb, "Read and write legacy data", "JDBC, monolith DB credentials")
    Rel(consumer, cdb, "Own data and migrations", "JDBC, Consumer DB credentials")
    Rel(restaurant, rdb, "Own data and migrations", "JDBC, Restaurant DB credentials")
    Rel(courier, udb, "Own data and migrations", "JDBC, Courier DB credentials")
    Rel(order, odb, "Own data and migrations", "JDBC, Order DB credentials")
```

The schemas share a MySQL server in the proposed local topology; they do not share credentials or service-to-service queries. Health, correlation IDs and compatible error/JSON handling may use a shared `ftgo-service-runtime` library, not another deployable. The gateway's `ftgo.routing.<context>=monolith|service` switch governs public routes; the monolith's `ftgo.integration.<context>=in-process|remote` switch governs calls from contexts still running there. Selectors must reject inconsistent routing and integration states. Never write to two stores for the same context. Dashboard and Swagger assets, `/api/tracking/**` and `/config/sentry` stay on the monolith.

The gateway owns the published public API specification for the opt-in topology and must serve it at the existing public spec URL. Keep it aligned with the public contract and independent of which handlers the monolith still registers; verify route coverage before retiring each fallback. The direct monolith retains its existing Swagger behavior.

| Context | Tables owned after cutover | Boundary change |
| --- | --- | --- |
| Consumer | `consumers`, `hibernate_sequence` | Order validates eligibility through a Consumer port; initialize the target sequence beyond imported IDs. |
| Restaurant | `restaurants`, `restaurant_menu_items` | Order reads a menu through a Restaurant port and retains the order's restaurant name and pickup coordinates for the public read model and delivery scheduling. |
| Courier | `courier`, `courier_actions` | Courier owns assignment and reads of per-order actions; `Action.order` becomes `orderId` in the service schema. |
| Order | `orders`, `order_line_items` | Replace Restaurant and Courier associations with IDs in the service schema; consumer already uses an ID. |
| Monolith | `api_request_log` | Retain operational tracking for requests served by the monolith. The log does not represent all requests after cutover. |

Retain same-owner foreign keys and independent migration histories. Keep the legacy cross-owner foreign keys during local refactors. At Restaurant and Courier cutovers, version the replacement of live cross-owner constraints once readers use IDs/ports and the rollback bridge is ready. Do not keep a foreign key on a live writer if the referenced IDs can exist only in a remote schema. Verify newly issued IDs, including Courier and Restaurant IDs used by monolith Order, and reconcile IDs and references on reverse-copy.

Order reads delivery actions through a Courier action-read port keyed by assigned courier ID and order ID. Its local adapter preserves `Courier.actionsForDelivery` before Courier cutover. From row 16, both monolith Order and standalone Order serve order responses from a read-only projection in Order's active store, with Courier as the source of truth. Seed and verify the projection at cutover; update it idempotently with acknowledged assignment or release results through row 14's durable workflow. Use Courier's private action-read API for backfill and bounded reconciliation, not on the order history request path. Do not query legacy Courier tables or expose the private read at the gateway.

Order history reads its projection set-wise with no per-order HTTP calls. A Courier outage does not block history with verified projections. For an affected order whose projection is missing or known inconsistent, map the read to the approved dependency error behavior and reconcile asynchronously with bounded retries; never substitute an empty list or guessed ETA. Every response assembled by `OrderController.makeGetOrderResponse` preserves `courierActions` and derives `estimatedDeliveryTime` from the first `DROPOFF` action's time, or `null` if none. An unassigned order still has `null` actions and ETA; an assigned order with a verified empty action set has an empty list and `null` ETA.

## Non-functional requirements

| Requirement | Target and evidence |
| --- | --- |
| Public behavior | Row 02 characterization tests and existing end-to-end tests must pass against the direct monolith, gateway in all-monolith mode, each mixed-mode cutover, and gateway in all-services mode. Keep direct-monolith tests unchanged. Gateway runs inject scoped test caller identities for the synthetic users and operator flows; compare authorized responses with the monolith baseline and verify anonymous and cross-owner requests are denied. Verify dashboard, status and error semantics as well as success paths. |
| Courier action-read parity | Extend row 02's delivery characterization from `AbstractEndToEndTests.assertOrderAssignedToCourier`: after acceptance, verify the public order response has the same ordered `PICKUP` and `DROPOFF` actions and timestamps, with ETA equal to the drop-off time. Exercise unassigned and empty-action responses and ensure actions for another order are excluded. Apply the same checks in row 16 with monolith Order on remote Courier and again in rows 17–18 with standalone Order. Verify a multi-order history makes no Courier calls, succeeds with verified projections during a Courier outage, and does not silently omit actions when reconciliation is pending. |
| Availability SLO | TBD — owner to confirm before ARB. Measure availability and dependency failures for both serving paths. |
| Latency and peak load | TBD — owner to confirm before ARB. Compare measured p95 against the same monolith workload; budget gateway and bounded downstream call time separately. |
| RPO and RTO | TBD — owner to confirm before ARB. Cutover and rollback must prove no acknowledged writes disappear: quiesce writes, verify synchronization and record the full recovery duration, including reconciliation. |
| Scaling | Scale stateless services independently; the shared MySQL server remains a common capacity and failure limit. Establish database resource headroom before any hosted rollout. |

## Security & compliance

- **Data and residency:** No new data categories or destinations are proposed for the local demonstration. Names, addresses, coordinates and payment tokens already exist; do not treat them as public, or use live data for rehearsals. Confirm formal classification, retention, and any hosted residency requirements before deploying outside the demo.
- **Network and auth:** Preserve existing public API behavior and allowlist only existing public paths and methods. Keep backends on a private network; block internal validation, courier assignment and Actuator routes at the gateway. Require scoped service identities and least-privilege authorization for all private calls, including calls from the gateway and monolith. Local or opt-in demo mode does not waive service authentication. Confirm the identity and transport/TLS design at the architecture gate.
- **Encryption and secrets:** Local MySQL volume encryption and enforced JDBC TLS are not guaranteed. Hosted encryption at rest/in transit and key ownership are unresolved. Scope DB users to their own schema, inject credentials through runtime configuration and exclude secrets from source, logs and artifacts.
- **Audit:** Propagate correlation IDs across gateway and services and capture them in cutover evidence. Keep monolith API tracking in place. Before enabling service routes, agree and verify how gateway/service traffic is tracked without counting monolith requests twice or silently undercounting dashboard traffic. Confirm retention and redaction; require replacement observability before retiring fallback wiring.
- **Operator access:** The monolith does not enforce operator authorization on tracking APIs. The gateway must restrict `/api/tracking/**` to authorized operators before exposing it, including the dashboard's log requests. If ARB explicitly approves leaving this gap open for a demo, limit that exception to isolated synthetic-data use and keep direct access to the monolith private.
- **Resource authorization:** Current Order, Courier and Consumer APIs trust caller-supplied IDs without checking ownership. Before enabling these routes, the gateway must authenticate callers and enforce resource ownership or a permitted role, delegating resource checks to the owner where needed; direct backend access must not bypass this control. Otherwise ARB must explicitly accept an isolated synthetic-data demo exception. Verify cross-owner reads, order mutations and courier updates are denied without the exception.
- **Policy:** No new cloud resource or hosted region is selected here, so no specific infrastructure exception is requested. Reassess against approved infrastructure policy when hosting is proposed; no approval or policy waiver is assumed.

## Cost

**Monthly estimate:** TBD — owner to confirm before ARB. Estimate the extra gateway and service compute, database capacity and backup storage, CI matrix runs, and telemetry ingestion and retention. Local Compose reuses the MySQL server and open-source components, but is not evidence of zero incremental cost. Confirm hosting, utilization and pricing before deciding whether the $2,000/month threshold is triggered.

## Operations

- **Ownership and on-call:** TBD — owner to confirm before ARB. Assign owners for each context, gateway, MySQL, and the migration runbook.
- **Runbook and monitoring:** Runbook path: TBD — owner to confirm before ARB. The implementation must document health/readiness, gateway routing state, downstream errors/timeouts, latency, MySQL capacity and alerts. Record verification and rollback evidence per context.
- **Sequence and gates:** Row 03 depends on row 02's behavior baseline for sign-off, not for drafting this ADR. Merging this ADR requires ARB and Abhay approval. Rows 04–08 stay in-process; rows 09–19 require the approved ADR and ARB ticket before merging, plus separate opt-in before deployment or cutover. Run ARB triage on each actual diff; an open ADR PR is not approval.
- **Cutover and rollback (11, 13, 16, 18):** Prove flags-off parity, behavior with real MySQL and demo data, and timeout/unavailable behavior with correlation and latency evidence. Quiesce all writers (including internal calls), drain in-flight requests, back up data, copy and verify counts, checksums, ID high-water marks and foreign-ID compatibility. Switch routing and caller adapters together before reopening only the new writer. To roll back, quiesce the context; after any service writes, reverse-copy and reconcile committed writes and verify IDs and references. Restore the monolith writer and reset both `ftgo.routing.<context>=monolith` and `ftgo.integration.<context>=in-process`. Verify public and internal paths use the restored owner before resuming traffic. No dual writes or unconditional retries of remote writes. Rehearse reverse dependency order for a multi-context rollback.

| Plan row | Slice and prerequisites |
| --- | --- |
| 01 | Restore and verify order/DB mapping on the selected base; skip implementation only if the equivalent fix is verified. |
| 02 | Freeze public and operational behavior after 01. Keep `:8081` as the default test port with an opt-in override. Tests are built separately. |
| 03 | Review this docs-only ADR against the behavior baseline (02). |
| 04 | Extract wire contracts without JPA dependencies or public drift (02). |
| 05 | Put Consumer ownership and validation behind a local port (04). |
| 06 | Put Restaurant behind a local catalog port, with IDs, snapshots and compatible backfill where needed (04). |
| 07 | Put Courier assignment and action reads behind local ports, use scalar cross-owner IDs and retain the single-DB transaction (06). |
| 08 | Add typed, local-by-default selectors; no gateway or remote calls (05–07). |
| 09 | Stand up private Consumer, scoped schema and remote validation adapter with local defaults (03, 08). |
| 10 | Add opt-in dark gateway; route every allowlisted public request to the monolith by default (03, 08). |
| 11 | Rehearse Consumer data move and rollback, then explicitly authorize switching both public routes and Order validation (09, 10). |
| 12 | Stand up private Restaurant and remote catalog in dark mode; prove menu, name and coordinate parity (03, 06, 10). |
| 13 | Rehearse and authorize Restaurant cutover; replace the live cross-owner foreign key and test service-only IDs through monolith Order (11, 12). |
| 14 | Define durable assignment intent, idempotency, timeouts and reconciliation for duplicate, lost-response, partial-write and conflict cases. Keep the local path default; no broker (03, 07, 08). |
| 15 | Stand up private Courier with remote assignment and action-read adapters in dark mode; prove assignment recovery, location, availability, workload and delivery behavior over HTTP and MySQL (10, 14). |
| 16 | Rehearse and authorize Courier cutover; reconcile outstanding assignments, replace live cross-owner foreign keys and verify monolith Order with new IDs (13, 15). |
| 17 | Stand up private Order in dark mode, using contract-backed downstream adapters and preserving the action projection in Order's own schema (03, 10, 14–16). |
| 18 | Rehearse and authorize Order cutover after full-graph parity, errors and latency checks; keep the direct monolith fallback (17). |
| 19 | Retire fallback wiring per context only after the rollback window, tested recovery, retention approval and replacement observability; re-triage each removal (18 and rollback-window exit). |

## Policy exceptions requested

None requested. An exception for the existing public-path authorization gaps would need explicit ARB approval before any isolated synthetic-data demo that leaves them open. It would not waive private service authentication.

## Consequences

- Contexts can be released and scaled independently without sharing write ownership; the monolith provides a staged fallback.
- Additional deployables, more network calls and temporarily duplicated data increase latency, failure modes and operating effort. A shared database host still limits failure isolation.
- Messaging/outbox, hosted traffic security, hosting and retirement of the legacy paths require separate decisions. The initial decomposition does not authorize those changes.

## Open questions

- Who owns and supports each new deployable and data store? What availability, p95 latency, peak load, RPO and RTO targets apply? TBD — owner to confirm before ARB.
- What topology, resource envelope, costs, data classification, retention, encryption and residency constraints apply outside local demos? TBD — owner to confirm before ARB.
- What contract for idempotency and reconciliation preserves order and courier behavior across partial failures? What legacy FK prerequisites must be met to run every mixed routing state without stale or dual writes?
- Which deployable stack and private service identity/transport design will the ARB approve? What gateway tracking coverage and retention are required before enabling service routes?
