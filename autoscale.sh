#!/usr/bin/env bash
# Autoscaler для docker compose: держит минимум 1 реплику app,
# добавляет реплику при устойчиво высокой нагрузке и убирает при простое.
# Запуск: ./autoscale.sh  (требует docker compose v2)

set -euo pipefail

COMPOSE_FILES=("-f" "docker-compose.yml" "-f" "docker-compose.scale.yml")
SERVICE="app"
MAX_REPLICAS=4
HIGH_THRESHOLD=70
LOW_THRESHOLD=20
HIGH_STREAK=3
LOW_STREAK=10
POLL_INTERVAL=10

high_streak=0
low_streak=0

replicas() {
  docker compose "${COMPOSE_FILES[@]}" ps --status running --format json "$SERVICE" 2>/dev/null | wc -l
}

scale_to() {
  docker compose "${COMPOSE_FILES[@]}" up -d --no-deps --scale "${SERVICE}=$1" >/dev/null
}

app_cpu() {
  docker stats --no-stream --format '{{.Name}}\t{{.CPUPerc}}' \
    | awk -F'\t' -v s="$SERVICE" '
        $1 ~ ("(^|-)" s "(-[0-9]+)?$") {
          gsub(/%/, "", $2); total += $2; n++
        }
        END { if (n > 0) printf "%.0f", total / n; else print "0" }'
}

while true; do
  current=$(replicas)
  if [ "$current" -lt 1 ]; then
    echo "app is down, restoring minimum of 1 replica"
    scale_to 1
    high_streak=0
    low_streak=0
  fi
  cpu=$(app_cpu)
  if [ "$cpu" -ge "$HIGH_THRESHOLD" ]; then
    high_streak=$((high_streak + 1))
    low_streak=0
  elif [ "$cpu" -le "$LOW_THRESHOLD" ]; then
    low_streak=$((low_streak + 1))
    high_streak=0
  else
    high_streak=0
    low_streak=0
  fi
  current=$(replicas)
  if [ "$high_streak" -ge "$HIGH_STREAK" ] && [ "$current" -lt "$MAX_REPLICAS" ]; then
    echo "cpu ${cpu}% sustained, scaling app to $((current + 1))"
    scale_to $((current + 1))
    high_streak=0
    low_streak=0
  elif [ "$low_streak" -ge "$LOW_STREAK" ] && [ "$current" -gt 1 ]; then
    echo "cpu ${cpu}% idle sustained, scaling app down to $((current - 1))"
    scale_to $((current - 1))
    high_streak=0
    low_streak=0
  fi
  sleep "$POLL_INTERVAL"
done
