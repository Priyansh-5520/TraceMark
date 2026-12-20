# TraceMark backend

Spring Boot backend for Google-authenticated personal document vaults, independent copies, and platform monitoring. This phase does not include deployment, encryption/decryption, steganography, fingerprint generation, or leak detection. Files are stored as ordinary files on local disk and are **not encrypted**.

## Requirements

- Java 21
- Maven 3.9+
- PostgreSQL 14+
- Google OAuth web client ID

Create an empty PostgreSQL database named `tracemark`, then configure environment variables:

| Variable | Purpose |
| --- | --- |
| `DATABASE_URL` | JDBC URL (default `jdbc:postgresql://localhost:5432/tracemark`) |
| `DATABASE_USERNAME` / `DATABASE_PASSWORD` | Database credentials |
| `GOOGLE_CLIENT_ID` | Google OAuth client ID used to verify ID tokens |
| `JWT_SECRET` | Random secret of at least 32 characters for HS256 JWTs |
| `ADMIN_EMAILS` | Comma-separated emails allowed the ADMIN role at first registration |
| `STORAGE_ROOT` | Private local storage directory (default `./data/vault`) |
| `MAX_FILE_SIZE` | Multipart size limit (default `20MB`) |
| `MAX_COPIES` | Maximum copies generated in one request (default `20`) |
| `CORS_ORIGIN` | Frontend origin (default `http://localhost:5173`) |

Start with `mvn spring-boot:run`. Flyway applies the database schema. Swagger UI is available at `/swagger-ui/index.html`.

## Authentication flow

The React client obtains a Google ID token using Google Identity Services and posts `{ "credential": "<google-id-token>" }` to `POST /api/auth/google`. The backend validates its signature/audience with Google, creates or updates the account, and responds with an access token. Send `Authorization: Bearer <accessToken>` on API calls. Role, user ID, and email are taken from verified identity and server-side records, never from client-supplied profile fields. The initial ADMIN role is assigned only when an account is first created and its verified email matches `ADMIN_EMAILS`; later environment changes do not silently promote existing users. `POST /api/auth/logout` returns 204; clients should discard their bearer token.

## API outline

- Auth/profile: `POST /api/auth/google`, `GET /api/auth/me`, `POST /api/auth/logout`, `GET|PUT /api/users/me`
- Vault: `POST /api/vault/documents` (multipart `file`, optional `numberOfCopies`), `GET /api/vault/documents?search=&type=&page=&size=`, `GET|DELETE /api/vault/documents/{id}`, `GET /api/vault/documents/{id}/download`
- Copies: `POST /api/vault/documents/{id}/copies` with `{ "numberOfCopies": 3 }`, `GET /api/vault/documents/{id}/copies`, `GET|DELETE /api/vault/copies/{copyId}`, `GET /api/vault/copies/{copyId}/download`
- Dashboards/activity: `GET /api/dashboard/user`, `GET /api/dashboard/admin`, `GET /api/activities/me`
- Admin only: `GET /api/admin/users`, `GET /api/admin/users/{id}`, `PATCH /api/admin/users/{id}/status`, `GET /api/admin/activities`, `GET /api/admin/statistics`
- Future placeholder: `POST /api/vault/documents/{id}/fingerprint-search` returns 501. No fake match is produced.

Admin user/activity APIs intentionally return account and activity information only, never storage paths or private document data. Every vault lookup is scoped to the authenticated owner. Supported uploads are PDF, DOC/DOCX, TXT, JPG/JPEG, PNG, and WEBP; extension and basic signature checks are applied where practical. Generated copies have distinct files and records; content is unchanged.

## Current limits

This is an initial backend implementation. File creation is cleaned up on request-time copy failures, and database writes use transactions; filesystem and database commits cannot form a single atomic transaction, so deployments should add durable cleanup/reconciliation before production use. Logout is client-side token disposal; access JWTs remain valid until expiry. FingerprintRecord exists in the schema as an empty future extension point and stores no fabricated values.
