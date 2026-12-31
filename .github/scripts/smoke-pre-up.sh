#!/usr/bin/env bash
# Provisions ephemeral env vars for the smoke-test compose stack.
# Invoked by the reusable playwright-tests workflow before `docker compose up`.
# Exports compose-time env vars through $GITHUB_ENV so they are visible to the
# subsequent `docker compose up --build` step in the same job.
#
# MongoDB password is passed via env only — the CI compose override rewires
# the `mongodb_password` secret to an `environment:` source so no file on
# disk is required.
#
# Read-only mode is off: it answers 405 to the local sign-in that staff smoke
# journeys start with. The stack is thrown away after each shard.

set -euo pipefail

: "${GITHUB_ENV:?GITHUB_ENV must be set — this script expects to run inside GitHub Actions}"

MONGODB_PASSWORD="$(openssl rand -hex 32)"

cat >> "$GITHUB_ENV" <<EOF
COMPOSE_PROJECT_NAME=bjj-platform-smoke
COMPOSE_PROFILES=app
SEED_DATASET=test
ASPNETCORE_ENVIRONMENT=Test
MONGODB_USER=admin
MONGODB_HOST=mongodb
MONGODB_PORT=27017
MONGODB_DB=bjj_platform_ci
MONGODB_PASSWORD=${MONGODB_PASSWORD}
CORS_ORIGINS=http://localhost:3000
CORS_METHODS=GET,HEAD,OPTIONS
CORS_HEADERS=Content-Type,Accept
READONLY_MODE_ENABLED=false
READ_ONLY_MODE_ENABLED=false
AZURE_AD_TENANT_ID=test-tenant-id
AZURE_AD_CLIENT_ID=test-client-id
AZURE_AD_AUDIENCE=api://test-client-id
OTEL_SERVICE_NAME=BjjPlatform.Api.Smoke
OTEL_EXPORTER_OTLP_ENDPOINT=
PORT=80
SERVICES_API_HTTP_0=http://api:80
BJJPLATFORM_ORGANISATION_SLUG=bjjeire
BJJPLATFORM_ORGANISATION_NAME=BJJ Éire
BJJPLATFORM_ORGANISATION_PUBLICURL=http://localhost:3000
BJJPLATFORM_ORGANISATION_CONTACTEMAIL=info@bjjeire.com
APP_API_URL=
APP_URL=http://localhost:3000
APP_ORGANISATION_NAME=BJJ Éire
APP_CONTACT_EMAIL=info@bjjeire.com
APP_LOCAL_SIGN_IN=false
APP_MSAL_CLIENT_ID=smoke-client-id
APP_MSAL_AUTHORITY=https://login.microsoftonline.com/smoke-tenant-id
APP_MSAL_API_SCOPE=api://smoke-client-id/.default
EOF

echo "smoke-pre-up: env exported"
