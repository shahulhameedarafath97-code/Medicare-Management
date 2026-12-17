#!/bin/sh
set -e

if [ -n "$DB_HOST" ] && [ -n "$DB_NAME" ]; then
  export DB_URL="jdbc:postgresql://${DB_HOST}:${DB_PORT:-5432}/${DB_NAME}"
elif [ -n "$DATABASE_URL" ] && [ -z "$DB_URL" ]; then
  # Parse postgres://user:password@host[:port]/dbname
  proto_stripped="${DATABASE_URL#*://}"
  creds="${proto_stripped%@*}"
  host_db="${proto_stripped#*@}"
  export DB_USERNAME="${DB_USERNAME:-${creds%%:*}}"
  export DB_PASSWORD="${DB_PASSWORD:-${creds#*:}}"
  host_port="${host_db%%/*}"
  db_name="${host_db#*/}"
  case "$host_port" in
    *:*) export DB_URL="jdbc:postgresql://${host_port}/${db_name}" ;;
    *)   export DB_URL="jdbc:postgresql://${host_port}:5432/${db_name}" ;;
  esac
fi

exec java -XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:+UseSerialGC -jar /app/app.jar
