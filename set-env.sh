if [ -z "$DOCKER_HOST_IP" ] ; then
    if [ -z "$DOCKER_HOST" ] ; then
      export DOCKER_HOST_IP=`hostname`
    else
      echo using ${DOCKER_HOST?}
      XX=${DOCKER_HOST%\:*}
      export DOCKER_HOST_IP=${XX#tcp\:\/\/}
    fi
fi

echo DOCKER_HOST_IP is $DOCKER_HOST_IP
export COMPOSE_HTTP_TIMEOUT=240

# Order API account used by docker-compose and the end-to-end tests; random unless already set
export FTGO_E2E_ADMIN_USERNAME=${FTGO_E2E_ADMIN_USERNAME:-e2e-admin}
export FTGO_E2E_ADMIN_PASSWORD=${FTGO_E2E_ADMIN_PASSWORD:-$(head -c 16 /dev/urandom | od -An -tx1 | tr -d ' \n')}
