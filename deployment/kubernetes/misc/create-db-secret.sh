#!/usr/bin/env bash
set -euo pipefail

: "${MYSQL_USER:?MYSQL_USER must be set}"
: "${MYSQL_PASSWORD:?MYSQL_PASSWORD must be set}"
: "${MYSQL_ROOT_PASSWORD:?MYSQL_ROOT_PASSWORD must be set}"

b64() {
  printf '%s' "$1" | base64 | tr -d '\n'
}

kubectl apply -f - <<EOF
apiVersion: v1
kind: Secret
metadata:
  name: ftgo-db-secret
type: Opaque
data:
  username: "$(b64 "${MYSQL_USER}")"
  password: "$(b64 "${MYSQL_PASSWORD}")"
  root-password: "$(b64 "${MYSQL_ROOT_PASSWORD}")"
EOF
