#!/usr/bin/env sh
. "$(dirname "$0")/rules.sh"

message="$(grep -v '^#' "$1")"

printf '%s' "$message" | grep -Eiq "$AI_ATTRIBUTION_REGEX" && fail "Commit zawiera atrybucję AI (Co-Authored-By / Generated with / 🤖). Usuń ją."
exit 0
