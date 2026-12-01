# SmartLoad Optimization API

Stateless REST service that, given a truck and a list of available orders, picks the
combination of orders that earns the carrier the most money without breaking the truck's
weight or volume limits.

Built with Java 17 and Spring Boot 3. No database, everything is in memory.

## How to run

```bash
git clone <your-repo>
cd <folder>
docker compose up --build
# -> service is available at http://localhost:8080
```

Health check:

```bash
curl http://localhost:8080/actuator/health
```

Example request:

```bash
curl -X POST http://localhost:8080/api/v1/load-optimizer/optimize \
  -H "Content-Type: application/json" \
  -d @sample-request.json
```

Response for the sample file:

```json
{
  "truck_id": "truck-123",
  "selected_order_ids": ["ord-001", "ord-002"],
  "total_payout_cents": 430000,
  "total_weight_lbs": 30000,
  "total_volume_cuft": 2100,
  "utilization_weight_percent": 68.18,
  "utilization_volume_percent": 70.0
}
```

To run without Docker you need JDK 17+ and Maven:

```bash
mvn test
mvn spring-boot:run
```

## API

`POST /api/v1/load-optimizer/optimize` with a JSON body (see `sample-request.json`).

| Status | When |
|--------|------|
| 200 | Optimization succeeded. An empty `orders` list, or orders that don't fit, gives an empty selection with zero totals. |
| 400 | Malformed JSON, missing or invalid fields, bad dates, `pickup_date` after `delivery_date`, duplicate order ids. |
| 413 | Request body over 1 MB, or more than 22 orders. |
| 415 | Content type is not `application/json`. |

Errors come back as JSON:

```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "Request validation failed",
  "details": ["orders[0].weightLbs must be greater than 0"]
}
```

## Compatibility rules

Orders can only share a truck if every pair of them satisfies all of these:

- **Same lane**: same origin and destination (compared ignoring case and extra whitespace).
- **Hazmat isolation**: hazmat orders are never mixed with non-hazmat orders. Several hazmat
  orders can travel together.
- **Time windows**: the pickup..delivery windows overlap, i.e. the truck can collect every
  order before it has to deliver any of them. Each order also has to satisfy
  `pickup_date <= delivery_date` on its own.

Orders that are too big for the truck on their own are ignored.

## How it works

This is a two-dimensional knapsack (weight and volume) with a pairwise compatibility
constraint. For at most 22 orders a depth-first search over "take it / skip it" is more
than fast enough, provided it prunes:

1. Orders are sorted by payout, highest first, so good solutions are found early.
2. A branch is dropped when the payout so far plus everything still left can't beat the
   best answer found.
3. Compatibility is precomputed as one bitmask per order. Taking an order narrows the set
   of orders still allowed with a single AND.

On the random 22-order inputs I tried (including tight capacities that make the pruning
less effective) it finishes in well under 100 ms. `LoadOptimizerTest` cross-checks the
result against a brute force over all subsets on random inputs.

If two selections earn exactly the same, the one the search reaches first wins, so the
same input always gives the same answer.

### Money

Payouts are `long` cents everywhere. The only `double` is the utilization percentage in the
response, which is rounded to two decimals with `BigDecimal`.

### Caching

Identical requests (same truck and same orders) are answered from a small in-memory LRU
cache (200 entries by default, `smartload.cache-size`; 0 disables it). The service stays
stateless in the sense that nothing is persisted and the cache only affects speed, never
the result.

## Configuration

In `src/main/resources/application.properties`:

| Property | Default | Meaning |
|----------|---------|---------|
| `smartload.max-orders` | 22 | Max orders per request |
| `smartload.max-payload-bytes` | 1048576 | Max request body size |
| `smartload.cache-size` | 200 | LRU cache entries |

## Project layout

```
src/main/java/com/smartload
  api/        controller, request/response DTOs, error handling, payload size filter
  domain/     Truck, Order, LoadPlan
  service/    OptimizationService, LoadOptimizer, CompatibilityRules, LruCache
  config/     typed configuration
```

## Things I'd do next

- Return the Pareto front (revenue vs. utilization), or let the caller weight utilization
  against revenue.
- Real multi-stop routing instead of a single lane.
- Enforce the body size limit for chunked requests that don't send `Content-Length`.
