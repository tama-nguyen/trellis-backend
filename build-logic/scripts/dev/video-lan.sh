#!/usr/bin/env bash
# Starts the backend, the video-transcript and video-translation workers and the web dev server so a
# phone on the same Wi-Fi can open the video-study feature. DEV ONLY: the keys below are throwaway
# local values. Server translation needs TRELLIS_ANTHROPIC_API_KEY in the environment of `up`;
# without it the translation worker still runs and answers every request NOT_CONFIGURED.
# Hosted captions (Supadata, tried first for phones and tablets) read TRELLIS_SUPADATA_API_KEY, or
# else the one-line key file $BACKEND_DIR/supadata, bare or NAME=key (keep it out of git); without either the
# transcript worker asks YouTube only.
#
#   video-lan.sh up [--https]   start what is not running yet, print the phone URL
#   video-lan.sh down           stop the four processes (docker is left alone)
#   video-lan.sh status         what listens where
#   video-lan.sh logs <backend|web|worker|translator>   follow a log
#
# The browser only calls same-origin /api/*, which Next proxies to the backend, so only the web port
# has to be reachable from the phone; backend and worker stay on localhost.
set -euo pipefail

# ---- checkouts (override with env vars) ---------------------------------------------------------
BACKEND_DIR="${TRELLIS_VIDEO_BACKEND_DIR:-/Users/tam/Documents/projects/trellis-backend}"
AI_DIR="${TRELLIS_VIDEO_AI_DIR:-/Users/tam/Documents/projects/trellis-ai}"
WEB_DIR="${TRELLIS_VIDEO_WEB_DIR:-/Users/tam/Documents/projects/trellis-web}"

# ---- ports ----------------------------------------------------------------------------------------
BACKEND_PORT=8080
ACTUATOR_PORT=8081
WEB_PORT=3000
WORKER_HEALTH_PORT=9464
TRANSLATOR_HEALTH_PORT=9465
KAFKA_PORT=19092
POSTGRES_PORT=15432

# ---- dev-only values (never reuse outside a local machine) -----------------------------------------
DEV_DB_NAME="trellis_tl7"
DEV_INTERNAL_KEY="dev-local-transcript-key"
DEV_DELEGATED_USER_ID="4"
ALL_INTERFACES="0.0.0.0"
VIDEO_PATH="/vi/video"
# The Wi-Fi interfaces to try, in order, when looking for the Mac's LAN address.
LAN_INTERFACES=(en0 en1)
KAFKA_CONTAINER="trellis-kafka-1"
# The broker's in-container listener (compose.yml); 9092 inside the container is not advertised.
KAFKA_INTERNAL_BOOTSTRAP="kafka:29092"
# Topics the workers consume, with their dead-letter topics; created here so `up` needs no setup job.
VIDEO_TOPICS=(video.transcript.requested video.transcript.translation.requested)
DLQ_SUFFIX=".dlq"

# ---- state ----------------------------------------------------------------------------------------
STATE_DIR="${TMPDIR:-/tmp}/trellis-video-lan"
CERT_DIR="${STATE_DIR}/certs"
WAIT_SECONDS_BACKEND=240
WAIT_SECONDS_WEB=90
WAIT_SECONDS_WORKER=60

log() { printf '[video-lan] %s\n' "$*"; }
die() { printf '[video-lan] error: %s\n' "$*" >&2; exit 1; }

lan_ip() {
  local iface ip
  for iface in "${LAN_INTERFACES[@]}"; do
    ip=$(ipconfig getifaddr "$iface" 2>/dev/null || true)
    if [[ -n "$ip" ]]; then printf '%s' "$ip"; return 0; fi
  done
  return 1
}

port_open() { lsof -nP -iTCP:"$1" -sTCP:LISTEN >/dev/null 2>&1; }

# Gradle and npm start grandchildren (the JVM, the next server), so stop the whole tree.
kill_tree() {
  local pid=$1 child
  for child in $(pgrep -P "$pid" 2>/dev/null || true); do kill_tree "$child"; done
  kill "$pid" 2>/dev/null || true
}

pid_file() { printf '%s/%s.pid' "$STATE_DIR" "$1"; }
log_file() { printf '%s/%s.log' "$STATE_DIR" "$1"; }

# Runs a command detached, remembering its pid so `down` can stop it.
spawn() {
  local name=$1 dir=$2
  shift 2
  (cd "$dir" && nohup "$@" >"$(log_file "$name")" 2>&1 </dev/null & echo $! >"$(pid_file "$name")")
}

wait_for() {
  local label=$1 url=$2 seconds=$3 insecure=${4:-}
  local deadline=$((SECONDS + seconds))
  while ((SECONDS < deadline)); do
    # -k: the dev certificate is not trusted by this Mac's curl in https mode.
    if curl -sf ${insecure:+-k} -o /dev/null "$url"; then log "$label is up"; return 0; fi
    sleep 2
  done
  die "$label did not answer at $url within ${seconds}s (see: video-lan.sh logs ...)"
}

ensure_docker() {
  if port_open "$POSTGRES_PORT" && port_open "$KAFKA_PORT"; then return 0; fi
  log "starting postgres and kafka"
  docker compose -f "$BACKEND_DIR/build-logic/docker/compose.yml" --profile full up -d --wait postgres kafka
}

start_backend() {
  if port_open "$BACKEND_PORT"; then log "backend already on :$BACKEND_PORT"; return 0; fi
  log "starting backend (first start compiles; this can take minutes)"
  JAVA_HOME=$(/usr/libexec/java_home -v 21) \
  TRELLIS_DB_URL="jdbc:postgresql://localhost:${POSTGRES_PORT}/${DEV_DB_NAME}" \
  TRELLIS_EVENTS_TRANSPORT=kafka \
  TRELLIS_INTERNAL_KEY="$DEV_INTERNAL_KEY" \
    spawn backend "$BACKEND_DIR" ./gradlew :trellis-app:bootRun
  wait_for backend "http://localhost:${ACTUATOR_PORT}/actuator/health/readiness" "$WAIT_SECONDS_BACKEND"
}

ensure_topics() {
  local topic
  for topic in "${VIDEO_TOPICS[@]}"; do
    for name in "$topic" "${topic}${DLQ_SUFFIX}"; do
      docker exec "$KAFKA_CONTAINER" /opt/kafka/bin/kafka-topics.sh --bootstrap-server "$KAFKA_INTERNAL_BOOTSTRAP" \
        --create --if-not-exists --topic "$name" --partitions 1 --replication-factor 1 >/dev/null 2>&1 \
        || log "could not create topic $name (is $KAFKA_CONTAINER running?)"
    done
  done
}

start_translator() {
  if curl -sf -o /dev/null "http://127.0.0.1:${TRANSLATOR_HEALTH_PORT}/health/ready"; then
    log "translator already running"
    return 0
  fi
  [[ -n "${TRELLIS_ANTHROPIC_API_KEY:-}" ]] || log "TRELLIS_ANTHROPIC_API_KEY is not set: server translations will report NOT_CONFIGURED"
  log "starting video-translation worker"
  TRELLIS_EVENTS_TRANSPORT=kafka \
  TRELLIS_KAFKA_BOOTSTRAP_SERVERS="localhost:${KAFKA_PORT}" \
  TRELLIS_API_URL="http://localhost:${BACKEND_PORT}" \
  TRELLIS_API_INTERNAL_KEY="$DEV_INTERNAL_KEY" \
  TRELLIS_API_DELEGATED_USER_ID="$DEV_DELEGATED_USER_ID" \
  TRELLIS_HEALTH_PORT="$TRANSLATOR_HEALTH_PORT" \
    spawn translator "$AI_DIR" uv run trellis worker run video-translation
  wait_for translator "http://127.0.0.1:${TRANSLATOR_HEALTH_PORT}/health/ready" "$WAIT_SECONDS_WORKER"
}

start_worker() {
  if curl -sf -o /dev/null "http://127.0.0.1:${WORKER_HEALTH_PORT}/health/ready"; then
    log "worker already running"
    return 0
  fi
  local key_file="$BACKEND_DIR/supadata" exported_key=no
  if [[ -z "${TRELLIS_SUPADATA_API_KEY:-}" && -s "$key_file" ]]; then
    # Read, never echoed; exported only while the worker is spawned. The file may hold the bare
    # key or a NAME=key line, so keep what follows the last "=".
    TRELLIS_SUPADATA_API_KEY="$(tr -d '[:space:]' < "$key_file")"
    TRELLIS_SUPADATA_API_KEY="${TRELLIS_SUPADATA_API_KEY##*=}"
    export TRELLIS_SUPADATA_API_KEY
    exported_key=yes
  fi
  if [[ -n "${TRELLIS_SUPADATA_API_KEY:-}" ]]; then
    log "hosted captions enabled for phones and tablets"
  else
    log "hosted captions disabled: no TRELLIS_SUPADATA_API_KEY and no $key_file"
  fi
  log "starting video-transcript worker"
  TRELLIS_EVENTS_TRANSPORT=kafka \
  TRELLIS_KAFKA_BOOTSTRAP_SERVERS="localhost:${KAFKA_PORT}" \
  TRELLIS_API_URL="http://localhost:${BACKEND_PORT}" \
  TRELLIS_API_INTERNAL_KEY="$DEV_INTERNAL_KEY" \
  TRELLIS_API_DELEGATED_USER_ID="$DEV_DELEGATED_USER_ID" \
    spawn worker "$AI_DIR" uv run trellis worker run video-transcript
  if [[ "$exported_key" == yes ]]; then unset TRELLIS_SUPADATA_API_KEY; fi
  wait_for worker "http://127.0.0.1:${WORKER_HEALTH_PORT}/health/ready" "$WAIT_SECONDS_WORKER"
}

start_web() {
  local ip=$1 https=$2 scheme=http
  local -a https_args=()
  if port_open "$WEB_PORT"; then log "web already on :$WEB_PORT (stop it with 'down' to change mode)"; return 0; fi
  if [[ "$https" == yes ]]; then
    command -v mkcert >/dev/null || die "https mode needs mkcert: brew install mkcert (then: mkcert -install)"
    mkdir -p "$CERT_DIR"
    mkcert -key-file "$CERT_DIR/key.pem" -cert-file "$CERT_DIR/cert.pem" "$ip" localhost 127.0.0.1 >/dev/null 2>&1
    https_args=(--experimental-https --experimental-https-key "$CERT_DIR/key.pem" --experimental-https-cert "$CERT_DIR/cert.pem")
    scheme=https
  fi
  log "starting web on ${ALL_INTERFACES}:${WEB_PORT} (${scheme})"
  # Next blocks dev assets/HMR from any host but localhost unless it is listed (next.config.ts).
  TRELLIS_DEV_ALLOWED_ORIGINS="$ip" \
    spawn web "$WEB_DIR" npm exec -- next dev --turbopack -H "$ALL_INTERFACES" -p "$WEB_PORT" ${https_args[@]+"${https_args[@]}"}
  wait_for web "${scheme}://localhost:${WEB_PORT}${VIDEO_PATH}" "$WAIT_SECONDS_WEB" insecure
}

cmd_up() {
  local https=no
  [[ "${1:-}" == "--https" ]] && https=yes
  mkdir -p "$STATE_DIR"
  local ip
  ip=$(lan_ip) || die "no LAN address on ${LAN_INTERFACES[*]}; join the Wi-Fi first"
  ensure_docker
  ensure_topics
  start_backend
  start_worker
  start_translator
  start_web "$ip" "$https"
  local scheme=http
  [[ "$https" == yes ]] && scheme=https
  log "open on the iPhone (same Wi-Fi): ${scheme}://${ip}:${WEB_PORT}${VIDEO_PATH}"
  log "logs and pids: $STATE_DIR"
}

cmd_down() {
  local name pid port
  for name in web translator worker backend; do
    if [[ -f "$(pid_file "$name")" ]]; then
      pid=$(<"$(pid_file "$name")")
      kill_tree "$pid"
      rm -f "$(pid_file "$name")"
      log "stopped $name"
    fi
  done
  # Anything we started that outlived its parent (a detached JVM or next server) still holds a port.
  for port in "$WEB_PORT" "$BACKEND_PORT"; do
    if [[ -d "$STATE_DIR" ]] && port_open "$port"; then
      log "port $port is still held; stopping its listener"
      lsof -nP -tiTCP:"$port" -sTCP:LISTEN | xargs kill 2>/dev/null || true
    fi
  done
}

cmd_status() {
  local ip="n/a"
  ip=$(lan_ip || echo n/a)
  port_open "$BACKEND_PORT" && log "backend  :$BACKEND_PORT up" || log "backend  :$BACKEND_PORT down"
  port_open "$WEB_PORT" && log "web      :$WEB_PORT up (LAN $ip)" || log "web      :$WEB_PORT down"
  curl -sf -o /dev/null "http://127.0.0.1:${WORKER_HEALTH_PORT}/health/ready" \
    && log "worker   :$WORKER_HEALTH_PORT ready" || log "worker   :$WORKER_HEALTH_PORT down"
  curl -sf -o /dev/null "http://127.0.0.1:${TRANSLATOR_HEALTH_PORT}/health/ready" \
    && log "translator :$TRANSLATOR_HEALTH_PORT ready" || log "translator :$TRANSLATOR_HEALTH_PORT down"
}

cmd_logs() {
  case "${1:-}" in
    backend | web | worker | translator) tail -f "$(log_file "$1")" ;;
    *) die "usage: video-lan.sh logs <backend|web|worker|translator>" ;;
  esac
}

case "${1:-}" in
  up) shift; cmd_up "$@" ;;
  down) cmd_down ;;
  status) cmd_status ;;
  logs) shift; cmd_logs "$@" ;;
  *) die "usage: video-lan.sh up [--https] | down | status | logs <backend|web|worker|translator>" ;;
esac
