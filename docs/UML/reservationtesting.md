# Concurrency and load testing

## Automated (JUnit): `ReservationConcurrencyTest`
| Scenario | Expectation |
|---|---|
| 15 customers, same machine, same slot | exactly 1 x 201, 14 x 409, 1 row in DB |
| 12 customers, overlapping windows | no two surviving reservations overlap |
| 10 customers, disjoint slots, one machine | all 10 succeed (locking causes no false rejections) |
| 5 machines x 3 customers | one winner per machine |

Run: `mvn -Dtest=ReservationConcurrencyTest test`

## Load test (k6): `reservation/TestReservations.js`
Run: `k6 run -e BASE_URL=http://localhost:8080 loadtest/reservations.js`
Scenarios: `browse_and_book` (ramp to 50 VUs) and `hot_slot` (30 VUs, same slot, same instant).
Pass criteria: hot_slot_success == 1, unexpected_errors == 0, p95 create_reservation < 1s, p95 list_machines < 300ms.

### Results ()
| Run date | Environment | VUs | p95 create (ms) | p95 list (ms) | hot_slot_success | Notes |
|---|---|---|---|---|---|---|

## Consistency mechanism
1. `SELECT ... FOR UPDATE` on the machine row (`findByIdForUpdate`) serialises bookings per machine; other machines are unaffected.
2. The overlap check runs inside that lock.
3. Backstop: PostgreSQL exclusion constraint `no_overlapping_reservations`, mapped to HTTP 409.

## Bottlenecks to discuss in the design document
- Hikari pool (default 10): requests waiting on a machine lock hold a connection. Tune `spring.datasource.hikari.maximum-pool-size`.
- A popular machine serialises its own bookings. This is intended.
- The simulation scheduler locks machine rows briefly. It is safe with several app instances because each tick re-checks state under the lock.