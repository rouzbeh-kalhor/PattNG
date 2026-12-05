#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../AndroidLibXrayLite"
test "$(git rev-parse HEAD)" = 21404f2ab5732072b6fde1607366e82a050dadf4
mkdir -p assets ../V2rayNG/app/libs
# Versioned upstream release assets; digests from GitHub release metadata.
release=https://github.com/FDeghy/Iran-v2ray-rules/releases/download/202612051340
curl --proto '=https' --proto-redir '=https' --fail --location --retry 3 "$release/geoip.dat" -o assets/geoip.dat
curl --proto '=https' --proto-redir '=https' --fail --location --retry 3 "$release/geosite.dat" -o assets/geosite.dat
sha256sum --check <<'HASHES'
bf835bd8fabd283bdf169dc3cb71c3968ea5e6d9ed1963d542716c8434bb14a9  assets/geoip.dat
26c644f9749eeac2c3273b91998067bc2d760129db269511a95053d91095d3b2  assets/geosite.dat
HASHES
curl --proto '=https' --proto-redir '=https' --fail --location --retry 3 \
  https://raw.githubusercontent.com/Loyalsoldier/geoip/f056ef9baa0cfd2709f941d1eeabb72a136ca9a3/geoip-only-cn-private.dat \
  -o assets/geoip-only-cn-private.dat
test "$(git hash-object assets/geoip-only-cn-private.dat)" = 8cc05efb91e81b1a66ed0bc133393fd3228ea4d6

export GOTOOLCHAIN=local
export GOFLAGS=-mod=readonly
go mod download
go mod verify
mobile_version=v0.0.0-20261117202452-47699113848a
go install "golang.org/x/mobile/cmd/gomobile@$mobile_version"
go install "golang.org/x/mobile/cmd/gobind@$mobile_version"
export PATH="$(go env GOPATH)/bin:$PATH"
# Avoid gomobile init, which installs gobind@latest.
gomobile bind -v -target=android/arm64 -androidapi 29 -trimpath \
  -ldflags='-s -w -buildid= -checklinkname=0' \
  -o ../V2rayNG/app/libs/libv2ray.aar ./
git diff --exit-code -- go.mod go.sum
test -s ../V2rayNG/app/libs/libv2ray.aar
sha256sum ../V2rayNG/app/libs/libv2ray.aar
