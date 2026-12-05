# Event contract

Exchange `laundromat.events` (topic, durable). Messages are persistent JSON, content-type `application/json`.

Envelope: `{ "eventId": "uuid", "eventType": "...", "version": 1, "occurredAt": "ISO-8601 UTC", "source": "laundromat-core", "data": { ... } }`
Times inside `data` are server-local `LocalDateTime` (same as the REST API). Consumers must ignore unknown fields.

| eventType | routing key | data |
|---|---|---|
| ReservationCreated | reservation.created | reservationId, userId, machineId, machineNumber, startTime, endTime |
| PaymentCompleted | payment.completed | paymentId, reservationId, userId, amount, currency |
| MachineStarted | machine.started | machineId, machineNumber, reservationId, startedAt |
| MachineCycleCompleted | machine.cycle-completed | machineId, machineNumber, reservationId, completedAt |
| MachineFailure | machine.failure | machineId, machineNumber, reason, occurredAt |
| MaintenanceRequired | maintenance.required | maintenanceId, machineId, machineNumber, type (FAILURE/WEAR/MANUAL), reason |

## Design decisions
- **RabbitMQ over Kafka**: routing by key and per-consumer queues fit pub/sub at this scale; far lighter to run.
- **No shared library**: services share only this JSON contract, so they deploy independently.
- **Publish after commit** (`@TransactionalEventListener`): a rolled-back booking never emits an event.
- **At-least-once delivery**: consumers de-duplicate on `eventId`.
- **Failure behaviour**: broker down -> error logged, request still succeeds (2s connect timeout).
  Known gap: a crash between DB commit and publish loses that event. A transactional outbox would close it.