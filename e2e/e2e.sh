#!/usr/bin/env bash
#
# End-to-end scenario against the built Docker image (the very image that is published).
#
# The scenario goes through the REST API like a real user would:
#   login -> categories -> income and expenses -> balance and statistics -> budget alert
#   -> transfer to another user -> export -> replace the container (a redeploy)
#   -> the data is still there.
#
# The container is started the same way as on the server: the data lives in a named
# volume, the users file is mounted read-only. The passwords are random for every run.
#
# Usage:  E2E_IMAGE=<image:tag> ./e2e/e2e.sh
# Needs:  docker, curl, jq, openssl.
# Output: $E2E_REPORT_DIR (default e2e-report): e2e.log, e2e-junit.xml, container logs.

set -uo pipefail

IMAGE="${E2E_IMAGE:?Set E2E_IMAGE to the image to test}"
REPORT_DIR="${E2E_REPORT_DIR:-e2e-report}"
READY_TIMEOUT_SECONDS="${E2E_READY_TIMEOUT_SECONDS:-90}"

RUN_ID="$$"
CONTAINER="finmanager-e2e-${RUN_ID}"
VOLUME="finmanager-e2e-data-${RUN_ID}"
WORK_DIR="$(mktemp -d)"
PAYER="payer"
PAYEE="payee"
PAYER_PASSWORD="$(openssl rand -hex 12)"
PAYEE_PASSWORD="$(openssl rand -hex 12)"
WRONG_PASSWORD="$(openssl rand -hex 12)"

mkdir -p "${REPORT_DIR}"
LOG="${REPORT_DIR}/e2e.log"
: > "${LOG}"
exec > >(tee -a "${LOG}") 2>&1

PASSED=0
FAILED=0
JUNIT_CASES=""
BASE_URL=""
STATUS=""
BODY=""

host_path() {
  if command -v cygpath > /dev/null 2>&1; then
    cygpath -m "$1"
  else
    printf '%s' "$1"
  fi
}

xml_escape() {
  local text="$1"
  text="${text//&/&amp;}"
  text="${text//</&lt;}"
  text="${text//>/&gt;}"
  text="${text//\"/&quot;}"
  printf '%s' "${text}"
}

record() {
  local name="$1" ok="$2" detail="$3"
  local escaped_name
  escaped_name="$(xml_escape "${name}")"
  if [ "${ok}" = "true" ]; then
    PASSED=$((PASSED + 1))
    echo "PASS  ${name}"
    JUNIT_CASES="${JUNIT_CASES}<testcase classname=\"e2e\" name=\"${escaped_name}\"/>"
  else
    FAILED=$((FAILED + 1))
    echo "FAIL  ${name}: ${detail}"
    JUNIT_CASES="${JUNIT_CASES}<testcase classname=\"e2e\" name=\"${escaped_name}\">"
    JUNIT_CASES="${JUNIT_CASES}<failure message=\"$(xml_escape "${detail}")\"/></testcase>"
  fi
}

# check <name> <expected> <actual>
check() {
  if [ "$2" = "$3" ]; then
    record "$1" true ""
  else
    record "$1" false "expected '$2', got '$3'"
  fi
}

# check_jq <name> <jq filter that must print true> : evaluated on the last response body
check_jq() {
  local name="$1" filter="$2" result
  result="$(printf '%s' "${BODY}" | jq -r "${filter}" 2> /dev/null || echo "invalid-json")"
  if [ "${result}" = "true" ]; then
    record "${name}" true ""
  else
    record "${name}" false "filter '${filter}' gave '${result}'; body: ${BODY:0:300}"
  fi
}

basic_header() {
  printf 'Authorization: Basic %s' "$(printf '%s:%s' "$1" "$2" | base64 | tr -d '\n')"
}

# call <method> <path> <login|-> <password|-> [json body]
# Fills STATUS and BODY. The credentials travel in the Authorization header.
call() {
  local method="$1" path="$2" login="$3" password="$4" data="${5:-}"
  local args=(-sS -X "${method}" -w '\n%{http_code}')
  if [ "${login}" != "-" ]; then
    args+=(-H "$(basic_header "${login}" "${password}")")
  fi
  if [ -n "${data}" ]; then
    args+=(-H 'Content-Type: application/json' --data "${data}")
  fi
  local response
  response="$(curl "${args[@]}" "${BASE_URL}${path}" 2> /dev/null || printf '\n000')"
  STATUS="${response##*$'\n'}"
  BODY="${response%$'\n'*}"
}

as_payer() { call "$1" "$2" "${PAYER}" "${PAYER_PASSWORD}" "${3:-}"; }
as_payee() { call "$1" "$2" "${PAYEE}" "${PAYEE_PASSWORD}" "${3:-}"; }

start_container() {
  local users_file="$1"
  docker run -d --name "${CONTAINER}" \
    -p 127.0.0.1::8080 \
    -v "${VOLUME}:/app/data" \
    -v "$(host_path "${users_file}"):/app/data/users.properties:ro" \
    "${IMAGE}" > /dev/null || return 1
  local mapping
  mapping="$(docker port "${CONTAINER}" 8080/tcp | head -n 1)"
  BASE_URL="http://127.0.0.1:${mapping##*:}"
}

wait_until_ready() {
  local waited=0
  while [ "${waited}" -lt "${READY_TIMEOUT_SECONDS}" ]; do
    call GET /api/me - -
    if [ "${STATUS}" = "401" ]; then
      return 0
    fi
    sleep 1
    waited=$((waited + 1))
  done
  return 1
}

save_container_logs() {
  docker logs "${CONTAINER}" > "${REPORT_DIR}/container-$1.log" 2>&1 || true
}

cleanup() {
  docker rm -f "${CONTAINER}" > /dev/null 2>&1 || true
  docker volume rm -f "${VOLUME}" > /dev/null 2>&1 || true
  rm -rf "${WORK_DIR}"
}

write_reports() {
  local total=$((PASSED + FAILED))
  {
    echo '<?xml version="1.0" encoding="UTF-8"?>'
    echo "<testsuite name=\"e2e\" tests=\"${total}\" failures=\"${FAILED}\">${JUNIT_CASES}</testsuite>"
  } > "${REPORT_DIR}/e2e-junit.xml"
  if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
    {
      echo "### E2E (image \`${IMAGE}\`)"
      echo
      echo "Passed: ${PASSED}, failed: ${FAILED}"
    } >> "${GITHUB_STEP_SUMMARY}"
  fi
}

finish() {
  save_container_logs final
  write_reports
  cleanup
  echo
  echo "E2E result: ${PASSED} passed, ${FAILED} failed"
}
trap finish EXIT

echo "E2E for image: ${IMAGE}"

USERS_FILE="${WORK_DIR}/users.properties"
printf '%s=%s\n%s=%s\n' "${PAYER}" "${PAYER_PASSWORD}" "${PAYEE}" "${PAYEE_PASSWORD}" > "${USERS_FILE}"
chmod 644 "${USERS_FILE}"
docker volume create "${VOLUME}" > /dev/null

# --- 1. The application starts and protects the API -----------------------------------------
if ! start_container "${USERS_FILE}" || ! wait_until_ready; then
  record "the application starts and answers" false "no HTTP answer within ${READY_TIMEOUT_SECONDS}s"
  save_container_logs failed-start
  exit 1
fi
record "the application starts and answers" true ""

call GET /api/me - -
check "request without credentials is rejected" "401" "${STATUS}"
call GET /api/me "${PAYER}" "${WRONG_PASSWORD}"
check "request with a wrong password is rejected" "401" "${STATUS}"

as_payer GET /api/me
check "login works with the generated password" "200" "${STATUS}"
check_jq "new wallet is empty" '.login == "payer" and .balance == 0'

# --- 2. Categories, operations, balance, statistics -----------------------------------------
as_payer POST /api/categories '{"type":"INCOME","name":"Salary"}'
check "income category is created" "201" "${STATUS}"
as_payer POST /api/categories '{"type":"EXPENSE","name":"Food"}'
check "expense category is created" "201" "${STATUS}"

as_payer POST /api/operations '{"type":"INCOME","category":"Salary","amount":60000,"comment":"Monthly pay"}'
check "income is added" "201" "${STATUS}"
check_jq "income is returned without alerts" '.operation.amount == 60000 and (.alerts | length) == 0'

as_payer POST /api/operations '{"type":"EXPENSE","category":"Food","amount":1500,"comment":"Groceries"}'
check "expense is added" "201" "${STATUS}"

as_payer GET /api/me
check_jq "balance is income minus expense" '.balance == 58500'

as_payer GET /api/operations
check "operations are listed" "200" "${STATUS}"
check_jq "both operations are listed" 'length == 2'

as_payer GET /api/statistics/summary
check "summary is available" "200" "${STATUS}"
check_jq "summary has correct totals" \
  '.totalIncome == 60000 and .totalExpense == 1500 and .balance == 58500'
check_jq "summary groups expenses by category" \
  '.expenseByCategory | length == 1 and .[0].category == "Food" and .[0].amount == 1500'

as_payer POST /api/operations '{"type":"EXPENSE","category":"Nope","amount":10}'
check "operation with an unknown category is refused" "true" \
  "$([ "${STATUS}" -ge 400 ] && [ "${STATUS}" -lt 500 ] && echo true || echo false)"
as_payer GET /api/me
check_jq "refused operation does not change the balance" '.balance == 58500'

# --- 3. Budget and alert ---------------------------------------------------------------------
as_payer PUT /api/budgets '{"category":"Food","limit":2000}'
check "budget is set" "200" "${STATUS}"
as_payer POST /api/operations '{"type":"EXPENSE","category":"Food","amount":1000,"comment":"Dinner"}'
check "expense over the budget is accepted" "201" "${STATUS}"
check_jq "budget alert is returned" \
  '[.alerts[] | select(.type == "BUDGET_EXCEEDED" and .category == "Food")] | length == 1'

# --- 4. Transfer between users ---------------------------------------------------------------
as_payer POST /api/transfers '{"toLogin":"payee","amount":5000,"comment":"Rent share"}'
check "transfer is created" "201" "${STATUS}"
check_jq "transfer names the recipient" '.toLogin == "payee"'
as_payer GET /api/me
check_jq "sender balance is reduced" '.balance == 52500'
as_payee GET /api/me
check_jq "recipient balance is increased" '.login == "payee" and .balance == 5000'

# --- 5. Export -------------------------------------------------------------------------------
as_payer GET /api/export/snapshot
check "snapshot is exported" "200" "${STATUS}"
check_jq "snapshot is valid JSON with data" 'type == "object" and (tostring | contains("Salary"))'
as_payer GET /api/export/operations.csv
check "operations are exported to CSV" "200" "${STATUS}"
check "CSV contains the operations" "true" \
  "$(printf '%s' "${BODY}" | grep -q 'Groceries' && echo true || echo false)"

# --- 6. A redeploy: stop, replace the container, keep the volume -----------------------------
docker stop "${CONTAINER}" > /dev/null
save_container_logs first
# SIGTERM ends the JVM with exit code 143; what matters is that the shutdown was graceful.
check "container shuts down gracefully on SIGTERM" "true" \
  "$(grep -q 'Graceful shutdown complete' "${REPORT_DIR}/container-first.log" && echo true || echo false)"
docker rm "${CONTAINER}" > /dev/null

if ! start_container "${USERS_FILE}" || ! wait_until_ready; then
  record "the replaced container starts" false "no HTTP answer within ${READY_TIMEOUT_SECONDS}s"
  exit 1
fi
record "the replaced container starts" true ""

as_payer GET /api/me
check_jq "sender balance survives the redeploy" '.balance == 52500'
as_payer GET /api/operations
check_jq "all operations survive the redeploy" 'length == 4'
as_payer GET /api/statistics/summary
check_jq "budget survives the redeploy" \
  '.budgets | length == 1 and .[0].category == "Food" and .[0].limit == 2000'
as_payee GET /api/me
check_jq "recipient balance survives the redeploy" '.balance == 5000'

# The exit code of the script is the result of the scenario.
if [ "${FAILED}" -ne 0 ]; then
  exit 1
fi
