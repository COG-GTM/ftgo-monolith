#!/usr/bin/env bash
set -euo pipefail

: "${MYSQL_USER:?MYSQL_USER must be set}"
: "${MYSQL_PASSWORD:?MYSQL_PASSWORD must be set}"
: "${MYSQL_ROOT_PASSWORD:?MYSQL_ROOT_PASSWORD must be set}"

kubectl create secret generic ftgo-db-secret \
  --from-literal=username="${MYSQL_USER}" \
  --from-literal=password="${MYSQL_PASSWORD}" \
  --from-literal=root-password="${MYSQL_ROOT_PASSWORD}"