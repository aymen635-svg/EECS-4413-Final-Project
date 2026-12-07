# Security, Logging and Observability

## Authentication

- Passwords are hashed with BCrypt before they are saved. The plain password is never stored or returned by the API.
- Registration rules: name is required (max 100 characters, no `<` or `>`), email must be a valid format, password must be 8 to 72 characters with at least one letter and one number.
- Login uses a server-side session (JSESSIONID cookie). On login the old session is thrown away and a new one is created, which prevents session fixation.
- The session cookie is HttpOnly (JavaScript can't read it) and SameSite=Lax (other sites can't send it with their POST requests). The Secure flag is turned on with `COOKIE_SECURE=true` when the app runs over HTTPS.
- Sessions expire after 30 minutes of inactivity.

## Login rate limiting

- After 5 failed logins for the same email, that email is locked for 15 minutes and the API returns 429 Too Many Requests.
- A successful login resets the counter.
- Wrong email and wrong password give the same message ("Invalid email or password"), so attackers can't tell which emails have accounts.
- Limit: the counter is kept in memory, so it resets if the app restarts and is not shared if more than one copy of the app runs. Moving it to the database or a cache like Redis would fix that.

## Authorization

- `AuthInterceptor` checks every `/api/` request before it reaches a controller:
    - not signed in: 401
    - signed in but not an admin on admin routes (`/api/admin/**`, changes to `/api/machines`): 403
- Services also check ownership, so a customer can only see or cancel their own reservations and payments.
- Registration always creates a CUSTOMER. The admin account is created on startup from environment variables.

## Input validation and injection

- All request bodies are validated (`@Valid` on machines and reservations, manual checks on register and login). Bad input returns 400 with one JSON error format: `{"message": "..."}`.
- All database access goes through JPA/Spring Data, which uses parameterized queries, so SQL injection isn't possible through user input.
- Database constraints (unique email, no overlapping reservations, one successful payment per reservation) are a second line of defence if the code misses something.

## Payments

- Payments are simulated. No real card numbers are collected or stored, only the amount, status and a payment reference.
- Each payment request can carry an `Idempotency-Key`, so a retried request doesn't charge twice.

## Secrets

- Database password, admin email/password and broker password come from environment variables (`.env` file for Docker, not committed to Git). `.env.example` shows which ones are needed.

## Security headers

Every response includes:
- `X-Content-Type-Options: nosniff` (browser won't guess file types)
- `X-Frame-Options: DENY` (pages can't be put inside another site's iframe, which stops clickjacking)
- `Referrer-Policy: same-origin`

## Logging

- Every request gets a request ID. It's sent back in the `X-Request-Id` header and printed on every log line for that request, so all logs for one request can be found together.
- One log line per API request: method, path, status, time taken and user ID. Example:
  `INFO [3f9a1c2e] method=POST path=/api/reservations status=201 ms=14 user=5`
- Never logged: passwords, session IDs, request bodies, query strings, payment details. Failed logins are logged without the email.

## Health check

- `GET /health` returns `{"status": "UP", "database": "UP"}` if the app can reach the database, or 503 with `DOWN` if it can't. Docker and the cloud host can use it to restart the app when it stops working.

## Known limits

- No CSRF token. SameSite=Lax cookies block the main cross-site attack, which is enough for this project, but a token would be safer.
- HTTPS depends on the cloud host. The app itself runs plain HTTP inside the container.
