#!/usr/bin/env bash
# Publish pact JSON files to the local Pact Broker and tag the consumer version
# `contract`. PactProviderVerificationIT selects that tag. ADR-0027.
set -euo pipefail

dir="${1:-pacts}"
base="${PACT_BROKER_BASE_URL:-http://host.docker.internal:9293}"
base="${base%/}"
user="${PACT_BROKER_USERNAME:-pact}"
pass="${PACT_BROKER_PASSWORD:-pact}"
version="${PACT_CONSUMER_VERSION:-local-$(git rev-parse --short=12 HEAD)}"
tag="${PACT_CONSUMER_TAG:-contract}"

if [ ! -d "${dir}" ]; then
  echo "No pact directory: ${dir}" >&2
  exit 1
fi

shopt -s nullglob
files=("${dir}"/*.json)
if [ "${#files[@]}" -eq 0 ]; then
  echo "No pact files in ${dir}" >&2
  exit 1
fi

for file in "${files[@]}"; do
  consumer="$(jq -er '.consumer.name' "${file}")"
  provider="$(jq -er '.provider.name' "${file}")"
  echo "Publishing ${consumer} -> ${provider} version ${version}"
  body="$(mktemp)"
  code="$(curl -sS -u "${user}:${pass}" \
    -H "Content-Type: application/json" \
    -X PUT \
    -o "${body}" \
    -w "%{http_code}" \
    "${base}/pacts/provider/${provider}/consumer/${consumer}/version/${version}" \
    --data-binary @"${file}")"
  if [ "${code}" -lt 200 ] || [ "${code}" -ge 300 ]; then
    echo "Broker rejected ${file} with HTTP ${code}" >&2
    cat "${body}" >&2
    rm -f "${body}"
    exit 1
  fi
  rm -f "${body}"
  curl -fsS -u "${user}:${pass}" \
    -H "Content-Type: application/json" \
    -X PUT \
    -o /dev/null \
    --data '' \
    "${base}/pacticipants/${consumer}/versions/${version}/tags/${tag}"
done
