#! /bin/bash -e

if ! kubectl get secret ftgo-db-secret >/dev/null 2>&1; then
  echo "Error: Secret 'ftgo-db-secret' does not exist. Provision it first (see deployment/kubernetes/misc/create-db-secret.sh)." >&2
  exit 1
fi

kubectl apply -f <(cat deployment/kubernetes/stateful-services/*.yml)

./deployment/kubernetes/scripts/kubernetes-wait-for-ready-pods.sh ftgo-mysql-0

kubectl apply -f <(cat */src/deployment/kubernetes/*.yml)
