# Restaurant API — Secure Software Development (Labs 1–9)

Spring Boot 4 (Java 21) REST API with a React + Vite frontend.
Everything from Lab 1 to Lab 9 is implemented, plus the extra exception-handling and logging tasks.

```
restaurant-api/
├── src/main/java/ku/restaurant/
│   ├── config/        JacksonConfig (pagination DTO)
│   ├── controller/    AuthenticationController, RestaurantController, GlobalExceptionHandler
│   ├── dto/           RestaurantRequest, SignupRequest, LoginRequest, GoogleAuthRequest, UserInfoResponse
│   ├── entity/        Restaurant, User
│   ├── listener/      AuthenticationEventListener, AuthorizationEventListener
│   ├── repository/    RestaurantRepository, UserRepository
│   ├── security/      SecurityConfig, JwtUtil, JwtAuthFilter, JwtCookieAuthFilter, CorsConfig,
│   │                  AttributeEncryptor, UnauthorizedEntryPointJwt, CustomAccessDeniedHandler
│   ├── service/       RestaurantService, UserService, CustomUserDetailsService
│   └── util/          LogSanitizer
├── src/test/java/...  SecurityIntegrationTests (17 tests covering every lab)
└── restaurant-frontend/   React + Vite (Lab 8, Lab 9)
```

## What each lab added

| Lab | Topic | Where |
|---|---|---|
| 1 | Spring Web API + Spring Data JPA (CRUD, find by name/location), H2, `.env` config | `RestaurantController`, `RestaurantService`, `RestaurantRepository` |
| 2 | UUID keys, DTOs (no mass assignment), Spring Security, signup with Argon2id, login with JWT | `dto/*`, `SecurityConfig`, `JwtUtil`, `JwtAuthFilter`, `CustomUserDetailsService` |
| 3 | PostgreSQL/MySQL, Spring profiles (`dev` = PostgreSQL, `test` = H2), RBAC (`ROLE_USER`, `ROLE_ADMIN`) | `application-*.properties`, `SecurityConfig` |
| 4 | Input validation (`@Valid`), error handling with proper HTTP status | DTO annotations, `GlobalExceptionHandler` |
| 5 | Logging with SLF4J, login success/failure events, log file `log/restaurant-api.log` | `listener/*`, `GlobalExceptionHandler` |
| 6 | Pagination (`offset`, `pageSize`, `sortBy`) | `RestaurantController`, `JacksonConfig` |
| 7 | Database encryption: H2 TDE (`CIPHER=AES`) and column-level encryption of `User.name` | `AttributeEncryptor`, `.env.example` |
| 8 | JWT in a `__Host-` HttpOnly/Secure/SameSite=Strict cookie, CORS, HTTPS (8443), `/me`, logout, secure headers, React frontend | `AuthenticationController`, `JwtCookieAuthFilter`, `CorsConfig`, `restaurant-frontend/` |
| 9 | Google sign-in (ID token verified by the backend, then our own JWT cookie) | `/api/auth/google`, `UserService.findOrCreateGoogleUser`, `GoogleLoginButton.jsx` |

## Assignment extras

1. **Catch clauses in `JwtUtil` and `JwtAuthFilter` now use `GlobalExceptionHandler`.**
   `JwtUtil.validateJwtToken` no longer catches anything — jjwt throws `SignatureException`,
   `MalformedJwtException`, `ExpiredJwtException`, `UnsupportedJwtException`, and a logged-out
   token throws `RevokedJwtException`. `JwtAuthFilter` (and `JwtCookieAuthFilter`, which extends it)
   passes any exception to Spring's `HandlerExceptionResolver`, so it reaches the
   `@ExceptionHandler` methods in `GlobalExceptionHandler`. Those log the details and return 401
   with a short message. The lab version also hid controller exceptions because `filterChain.doFilter`
   was inside the `try`; that is fixed.
2. **Authorization logs with roles.**
   - Sign-in: `jenny has successfully logged in with roles [ROLE_USER] at ...` (password and Google login).
   - Every access decision: `Access GRANTED: user 'jenny' with roles [ROLE_USER] to GET /api/restaurants` (DEBUG)
     and `Access DENIED: user 'jenny' with roles [ROLE_USER] tried to access POST /api/restaurants` (WARN).
   - Admin actions: `Restaurant <id> 'Art of Coffee' created by 'boss'`.
3. **(Optional) `EntityExistsException` for an existing username.** `UserService.createUser` throws it and
   `AuthenticationController.registerUser` is now just `createUser` + success response.
4. **Lab homework**: other exception handlers (Lab 4), `role` in `UserInfoResponse` so the frontend shows the
   *Add Restaurant* menu only to admins (Lab 8).

## Security fixes on top of the lab code

| Problem in the lab code | Fix |
|---|---|
| `DELETE "/api/restaurants"` matcher does not match `/api/restaurants/{id}`, so any user could delete | matcher is `/api/restaurants/**` (test: `userCanReadButNotWrite`) |
| Logout removed the token from `tokenStore` but validation never checked it, so a logged-out token still worked | `validateJwtToken` rejects tokens not in the store (test: `logoutRevokesTheToken`) |
| Google users got the password `NO_PASSWORD`, so anyone could log in to a Google account through `/login` | random unguessable password; a Google login can't take over a local account |
| `AES` = AES/ECB (same name → same ciphertext) and one shared, non-thread-safe `Cipher` | AES-GCM with a random IV per value, new `Cipher` per call, key length checked at start-up |
| Filters were both `@Component` and `@Bean`, so they ran twice | filters are created only inside `SecurityConfig` |
| `pageSize`/`sortBy` unbounded (dump whole table, sort by any column) | `pageSize` 1–100, `sortBy` whitelist |
| User input written straight to logs (log injection) | `LogSanitizer` strips control characters |
| Generic errors could return stack traces | fallback handler returns `Internal server error` and logs the details |
| Name regex rejected "Jenny Smith" | letters with single spaces |
| Secrets in properties | everything comes from `.env` (git-ignored); `.env.example` documents it |

Also: Google ID tokens must have a verified email, the cookie lifetime follows `jwt.expiration`,
CORS allows only `https://localhost:3001`, and responses carry CSP, HSTS, `X-Frame-Options: DENY`,
`Referrer-Policy`, `Permissions-Policy` and `Cache-Control: no-store`.

## Running it

### 1. Secrets

```bash
cp src/main/resources/.env.example src/main/resources/.env
openssl rand -hex 32   # -> JWT_SECRET
openssl rand -hex 16   # -> DB_SECRET (32 characters)
```

### 2. HTTPS certificate (Lab 8)

```bash
brew install mkcert nss
mkcert -install
mkcert -pkcs12 localhost
mv localhost.p12 src/main/resources/keystore.p12   # password: changeit (git-ignored)
```

### 3. Database

- **dev** (PostgreSQL): `docker compose --env-file src/main/resources/.env up -d`
- **test** (H2): set `SPRING_PROFILES_ACTIVE=test` and the H2 lines in `.env`
  (H2 console: `https://localhost:8443/h2-console`, URL with `;CIPHER=AES`, password `filepwd userpwd`).

### 4. Backend

```bash
./mvnw spring-boot:run      # https://localhost:8443
./mvnw test                 # 18 tests, uses H2 and needs no .env
```

### 5. Make an admin (Lab 3)

Sign up `boss`, then:

```bash
docker exec -it postgres_restaurant psql -U manager -d postgres \
  -c "UPDATE user_info SET role = 'ROLE_ADMIN' WHERE username = 'boss';"
```

### 6. Frontend

```bash
cd restaurant-frontend
cp .env.example .env        # VITE_GOOGLE_CLIENT_ID = your Google OAuth client id
npm install
npm run dev                 # https://localhost:3001  (Firefox works best with self-signed certs)
```

For Google login create an OAuth client (Web application) with the authorised JavaScript origin
`https://localhost:3001`, and put the same client id in `GOOGLE_CLIENT_ID` (backend) and
`VITE_GOOGLE_CLIENT_ID` (frontend).

## API

| Method | Path | Access |
|---|---|---|
| POST | `/api/auth/signup` | public |
| POST | `/api/auth/login` | public — sets the `__Host-token` cookie |
| POST | `/api/auth/google` | public — body `{ "credential": "<Google ID token>" }` |
| GET | `/api/auth/me` | logged in — `{ username, name, role }` |
| POST | `/api/auth/logout` | public — revokes the token, clears the cookie |
| GET | `/api/restaurants?offset=0&pageSize=10&sortBy=name` | USER, ADMIN |
| GET | `/api/restaurants/{id}`, `/name/{name}`, `/location/{location}` | USER, ADMIN |
| POST / PUT | `/api/restaurants` | ADMIN |
| DELETE | `/api/restaurants/{id}` | ADMIN |

Error responses: 400 validation / bad input, 401 not logged in or bad token, 403 wrong role,
404 not found, 409 conflict, 500 generic message only.
