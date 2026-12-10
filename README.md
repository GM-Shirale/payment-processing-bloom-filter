# Payment Processing API with a Custom Bloom Filter

A Java 17 / Spring Boot payment service demonstrating how a custom Bloom Filter can reduce unnecessary database existence queries. The Bloom Filter is implemented from scratch; no external Bloom Filter library is used.

## Key design decisions

- `BloomFilter` uses an `AtomicLongArray` as a compact bit array. Atomic OR updates make concurrent additions safe and reads are lock-free.
- SHA-256 is computed once per value. The first two 64-bit digest words are used for double hashing: `g(i) = h1 + i * h2`. Each result is mapped to `[0, m)` using unsigned remainder, avoiding negative indexes.
- A Bloom Filter negative skips the preliminary `existsByTransactionId` query. A positive is only a hint and is verified in the database.
- `payments.transaction_id` has a database unique constraint. This is the final idempotency guarantee, including when two application threads/instances both see a Bloom-filter negative.
- The filter is updated only after `saveAndFlush` succeeds. The sample uses H2 in-memory storage for easy local execution.

## Requirements

- JDK 17 or later
- Maven 3.9+

## Run

```bash
mvn clean test
mvn spring-boot:run
```

The API listens on `http://localhost:8080`. H2 console: `http://localhost:8080/h2-console` (JDBC URL `jdbc:h2:mem:paymentdb`, user `sa`, blank password).

## REST API

### 1. Process a payment

`POST /api/payments`

```json
{
  "transactionId": "TXN10001",
  "amount": 1500.00,
  "currency": "INR"
}
```

Successful response (`201 Created`):

```json
{
  "transactionId": "TXN10001",
  "amount": 1500.00,
  "currency": "INR",
  "status": "PROCESSED",
  "createdAt": "2026-12-10T10:00:00Z"
}
```

A duplicate returns `409 Conflict`. Invalid request data returns `400 Bad Request`.

### 2. Retrieve a payment

`GET /api/payments/TXN10001`

Returns the payment details, or `404 Not Found` when absent.

### 3. Check Bloom Filter membership

`GET /api/bloom-filter/check/TXN10001`

Example response:

```json
{
  "transactionId": "TXN10001",
  "mightContain": true,
  "message": "Might be present; verify in database"
}
```

A `false` result means definitely absent from this filter. A `true` result does not prove that the transaction exists.

## Bloom Filter mathematics (1,000,000 expected items, 1% false-positive probability)

Given `n = 1,000,000`, `p = 0.01`:

**Optimal bit count**

`m = -(n × ln(p)) / (ln(2))²`

`m = -(1,000,000 × ln(0.01)) / (ln(2))² ≈ 9,585,059 bits (rounded up)`

**Optimal hash count**

`k = (m / n) × ln(2) ≈ 6.64`, rounded to `7` hash functions.

**Memory**

`9,585,059 / 8 ≈ 1,198,132.38 bytes`, approximately `1.14 MiB` (about `1.20 MB` decimal). The implementation allocates whole 64-bit words, so the actual backing array is rounded up to a multiple of 64 bits (about 1,198,136 bytes).

The default Spring bean uses `m = 9,585,059` and `k = 7`.

If substantially more than one million distinct values are inserted, the fraction of set bits increases and the false-positive probability rises. A Bloom Filter cannot delete individual entries in this implementation. For a production system, monitor capacity/FPP and rotate or rebuild a larger filter when needed.

## Complexity and trade-offs

| Operation | Time | Extra space |
|---|---:|---:|
| Add | O(k) | O(1) per operation |
| Might contain | O(k) | O(1) per operation |
| Filter storage | — | O(m) bits |

Increasing `k` performs more hashing/bit operations. It can reduce false positives up to the optimal `k`, but beyond that it increases work and can set more bits. Increasing `m` lowers the false-positive rate for a fixed item count but consumes more memory. The approximate false-positive rate after inserting `n` items is `(1 - e^(-kn/m))^k`.

## Thread safety

The backing storage is an `AtomicLongArray`; each bit set is an atomic read-modify-write OR, so concurrent inserts cannot overwrite one another's bit updates. Membership reads use atomic reads. The Bloom Filter itself is thread-safe. Payment uniqueness is not protected by the Bloom Filter: the relational unique constraint is the serialization point for concurrent requests. The repository insert is flushed before the filter is updated.

## Distributed deployment considerations

The included filter is local to one JVM. In a multi-instance deployment, each instance can have a different view, causing extra database reads (a stale negative) but never allowing duplicates because the database unique constraint remains authoritative. Options:

1. **RedisBloom/shared Redis filter:** common membership view across instances; operational dependency and Redis availability/consistency must be managed.
2. **Central filter service:** consistent shared lookup, but adds network latency and a service dependency.
3. **Periodic synchronization or rebuild:** rebuild each local filter from committed database transaction IDs at startup and periodically. Simple but temporarily stale and potentially expensive for large histories.

A practical design is RedisBloom for shared acceleration plus the database unique constraint for correctness. Rebuild from durable transaction data after cache loss. Never use a distributed Bloom Filter as the only duplicate-payment control.

## Tests included

- Insert and lookup, absent lookup, duplicate and multiple insertions
- Null/blank validation and invalid configuration
- Deterministic false-positive demonstration using a one-bit filter
- Concurrent Bloom Filter writes
- Service behavior: negative skips preliminary existence query; positive checks the database
- Spring Boot/H2 integration test issuing concurrent duplicate payment requests and asserting exactly one persisted payment

## Assumptions and limitations

- A successful insert represents a processed payment in this assignment demo; no external payment gateway is called.
- H2 is used for local execution. Use a production relational database with a unique constraint on `transaction_id` in a real deployment.
- The in-memory filter is rebuilt from persisted transaction IDs at application startup. The H2 database is in-memory and starts empty each run; with a persistent database this startup rebuild restores the filter after a restart.
- `POST /api/payments` returns `409` for a duplicate request. An alternative idempotency contract could return the existing payment response.
