# EECS 4413 Final Project - Smart Laundromat

Spring Boot backend, HTML/CSS/JS frontend, PostgreSQL database.

## Running it

Open the folder with pom.xml in VS Code or IntelliJ and run LaundromatApplication, then go to http://localhost:8080

Admin account: admin@laundromat.com / admin12345

Using PostgreSQL for persistent storage, so data is saved even after restarting the application.

Database setup instructions are in database/README.md . Make sure the database is configured before running the application.

## Running with Docker (recommended)

Runs the whole stack (app, PostgreSQL, RabbitMQ) with no local database setup:

    cp .env.example .env        # then change the passwords in .env
    docker compose up --build

- App: http://localhost:8080 (change `APP_PORT` in `.env` if 8080 is taken)
- Admin login: `ADMIN_EMAIL` / `ADMIN_PASSWORD` from `.env`
- RabbitMQ admin UI: http://localhost:15672
- PostgreSQL for pgAdmin/psql or running the app from an IDE: `localhost:5433` (set `DB_PORT=5433`)

The `db-init` service applies `database/constraints-postgresql.sql` automatically once the app has
created the tables, then exits. Data is kept in Docker volumes across `docker compose down`/`up`;
`docker compose down -v` wipes it.

Configuration comes from environment variables (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`,
`DB_PASSWORD`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`); defaults keep the local setup below working.

If `mvn` fails inside the build with `PKIX path building failed`, antivirus HTTPS scanning (e.g.
Norton Web Shield) is intercepting the connection. Turn off HTTPS scanning while building, or build
on another network.

The notification service (`notification-service/`) is a separate
Spring Boot app and image; it is not published to the host, and only the core app calls it using
`NOTIFICATION_TOKEN`. Data is kept in Docker volumes across `docker compose down`/`up`;
`docker compose down -v` wipes it.

## Cloud deployment

Deployed on an Oracle Cloud Always Free VM with Docker Compose and Caddy (automatic HTTPS).
Public address: _add the https://...sslip.io URL here after deploying_.
Step-by-step instructions and scripts: [deploy/README.md](deploy/README.md).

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

## Database

Using Spring Data JPA with PostgreSQL for users, machines, reservations, and payments.

Database constraints handle data validation and prevent overlapping reservations.

See database/README.md for details.

## Testing

Run tests using:

    mvn test
