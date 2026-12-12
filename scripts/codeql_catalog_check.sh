#!/usr/bin/env bash
# Retry only compiler-catalog configuration after an explicit Maven Central 429.
# Never retry extraction, analysis, or any application qualification task.
set -euo pipefail
case "${1:-}" in
  production)
    export CALLTRACK_EXPECTED_COMPILER=2.5.0
    unset CALLTRACK_CODEQL_COMPATIBILITY_BUNDLE
    mode=production
    ;;
  analysis)
    export CALLTRACK_EXPECTED_COMPILER=2.4.21
    export CALLTRACK_CODEQL_COMPATIBILITY_BUNDLE=2.27.6
    mode=analysis
    ;;
  *) echo 'Expected production or analysis catalog check' >&2; exit 2 ;;
esac
out="${RUNNER_TEMP:?}/codeql-compatibility"
init="$RUNNER_TEMP/verify-kotlin-catalog.gradle"
test -d "$out"
test -f "$init"

# Gradle validates cached POMs with HEAD and downloads missing ones with GET.
# Match each HTTP response to its own preceding request. A denial or a failed
# verification anywhere in the same attempt must remain visible immediately.
central_rate_limited() {
  LC_ALL=C awk '
    /Received status code/ {
      if (central && /Received status code 429 from server: Too Many Requests/) limited = 1
      else blocked = 1
    }
    tolower($0) ~ /dependency verification failed|checksum.*(mismatch|failed)/ { blocked = 1 }
    { central = /Could not (HEAD|GET) \047https:\/\/repo\.maven\.apache\.org\/maven2\// }
    END { exit !(limited && !blocked) }
  ' "$1"
}

for attempt in 1 2; do
  log="$out/$mode-catalog-attempt-$attempt.log"
  if sh gradlew --no-daemon --console=plain -q -I "$init" help 2>&1 | tee "$log"; then
    cp "$log" "$out/$mode-catalog.log"
    exit 0
  else
    code=$?
  fi
  # An exact failed command is retained. Only rate limiting from the Maven
  # Central endpoint is eligible; an unsuccessful retry remains a failure.
  if [ "$attempt" -eq 1 ] && central_rate_limited "$log"; then
    echo 'Maven Central rate limit during catalog configuration; retrying once in 15 seconds.' >&2
    sleep 15
  else
    exit "$code"
  fi
done
exit 1
