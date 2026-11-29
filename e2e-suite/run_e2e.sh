#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
cd "${REPO_ROOT}"

if [[ -z "${ANDROID_HOME:-}" && -f "${REPO_ROOT}/local.properties" ]]; then
  sdk_from_props="$(grep -E '^sdk\.dir=' "${REPO_ROOT}/local.properties" | head -n1 | cut -d'=' -f2- | tr -d '\r' || true)"
  if [[ -n "${sdk_from_props}" ]]; then
    export ANDROID_HOME="${sdk_from_props}"
  fi
fi
export ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
if [[ -n "${JAVA_HOME:-}" ]]; then
  export PATH="${JAVA_HOME}/bin:${PATH}"
fi
if [[ -n "${ANDROID_HOME:-}" ]]; then
  export PATH="${ANDROID_HOME}/platform-tools:${ANDROID_HOME}/cmdline-tools/latest/bin:${ANDROID_HOME}/build-tools/34.0.0:${PATH}"
fi

usage() {
  cat <<'EOF'
Usage: bash e2e-suite/run_e2e.sh [OPTIONS]

Options:
  -h, --help        Show this help message and exit 0.
  --self-check      Validate shell scripts, fixtures (JSON/XML/GZ/M3U), Kotlin harness files,
                    and run credential hygiene check (warn-skip if app/src/main is absent).
  --skip-apk        Run strict credential hygiene check + Gradle JVM 4-tier E2E suite (skip APK build).
  --tests-only      Run Gradle JVM 4-tier E2E suite only.
  --live            Additive flag: run verify_live_smoke.sh after the selected pipeline
                    (or after the full default pipeline if passed alone).
  --live-only       Run verify_live_smoke.sh only (requires IPTV_TEST_SERVER/USER/PASS env vars).

Default (no flags):
  1. Strict Credential Hygiene Check on app/src/main
  2. APK Build (./gradlew assembleDebug) & Manifest Inspection (apkanalyzer manifest print)
  3. Deterministic JVM 4-Tier E2E Suite (./gradlew testDebugUnitTest -Pe2eTests=true --tests "com.iptvmaster.e2e.*")
EOF
}

log_info() {
  printf '[INFO] %s\n' "$*"
}

log_pass() {
  printf '[PASS] %s\n' "$*"
}

log_warn() {
  printf '[WARN] %s\n' "$*"
}

log_fail() {
  printf '[FAIL] %s\n' "$*" >&2
}

credential_hygiene_check() {
  local allow_missing="${1:-false}"
  local target_dir="${REPO_ROOT}/app/src/main"

  log_info "Running Credential Hygiene Check on ${target_dir}..."
  if [[ ! -d "${target_dir}" ]]; then
    if [[ "${allow_missing}" == "true" ]]; then
      log_warn "app/src/main not found yet — skipping credential hygiene scan in --self-check mode"
      return 0
    else
      log_fail "Required directory ${target_dir} does not exist"
      return 1
    fi
  fi

  local found=0
  local hits

  # Check for private keys or non-empty hardcoded credentials in app/src/main
  if hits="$(grep -rnE -- "BEGIN (RSA|EC|DSA|OPENSSH )?PRIVATE KEY" "${target_dir}" 2>/dev/null)"; then
    log_fail "Private key material matched in app/src/main:"
    printf '%s\n' "${hits}" >&2
    found=1
  fi

  # Optional caller-supplied comma-separated patterns via IPTV_FORBIDDEN_PATTERNS
  if [[ -n "${IPTV_FORBIDDEN_PATTERNS:-}" ]]; then
    local IFS=','
    for pattern in ${IPTV_FORBIDDEN_PATTERNS}; do
      [[ -z "${pattern}" ]] && continue
      if hits="$(grep -rnF -- "${pattern}" "${target_dir}" 2>/dev/null)"; then
        log_fail "Forbidden pattern matched in app/src/main:"
        printf '%s\n' "${hits}" >&2
        found=1
      fi
    done
  fi

  if [[ "${found}" -ne 0 ]]; then
    return 1
  fi

  log_pass "Credential Hygiene Check passed (0 matches in app/src/main)"
}

self_check() {
  log_info "Running E2E-M1 --self-check..."

  # 1. Shell script syntax checks
  bash -n "${SCRIPT_DIR}/run_e2e.sh"
  bash -n "${SCRIPT_DIR}/verify_live_smoke.sh"
  log_pass "Shell syntax check passed (run_e2e.sh, verify_live_smoke.sh)"

  # 2. Xtream JSON fixtures
  local xtream_dir="${SCRIPT_DIR}/fixtures/xtream"
  local required_json=(
    "auth_valid.json"
    "auth_disabled.json"
    "auth_string_bool_variants.json"
    "categories_live.json"
    "categories_vod.json"
    "categories_series.json"
    "live_streams.json"
    "vod_streams.json"
    "vod_info_valid.json"
    "vod_info_php_empty_array.json"
    "vod_info_nested_php_quirks.json"
    "series_list.json"
    "series_info_valid.json"
    "series_info_php_quirks.json"
    "series_info_seasons_empty_array.json"
    "short_epg_base64.json"
    "short_epg_plaintext.json"
    "simple_data_table.json"
  )

  local f
  for f in "${required_json[@]}"; do
    local path="${xtream_dir}/${f}"
    if [[ ! -s "${path}" ]]; then
      log_fail "Missing or empty Xtream JSON fixture: ${path}"
      return 1
    fi
  done

  local has_jq=false
  if command -v jq >/dev/null 2>&1; then
    has_jq=true
  fi

  local json_count=0
  for path in "${xtream_dir}"/*.json; do
    [[ -e "${path}" ]] || { log_fail "No JSON files found in ${xtream_dir}"; return 1; }
    python3 -m json.tool "${path}" >/dev/null
    if [[ "${has_jq}" == "true" ]]; then
      jq empty "${path}"
    fi
    json_count=$((json_count + 1))
  done
  log_pass "Validated ${json_count} Xtream JSON fixtures"

  # 3. XMLTV fixtures
  local xmltv_dir="${SCRIPT_DIR}/fixtures/xmltv"
  local xml_file
  for xml_file in "sample_multi_tz.xml" "missing_stop.xml"; do
    local path="${xmltv_dir}/${xml_file}"
    if [[ ! -s "${path}" ]]; then
      log_fail "Missing or empty XMLTV fixture: ${path}"
      return 1
    fi
    xmllint --noout "${path}"
    python3 -c 'import sys, xml.etree.ElementTree as ET; ET.parse(sys.argv[1])' "${path}"
  done

  local gz_path="${xmltv_dir}/sample.xml.gz"
  if [[ ! -s "${gz_path}" ]]; then
    log_fail "Missing or empty gzipped XMLTV fixture: ${gz_path}"
    return 1
  fi
  gzip -t "${gz_path}"
  gzip -dc "${gz_path}" | xmllint --noout -

  local invalid_xml_path="${xmltv_dir}/invalid_auth_json.xml"
  if [[ ! -s "${invalid_xml_path}" ]]; then
    log_fail "Missing or empty negative XMLTV fixture: ${invalid_xml_path}"
    return 1
  fi
  python3 -m json.tool "${invalid_xml_path}" >/dev/null
  if xmllint --noout "${invalid_xml_path}" 2>/dev/null; then
    log_fail "invalid_auth_json.xml unexpectedly parsed as valid XML"
    return 1
  fi
  log_pass "Validated XMLTV fixtures (sample_multi_tz.xml, missing_stop.xml, sample.xml.gz, invalid_auth_json.xml)"

  # 4. M3U fixtures
  local m3u_dir="${SCRIPT_DIR}/fixtures/m3u"
  local required_m3u=(
    "sample_valid.m3u"
    "malformed_quotes_bom_crlf.m3u"
    "extgrp_extvlcopt.m3u"
    "mixed_live_vod_series.m3u"
  )
  for f in "${required_m3u[@]}"; do
    local path="${m3u_dir}/${f}"
    if [[ ! -s "${path}" ]]; then
      log_fail "Missing or empty M3U fixture: ${path}"
      return 1
    fi
  done

  python3 - "${m3u_dir}" <<'PY'
import pathlib, sys

m3u_dir = pathlib.Path(sys.argv[1])
files = [
    "sample_valid.m3u",
    "malformed_quotes_bom_crlf.m3u",
    "extgrp_extvlcopt.m3u",
    "mixed_live_vod_series.m3u",
]

for name in files:
    raw = (m3u_dir / name).read_bytes()
    if name == "malformed_quotes_bom_crlf.m3u":
        assert raw.startswith(b"\xef\xbb\xbf"), f"{name} must start with UTF-8 BOM"
        assert b"\r\n" in raw, f"{name} must contain CRLF line endings"
    text = raw.decode("utf-8")
    if text.startswith("\ufeff"):
        text = text[1:]
    lines = [ln.rstrip("\r") for ln in text.splitlines() if ln.strip()]
    assert lines and lines[0].startswith("#EXTM3U"), f"{name} must start with #EXTM3U"
    assert any(ln.startswith("#EXTINF:") for ln in lines), f"{name} must contain #EXTINF:"
    if name == "extgrp_extvlcopt.m3u":
        assert any(ln.startswith("#EXTGRP:") for ln in lines), f"{name} missing #EXTGRP:"
        assert any(ln.startswith("#EXTVLCOPT:") for ln in lines), f"{name} missing #EXTVLCOPT:"
PY
  log_pass "Validated 4 M3U fixtures (including BOM/CRLF and #EXTGRP/#EXTVLCOPT checks)"

  # 5. Kotlin harness files
  local harness_dir="${SCRIPT_DIR}/android-e2e/com/iptvmaster/e2e/harness"
  local harness_files=(
    "E2eFixtures.kt"
    "MockXtreamDispatcher.kt"
    "LargeDatasetGenerator.kt"
    "ManifestChecks.kt"
    "ComposeE2eHarness.kt"
  )
  for f in "${harness_files[@]}"; do
    local path="${harness_dir}/${f}"
    if [[ ! -s "${path}" ]]; then
      log_fail "Missing or empty Kotlin harness file: ${path}"
      return 1
    fi
    if ! grep -qE '^package com\.iptvmaster\.e2e\.harness$' "${path}"; then
      log_fail "Missing expected package declaration in ${path}"
      return 1
    fi
  done
  log_pass "Validated 5 Kotlin harness files under ${harness_dir}"

  # 6. Credential hygiene check (warn-skip if app/src/main is absent)
  credential_hygiene_check "true"

  log_pass "All --self-check validations succeeded"
}

check_gradle_project_ready() {
  if [[ ! -f "${REPO_ROOT}/gradlew" ]]; then
    log_fail "Missing ${REPO_ROOT}/gradlew (M1 Gradle project bootstrap not complete yet)"
    return 1
  fi
  if [[ ! -x "${REPO_ROOT}/gradlew" ]]; then
    chmod +x "${REPO_ROOT}/gradlew"
  fi
  if [[ ! -f "${REPO_ROOT}/app/build.gradle.kts" ]]; then
    log_fail "Missing ${REPO_ROOT}/app/build.gradle.kts (M1 Gradle project bootstrap not complete yet)"
    return 1
  fi
}

build_and_verify_apk() {
  check_gradle_project_ready

  log_info "Building debug APK via ./gradlew assembleDebug --no-daemon..."
  ./gradlew assembleDebug --no-daemon

  local apk_path="${REPO_ROOT}/app/build/outputs/apk/debug/app-debug.apk"
  if [[ ! -s "${apk_path}" ]]; then
    log_fail "Expected debug APK not found or empty: ${apk_path}"
    return 1
  fi
  log_pass "Built debug APK: ${apk_path}"

  local apkanalyzer_bin="${ANDROID_HOME}/cmdline-tools/latest/bin/apkanalyzer"
  if [[ ! -x "${apkanalyzer_bin}" ]]; then
    apkanalyzer_bin="$(command -v apkanalyzer || true)"
  fi
  if [[ -z "${apkanalyzer_bin}" || ! -x "${apkanalyzer_bin}" ]]; then
    log_fail "apkanalyzer binary not found under ${ANDROID_HOME}/cmdline-tools/latest/bin or PATH"
    return 1
  fi

  log_info "Inspecting compiled AndroidManifest.xml with apkanalyzer..."
  local manifest_xml
  manifest_xml="$("${apkanalyzer_bin}" manifest print "${apk_path}")"

  python3 - "${manifest_xml}" <<'PY'
import sys
import xml.etree.ElementTree as ET

ANDROID_NS = "http://schemas.android.com/apk/res/android"
xml_text = sys.argv[1]
root = ET.fromstring(xml_text)

def get_android_attr(elem, local_name):
    val = elem.attrib.get(f"{{{ANDROID_NS}}}{local_name}")
    if val is None:
        val = elem.attrib.get(f"android:{local_name}")
    return val

# 1 & 2. uses-feature checks
features = {}
for uf in root.findall("uses-feature"):
    name = get_android_attr(uf, "name")
    req = get_android_attr(uf, "required")
    if name:
        features[name] = req

assert features.get("android.software.leanback") == "false", (
    f"Expected android.software.leanback android:required=\"false\", got {features.get('android.software.leanback')!r}"
)
assert features.get("android.hardware.touchscreen") == "false", (
    f"Expected android.hardware.touchscreen android:required=\"false\", got {features.get('android.hardware.touchscreen')!r}"
)

# 3 & 4. Launcher categories alongside MAIN
app = root.find("application")
assert app is not None, "Missing <application> element in AndroidManifest.xml"

uses_cleartext = get_android_attr(app, "usesCleartextTraffic")
assert uses_cleartext == "true", f"Expected android:usesCleartextTraffic=\"true\", got {uses_cleartext!r}"

banner = get_android_attr(app, "banner")
assert banner is not None and banner.strip() != "", (
    f"Expected non-blank android:banner on <application>, got {banner!r}"
)

found_mobile_launcher = False
found_leanback_launcher = False
for tag in ("activity", "activity-alias"):
    for act in app.findall(tag):
        for flt in act.findall("intent-filter"):
            actions = {get_android_attr(a, "name") for a in flt.findall("action")}
            categories = {get_android_attr(c, "name") for c in flt.findall("category")}
            if "android.intent.action.MAIN" in actions:
                if "android.intent.category.LAUNCHER" in categories:
                    found_mobile_launcher = True
                if "android.intent.category.LEANBACK_LAUNCHER" in categories:
                    found_leanback_launcher = True

assert found_mobile_launcher, "Missing MAIN + android.intent.category.LAUNCHER intent-filter"
assert found_leanback_launcher, "Missing MAIN + android.intent.category.LEANBACK_LAUNCHER intent-filter"
print("Manifest verification passed: leanback=false, touchscreen=false, cleartext=true, banner=" + banner + ", LAUNCHER + LEANBACK_LAUNCHER present")
PY
  log_pass "Compiled APK manifest inspection passed"
}

run_gradle_e2e_tests() {
  check_gradle_project_ready

  local app_gradle="${REPO_ROOT}/app/build.gradle.kts"
  local libs_toml="${REPO_ROOT}/gradle/libs.versions.toml"

  if ! grep -q "e2eTests" "${app_gradle}"; then
    log_fail "Pre-flight check failed: ${app_gradle} does not configure '-Pe2eTests=true' / 'e2eTests' sourceSet"
    return 1
  fi

  local has_ui_test=false
  if grep -qE 'ui-test-junit4|ui\.test\.junit4|uiTestJunit4' "${app_gradle}"; then
    has_ui_test=true
  elif [[ -f "${libs_toml}" ]] && grep -qE 'ui-test-junit4|ui\.test\.junit4' "${libs_toml}" && grep -qE 'ui\.test\.junit4|ui-test-junit4|uiTestJunit4' "${app_gradle}"; then
    has_ui_test=true
  fi

  if [[ "${has_ui_test}" != "true" ]]; then
    log_fail "Pre-flight check failed: ${app_gradle} does not reference Compose 'ui-test-junit4' dependency"
    return 1
  fi

  log_info "Running deterministic JVM 4-tier E2E suite (-Pe2eTests=true)..."
  ./gradlew testDebugUnitTest -Pe2eTests=true --tests "com.iptvmaster.e2e.*" --no-daemon
  log_pass "Deterministic JVM 4-tier E2E suite passed"
}

run_live_smoke() {
  log_info "Running isolated live endpoint smoke verification..."
  bash "${SCRIPT_DIR}/verify_live_smoke.sh"
}

MODE="default"
WITH_LIVE=false

while [[ $# -gt 0 ]]; do
  case "$1" in
    -h|--help)
      usage
      exit 0
      ;;
    --self-check)
      MODE="self-check"
      shift
      ;;
    --skip-apk)
      MODE="skip-apk"
      shift
      ;;
    --tests-only)
      MODE="tests-only"
      shift
      ;;
    --live-only)
      MODE="live-only"
      shift
      ;;
    --live)
      WITH_LIVE=true
      shift
      ;;
    *)
      printf 'Unknown option: %s\n\n' "$1" >&2
      usage >&2
      exit 2
      ;;
  esac
done

case "${MODE}" in
  self-check)
    self_check
    ;;
  skip-apk)
    credential_hygiene_check "false"
    run_gradle_e2e_tests
    ;;
  tests-only)
    run_gradle_e2e_tests
    ;;
  live-only)
    run_live_smoke
    exit 0
    ;;
  default)
    credential_hygiene_check "false"
    build_and_verify_apk
    run_gradle_e2e_tests
    ;;
esac

if [[ "${WITH_LIVE}" == "true" ]]; then
  run_live_smoke
fi

log_pass "E2E runner completed successfully (mode=${MODE}, live=${WITH_LIVE})"
