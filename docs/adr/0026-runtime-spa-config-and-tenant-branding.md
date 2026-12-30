# ADR-0026: Runtime SPA config and tenant branding

- **Status:** Accepted (2026-12-04, #330). Applied by spec 007: slice 2 shipped runtime `/config.json`, the organisation settings on the API and the removal of the About page, and slice 5 replaced the workforce sign-in values with `staffIssuer`.
- **Date:** 2026-12-04
- **Applies to:** `src/bjjeire-app/src/config/env.ts` (the Zod schema), a `/config.json` served by Caddy (`Caddyfile`, the frontend Dockerfile), the tenant HelmRelease values in `bjj-platform-gitops` and `bjj-platform-deploy`, copy in `src/bjjeire-app/src/config/content/`; [specs/005-bjj-gym-platform/](../../specs/005-bjj-gym-platform/spec.md) research R10. Supersedes [ADR-0006](0006-vite-config-is-baked-at-image-build.md). Amends the constitution's frontend section (amendment 1.5.0).

## Context

Every `VITE_APP_*` value is baked into the bundle when the image is built
(ADR-0006): the API URL, the MSAL client ids and scopes, the beacon token, the
app URL, the contact details. One image therefore serves one environment.

On the platform every organisation runs the same frontend image, promoted by
digest across all of them (ADR-0004). An image per organisation would break
that, and every gym would otherwise look like BJJ Éire.

## Decision

**One web image for every organisation; its configuration is read at runtime.**

- **`/config.json`.** Caddy serves it, rendered from environment variables on the
  organisation's HelmRelease: the API URL, the staff and athlete issuers and
  client ids, the organisation's name, logo URL, currency and contact.
- **The SPA loads it before the first render.** `env.ts` keeps its Zod schema and
  validates `config.json` against it, falling back to `import.meta.env` for local
  development, so a missing or invalid value still fails at start-up, not later.
- **Copy** stays in `config/content/` (ADR-0008), with `{orgName}` placeholders
  where it says "BJJ Éire" today.
- **Branding is limited to the name, logo and favicon.** The three themes stay as
  they are (ADR-0011); there are no per-organisation colour themes at launch.
- **Still public.** Everything in `config.json` ships to the browser, exactly as
  `VITE_APP_*` values do today. No secret goes in it.

## Consequences

- One frontend digest serves every organisation and every environment, so
  release rings (ADR-0027, planned) promote one artifact.
- Changing an organisation's name or logo is a values change, not a rebuild.
- The first paint waits for one small request; it is cached with the shell.
- Tests and local development keep working from `import.meta.env`.
- Going back to build-time configuration would need an image per organisation.

## Alternatives considered

- **An image per organisation.** Breaks promotion by digest and multiplies
  builds.
- **Injecting values into `index.html` at serve time.** Works, but mixes config
  into the cached shell; a separate `config.json` is easier to validate and
  cache.
- **Per-organisation themes at launch.** Not needed yet; the three themes and
  their contrast checks stay one set.
