# SupportDesk: ticket system with ML-assisted triage

## Screenshots

**ML triage service: predicting category and priority**

![ML prediction API](docs/screenshots/predict-docs.png)

**All tests passing**

![Tests passing](docs/screenshots/tests.png)

A support-ticket backend. Customers raise tickets; the system **classifies each ticket's category and
priority with a Python ML service**, **auto-assigns it to the least-busy agent**, and enforces a strict
ticket lifecycle. If the ML service is down, ticket creation keeps working through a rule-based fallback.

**Stack:** Java 25, Spring Boot 3, Spring Data JPA, SQL (PostgreSQL / H2) · Python 3.12, FastAPI, scikit-learn · Docker Compose, GitHub Actions

## Architecture

```mermaid
flowchart LR
    C[Client / curl] -->|REST + X-User-Id| API[ticket-service<br/>Spring Boot]
    API -->|JPA / SQL| DB[(PostgreSQL)]
    API -->|POST /predict, 2s timeout| ML[triage-service<br/>FastAPI + scikit-learn]
    API -.->|ML down or slow| RULES[Rule-based fallback]
```

**Creating a ticket:** validate input → triage (ML, else rules) → pick least-loaded agent with one SQL
query → save → return `201`. The network call to the ML service happens *outside* any database transaction.

## Features

- Ticket lifecycle as a state machine: `OPEN → IN_PROGRESS → RESOLVED → CLOSED` (reopen allowed from `RESOLVED`; `CLOSED` is terminal). Invalid moves return `409`.
- Role-based rules: customers see only their tickets; agents change only tickets assigned to them; admins assign and see stats.
- Filtering and pagination (JPA Specifications): `status`, `category`, `priority`, `assigneeId`.
- Comments per ticket, with the same visibility rules.
- Optimistic locking (`@Version`) so concurrent edits cannot silently overwrite each other (`409`).
- Stats endpoint: counts by status, category and priority, average resolution time, agent workload (SQL `LEFT JOIN` + `GROUP BY`).
- Consistent JSON errors (`@RestControllerAdvice`).

## Run it

**Everything with Docker (PostgreSQL + both services):**
```bash
docker compose up --build
```

**Without Docker (H2 in-memory database, rule-based triage unless you also start the ML service):**
```bash
# terminal 1: ML service (optional)
cd triage-service && pip install -r requirements.txt && python train.py
uvicorn app.main:app --port 8000

# terminal 2: API
cd ticket-service && mvn spring-boot:run
```

**Tests:**
```bash
cd ticket-service && mvn test
cd triage-service && pip install -r requirements-dev.txt && python train.py && pytest
```

## Try it

Demo users are seeded on first start: `1` admin, `2` and `3` agents, `4` and `5` customers.
Identity is passed in the `X-User-Id` header (see limitations).

```bash
# customer 4 raises a ticket
curl -s -X POST localhost:8080/api/tickets -H 'X-User-Id: 4' -H 'Content-Type: application/json' \
  -d '{"title":"Charged twice","description":"I was charged twice on my invoice, please refund"}'

# agent 2 starts work, then resolves it
curl -s -X PATCH localhost:8080/api/tickets/1/status -H 'X-User-Id: 2' -H 'Content-Type: application/json' -d '{"status":"IN_PROGRESS"}'

# admin views stats
curl -s localhost:8080/api/stats/summary -H 'X-User-Id: 1'
```

| Method | Path | Who | Purpose |
|---|---|---|---|
| POST | `/api/tickets` | any user | create + auto-triage + auto-assign |
| GET | `/api/tickets` | any (customers: own only) | list, filter, paginate |
| GET | `/api/tickets/{id}` | owner / staff | details |
| PATCH | `/api/tickets/{id}/status` | assignee / admin / owner (close only) | move through lifecycle |
| PATCH | `/api/tickets/{id}/assignee` | admin | reassign |
| POST/GET | `/api/tickets/{id}/comments` | owner / staff | discuss |
| GET | `/api/stats/summary` | staff | dashboard numbers |
| GET | `/api/users` | staff | list user ids |

ML service: `POST /predict`, `GET /health`, `GET /metrics` (port 8000).

## The ML model: what it is and what it is not

TF-IDF (1-2 grams) + Logistic Regression, one model for category and one for priority, trained by
`train.py` and evaluated on a held-out 20% split.

| Target | Accuracy | Macro-F1 | Chance |
|---|---|---|---|
| Category (4 classes) | 0.938 | 0.938 | 0.25 |
| Priority (4 classes) | 0.743 | 0.727 | 0.25 |

**These numbers come from a synthetic dataset** generated in `triage-service/app/data.py` (phrase
templates, typos, dropped words, confusing cross-category phrases, and deliberate label noise). They show
the pipeline works and are reproducible, but they are **not** a claim about real customer data. To get
meaningful metrics, replace `generate_dataset` with a loader for a real labelled ticket CSV.

## Design decisions

- **Strategy + graceful degradation:** `TriageClient` has an HTTP implementation and a rule-based one; `ResilientTriageClient` tries ML first and falls back. Tested with the ML service unreachable.
- **State machine in the enum:** allowed transitions live in `TicketStatus`, not scattered across services.
- **SQL does the heavy lifting:** assignment and workload use one `LEFT JOIN ... GROUP BY ... ORDER BY COUNT` query; the schema has CHECK constraints, foreign keys and indexes matching the query patterns.
- **No DB transaction across a network call.**
- **Plain `Long` foreign-key ids instead of JPA relations:** avoids lazy-loading pitfalls for a service this size.

## Known limitations

- **Authentication is a demo stub** (`X-User-Id` header). A real deployment needs JWT/OAuth (Spring Security).
- Synthetic training data (above); no retraining pipeline or model versioning beyond a version string.
- Schema is created by `schema.sql`; a migration tool (Flyway) would be the next step.
- Statistics load resolved timestamps into memory to compute the average; fine at this scale, not for millions of rows.

## Layout

```
ticket-service/   Spring Boot API (domain, repository, service, web, triage)
triage-service/   FastAPI + scikit-learn (data generator, training, API, tests)
docs/WALKTHROUGH.md   explanation, interview questions, resume bullets
```
