#!/usr/bin/env bash
#
# Smoke test of the whole system (run from the repo root after `docker compose up -d`):
#   bash infra/smoke-test.sh            # parking + PSP + bank
#   bash infra/smoke-test.sh --logging  # + ELK checks
#
# Checks HTTPS on every service, Eureka registrations, gateway routing, nginx proxies, bank mTLS,
# database schemas, RabbitMQ TLS and (optionally) that logs reach Elasticsearch.

set -uo pipefail
export MSYS_NO_PATHCONV=1
cd "$(dirname "$0")/.."

CA=certs/out/ca/ca.crt
# --ssl-no-revoke: Windows curl (Schannel) cannot check revocation for our private CA
CURL=(curl -s --max-time 6 --cacert "$CA")
curl --help all 2>/dev/null | grep -q -- --ssl-no-revoke && CURL+=(--ssl-no-revoke)

pass=0; fail=0
check() { # name, expected substring, actual
  if [[ "$3" == *"$2"* ]]; then echo "  PASS  $1"; pass=$((pass+1)); else echo "  FAIL  $1  (got: ${3:0:150})"; fail=$((fail+1)); fi
}
empty() { # name, actual (must be empty)
  if [[ -z "$2" ]]; then echo "  PASS  $1"; pass=$((pass+1)); else echo "  FAIL  $1  (got: ${2:0:150})"; fail=$((fail+1)); fi
}
get()  { "${CURL[@]}" "$@"; }
code() { "${CURL[@]}" -o /dev/null -w '%{http_code}' "$@"; }

echo "== HTTPS health of every service"
for svc in parking-gateway:8080 user-service:8081 parking-service:8082 eureka-server:8761 psp-gateway:9000 \
           client-service:9001 transaction-service:9002 notification-service:9003 status-check-service:9004 \
           card-plugin:9011 qr-plugin:9012 paypal-plugin:9013 crypto-plugin:9014 bank-service:7000; do
  check "${svc%%:*}" '"status":"UP"' "$(get "https://localhost:${svc##*:}/actuator/health")"
done
check "plain HTTP is not served (9002)" "400" "$(curl -s -o /dev/null -w '%{http_code}' --max-time 4 http://localhost:9002/actuator/health)"

echo "== Eureka (all PSP services registered with the secure port only)"
apps=$(get -H "Accept: application/json" https://localhost:8761/eureka/apps)
for app in PSP-GATEWAY CLIENT-SERVICE TRANSACTION-SERVICE NOTIFICATION-SERVICE STATUS-CHECK-SERVICE CARD-PLUGIN QR-PLUGIN PAYPAL-PLUGIN CRYPTO-PLUGIN; do
  check "registered $app" "\"name\":\"$app\"" "$apps"
done
empty "no plain-HTTP port registered" "$(grep -oE '"port":\{"\$":[0-9]+,"@enabled":"true"' <<<"$apps")"

echo "== Gateways"
check "psp-gateway -> transaction-service" '"transaction-service"' "$(get https://localhost:9000/api/payments/ping)"
check "psp-gateway -> client-service" '"client-service"' "$(get https://localhost:9000/api/clients/ping)"
# parking: log in as a seed user, then call parking-service with the token
login=$(get -X POST -H "Content-Type: application/json" \
  -d '{"email":"marko.markovic@example.com","password":"Password123!"}' https://localhost:8080/api/auth/login)
check "parking-gateway -> user-service (login)" '"accessToken"' "$login"
TOKEN=$(sed -n 's/.*"accessToken":"\([^"]*\)".*/\1/p' <<<"$login")
check "parking-gateway -> parking-service (zones)" '"tariffs"' \
  "$(get -H "Authorization: Bearer $TOKEN" https://localhost:8080/api/parking/zones)"
check "parking-gateway protects other routes (401)" "401" "$(code https://localhost:8080/api/parking/zones)"

echo "== Frontends (nginx, HTTPS, /api proxy)"
check "parking-frontend /api" '"tariffs"' "$(get -H "Authorization: Bearer $TOKEN" https://localhost:4200/api/parking/zones)"
check "psp-checkout /api" '"transaction-service"' "$(get https://localhost:4201/api/payments/ping)"
check "psp-dashboard /api" '"client-service"' "$(get https://localhost:4202/api/clients/ping)"
check "bank-frontend /api" '"bank-service"' "$(get https://localhost:4203/api/payment/ping)"
for p in 4200 4201 4202 4203; do check "index.html on $p" "200" "$(code https://localhost:$p/)"; done

echo "== Bank mTLS (from inside the Docker network)"
M=(docker run --rm --network sep_default -v "$(pwd -W 2>/dev/null || pwd)/certs/out:/certs:ro" curlimages/curl -s --max-time 6 --cacert /certs/ca/ca.crt)
check "no client certificate -> 401" "401" "$("${M[@]}" -o /dev/null -w '%{http_code}' https://bank-service:7000/api/psp/ping)"
check "card-plugin certificate -> 200" '"client":"card-plugin"' "$("${M[@]}" --cert /certs/card-plugin/card-plugin.crt --key /certs/card-plugin/card-plugin.key https://bank-service:7000/api/psp/ping)"
check "qr-plugin certificate -> 200" '"client":"qr-plugin"' "$("${M[@]}" --cert /certs/qr-plugin/qr-plugin.crt --key /certs/qr-plugin/qr-plugin.key https://bank-service:7000/api/psp/ping)"
check "other service certificate -> 401" "401" "$("${M[@]}" -o /dev/null -w '%{http_code}' --cert /certs/user-service/user-service.crt --key /certs/user-service/user-service.key https://bank-service:7000/api/psp/ping)"

echo "== Databases (Flyway schema)"
tables() { docker compose exec -T "$1" psql -U "$2" -d "$3" -Atc "select string_agg(tablename, ',' order by tablename) from pg_tables where schemaname='public'"; }
check "user_db" "app_user" "$(tables user-db user_service user_db)"
check "parking_db" "parking_order,parking_session,parking_zone,session_history,tariff,vehicle" "$(tables parking-db parking_service parking_db)"
check "client_db" "client,flyway_schema_history,merchant,merchant_method_config,merchant_payment_method,payment_method,payment_method_field,psp_user" "$(tables client-db client_service client_db)"
check "transaction_db" "crypto_details,flyway_schema_history,outbox_event,payment_transaction,paypal_details,transaction_history" "$(tables transaction-db transaction_service transaction_db)"
check "bank_db" "account,bank_customer,card,exchange_rate,flyway_schema_history,merchant,mobile_session,payment" "$(tables bank-db bank_service bank_db)"

echo "== RabbitMQ"
conns=$(docker compose exec -T rabbitmq rabbitmqctl list_connections ssl ssl_protocol -q 2>/dev/null)
check "AMQP connections use TLS" "true" "$conns"
empty "no plain AMQP connection" "$(grep -w false <<<"$conns")"

echo "== Logs"
check "services log JSON (ECS)" '"service":{"name":"transaction-service"' "$(docker compose logs --no-log-prefix --tail 5 transaction-service 2>/dev/null)"
empty "no generated passwords in logs" "$(docker compose logs --no-log-prefix 2>/dev/null | grep -i "generated security password")"

if [[ "${1:-}" == "--logging" ]]; then
  echo "== ELK"
  EP=$(grep '^ELASTIC_PASSWORD=' .env | cut -d= -f2 | tr -d '\r')
  svcs=$(get -u "elastic:$EP" -H 'Content-Type: application/json' "https://localhost:9200/filebeat-*/_search?size=0" \
         -d '{"aggs":{"s":{"terms":{"field":"service.name","size":50}}}}')
  for s in parking-gateway user-service parking-service eureka-server psp-gateway client-service transaction-service \
           notification-service status-check-service card-plugin qr-plugin paypal-plugin crypto-plugin bank-service; do
    check "logs of $s in Elasticsearch" "\"key\":\"$s\"" "$svcs"
  done
  check "Kibana answers over HTTPS" "200" "$(code https://localhost:5601/api/status)"
fi

echo
echo "PASSED: $pass   FAILED: $fail"
[[ $fail -eq 0 ]]
