# ADR-0031: The SPA has light and dark themes on a neutral palette

- **Status:** Accepted
- **Date:** 2026-12-12
- **Applies to:** `src/bjjeire-app/tokens/`, `src/bjjeire-app/src/index.css`, the fonts in `src/bjjeire-app/src/main.tsx`, `src/bjjeire-app/src/hooks/useTheme.ts`, the theme control in the nav, layouts, CVA variants in `lib/`
- **Supersedes:** [ADR-0011](0011-light-dark-competition-themes.md)

## Context

ADR-0011 recorded three themes: light, dark, and competition. Competition was a
match-day variant of dark: dark surfaces with brass edges and its own focus
colour. Every theme-sensitive change had three targets, and about twenty
components carry `competition:` variants to serve it.

The palette itself is the old academy palette: Celtic pine CTAs, oatmeal
lights, brass and copper. It carried BJJ Éire's Irish identity. Since
ADR-0028, BJJ Éire is one organisation on the platform, not the platform, and
ADR-0026 limits an organisation's branding to its name, logo and favicon. A
palette built on one organisation's identity is now the wrong default for
every organisation.

## Decision

The SPA ships two themes: `light` and `dark`.

`useTheme` stays the only place that changes the theme, under the same
`localStorage` key, `bjjeire-theme`. With nothing stored, it follows
`prefers-color-scheme`. The nav control toggles between the two themes.

A stored `competition` value is read as `dark`, so a visitor who chose
competition keeps a dark page and the stored value is rewritten on the next
save. The `competition` class, the `competition` custom variant, the
`html.competition` token block and every `competition:` variant are removed.

On `<html>`:

- `light` sets `color-scheme: light` and does not set `dark`.
- `dark` sets `color-scheme: dark` and the `dark` class.

The palette is neutral, in a Linear-style direction: cool grey neutrals,
1px borders, restrained shadows and moderate radii. Colour comes from a single
accent family, used for primary actions, focus and selected states, and never
as a page wash. The accent is indigo: `#4F46E5` in light and `#818CF8` in
dark, with the rest of its scale derived from those two. The pine, oatmeal,
brass and copper primitives are removed, not kept beside the new ones, and so
are the woven background and the Bitcoin-orange Support button (the Support button itself was removed on 2026-12-12: it belonged to the old design). Status colours
(error, warning, success) stay separate from the accent.

Headings and body text use Inter (variable, self-hosted like today's fonts).
The monospace face stays. Archivo and Hanken Grotesk are removed.

The design tokens are defined once, in DTCG JSON under
`src/bjjeire-app/tokens/` (primitive, then semantic for light and dark), and
generated into the theme's custom properties in `src/bjjeire-app/src/index.css`
(`:root` and `html.dark`). The generated block is not edited by hand. A new
surface colour is a semantic token, or a CVA variant in
`src/bjjeire-app/src/lib/` built from tokens. It is not a one-off hex.
`PageLayout` stays transparent: the canvas belongs to `body`.

The `ux-ui-agent-skills` plugin's gates pass on the SPA:

- `lint_hardcodes` on `src/bjjeire-app/src` (no colour, size or radius outside
  a token, except a commented `ds-allow-hardcode` exception);
- `check_no_emoji` on `src/bjjeire-app/src` (no emoji or pictograph in the UI,
  and no em or en dash in its source and copy);
- `validate_theme_refs` with `index.css` as the theme (every `var(--…)` resolves);
- `validate_tokens` and `validate_contrast` on `src/bjjeire-app/tokens/`
  (aliases resolve; the required pairs meet WCAG AA in light and in dark).

They run through the plugin's `scripts/gate.mjs`, so each pass leaves a receipt.

Do not add a third theme without a token block, a `useTheme` step, and a
revision of this record.

## Consequences

- Theme-sensitive snapshots and contrast checks have two targets, not three.
- Components keep their semantic token names, so most of them change colour
  without being edited. A component that hardcodes an old pine or oatmeal
  value is a defect the hardcoded-value lint should catch.
- The gates make the SPA's existing debts visible: on 2026-12-12,
  `lint_hardcodes` found 58 hardcoded values (34 outside tests) and
  `check_no_emoji` found 55 findings (one pictograph in the footer, the rest
  dashes). They are fixed with this change, not allowed through.
- The plugin is a developer tool, not a dependency of the build. Until CI runs
  the same checks, a pass is shown by its receipt, not by the pipeline.
- Visitors with `competition` stored see dark. Nothing else about their saved
  state changes.
- BJJ Éire loses its green identity in the SPA. Its identity is its name and
  logo, the same as any other organisation.
- Acceptance tests in `bjj-platform-tests` that cycle three themes must change
  to toggle two.

## Alternatives considered

- **Keep competition as a third theme on the new palette.** Rejected. It was
  a variant of dark with brass edges, it tripled theme-sensitive coverage, and
  the brass belonged to the palette being retired.
- **Keep the pine accent.** Rejected. It is one organisation's identity, and
  ADR-0026 keeps organisation identity to name, logo and favicon.
- **Per-organisation accent colours.** Deferred. ADR-0026 rules out
  per-organisation themes at launch; a single accent token family keeps the
  door open without building it now.
- **Follow `prefers-color-scheme` with no manual control.** Rejected. Visitors
  already have a saved choice under `bjjeire-theme`, and the control is how
  they set it.
