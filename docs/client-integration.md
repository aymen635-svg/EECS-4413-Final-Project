# Client and Integration

## UI Screens

### `index.html`
Main entry point. Handles authentication and the customer booking workflow.

- **Auth panel**: Email/password sign-in and registration. On success, the session is established and the app panel is revealed.
- **Navigation bar**: Links to Machines, Payments (customers only), and Logout. Displays the current role badge.
- **Search panel**: Natural-language input that calls `POST /api/ai/search`.
- **Machine grid**: Renders machines returned from `GET /api/machines`. Each card shows type, number, status, and a Reserve button that is disabled unless the machine is `Available`.

### `payments.html` (existing)
Unchanged. Reached via redirect from `index.html` after a reservation is created, using `?reservationId=ID`.

### `admin-*.html` (existing)
Unchanged. Admin pages continue to operate against the existing endpoints.

## Client Behavior

- `app.js` checks `GET /api/users/me` on load to restore an active session.
- Reservations are created via `POST /api/reservations` with a one-hour slot starting one hour from the current time.
- On a successful reservation, the client redirects to `payments.html?reservationId=<id>` to complete simulated payment.
- Notifications are displayed in a fixed banner above the content area. Errors use a red style; successes use a green style.

## AI Search Endpoint

`POST /api/ai/search`

Request body:

```json
{ "query": "find an available washer" }