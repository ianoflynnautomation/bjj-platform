#!/usr/bin/env bash
# Runs on create and on rebuild (updateContentCommand).
set -euo pipefail

echo "==> Fixing cache volume ownership..."
for dir in \
  "${HOME}/.m2" \
  "${HOME}/.npm" \
  "${HOME}/.claude" \
  "${HOME}/.grok" \
  "${HOME}/.config/gh" \
  "/workspaces/bjjeire-tests/node_modules"
do
  if [ -d "${dir}" ]; then
    sudo chown -R "$(id -u):$(id -g)" "${dir}"
  fi
done

echo "==> Installing ripgrep and jq..."
sudo apt-get update
sudo apt-get install -y --no-install-recommends ripgrep jq

# Native installers write into the vscode home directory. A global npm
# install is root-owned, so `claude update` / `grok update` fail with
# "Insufficient permissions" for the vscode user.
echo "==> Installing Claude Code..."
curl -fsSL https://claude.ai/install.sh | bash

echo "==> Installing Grok Build..."
curl -fsSL https://x.ai/cli/install.sh | bash

export PATH="${HOME}/.local/bin:${HOME}/.grok/bin:${PATH}"

echo "==> Marking the workspace as a safe git directory..."
workspace="${containerWorkspaceFolder:-$(pwd)}"
existing="$(git config --global --get-all safe.directory || true)"
for repo in "${workspace}" "/workspaces/bjjeire-tests" \
  "/workspaces/bjjeire-terraform-azurerm-aks" "/workspaces/bjjeire-gitops" \
  "/workspaces/bjjeire-deploy"; do
  if ! printf '%s\n' "${existing}" | grep -Fxq "${repo}"; then
    git config --global --add safe.directory "${repo}"
  fi
done

echo "==> Ensuring Maven Wrapper is executable..."
chmod +x ./mvnw

echo "==> Warming Maven dependency cache..."
./mvnw -q -pl src/bjjeire-api dependency:go-offline

echo "==> Installing frontend dependencies..."
if [ -f src/bjjeire-app/package-lock.json ]; then
  (cd src/bjjeire-app && npm ci)
else
  (cd src/bjjeire-app && npm install)
fi

# Chromium and its system libraries, for `npx playwright cli` (the qa-subagent's
# browser) and the Vitest browser project. Without --with-deps the binary is
# downloaded but cannot start (missing libnspr4 and friends).
echo "==> Installing Playwright Chromium with system dependencies..."
(cd src/bjjeire-app && npx playwright install --with-deps chromium)

# Static binary on PATH for every shell. Compose publishes the API on the Mac,
# so `stripe listen` in this container forwards to host.docker.internal:5003.
echo "==> Installing Stripe CLI..."
if ! command -v stripe >/dev/null 2>&1; then
  stripe_version="1.55.15"
  case "$(uname -m)" in
    x86_64 | amd64) stripe_arch="x86_64" ;;
    aarch64 | arm64) stripe_arch="arm64" ;;
    *)
      echo "Unsupported architecture: $(uname -m)" >&2
      exit 1
      ;;
  esac
  stripe_tmp="$(mktemp -d)"
  curl -fsSL "https://github.com/stripe/stripe-cli/releases/download/v${stripe_version}/stripe_${stripe_version}_linux_${stripe_arch}.tar.gz" \
    | tar xz -C "${stripe_tmp}"
  sudo install -m 0755 "${stripe_tmp}/stripe" /usr/local/bin/stripe
  rm -rf "${stripe_tmp}"
fi

echo "==> Toolchain versions:"
java -version
./mvnw -version
mvn -version
node --version
claude --version
grok --version
stripe --version
rg --version

echo "==> Dev container setup complete."
echo "    Sign in once: claude    and    grok login"
echo "    Headless: ANTHROPIC_API_KEY and XAI_API_KEY from the host environment."
