#!/usr/bin/env bash
set -euo pipefail

if [[ -z "${IPTV_TEST_SERVER:-}" || -z "${IPTV_TEST_USER:-}" || -z "${IPTV_TEST_PASS:-}" ]]; then
  cat >&2 <<'EOF'
Error: IPTV_TEST_SERVER, IPTV_TEST_USER, and IPTV_TEST_PASS environment variables are required.

Usage:
  IPTV_TEST_SERVER="https://example.com" IPTV_TEST_USER="user" IPTV_TEST_PASS="pass" bash e2e-suite/verify_live_smoke.sh
EOF
  exit 2
fi

BASE_URL="${IPTV_TEST_SERVER%/}"
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "${TMP_DIR}"' EXIT

require_cmd() {
  if ! command -v "$1" >/dev/null 2>&1; then
    printf '[FAIL] Missing required command: %s\n' "$1" >&2
    exit 1
  fi
}

require_cmd curl
require_cmd jq
require_cmd xmllint
require_cmd gzip
require_cmd python3

ENCODED_USER="$(python3 -c 'import os, urllib.parse; print(urllib.parse.quote(os.environ["IPTV_TEST_USER"], safe=""), end="")')"
ENCODED_PASS="$(python3 -c 'import os, urllib.parse; print(urllib.parse.quote(os.environ["IPTV_TEST_PASS"], safe=""), end="")')"

fetch_endpoint() {
  local out_file="$1"
  local url="$2"
  curl -sS -L --max-time 30 -o "${out_file}" -w '%{http_code}' "${url}"
}

printf '[INFO] Probing Xtream/M3U/XMLTV endpoints against %s (user=%s)\n' "${BASE_URL}" "${IPTV_TEST_USER}"

# 1. Auth
AUTH_FILE="${TMP_DIR}/auth.json"
AUTH_CODE="$(fetch_endpoint "${AUTH_FILE}" "${BASE_URL}/player_api.php?username=${ENCODED_USER}&password=${ENCODED_PASS}")"
if [[ "${AUTH_CODE}" != "200" ]]; then
  printf '[FAIL] 1/8 player_api.php auth returned HTTP %s\n' "${AUTH_CODE}" >&2
  exit 1
fi
jq -e '(.user_info.auth | tostring) == "1" or .user_info.auth == true' "${AUTH_FILE}" >/dev/null
printf '[PASS] 1/8 player_api.php auth (HTTP %s, %s bytes)\n' "${AUTH_CODE}" "$(wc -c < "${AUTH_FILE}")"

# 2. Live Categories
LIVE_CAT_FILE="${TMP_DIR}/live_categories.json"
LIVE_CAT_CODE="$(fetch_endpoint "${LIVE_CAT_FILE}" "${BASE_URL}/player_api.php?username=${ENCODED_USER}&password=${ENCODED_PASS}&action=get_live_categories")"
[[ "${LIVE_CAT_CODE}" == "200" ]] || { printf '[FAIL] 2/8 get_live_categories HTTP %s\n' "${LIVE_CAT_CODE}" >&2; exit 1; }
LIVE_CAT_COUNT="$(jq -e 'if type == "array" then length else error("not array") end' "${LIVE_CAT_FILE}")"
printf '[PASS] 2/8 get_live_categories (HTTP %s, %s items)\n' "${LIVE_CAT_CODE}" "${LIVE_CAT_COUNT}"

# 3. VOD Categories
VOD_CAT_FILE="${TMP_DIR}/vod_categories.json"
VOD_CAT_CODE="$(fetch_endpoint "${VOD_CAT_FILE}" "${BASE_URL}/player_api.php?username=${ENCODED_USER}&password=${ENCODED_PASS}&action=get_vod_categories")"
[[ "${VOD_CAT_CODE}" == "200" ]] || { printf '[FAIL] 3/8 get_vod_categories HTTP %s\n' "${VOD_CAT_CODE}" >&2; exit 1; }
VOD_CAT_COUNT="$(jq -e 'if type == "array" then length else error("not array") end' "${VOD_CAT_FILE}")"
printf '[PASS] 3/8 get_vod_categories (HTTP %s, %s items)\n' "${VOD_CAT_CODE}" "${VOD_CAT_COUNT}"

# 4. Series Categories
SERIES_CAT_FILE="${TMP_DIR}/series_categories.json"
SERIES_CAT_CODE="$(fetch_endpoint "${SERIES_CAT_FILE}" "${BASE_URL}/player_api.php?username=${ENCODED_USER}&password=${ENCODED_PASS}&action=get_series_categories")"
[[ "${SERIES_CAT_CODE}" == "200" ]] || { printf '[FAIL] 4/8 get_series_categories HTTP %s\n' "${SERIES_CAT_CODE}" >&2; exit 1; }
SERIES_CAT_COUNT="$(jq -e 'if type == "array" then length else error("not array") end' "${SERIES_CAT_FILE}")"
printf '[PASS] 4/8 get_series_categories (HTTP %s, %s items)\n' "${SERIES_CAT_CODE}" "${SERIES_CAT_COUNT}"

# 5. Live Streams
LIVE_STREAMS_FILE="${TMP_DIR}/live_streams.json"
LIVE_STREAMS_CODE="$(fetch_endpoint "${LIVE_STREAMS_FILE}" "${BASE_URL}/player_api.php?username=${ENCODED_USER}&password=${ENCODED_PASS}&action=get_live_streams")"
[[ "${LIVE_STREAMS_CODE}" == "200" ]] || { printf '[FAIL] 5/8 get_live_streams HTTP %s\n' "${LIVE_STREAMS_CODE}" >&2; exit 1; }
LIVE_STREAMS_COUNT="$(jq -e 'if type == "array" and length > 0 then length else error("empty or not array") end' "${LIVE_STREAMS_FILE}")"
FIRST_STREAM_ID="$(jq -r '.[0].stream_id' "${LIVE_STREAMS_FILE}")"
if [[ -z "${FIRST_STREAM_ID}" || "${FIRST_STREAM_ID}" == "null" ]]; then
  printf '[FAIL] 5/8 get_live_streams missing stream_id on first item\n' >&2
  exit 1
fi
printf '[PASS] 5/8 get_live_streams (HTTP %s, %s items, first stream_id=%s)\n' "${LIVE_STREAMS_CODE}" "${LIVE_STREAMS_COUNT}" "${FIRST_STREAM_ID}"

# 6. Short EPG
SHORT_EPG_FILE="${TMP_DIR}/short_epg.json"
SHORT_EPG_CODE="$(fetch_endpoint "${SHORT_EPG_FILE}" "${BASE_URL}/player_api.php?username=${ENCODED_USER}&password=${ENCODED_PASS}&action=get_short_epg&stream_id=${FIRST_STREAM_ID}&limit=4")"
[[ "${SHORT_EPG_CODE}" == "200" ]] || { printf '[FAIL] 6/8 get_short_epg HTTP %s\n' "${SHORT_EPG_CODE}" >&2; exit 1; }
EPG_COUNT="$(jq -e 'if (.epg_listings | type) == "array" then (.epg_listings | length) else error("missing epg_listings array") end' "${SHORT_EPG_FILE}")"
printf '[PASS] 6/8 get_short_epg (HTTP %s, %s items)\n' "${SHORT_EPG_CODE}" "${EPG_COUNT}"

# 7. XMLTV
XMLTV_RAW_FILE="${TMP_DIR}/xmltv.raw"
XMLTV_XML_FILE="${TMP_DIR}/xmltv.xml"
XMLTV_CODE="$(fetch_endpoint "${XMLTV_RAW_FILE}" "${BASE_URL}/xmltv.php?username=${ENCODED_USER}&password=${ENCODED_PASS}")"
[[ "${XMLTV_CODE}" == "200" ]] || { printf '[FAIL] 7/8 xmltv.php HTTP %s\n' "${XMLTV_CODE}" >&2; exit 1; }
if gzip -t "${XMLTV_RAW_FILE}" 2>/dev/null; then
  gzip -dc "${XMLTV_RAW_FILE}" > "${XMLTV_XML_FILE}"
else
  cp "${XMLTV_RAW_FILE}" "${XMLTV_XML_FILE}"
fi
python3 - "${XMLTV_XML_FILE}" <<'PY'
import pathlib, sys
text = pathlib.Path(sys.argv[1]).read_text(encoding="utf-8", errors="replace").lstrip()
assert text.startswith("<"), f"Expected XMLTV starting with '<', got prefix: {text[:40]!r}"
PY
xmllint --noout "${XMLTV_XML_FILE}"
printf '[PASS] 7/8 xmltv.php (HTTP %s, %s bytes XML)\n' "${XMLTV_CODE}" "$(wc -c < "${XMLTV_XML_FILE}")"

# 8. M3U Playlist
M3U_FILE="${TMP_DIR}/playlist.m3u"
M3U_CODE="$(fetch_endpoint "${M3U_FILE}" "${BASE_URL}/get.php?username=${ENCODED_USER}&password=${ENCODED_PASS}&type=m3u_plus&output=ts")"
[[ "${M3U_CODE}" == "200" ]] || { printf '[FAIL] 8/8 get.php HTTP %s\n' "${M3U_CODE}" >&2; exit 1; }
M3U_ENTRIES="$(python3 - "${M3U_FILE}" <<'PY'
import pathlib, sys
raw = pathlib.Path(sys.argv[1]).read_bytes()
text = raw.decode("utf-8", errors="replace")
if text.startswith("\ufeff"):
    text = text[1:]
lines = [ln.rstrip("\r") for ln in text.splitlines() if ln.strip()]
assert lines and lines[0].startswith("#EXTM3U"), "M3U does not start with #EXTM3U"
extinf_count = sum(1 for ln in lines if ln.startswith("#EXTINF:"))
assert extinf_count > 0, "M3U contains zero #EXTINF entries"
print(extinf_count)
PY
)"
printf '[PASS] 8/8 get.php M3U (HTTP %s, %s entries)\n' "${M3U_CODE}" "${M3U_ENTRIES}"

printf '[PASS] All 8 live smoke endpoints verified.\n'
