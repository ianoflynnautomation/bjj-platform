#!/bin/sh
# Renders /config.json and the public files that name the organisation, then starts Caddy.
# Required: APP_ORGANISATION_NAME (1–80 characters), APP_URL (http or https), APP_CONTACT_EMAIL.
# A logo or favicon may be absent. A present one that is not an http(s) URL refuses to start.
set -eu

die() {
  printf '%s\n' "$1" >&2
  exit 1
}

trim() {
  printf '%s' "$1" | sed 's/^[[:space:]]*//;s/[[:space:]]*$//'
}

json_escape() {
  printf '%s' "$1" | tr -d '\r\n' | sed 's/\\/\\\\/g; s/"/\\"/g; s/	/\\t/g'
}

# sed replacement, after JSON escaping: \, # and & are special on the replacement side.
sed_replacement() {
  printf '%s' "$1" | sed -e 's/\\/\\\\/g' -e 's/#/\\#/g' -e 's/&/\\&/g'
}

char_len() {
  printf '%s' "$1" | wc -m | tr -d ' '
}

is_http() {
  printf '%s' "$1" | grep -Eq '^https?://[^[:space:]]+$'
}

is_email() {
  printf '%s' "$1" | grep -Eq '^[^@[:space:]]+@[^@[:space:]]+\.[^@[:space:]]+$'
}

require_url() {
  if [ -n "$1" ]; then
    is_http "$1" || die "$2 is missing or not valid. The site refuses to start until it is set."
  fi
}

NAME=$(trim "${APP_ORGANISATION_NAME:-}")
URL=$(trim "${APP_URL:-}")
while [ "$URL" != "${URL%/}" ]; do
  URL=${URL%/}
done
EMAIL=$(trim "${APP_CONTACT_EMAIL:-}")
# Origin in front of /api/v1. Empty means the page's own host (Caddy proxies /api).
API=$(trim "${APP_API_URL:-}")
LOGO=$(trim "${APP_LOGO_URL:-}")
FAVICON=$(trim "${APP_FAVICON_URL:-}")
ATHLETE_ID=$(trim "${APP_ATHLETE_CLIENT_ID:-}")
ATHLETE_AUTHORITY=$(trim "${APP_ATHLETE_AUTHORITY:-}")
ATHLETE_SCOPE=$(trim "${APP_ATHLETE_SCOPE:-}")
STAFF_ISSUER=$(trim "${APP_STAFF_ISSUER:-}")
INSTAGRAM=$(trim "${APP_SOCIAL_INSTAGRAM_URL:-}")
FACEBOOK=$(trim "${APP_SOCIAL_FACEBOOK_URL:-}")
GITHUB=$(trim "${APP_GITHUB_URL:-}")
BEACON=$(trim "${APP_CF_BEACON_TOKEN:-}")
PUSH=$(trim "${APP_PUSH_VAPID_PUBLIC_KEY:-}")
THEME=$(trim "${APP_THEME_COLOUR:-}")
if [ -z "$THEME" ]; then
  THEME="#141517"
fi
printf '%s' "$THEME" | grep -Eq '^#[0-9A-Fa-f]{6}$' || die "APP_THEME_COLOUR is missing or not valid. The site refuses to start until it is set."

require_url "$LOGO" "APP_LOGO_URL"
require_url "$FAVICON" "APP_FAVICON_URL"
require_url "$ATHLETE_AUTHORITY" "APP_ATHLETE_AUTHORITY"
require_url "$STAFF_ISSUER" "APP_STAFF_ISSUER"
require_url "$INSTAGRAM" "APP_SOCIAL_INSTAGRAM_URL"
require_url "$FACEBOOK" "APP_SOCIAL_FACEBOOK_URL"
require_url "$GITHUB" "APP_GITHUB_URL"

[ -n "$NAME" ] || die "APP_ORGANISATION_NAME is missing or not valid. The site refuses to start until it is set."
LENGTH=$(char_len "$NAME")
[ "$LENGTH" -ge 1 ] && [ "$LENGTH" -le 80 ] || die "APP_ORGANISATION_NAME is missing or not valid. The site refuses to start until it is set."
is_http "$URL" || die "APP_URL is missing or not valid. The site refuses to start until it is set."
is_email "$EMAIL" || die "APP_CONTACT_EMAIL is missing or not valid. The site refuses to start until it is set."

case "${APP_LOCAL_SIGN_IN:-false}" in
  true | false) LOCAL=${APP_LOCAL_SIGN_IN:-false} ;;
  *) die "APP_LOCAL_SIGN_IN is missing or not valid. The site refuses to start until it is set." ;;
esac

SHORT=$(trim "${APP_SHORT_NAME:-}")
if [ -z "$SHORT" ]; then
  SHORT=$(printf '%s' "$NAME" | awk '{ print substr($0, 1, 12) }')
else
  SHORT=$(printf '%s' "$SHORT" | awk '{ print substr($0, 1, 12) }')
fi

icon_type() {
  case "$1" in
    *.svg|*.SVG) printf '%s' 'image/svg+xml' ;;
    *.webp|*.WEBP) printf '%s' 'image/webp' ;;
    *.jpg|*.jpeg|*.JPG|*.JPEG) printf '%s' 'image/jpeg' ;;
    *) printf '%s' 'image/png' ;;
  esac
}

if [ -n "$LOGO" ]; then
  ICON_SRC="$LOGO"
else
  ICON_SRC="/favicon.svg"
fi
ICON_TYPE=$(icon_type "$ICON_SRC")
ICON_SRC_JSON=$(json_escape "$ICON_SRC")
ICONS="[{\"src\":\"${ICON_SRC_JSON}\",\"sizes\":\"192x192\",\"type\":\"${ICON_TYPE}\",\"purpose\":\"any\"},{\"src\":\"${ICON_SRC_JSON}\",\"sizes\":\"512x512\",\"type\":\"${ICON_TYPE}\",\"purpose\":\"any\"},{\"src\":\"${ICON_SRC_JSON}\",\"sizes\":\"512x512\",\"type\":\"${ICON_TYPE}\",\"purpose\":\"maskable\"}]"

cat > /tmp/runtime-config.json <<EOF
{
  "apiUrl": "$(json_escape "$API")",
  "appUrl": "$(json_escape "$URL")",
  "organisationName": "$(json_escape "$NAME")",
  "logoUrl": "$(json_escape "$LOGO")",
  "faviconUrl": "$(json_escape "$FAVICON")",
  "contactEmail": "$(json_escape "$EMAIL")",
  "athleteClientId": "$(json_escape "$ATHLETE_ID")",
  "athleteAuthority": "$(json_escape "$ATHLETE_AUTHORITY")",
  "athleteScope": "$(json_escape "$ATHLETE_SCOPE")",
  "staffIssuer": "$(json_escape "$STAFF_ISSUER")",
  "socialInstagramUrl": "$(json_escape "$INSTAGRAM")",
  "socialFacebookUrl": "$(json_escape "$FACEBOOK")",
  "githubUrl": "$(json_escape "$GITHUB")",
  "cfBeaconToken": "$(json_escape "$BEACON")",
  "localSignIn": "$LOCAL",
  "app": {
    "shortName": "$(json_escape "$SHORT")",
    "themeColour": "$(json_escape "$THEME")",
    "icons": $ICONS
  },
  "push": {
    "vapidPublicKey": "$(json_escape "$PUSH")"
  }
}
EOF

URL_SED=$(sed_replacement "$URL")
if [ -f /srv/sitemap.xml ]; then
  sed "s#https://example.invalid#${URL_SED}#g" /srv/sitemap.xml > /tmp/runtime-sitemap.xml
fi
if [ -f /srv/robots.txt ]; then
  sed "s#https://example.invalid#${URL_SED}#g" /srv/robots.txt > /tmp/runtime-robots.txt
fi
SHORT_JSON=$(json_escape "$SHORT")
THEME_JSON=$(json_escape "$THEME")
NAME_JSON=$(json_escape "$NAME")
cat > /tmp/runtime-manifest.webmanifest <<EOF
{
  "name": "${NAME_JSON}",
  "short_name": "${SHORT_JSON}",
  "description": "Your classes, bookings and membership.",
  "start_url": "/m",
  "scope": "/",
  "display": "standalone",
  "background_color": "#141517",
  "theme_color": "${THEME_JSON}",
  "icons": $ICONS
}
EOF

exec "$@"
