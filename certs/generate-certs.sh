#!/usr/bin/env bash
#
# Generates the TLS material for the whole system:
#   out/ca/ca.crt, ca.key          private root CA (created once, reused afterwards)
#   out/truststore.p12             PKCS12 truststore containing only the CA (used by every Java service)
#   out/<name>/<name>.p12          PKCS12 keystore: private key + certificate (+ CA) for Spring Boot
#   out/<name>/<name>.crt|.key     PEM files for nginx, RabbitMQ and the Elastic stack
#   out/<name>/<name>-chain.crt    certificate + CA (full chain for nginx)
#
# Usage (Git Bash on Windows, or any Linux/macOS shell):
#   bash certs/generate-certs.sh            # creates the CA if missing, (re)issues all service certificates
#   bash certs/generate-certs.sh --force-ca # also recreates the CA (all browsers must re-import it!)
#
# Requirements: openssl, keytool (from the JDK). Passwords come from ../.env.
# To run on 2 machines, every machine must use the SAME CA: copy out/ca/ privately (never via git)
# before running this script there, and put the machine IPs into EXTRA_SANS.

set -euo pipefail

# Git Bash would otherwise rewrite "/CN=..." subjects into Windows paths
export MSYS_NO_PATHCONV=1
export MSYS2_ARG_CONV_EXCL='*'

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
OUT="$SCRIPT_DIR/out"
ENV_FILE="$SCRIPT_DIR/../.env"
SERVICES_FILE="$SCRIPT_DIR/services.txt"

CA_DAYS=1825
LEAF_DAYS=365

if [[ -f "$ENV_FILE" ]]; then
  set -a
  # shellcheck disable=SC1090
  source <(tr -d '\r' < "$ENV_FILE")
  set +a
fi
: "${KEYSTORE_PASSWORD:?KEYSTORE_PASSWORD is not set (copy .env.example to .env)}"
: "${TRUSTSTORE_PASSWORD:?TRUSTSTORE_PASSWORD is not set (copy .env.example to .env)}"
EXTRA_SANS="${EXTRA_SANS:-}"

command -v openssl >/dev/null || { echo "openssl not found"; exit 1; }
KEYTOOL="keytool"
if [[ -n "${JAVA_HOME:-}" && -x "$JAVA_HOME/bin/keytool" ]]; then KEYTOOL="$JAVA_HOME/bin/keytool"; fi
command -v "$KEYTOOL" >/dev/null || [[ -x "$KEYTOOL" ]] || { echo "keytool not found (install a JDK)"; exit 1; }

mkdir -p "$OUT/ca"
# Work with relative paths: native Windows openssl/keytool do not understand /c/... paths
cd "$OUT"

# ---------------------------------------------------------------- CA
if [[ "${1:-}" == "--force-ca" ]]; then
  rm -f "ca/ca.key" "ca/ca.crt" "ca/ca.srl"
fi

if [[ ! -f "ca/ca.key" ]]; then
  echo ">> Creating root CA"
  openssl genrsa -out "ca/ca.key" 4096 2>/dev/null
  openssl req -x509 -new -sha256 -days "$CA_DAYS" \
    -key "ca/ca.key" \
    -subj "/CN=SEP Root CA/O=SEP Project" \
    -addext "basicConstraints=critical,CA:TRUE" \
    -addext "keyUsage=critical,keyCertSign,cRLSign" \
    -out "ca/ca.crt"
else
  echo ">> Reusing existing root CA ($OUT/ca/ca.crt)"
fi

# ---------------------------------------------------------------- truststore
echo ">> Creating truststore"
rm -f "truststore.p12"
"$KEYTOOL" -importcert -noprompt \
  -alias sep-root-ca \
  -file "ca/ca.crt" \
  -keystore "truststore.p12" \
  -storetype PKCS12 \
  -storepass "$TRUSTSTORE_PASSWORD" >/dev/null

# ---------------------------------------------------------------- service certificates
INVENTORY="inventory.txt"
echo "# Generated $(date -u +%Y-%m-%dT%H:%M:%SZ)" > "$INVENTORY"

while read -r name extra || [[ -n "${name:-}" ]]; do
  name="${name%$'\r'}"; extra="${extra%$'\r'}"
  [[ -z "$name" || "$name" == \#* ]] && continue

  dir="$name"
  mkdir -p "$dir"

  san="DNS:$name,DNS:localhost,DNS:host.docker.internal,IP:127.0.0.1"
  for e in $extra; do san="$san,DNS:$e"; done
  [[ -n "$EXTRA_SANS" ]] && san="$san,$EXTRA_SANS"

  echo ">> $name"
  openssl genrsa -out "$dir/$name.key" 2048 2>/dev/null
  openssl req -new -key "$dir/$name.key" -subj "/CN=$name/O=SEP Project" -out "$dir/$name.csr"

  cat > "$dir/ext.cnf" <<EOF
basicConstraints=critical,CA:FALSE
keyUsage=critical,digitalSignature,keyEncipherment
extendedKeyUsage=serverAuth,clientAuth
subjectAltName=$san
EOF

  openssl x509 -req -sha256 -days "$LEAF_DAYS" \
    -in "$dir/$name.csr" \
    -CA "ca/ca.crt" -CAkey "ca/ca.key" -CAcreateserial \
    -extfile "$dir/ext.cnf" \
    -out "$dir/$name.crt" 2>/dev/null

  cat "$dir/$name.crt" "ca/ca.crt" > "$dir/$name-chain.crt"
  cp "ca/ca.crt" "$dir/ca.crt"

  openssl pkcs12 -export \
    -name "$name" \
    -inkey "$dir/$name.key" \
    -in "$dir/$name.crt" \
    -certfile "ca/ca.crt" \
    -out "$dir/$name.p12" \
    -passout "pass:$KEYSTORE_PASSWORD"

  rm -f "$dir/$name.csr" "$dir/ext.cnf"

  {
    echo "$name"
    openssl x509 -in "$dir/$name.crt" -noout -enddate | sed 's/^/  /'
    echo "  SAN: $san"
  } >> "$INVENTORY"
done < "$SERVICES_FILE"

echo
echo "Done. Inventory: $OUT/inventory.txt"
echo "Trust the CA in your browser (Windows, current user):"
CA_DIR_WIN="$(cd ca && (pwd -W 2>/dev/null || pwd))"
echo "  certutil -user -addstore Root \"$CA_DIR_WIN/ca.crt\""
