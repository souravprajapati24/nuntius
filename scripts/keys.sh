#!/usr/bin/env bash

# Usage:
#   scripts/keys.sh create-client <client-name>
#   scripts/keys.sh create-operator
#   scripts/keys.sh rotate-client <client-name>
#   scripts/keys.sh rotate-operator
#
# Database settings come from DB_URL, DB_USER and DB_PASSWORD (defaults match docker-compose on localhost).
set -euo pipefail

cd "$(dirname "$0")/.."

JAR="target/nuntius.jar"

usage() {
  echo "Usage: scripts/keys.sh create-client <name> | create-operator | rotate-client <name> | rotate-operator" >&2
}

if [[ ! -f "$JAR" ]]; then
  echo "Build first: mvn -B -DskipTests package" >&2
  exit 1
fi

command="${1:-}"
args=(
  "--spring.main.web-application-type=none"
  "--spring.main.banner-mode=off"
  "--logging.level.root=ERROR"
  "--app.roles=none"
)

case "$command" in
  create-client|rotate-client)
    if [[ $# -ne 2 ]]; then usage; exit 2; fi
    args+=("--app.cli.command=$command" "--app.cli.client-name=$2")
    ;;
  create-operator|rotate-operator)
    if [[ $# -ne 1 ]]; then usage; exit 2; fi
    args+=("--app.cli.command=$command")
    ;;
  *)
    usage
    exit 2
    ;;
esac

exec java -jar "$JAR" "${args[@]}"