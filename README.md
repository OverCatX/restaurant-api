# Restaurant API

Secure Software Development — Labs 1–9 + assignment extras.
Spring Boot 4 (Java 21) REST API with a React + Vite frontend.

## Quick start

You need **Java 21+**, **Node.js 22+** and **OpenSSL** (already on macOS / Linux).
Docker is only needed for PostgreSQL.

```bash
git clone https://github.com/OverCatX/restaurant-api.git
cd restaurant-api
./setup.sh              # H2 database, nothing else to install
# or: ./setup.sh postgres   (PostgreSQL in Docker — Lab 3 "dev" profile)
```

`setup.sh` creates `.env` with random secrets, an HTTPS certificate and an admin account, then installs the frontend packages. It prints the admin username and password at the end.

Then, in two terminals:

```bash
./mvnw spring-boot:run                      # backend  -> https://localhost:8443
```

```bash
cd restaurant-frontend && npm run dev       # frontend -> https://localhost:3001
```

Open **https://localhost:3001**, register a user, and log in. Log in as the admin to see **Add Restaurant**.

> **Certificate warning?** Without [mkcert](https://github.com/FiloSottile/mkcert) the certificate is self-signed.
> Open https://localhost:8443/api/auth/me once and accept the warning, then reload the frontend.
> For a certificate your browser trusts: `brew install mkcert nss`, delete `src/main/resources/keystore.p12`, run `./setup.sh` again.
> Firefox handles local certificates best (as the lab says).

## Testing

```bash
./mvnw test                  # 21 automated tests, no setup needed
./scripts/smoke-test.sh      # 25 end-to-end checks against the running backend
```

| What is checked | Where |
|---|---|
| Signup/login, validation, duplicate username, wrong password | tests + smoke test |
| Cookie is `__Host-`, `HttpOnly`, `Secure`, `SameSite=Strict` | tests + smoke test |
| RBAC: user can read, only admin can add / edit / delete | tests + smoke test |
| Bad, tampered, expired and logged-out JWTs → 401 via `GlobalExceptionHandler` | tests + smoke test |
| Roles logged at sign-in; granted/denied access logged with roles | tests (log output) |
| Pagination and its limits | tests + smoke test |
| `User.name` stored encrypted in the database | tests (checked with SQL) |
| Security headers and CORS | tests + smoke test |
| Google token rejected when invalid | tests |

The frontend was checked by hand in a browser: register (including the validation message), login, list, admin-only menu, add restaurant, pagination, logout.

## Assignment extras

1. **`JwtUtil` / `JwtAuthFilter` catch clauses → `GlobalExceptionHandler`.**
   `JwtUtil.validateJwtToken` has no `try/catch` anymore. jjwt's exceptions (`SignatureException`, `MalformedJwtException`, `ExpiredJwtException`, `UnsupportedJwtException`) and our `RevokedJwtException` are passed by `JwtAuthFilter` to Spring's `HandlerExceptionResolver`. They then reach the `@ExceptionHandler` methods in `GlobalExceptionHandler`, which log the details and return `401`.
2. **Access-control logs with roles** (`log/restaurant-api.log`):
   ```
   jenny has successfully logged in with roles [ROLE_USER] at 2026-12-16T07:23:08Z
   Access GRANTED: user 'jenny' with roles [ROLE_USER] to GET /api/restaurants
   Access DENIED: user 'jenny' with roles [ROLE_USER] tried to access POST /api/restaurants
   ```
3. **(Optional) `EntityExistsException`.** `UserService.createUser` throws it for an existing username, so `AuthenticationController.registerUser` only calls the service.

## Labs

| Lab | Topic | Main files |
|---|---|---|
| 1 | REST API + Spring Data JPA | `RestaurantController`, `RestaurantService`, `RestaurantRepository` |
| 2 | UUID, DTOs, Spring Security, Argon2id, JWT | `dto/`, `SecurityConfig`, `JwtUtil`, `JwtAuthFilter` |
| 3 | PostgreSQL/MySQL, profiles (`dev`/`test`), RBAC | `application-*.properties`, `SecurityConfig` |
| 4 | Input validation, error handling | DTO annotations, `GlobalExceptionHandler` |
| 5 | Logging | `AuthenticationEventListener`, `AuthorizationEventListener` |
| 6 | Pagination | `RestaurantController`, `JacksonConfig` |
| 7 | DB encryption: H2 `CIPHER=AES`, column-level encryption | `AttributeEncryptor`, `User.name` |
| 8 | JWT in HttpOnly cookie, HTTPS, CORS, `/me`, logout, secure headers, frontend | `AuthenticationController`, `JwtCookieAuthFilter`, `CorsConfig`, `restaurant-frontend/` |
| 9 | Google sign-in | `/api/auth/google`, `GoogleLoginButton.jsx` |

Lab homework is included too: more exception handlers (Lab 4), roles in the logs (Lab 5), and `role` in `/me` so only admins see the admin menu (Lab 8).

## Security fixes on top of the lab code

| Problem in the lab code | Fix |
|---|---|
| `DELETE /api/restaurants` matcher misses `/api/restaurants/{id}`, so any user could delete | matcher is `/api/restaurants/**` |
| Logout did not really revoke the token (validation never checked `tokenStore`) | revoked tokens get `401` |
| Google users had the password `NO_PASSWORD`, so anyone could log in to them via `/login` | random secret password; Google can't take over a local account; email must be verified |
| `AES` means AES/ECB (same name → same ciphertext); `Cipher` shared between threads | AES-GCM, random IV per value, new `Cipher` per call |
| Filters registered twice (`@Component` + `@Bean`); `filterChain.doFilter` inside `try` hid errors | filters built only in `SecurityConfig`; chain call outside `try` |
| `pageSize` / `sortBy` unlimited | `pageSize` 1–100, `sortBy` whitelist |
| User input written to logs as-is (log injection) | `LogSanitizer` |
| Stack traces could leak to clients | generic `500` message, details only in the log |

Extra: CSP, HSTS, `X-Frame-Options`, `Referrer-Policy`, `Permissions-Policy`, `Cache-Control: no-store` headers; CORS allows only the frontend; cookie lifetime = JWT lifetime; secrets only in `.env` (git-ignored).

## Configuration

Everything is in `src/main/resources/.env` (created by `setup.sh`, template: `.env.example`).

| Variable | Meaning |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `test` = H2, `dev` = PostgreSQL |
| `SPRING_DATASOURCE_URL` / `_USERNAME` / `_PASSWORD` | database connection |
| `JWT_SECRET` | JWT signing key (≥ 256 bits) |
| `DB_SECRET` | AES key for column encryption (16 or 32 characters) |
| `ADMIN_USERNAME` / `ADMIN_PASSWORD` | first admin, created at start-up if missing |
| `GOOGLE_CLIENT_ID` | Google login (optional) |
| `CORS_ALLOWED_ORIGIN` | frontend URL (default `https://localhost:3001`) |

**Google login (optional, Lab 9):** create an OAuth client ID (Web application) in Google Cloud Console with the JavaScript origin `https://localhost:3001`. Put the ID in `GOOGLE_CLIENT_ID` (backend `.env`) and `VITE_GOOGLE_CLIENT_ID` (`restaurant-frontend/.env`), then restart both.

**Admin the lab way (Lab 3):** sign up, then
`docker exec -it postgres_restaurant psql -U manager -d postgres -c "UPDATE user_info SET role='ROLE_ADMIN' WHERE username='boss';"`

**H2 console** (H2 setup only): https://localhost:8443/h2-console with the JDBC URL, username and password from `.env`.

## API

| Method | Path | Who |
|---|---|---|
| POST | `/api/auth/signup` | anyone |
| POST | `/api/auth/login` | anyone (sets the `__Host-token` cookie) |
| POST | `/api/auth/google` | anyone, body `{ "credential": "<Google ID token>" }` |
| GET | `/api/auth/me` | logged in, returns `{ username, name, role }` |
| POST | `/api/auth/logout` | anyone (revokes the token, clears the cookie) |
| GET | `/api/restaurants?offset=0&pageSize=10&sortBy=name` | USER, ADMIN |
| GET | `/api/restaurants/{id}` · `/name/{name}` · `/location/{location}` | USER, ADMIN |
| POST · PUT | `/api/restaurants` | ADMIN |
| DELETE | `/api/restaurants/{id}` | ADMIN |

Errors: `400` bad input · `401` not logged in / bad token · `403` wrong role · `404` not found · `409` conflict · `500` generic message.

## Project layout

```
src/main/java/ku/restaurant/
├── config/       AdminAccountInitializer, JacksonConfig
├── controller/   AuthenticationController, RestaurantController, GlobalExceptionHandler
├── dto/          request / response objects with validation
├── entity/       Restaurant, User
├── listener/     AuthenticationEventListener, AuthorizationEventListener
├── repository/   RestaurantRepository, UserRepository
├── security/     SecurityConfig, JwtUtil, JwtAuthFilter, JwtCookieAuthFilter, CorsConfig,
│                 AttributeEncryptor, entry point / access-denied handlers
├── service/      RestaurantService, UserService, CustomUserDetailsService
└── util/         LogSanitizer
restaurant-frontend/   React + Vite (Login, Register, Restaurant, RestaurantAdd, GoogleLoginButton)
scripts/smoke-test.sh  end-to-end checks
setup.sh               one-time setup
docker-compose.yml     PostgreSQL
```
