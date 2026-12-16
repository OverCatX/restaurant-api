#!/usr/bin/env bash
# End-to-end check of a RUNNING backend (start it first with ./mvnw spring-boot:run).
# Uses the admin account from src/main/resources/.env.
set -uo pipefail
cd "$(dirname "$0")/.."

API=${API:-https://localhost:8443}
ENV_FILE=src/main/resources/.env
ADMIN_USER=$(grep -E '^ADMIN_USERNAME=' "$ENV_FILE" | cut -d= -f2-)
ADMIN_PASS=$(grep -E '^ADMIN_PASSWORD=' "$ENV_FILE" | cut -d= -f2-)
TMP=$(mktemp -d); trap 'rm -rf "$TMP"' EXIT
USER_NAME="smoke$RANDOM$RANDOM"
PASSED=0; FAILED=0

# request METHOD PATH [JSON] [COOKIE_JAR] -> sets $CODE and $BODY
request() {
  # works with the old bash 3.2 on macOS (no empty arrays under set -u)
  local jar=${4:-$TMP/no-cookies}
  [[ -n ${4:-} ]] || : > "$jar"
  if [[ -n ${3:-} ]]; then
    BODY=$(curl -sk -o - -w '\n%{http_code}' -X "$1" "$API$2" -H 'Content-Type: application/json' \
           -d "$3" -b "$jar" -c "$jar" -D "$TMP/headers")
  else
    BODY=$(curl -sk -o - -w '\n%{http_code}' -X "$1" "$API$2" -b "$jar" -c "$jar" -D "$TMP/headers")
  fi
  CODE=$(tail -n1 <<<"$BODY"); BODY=$(sed '$d' <<<"$BODY")
}

check() { # check "description" EXPECTED_CODE [text that must be in the body]
  if [[ $CODE == "$2" && ( -z ${3:-} || $BODY == *"$3"* ) ]]; then
    printf '  \033[32mPASS\033[0m %s\n' "$1"; PASSED=$((PASSED+1))
  else
    printf '  \033[31mFAIL\033[0m %s (got %s: %s)\n' "$1" "$CODE" "${BODY:0:120}"; FAILED=$((FAILED+1))
  fi
}

echo "Smoke test against $API"
U="$TMP/user"; A="$TMP/admin"

echo "Lab 2/4 - signup, validation, login"
request POST /api/auth/signup '{"username":"ab","password":"x","name":"Smoke"}'
check "invalid signup -> 400 with field errors" 400 "Username must be"
request POST /api/auth/signup "{\"username\":\"$USER_NAME\",\"password\":\"password123\",\"name\":\"Smoke Tester\"}"
check "signup" 200 "registered"
request POST /api/auth/signup "{\"username\":\"$USER_NAME\",\"password\":\"password123\",\"name\":\"Smoke Tester\"}"
check "duplicate username -> 400" 400 "already taken"
request POST /api/auth/login "{\"username\":\"$USER_NAME\",\"password\":\"wrong-pass\"}"
check "wrong password -> 401" 401
request POST /api/auth/login "{\"username\":\"$USER_NAME\",\"password\":\"password123\"}" "$U"
check "login" 200 "Successfully logged in"
grep -qi 'set-cookie: __Host-token=.*Secure.*HttpOnly.*SameSite=Strict' "$TMP/headers" \
  && { CODE=ok; BODY=; check "cookie is __Host-, Secure, HttpOnly, SameSite=Strict" ok; } \
  || { CODE=missing; BODY=$(grep -i set-cookie "$TMP/headers"); check "cookie flags" ok; }

echo "Lab 3 - role-based access"
request GET /api/restaurants
check "no cookie -> 401" 401
request GET /api/auth/me "" "$U"
check "/me returns role" 200 '"role":"ROLE_USER"'
request GET /api/restaurants "" "$U"
check "user can list restaurants" 200 '"content"'
request POST /api/restaurants '{"name":"Nope","rating":4,"location":"X"}' "$U"
check "user cannot add a restaurant -> 403" 403

echo "Lab 4/6 - admin, errors, pagination"
request POST /api/auth/login "{\"username\":\"$ADMIN_USER\",\"password\":\"$ADMIN_PASS\"}" "$A"
check "admin login" 200
NAME="Smoke Cafe $RANDOM"
request POST /api/restaurants "{\"name\":\"$NAME\",\"rating\":4.5,\"location\":\"Bangkhen\"}" "$A"
check "admin adds a restaurant" 200 "\"name\":\"$NAME\""
ID=$(sed -E 's/.*"id":"([^"]+)".*/\1/' <<<"$BODY")
request POST /api/restaurants "{\"name\":\"$NAME\",\"rating\":4,\"location\":\"Bangkhen\"}" "$A"
check "duplicate restaurant name -> 400" 400
request POST /api/restaurants '{"name":"Too Good","rating":9,"location":"X"}' "$A"
check "rating 9 -> 400" 400 "Rating cannot exceed 5"
request GET "/api/restaurants?offset=0&pageSize=1" "" "$A"
check "pagination pageSize=1" 200 '"size":1'
request GET "/api/restaurants?pageSize=100000" "" "$A"
check "pageSize too big -> 400" 400
request GET /api/restaurants/not-a-uuid "" "$A"
check "bad id -> 400" 400
request DELETE "/api/restaurants/$ID" "" "$U"
check "user cannot delete -> 403" 403
request DELETE "/api/restaurants/$ID" "" "$A"
check "admin deletes" 200
request GET "/api/restaurants/$ID" "" "$A"
check "deleted restaurant -> 404" 404

echo "Homework - JWT errors handled by GlobalExceptionHandler"
BODY=$(curl -sk -w '\n%{http_code}' "$API/api/restaurants" -b "__Host-token=not.a.jwt"); CODE=$(tail -n1 <<<"$BODY"); BODY=$(sed '$d' <<<"$BODY")
check "garbage token -> 401" 401 "Invalid JWT token"

echo "Lab 8 - headers, CORS, logout"
request GET /api/restaurants "" "$U"
grep -qi '^content-security-policy:' "$TMP/headers" && grep -qi '^strict-transport-security:' "$TMP/headers" \
  && grep -qi '^x-frame-options: DENY' "$TMP/headers"; CODE=$([[ $? == 0 ]] && echo ok || echo missing); BODY=
check "CSP, HSTS and X-Frame-Options headers" ok
CODE=$(curl -sk -o /dev/null -w '%{http_code}' -X OPTIONS "$API/api/restaurants" \
  -H 'Origin: https://evil.example' -H 'Access-Control-Request-Method: GET'); BODY=
check "CORS rejects other origins" 403
cp "$U" "$TMP/old-cookie"
request POST /api/auth/logout "" "$U"
check "logout" 200
BODY=$(curl -sk -w '\n%{http_code}' "$API/api/restaurants" -b "$TMP/old-cookie"); CODE=$(tail -n1 <<<"$BODY"); BODY=$(sed '$d' <<<"$BODY")
check "old token is revoked after logout -> 401" 401 "no longer valid"

echo
echo "Passed: $PASSED  Failed: $FAILED"
[[ $FAILED == 0 ]]
