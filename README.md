# amana-api

Spring Boot backend for Amana: checked domestic workers in Lagos, paid trial days, placements on three plans, and payroll for workers Amana employs.

Java 21 · Spring Boot 4.2 · Spring Security (JWT) · JPA/Hibernate · Flyway · PostgreSQL (H2 in memory for tests only) · springdoc OpenAPI.

## Run

```bash
./mvnw spring-boot:run          # dev profile: local PostgreSQL from .env, Swagger on, 6 sample workers if none exist
# or
./mvnw package && java -jar target/amana-api-0.1.0-SNAPSHOT.jar
```

- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html
- First platform manager: `admin@amana.local` / `change-me-now` (override with `AMANA_ADMIN_EMAIL`, `AMANA_ADMIN_PASSWORD`)
- Emails: with no `MAIL_HOST`, emails are written to the log instead of sent.
- CORS allows the Vite dev server (`http://localhost:5173`).

Tests: `./mvnw test`. They cover the whole hiring flow over HTTP, plus pricing.

### Production

`SPRING_PROFILES_ACTIVE=prod` with:

| Variable | |
|---|---|
| `DATABASE_URL` | e.g. `jdbc:postgresql://localhost:5432/amana` |
| `DATABASE_USERNAME`, `DATABASE_PASSWORD` | |
| `AMANA_JWT_SECRET` | at least 32 bytes |
| `AMANA_CORS_ORIGINS` | comma-separated frontend origins |
| `GOOGLE_CLIENT_ID` | optional: turns on Google sign-in |
| `AMANA_ADMIN_EMAIL`, `AMANA_ADMIN_PASSWORD` | optional: first platform manager, created once |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` | SMTP for staff emails. Gmail: `smtp.gmail.com`, 587, and an app password |
| `AMANA_APP_URL` | the frontend's address, for links in emails |

Swagger is off in prod.

Locally, put these in `.env` in this folder (copy `.env.example`). Spring imports it at startup, together with `../.env` (the Google keys shared with the frontend). Real environment variables override both files. On a server, set real environment variables instead of shipping a `.env`.

### Local PostgreSQL and migrations

The API uses a locally installed PostgreSQL (no Docker). Create the database once:

```
psql -h localhost -U postgres -c "CREATE DATABASE amana"
```

Migrations live in `src/main/resources/db/migration` (`V1__init.sql`, `V2__google_sign_in.sql`, `V3__worker_reviews.sql`, `V4__operator_and_manager_roles.sql`, ...). Flyway applies any new ones when the app starts, and records them in `flyway_schema_history`. Hibernate only validates the schema; it never changes it. To change the schema, add the next file, e.g. `V5__something.sql`. Never edit one that has already run.

```
./mvnw spring-boot:run -Dspring-boot.run.profiles=prod   # or: java -jar target/*.jar --spring.profiles.active=prod
```

## Roles

- **Employer:** signs up, posts a hire request and chooses how Amana gets back to them (email, the default, or a phone call). Every operator and manager gets an email for each new request.
- **Operator:** follows up on requests (`POST /api/admin/hire-requests/{id}/follow-up` with a note), books trials and hires for employers, registers workers, runs worker checks and listing, and approves reviews. Worker interest from the Join page is emailed to every operator and manager and is not saved; an operator registers the worker with `POST /api/admin/workers`.
- **Platform manager:** everything an operator can do, plus payroll, business inquiries and staff. Managers add operators (`POST /api/admin/staff/operators`, which emails a temporary password) and deactivate or reactivate them. A deactivated operator is signed out at once.

Staff change their password with `POST /api/auth/password`.

## Sign in with Google

1. In Google Cloud Console, go to **APIs & Services → Credentials → Create credentials → OAuth client ID**. Choose **Web application** and add your frontend origins under **Authorised JavaScript origins**, such as `http://localhost:5173` and your production domain. Redirect URIs are not needed.
2. Give the API the client ID: `GOOGLE_CLIENT_ID=xxxx.apps.googleusercontent.com`. Without it, `/api/auth/google` returns 422 "not set up".
3. In the frontend, load `https://accounts.google.com/gsi/client` and send the credential to the API:

```ts
google.accounts.id.initialize({
  client_id: import.meta.env.VITE_GOOGLE_CLIENT_ID,
  callback: async ({ credential }) => {
    const res = await fetch(`${API}/api/auth/google`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ idToken: credential }),
    })
    const { token, user } = await res.json()   // store token; send as "Authorization: Bearer <token>"
    if (!user.profileComplete) {/* ask for a phone, then PATCH /api/auth/me { phone } */}
  },
})
google.accounts.id.renderButton(document.getElementById('google-btn')!, { theme: 'outline', size: 'large' })
```

The API checks the token's signature against Google's keys, its expiry and issuer, and that it was issued for your client ID. Then, in order:

- the account already linked to that Google user signs in;
- otherwise, an account with the same email is linked, but only if Google has verified the email;
- otherwise, a new employer account is created, with no password and no phone.

Google does not give a phone number, so `user.profileComplete` is false until the user sends `PATCH /api/auth/me` with `{ "phone": "..." }`. Creating a hire request without a phone returns 422.

## How the frontend maps to the API

| Landing page | Backend |
|---|---|
| Worker card (name, role, area, years, languages, badges, price) | `GET /api/workers`, `GET /api/workers/{id}`: `WorkerView` has `displayName`, `role`, `area`, `years`, `languages`, `badges`, `price` in the shape `WorkerCard` takes |
| Badges `id`, `guarantor`, `address`, `trained` | `CheckType`. `badges` lists the passed ones; `fullyVerified` is true when all four passed (the `full` tier) |
| "Address visited on 3 Nov" | `checks[].summary` |
| "Phone numbers stay private until you hire" | `contact` is null except for the hiring employer (active placement) and admins |
| Three ways to hire | `Plan`: `FIND`, `FIND_AND_CHECK`, `EMPLOY_FOR_YOU`; `GET /api/meta/plans`, `GET /api/meta/quote` |
| How it works, steps 1 to 4 | `POST /api/hire-requests` → `GET /api/hire-requests/{id}/matches` → `POST /api/hire-requests/{id}/trials`, `POST /api/trials/{id}/complete` → `POST /api/hire-requests/{id}/placements` |
| Free replacement within 30 days | `POST /api/placements/{id}/end` with `requestReplacement: true` |
| Pension and health cover paid | `POST /api/admin/payroll/runs`, `GET /api/placements/{id}/payroll` |
| "Join free on WhatsApp" | `POST /api/worker-applications`: emails the worker's details to staff (202), saves nothing |
| "Talk to us" | `POST /api/business-inquiries` |

## Ratings and reviews

Employers rate workers they hired, and Amana approves each rating before anyone else sees it.

- **Who can rate:** the employer on a placement, once the start date has arrived. That means one review per placement: 1–5 stars, plus an optional comment of up to 1,000 characters. `PUT /api/placements/{id}/review` creates the review, or edits it.
- **Moderation:** every new or edited review is `PENDING`, including edits to an approved one, which comes off the profile until approved again. Admins work through `GET /api/admin/reviews` (pending, oldest first) with `POST /api/admin/reviews/{id}/approve` or `POST /api/admin/reviews/{id}/reject` and a `reason`. The employer sees the reason and can edit and resubmit.
- **Public:** worker profiles include `rating` (average of approved reviews, one decimal; null if none) and `reviewCount`. `GET /api/workers/{id}/reviews` lists approved reviews, showing the reviewer as "Ada O.". Search takes `minRating` and `sort=ratingAverage,desc`.

## Endpoints

**Public:** `POST /api/auth/register` (employers), `POST /api/auth/login`, `POST /api/auth/google`, `GET /api/workers` (filters: `jobType`, `area`, `language`, `minYears`, `maxMonthlyRate`, plus `page`, `size`, `sort`), `GET /api/workers/{id}`, `GET /api/workers/{id}/reviews`, `POST /api/worker-applications`, `POST /api/business-inquiries`, `GET /api/meta/{job-types|languages|plans|checks|quote}`.

**Employer** (Bearer token): `GET|PATCH /api/auth/me`; hire requests `POST/GET /api/hire-requests`, `GET /api/hire-requests/{id}`, `POST /{id}/cancel`, `GET /{id}/matches`; trials `POST/GET /api/hire-requests/{id}/trials`, `POST /api/trials/{id}/complete|cancel`; placements `POST /api/hire-requests/{id}/placements`, `GET /api/placements`, `GET /api/placements/{id}`, `POST /api/placements/{id}/end`, `GET /api/placements/{id}/payroll`; reviews `PUT|GET /api/placements/{id}/review`, `GET /api/reviews`.

**Operators and managers:** `POST /api/admin/workers`, `GET /api/admin/workers?status=`, `GET|PUT /api/admin/workers/{id}`, `PUT /api/admin/workers/{id}/checks/{IDENTITY|GUARANTOR|ADDRESS|TRAINING}`, `POST /api/admin/workers/{id}/list|deactivate`, `GET /api/admin/hire-requests?status=&awaitingFollowUp=`, `POST /api/admin/hire-requests/{id}/follow-up`, `GET /api/admin/placements`, `GET /api/admin/reviews?status=`, `POST /api/admin/reviews/{id}/approve|reject`, plus the employer's trial and placement endpoints on any request.

**Managers only:** `POST /api/admin/payroll/runs`, `GET /api/admin/payroll?period=2026-12`, `POST /api/admin/payroll/{id}/mark-paid`, `GET /api/admin/business-inquiries`, `PATCH /api/admin/business-inquiries/{id}`, `GET /api/admin/staff`, `POST /api/admin/staff/operators`, `POST /api/admin/staff/{id}/deactivate|activate`.

Errors are RFC 9457 problem details (`title`, `detail`, and `fields` on validation errors). 404 also means "not yours": employers cannot probe other employers' ids.

## Business rules

- **Listing:** identity, guarantor and address must have passed, and a monthly rate must be set, before an admin can list a worker. Training is an extra badge. A failed required check takes a listed worker off the list at once.
- **Trial day:** one working day of the worker's monthly rate (rate ÷ 22), rounded up to the next ₦100. The worker must be listed and do the requested job, with no other trial that day.
- **Hiring** needs a completed trial on that request marked `HIRE`. The worker becomes `HIRED` (hidden from search) and the employer can see their name and phone.
- **Fees** (whole naira, set in `application.yml` under `amana.pricing`):
  - Find: 10% of one month's salary at hire. No free replacement.
  - Find and check: 25% at hire. Free replacement for 30 days from the start date.
  - We employ for you: no hire fee. Each month the employer pays salary + 10% employer pension + ₦5,000 health cover + 15% service fee. The worker gets salary minus 8% employee pension. Replacement is always free.
- **Ending a placement** puts the worker back on the list if their checks still hold. With `requestReplacement`, the original request reopens and the next hire on it has a zero fee if the replacement is free.
- **Payroll** runs per month, idempotently, for active "We employ for you" placements that started by the end of that month. It does not prorate a part month yet.

## Assumptions to confirm

These were inferred from the landing page; the numbers are placeholders:

- the fee percentages, health cover amount and service fee;
- whether "Find" needs a trial day before hiring (currently every plan does);
- workers have no login and use WhatsApp only;
- "Not happy after 30 days" means within 30 days of the start date.

Not built yet: payments (e.g. Paystack), the WhatsApp/voice-note integration (the API takes a `voiceNoteUrl`), SMS/email notifications, and file uploads for ID documents.
