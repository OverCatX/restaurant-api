# Restaurant API

REST API for restaurants with user accounts, JWT login, role-based access and a React frontend.

- Backend: Spring Boot 4, Java 21, PostgreSQL or H2
- Frontend: React + Vite (`restaurant-frontend/`)

## Requirements

- Java 21+
- Node.js 22+
- OpenSSL (already on macOS / Linux)
- Docker (only for PostgreSQL)

## Setup

```bash
git clone https://github.com/OverCatX/restaurant-api.git
cd restaurant-api
./setup.sh              # H2 in-memory database
# or
./setup.sh postgres     # PostgreSQL in Docker
```

`setup.sh` creates `src/main/resources/.env` with random secrets, an HTTPS certificate and an admin account, then installs the frontend packages. It prints the admin username and password at the end.

On Windows, run it from Git Bash or WSL.

## Run

Backend:

```bash
./mvnw spring-boot:run
```

Frontend (second terminal):

```bash
cd restaurant-frontend
npm run dev
```

Open https://localhost:3001

If the browser warns about the certificate, open https://localhost:8443/api/auth/me once and accept it, then reload. To avoid the warning, install mkcert (`brew install mkcert nss`), delete `src/main/resources/keystore.p12`, and run `./setup.sh` again.

## Test

```bash
./mvnw test                  # automated tests, no setup needed
./scripts/smoke-test.sh      # end-to-end checks, backend must be running
```

## Configuration

All settings are in `src/main/resources/.env` (template: `.env.example`).

| Variable | Description |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `test` = H2, `dev` = PostgreSQL |
| `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | Database connection |
| `JWT_SECRET` | JWT signing key, at least 256 bits |
| `DB_SECRET` | AES key for encrypted columns, 16 or 32 characters |
| `ADMIN_USERNAME`, `ADMIN_PASSWORD` | Admin account created at start-up if it does not exist |
| `GOOGLE_CLIENT_ID` | Google OAuth client ID (optional) |
| `CORS_ALLOWED_ORIGIN` | Frontend URL, default `https://localhost:3001` |

Google login (optional): create an OAuth client ID (Web application) in Google Cloud Console with the JavaScript origin `https://localhost:3001`. Put it in `GOOGLE_CLIENT_ID` in the backend `.env` and in `VITE_GOOGLE_CLIENT_ID` in `restaurant-frontend/.env`, then restart both.

## API

| Method | Path | Access |
|---|---|---|
| POST | `/api/auth/signup` | Public |
| POST | `/api/auth/login` | Public, sets the auth cookie |
| POST | `/api/auth/google` | Public |
| GET | `/api/auth/me` | Logged in |
| POST | `/api/auth/logout` | Public |
| GET | `/api/restaurants?offset=0&pageSize=10&sortBy=name` | User, Admin |
| GET | `/api/restaurants/{id}` | User, Admin |
| GET | `/api/restaurants/name/{name}` | User, Admin |
| GET | `/api/restaurants/location/{location}` | User, Admin |
| POST | `/api/restaurants` | Admin |
| PUT | `/api/restaurants` | Admin |
| DELETE | `/api/restaurants/{id}` | Admin |

Logs are written to `log/restaurant-api.log`.
