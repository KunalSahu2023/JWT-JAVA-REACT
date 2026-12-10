#!/usr/bin/env bash
# End-to-end test: runs the whole user journey against the REAL running backend.
# Usage:  ./e2e.sh                         (default http://localhost:8080)
#         ./e2e.sh http://localhost:9090   (other URL)
# Needs: curl + python3 (both built into macOS / Linux)

BASE="${1:-http://localhost:8080}"
API="$BASE/api"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

PASS=0
FAIL=0
GREEN=$'\e[32m'; RED=$'\e[31m'; BOLD=$'\e[1m'; RESET=$'\e[0m'

# call METHOD PATH [JSON] [extra curl args...]  -> sets $STATUS, body in $TMP/body
call() {
  local method=$1 path=$2 data=$3; shift 3
  if [[ -n "$data" ]]; then
    STATUS=$(curl -s -o "$TMP/body" -w "%{http_code}" -X "$method" "$API$path" \
      -H "Content-Type: application/json" -d "$data" "$@")
  else
    STATUS=$(curl -s -o "$TMP/body" -w "%{http_code}" -X "$method" "$API$path" "$@")
  fi
}

# json FIELD  -> prints a field from the last response body
json() {
  python3 -c "import json,sys; d=json.load(open('$TMP/body')); print(d$1)" 2>/dev/null
}

# check "description" expected actual
check() {
  if [[ "$2" == "$3" ]]; then
    echo "  ${GREEN}✔${RESET} $1"
    PASS=$((PASS + 1))
  else
    echo "  ${RED}✘ $1${RESET}  (expected: $2, got: $3)"
    echo "      body: $(head -c 200 "$TMP/body")"
    FAIL=$((FAIL + 1))
  fi
}

echo "${BOLD}SecureAuth end-to-end test against $BASE${RESET}"

# 0. Is the server up?
if ! curl -s -o /dev/null "$API/users/me"; then
  echo "${RED}Server not reachable at $BASE. Start it with ./mvnw spring-boot:run${RESET}"
  exit 1
fi

EMAIL="e2e.$(date +%s)@test.com"   # new email every run
PASSWORD="Password1"

echo "${BOLD}1. Anonymous${RESET}"
call GET /users/me ""
check "GET /users/me without token -> 401" 401 "$STATUS"
check "message = Authentication required" "Authentication required" "$(json "['message']")"

echo "${BOLD}2. Register${RESET}"
call POST /auth/register "{\"name\":\"E2E\",\"email\":\"$EMAIL\",\"password\":\"$PASSWORD\"}"
check "register new user -> 201" 201 "$STATUS"
check "new user has role USER" USER "$(json "['role']")"
call POST /auth/register "{\"name\":\"E2E\",\"email\":\"$EMAIL\",\"password\":\"$PASSWORD\"}"
check "register same email -> 409" 409 "$STATUS"
call POST /auth/register '{"name":"","email":"bad","password":"1"}'
check "register invalid data -> 400" 400 "$STATUS"
check "400 has fieldErrors.email" "Email is not valid" "$(json "['fieldErrors']['email']")"

echo "${BOLD}3. Login${RESET}"
call POST /auth/login "{\"email\":\"$EMAIL\",\"password\":\"wrong-pass\"}"
check "login wrong password -> 401" 401 "$STATUS"
call POST /auth/login "{\"email\":\"$EMAIL\",\"password\":\"$PASSWORD\"}" -c "$TMP/jar"
check "login correct -> 200" 200 "$STATUS"
TOKEN="$(json "['accessToken']")"
check "login returned an access token" yes "$([[ -n "$TOKEN" ]] && echo yes || echo no)"
check "refresh cookie was stored" yes "$(grep -q refreshToken "$TMP/jar" && echo yes || echo no)"

echo "${BOLD}4. Use the access token${RESET}"
call GET /users/me "" -H "Authorization: Bearer $TOKEN"
check "GET /users/me with token -> 200" 200 "$STATUS"
check "/me returns my email" "$EMAIL" "$(json "['email']")"
call GET /admin/users "" -H "Authorization: Bearer $TOKEN"
check "USER on /admin/users -> 403" 403 "$STATUS"
call GET /users/me "" -H "Authorization: Bearer abc.def.ghi"
check "garbage token -> 401 Invalid access token" "Invalid access token" "$(json "['message']")"

echo "${BOLD}5. Refresh (rotation + reuse detection)${RESET}"
cp "$TMP/jar" "$TMP/old-jar"                       # keep the OLD refresh token
call POST /auth/refresh "" -b "$TMP/jar" -c "$TMP/jar"
check "refresh -> 200" 200 "$STATUS"
NEW_TOKEN="$(json "['accessToken']")"
check "refresh returned a new access token" yes "$([[ -n "$NEW_TOKEN" ]] && echo yes || echo no)"
check "refresh cookie was rotated" yes "$(cmp -s "$TMP/jar" "$TMP/old-jar" && echo no || echo yes)"
call POST /auth/refresh "" -b "$TMP/old-jar"
check "re-using OLD refresh token -> 401 (reuse detected)" 401 "$STATUS"
call POST /auth/refresh "" -b "$TMP/jar"
check "NEW refresh token also killed after reuse -> 401" 401 "$STATUS"

echo "${BOLD}6. Logout${RESET}"
call POST /auth/login "{\"email\":\"$EMAIL\",\"password\":\"$PASSWORD\"}" -c "$TMP/jar2"
call POST /auth/logout "" -b "$TMP/jar2"
check "logout -> 204" 204 "$STATUS"
call POST /auth/refresh "" -b "$TMP/jar2"
check "refresh after logout -> 401" 401 "$STATUS"

echo "${BOLD}7. Admin${RESET}"
call POST /auth/login '{"email":"admin@secureauth.dev","password":"Admin@123"}'
ADMIN_TOKEN="$(json "['accessToken']")"
call GET /admin/users "" -H "Authorization: Bearer $ADMIN_TOKEN"
check "ADMIN on /admin/users -> 200" 200 "$STATUS"

echo
if [[ $FAIL -eq 0 ]]; then
  echo "${GREEN}${BOLD}All $PASS checks passed ✔${RESET}"
else
  echo "${RED}${BOLD}$FAIL failed${RESET}, $PASS passed"
fi
exit $FAIL