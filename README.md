# EECS 4413 Final Project - Smart Laundromat

Spring Boot backend, HTML/CSS/JS frontend, PostgreSQL database.

## Running it locally (with your own PostgreSQL)

Open the folder with pom.xml in VS Code or IntelliJ and run LaundromatApplication, then go to http://localhost:8080

Admin account: admin@laundromat.com / admin12345

Using PostgreSQL for persistent storage, so data is saved even after restarting the application.

Database setup instructions are in database/README.md . Make sure the database is configured before running the application.

## Running it with Docker (easiest, no local PostgreSQL needed)

The repository includes a `docker-compose.yml` that starts both PostgreSQL and the Spring Boot application. This is the fastest way to run the project on a clean machine.

Prerequisites: Docker Desktop (Windows/Mac) or Docker Engine + Compose (Linux).

1. Make sure Docker Desktop is running (look for the whale icon in the system tray).
2. From the project root (the folder containing `docker-compose.yml` and `pom.xml`), run:

       docker compose up --build

3. Wait until you see `Started LaundromatApplication` in the logs.
4. Open http://localhost:8080

Admin account: admin@laundromat.com / admin12345

To stop the containers:

    docker compose down

To stop and wipe the database (deletes all users, machines, reservations, payments, then re-seeds on next start):

    docker compose down -v
    docker compose up --build

### Running only the database in Docker

If you prefer to develop the Spring Boot app in your IDE while keeping PostgreSQL in Docker:

1. Start just the database:

       docker compose up -d db

2. Wait a few seconds for the log to show `database system is ready to accept connections`.
3. Run `LaundromatApplication` from VS Code or IntelliJ.
4. Open http://localhost:8080

The `db` service is reachable at `localhost:5432` with user `laundromat_app`, password `laundromat_dev_pw`, database `laundromat` — the same values `src/main/resources/application.properties` uses.

### Troubleshooting Docker

- `Connection to localhost:5432 refused` — the `db` container is not running. Run `docker compose ps` and confirm it shows `Up`. If it is not, run `docker compose logs db` to see the error.
- `password authentication failed for user "laundromat_app"` — the database volume was created with old credentials. Run `docker compose down -v` to wipe it, then `docker compose up --build` to reinitialize with the correct user.
- `database "laundromat" does not exist` — the volume was initialized without `POSTGRES_DB=laundromat`. Same fix: `docker compose down -v && docker compose up --build`.
- Port 8080 or 5432 already in use — stop whatever else is using it, or change the host side of the port mapping in `docker-compose.yml`.

## Folders

Same setup as the lectures: controller, service, repository, model under src/main/java/com/laundromat. Put your stuff in those. HTML/CSS/JS goes in src/main/resources/static.

Database scripts and documentation are in the database folder.

## Auth (done)

- POST /api/auth/register
- POST /api/auth/login
- POST /api/auth/logout
- GET /api/users/me

If you're adding endpoints:
- start them with /api/ and login is checked automatically
- anything under /api/admin/ and any non-GET on /api/machines is admin only
- logged in user: `(Long) session.getAttribute("userId")` and `(String) session.getAttribute("role")`
- errors: `throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Machine not found");`

## Payments (done)

- POST /api/payments (pay with a test token, e.g. `tok_visa` / `tok_chargeDeclined`)
- GET /api/payments, GET /api/payments/{id}, GET /api/payments/quote?reservationId=
- GET /api/reservations/{id}/payments
- GET /api/admin/payments?status=

Pages: payments.html?reservationId=ID, admin-payments.html. Full docs and notes for booking/notifications in docs/payments.md.

## AI search (done)

- POST /api/ai/search with body `{"query": "available washer"}` returns a filtered list of machines.
- Matches `washer` and `dryer` against `machineType`, and `available` against `status`.
- Read-only: does not create or modify reservations, payments, or machine state.
- The search bar on `/machines.html` calls this endpoint. An empty query falls back to `GET /api/machines`.
- See `docs/client-integration.md` for details.

Example:

    curl -X POST http://localhost:8080/api/ai/search \
      -H "Content-Type: application/json" \
      -b cookies.txt \
      -d '{"query":"available washer"}'

## Booking flow

The end-to-end customer flow is:

1. Sign in at `/login.html`.
2. Browse machines at `/machines.html`. Filter by type and status, or use the plain-English search bar.
3. Click Reserve on an available machine. You land on `/reserve.html?machineId=X`.
4. Pick a start time and duration, then click Continue to checkout.
5. A reservation is created with status `PENDING_PAYMENT`. You land on `/payments.html?reservationId=Y`.
6. Pay with a test token (`tok_visa` succeeds, `tok_chargeDeclined` fails).
7. On success, the reservation becomes `CONFIRMED` and appears under `/my-reservations.html`.

Administrators see every payment at `/admin-payments.html`.

## Database

Using Spring Data JPA with PostgreSQL for users, machines, reservations, and payments.

Database constraints handle data validation and prevent overlapping reservations.

See database/README.md for details.

## Testing

Run tests using:

    mvn test