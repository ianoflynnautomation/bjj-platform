# Quickstart: validating 007

Run everything in the dev container; the local stack runs on the Mac (`docker compose`), rebuilt from the branch. Test names are planned; each slice creates its own.

## Slice 1: rename

```bash
mvn -pl src/bjjeire-api verify                  # every competition, registration and result IT green under the new names
cd src/bjjeire-app && npm run lint && npm run typecheck && npm test && npm run test:integration
curl -s -o /dev/null -w '%{http_code}\n' localhost:8080/api/v1/competition                # 200
curl -s -o /dev/null -w '%{http_code}\n' localhost:8080/api/v1/bjjeire-competition        # as an unknown address (401 anonymous)
curl -s localhost:8080/api/v1/featureflag                                                 # {"Competitions":…,"Merch":…}
```

The OpenAPI gate reports the rename; its lines are in `contracts/openapi-accepted-breaks.txt`.

## Slice 2: runtime config

The container writes `/config.json` before Caddy starts. A stand-in for Caddy checks the script without building the image (`true` replaces `caddy`; `/srv` may be absent, and those rewrites are skipped):

```bash
APP_ORGANISATION_NAME="BJJ Éire" APP_URL=http://localhost:3000 APP_CONTACT_EMAIL=info@bjjeire.com \
  sh src/bjjeire-app/docker-entrypoint.sh true
# /tmp/runtime-config.json organisationName is "BJJ Éire".
# Unset APP_CONTACT_EMAIL and the same command exits 1.
```

With the image running:

```bash
curl -s localhost:3000/config.json | jq .organisationName                    # "BJJ Éire" (placeholder)
APP_ORGANISATION_NAME="Test Org" docker compose up -d web                    # same image
curl -s localhost:3000/config.json | jq .organisationName                    # "Test Org"; the header shows it on reload
```

Remove a required variable: the page shows the configuration error and nothing else. The entrypoint itself refuses to start when the name, public address or contact email is missing, and when a logo or favicon is present but not a URL.

## Slice 3: several copies

Start two API processes against one MongoDB and let a seeded sign-up hold expire: the place is released once and Stripe is asked once. The hold sweep sends no mail. The `shedLock` collection shows one lock per sweep. Logs are JSON and carry `tenant`. The metrics scrape (`GET /metrics` on the metrics port) labels series `tenant="bjjeire"`.

`docker compose up --scale api=3` does not work as written: the `api` service sets `container_name: api` and publishes a fixed host port, so Compose cannot start a second copy. That scale check is unverified.

## Slice 4: organisation, locations, data move

Start against the seeded test dataset and compare counts (`mongosh` count of each collection) before and after the first start: equal. Every competition, sign-up, product and order has `locationId`. A second start logs "nothing to move". In the SPA, add a location in another time zone and create a competition there: its day shows in that zone.

## Slice 5: staff

Sign in as the bootstrapped owner from the emailed link (Mailpit) and register a passkey (Chromium's virtual authenticator in Playwright, or a real device). Invite a coach for one location; sign in as them: the shop tab is absent, sign-ups show no emails or phones, recording a result works. Change their role: within a minute their next request follows the new role. Remove the last owner: refused.

## Slice 6: payments

With Stripe test keys and the Stripe CLI forwarding Connect events to `/api/v1/stripe/connect-webhook`: connect a test Standard account, sign up for a competition and buy a product. In the Stripe dashboard both payments are on the connected account; with `PLATFORM_FEE_BASIS_POINTS=0` there is no application fee. Refund one: it comes from the connected account.

## Done when

Every slice's checks pass, the `bjjeire-tests` competition, shop, accounts and admin suites pass unchanged against the stack, and the 007 scenarios in `bjjeire-tests/specs/features/platform.md` are green.
