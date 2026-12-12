# Walkthrough: learn this project before you put it on your resume

If you cannot explain a part, remove it from your resume until you can. Work through this in order
(about 2-3 days), typing the key parts yourself instead of only reading them.

## 1. The request flow (be able to draw this)

`POST /api/tickets` → `TicketController` (validates JSON, reads `X-User-Id`) → `TicketService.create` →
`ResilientTriageClient` → `HttpTriageClient` → Python `/predict` (or `RuleBasedTriage` on failure) →
`UserRepository.agentWorkload()` picks the least-busy agent → `TicketRepository.save` → `201` JSON.

## 2. Reading order

1. `domain/TicketStatus.java`: the state machine (smallest file, most interview value).
2. `domain/Ticket.java`: why `changeStatus` is a method and not a setter; what `@Version` does.
3. `schema.sql`: tables, constraints, foreign keys, indexes.
4. `repository/UserRepository.java`: the workload query, line by line.
5. `triage/*`: strategy pattern + fallback.
6. `service/TicketService.java`: roles, specifications, why `create` is not `@Transactional`.
7. `web/*`: controllers, DTO records, `GlobalExceptionHandler`.
8. `triage-service/app/data.py`, `model.py`, `main.py`: the ML side.
9. Tests: read them as a specification of the behaviour.

## 3. Exercises that make it yours (do at least 4)

1. Add a new status transition rule (e.g. `IN_PROGRESS → OPEN` only by an admin) and update the tests.
2. Add a `GET /api/tickets/{id}/history` endpoint backed by a new `ticket_events` table.
3. Add a `DELETE` comment endpoint with the right permission rules.
4. Change the assignment rule to "least loaded among agents with the matching skill".
5. Replace the header identity with JWT using Spring Security.
6. Break the ML service on purpose (stop it, return garbage, add a 5-second sleep) and watch the fallback.
7. Replace the synthetic data with a real ticket dataset and report the new metrics.
8. Add Flyway migrations instead of `schema.sql`.

## 4. Interview questions and short answers

**Q1. Why a separate Python service instead of doing ML in Java?**
Python has the mature ML ecosystem (scikit-learn), and the model can be retrained and deployed independently of the API. The cost is a network hop, which is why there is a timeout and a fallback.

**Q2. What happens if the ML service is down?**
`HttpTriageClient` throws `TriageUnavailableException`; `ResilientTriageClient` catches it and uses `RuleBasedTriage`. The ticket is saved with `triage_source = RULES`. There is a test with an unreachable port.

**Q3. Why not hold a transaction while calling the ML service?**
A transaction pins a database connection. If the network call is slow, the pool runs dry and unrelated requests start failing. So `create` calls the service first and only the save is transactional.

**Q4. How does the state machine work and why is it in the enum?**
Each status defines which next statuses are allowed. Keeping the rules next to the states means no service or controller can bypass them. Invalid moves throw a conflict (409).

**Q5. What does `@Version` do?**
Hibernate adds `version` to every UPDATE's WHERE clause and increments it. If two users load the same ticket and both save, the second update matches zero rows and an optimistic-locking exception becomes a 409. No lock is held while users think.

**Q6. Explain the agent workload SQL.**
`LEFT JOIN` tickets to agents so agents with zero tickets still appear, with the "active status" filter in the `ON` clause (in `WHERE` it would turn the join into an inner join and drop idle agents). `GROUP BY` agent, `ORDER BY COUNT` ascending, ties broken by id so it is deterministic.

**Q7. Two tickets are created at the same moment. Can they go to the same agent?**
Yes. The workload read and the save are not one atomic step, so a small imbalance is possible. Acceptable for load balancing; if it had to be exact I would lock or use a queue.

**Q8. Why indexes on `(assignee_id, status)`?**
The workload query and agent ticket lists filter by assignee and status together; a composite index serves both.

**Q9. How does the classifier work?**
TF-IDF turns text into weighted word and word-pair features; logistic regression learns a weight per feature per class and outputs probabilities. I use the highest probability as the label and the lowest of the two probabilities as the overall confidence.

**Q10. How did you evaluate it, and can you trust the numbers?**
80/20 split, accuracy and macro-F1. But the data is synthetic with injected noise, so the numbers show the pipeline works, not real-world performance. With real data I would also check per-class recall and a confusion matrix.

**Q11. Why macro-F1 and not just accuracy?**
Macro-F1 averages per-class F1 equally, so a rare class (URGENT) is not hidden by the large classes.

**Q12. What would you change before production?**
Real authentication (JWT), Flyway migrations, real training data with periodic retraining, structured logging and metrics, rate limiting, pagination on stats, and a retry/circuit breaker around the ML call.

**Q13. Why `Long` ids instead of JPA `@ManyToOne` relations?**
At this size the relations add lazy-loading and N+1 risk without much benefit. Trade-off: no object navigation, so joins are explicit in queries.

**Q14. How do customers only see their tickets?**
`TicketService.list` adds a `customerId = caller` predicate to the JPA `Specification` for customers. Single-ticket reads check `assertCanView`.

**Q15. How is this tested?**
Unit tests for the state machine and rule-based triage; integration tests with MockMvc on in-memory H2 covering roles, lifecycle, pagination, stats; a fallback test with the ML service unreachable; Python tests for the API and a metrics threshold.

**Q16. What bug did the contract test catch?**
Java's default `HttpClient` tries an HTTP/2 upgrade on plain HTTP, and uvicorn answered the POST with 422. Forcing HTTP/1.1 fixed it. The lesson: test the real integration between services, not only each side alone.

## 5. Resume bullets (accurate to the code)

**Support Ticket System with ML-Assisted Triage** | Java, Spring Boot, SQL, Python, FastAPI, scikit-learn, Docker
- Built a Spring Boot REST backend for support tickets with role-based access, a validated ticket lifecycle state machine, pagination/filtering, and optimistic locking.
- Designed a normalized SQL schema (constraints, foreign keys, indexes) and a single-query workload balancer that auto-assigns tickets to the least-busy agent.
- Built a FastAPI microservice (TF-IDF + Logistic Regression) that predicts ticket category and priority, with a rule-based fallback when the service is unavailable.
- Wrote unit and integration tests (JUnit, MockMvc, pytest), Docker Compose setup, and a GitHub Actions CI pipeline.

Only add a number (e.g. accuracy) if you re-measure it on real data, and say "synthetic data" if the model still uses the generated set.
