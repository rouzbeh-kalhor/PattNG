# PattNG hardening — review candidate 0.1

**Status: source-level patch, not a production release.** Do not distribute an APK from this branch until all required build, integration and device checks pass. No assurance of anonymity, leak prevention or malware absence is made.

## Reviewed baseline

- PattNG: `1c24df0e73e8199e864314c90a008c258ce2a830` (`my-releases`)
- Aether: `d58f9d568083129ce2c767c85054021eb3ee6a38`
- AndroidLibXrayLite: `21404f2ab5732072b6fde1607366e82a050dadf4` (unchanged)
- Upstream attribution and GPL/AGPL license obligations remain unchanged. Preserve source, license and copyright notices.

## Changes in this candidate

| Change | Scope | Validation required |
| --- | --- | --- |
| Mandatory MASQUE SPKI pinning; no missing-pin or environment opt-out | Aether HTTP/2 and HTTP/3 configuration | Wrong pin and trusted pin handshakes; inspect QUIC verification behavior |
| HTTPS peer verification against the actual HTTP authority, independent of routing SNI | Aether HTTPS client (registration and ECH lookup) | Trusted CA, forged cert, wrong hostname, expired cert, ECH retry; Android system CA availability |
| Android system trust only; no cleartext HTTP | App networking covered by Android policy | HTTPS subscription and update, rejection of user CA and HTTP; Native networking has separate policy |
| Cross-scheme automatic redirects disabled | OkHttp helper | HTTP and HTTPS behavior; explicit HTTP-to-HTTPS upgrades may no longer follow automatically |
| OS auto backup disabled, cloud and device-transfer exclusions | Manifest and Android 12+ rules | Device backup/restore and OEM transfer behavior |
| Require credentials when sharing standard SOCKS on LAN; legacy HTTP listener loopback only | Generated inbound configuration | Xray mixed inbound authentication, local proxy functionality, IPv4/IPv6 and sharing tests |
| Native overlay with exact baseline blob checks; cache key includes patch | Build workflow and compile script | Fresh and cached build, inspect actual library provenance |

**Trade-offs:** Some working insecure profiles, HTTP subscriptions, user-installed interception CAs, custom SNI arrangements and gateways without a recognized pin may no longer connect. Do not fix this by falling back to unverified TLS. The existing pinned key set needs a vetted rotation process. Existing native unit tests using self-signed fixtures need to be migrated to explicit trusted test certificates before the entire suite can pass; never globally bypass verification in tests. Local-only SOCKS is not per-app authentication. This candidate does not change all custom JSON outbounds, imports, raw Xray transport policy or direct traffic routing.

## Reproduction and build

Initialize submodules from the pinned checkout. `python3 security/apply_aether.py --check` checks the overlay without changing the source. `compile-aether.sh` applies the overlay before building Aether; CI cache keys include overlay content. The submodule gitlink stays on the upstream commit; the source-level overlay remains versioned with the parent project. The tool refuses unreviewed content or a baseline with incompatible files. `python3 security/apply_aether.py --reverse` restores only the known native changes (not arbitrary user edits). Do not build from an unrelated checkout or accidentally package a prebuilt unpatched native library.

## Release gates — all pending on real sources/device

1. Build pinned Aether and Android app for supported ABIs using the upstream toolchain; audit Gradle, Cargo and Go lockfiles, downloaded AARs and generated APKs. Run existing upstream tests and migrate self-signed fixtures to a local test CA. Add positive and negative TLS cases, including SPKI mismatch, missing pin, wrong hostname and ECH rejection. Verify no opt-out bypass. **No production release if any gate fails.**
2. Test an isolated Android device or emulator and controlled network. Capture Wi-Fi/mobile uplink traffic with VPN connected, disconnected, crashing, reconnecting, changing networks and resuming from sleep. Test DNS, IPv6, UDP, split tunneling, captive portals and Always-on VPN with system lockdown. Zero unexpected direct packets is the acceptance criterion, excluding explicitly documented tunnel establishment traffic. Test Android lockdown separately from app-only behavior.
3. Test correct routing, LAN sharing and local proxy authentication, including imported custom configs. Audit exposed components, deep links, raw JSON and Aether argument validation; prevent secrets in logs. Reject invalid or unexpected externally provided endpoints before execution.
4. Secure storage design: use Android Keystore-protected AES-GCM keys to encrypt sensitive values, versioned storage migration, strict backup exclusions, separately encrypted user-initiated backups, and scoped access for native processes. No plaintext manual backup or WebDAV should be used for sensitive credentials until redesigned. Check storage before and after restart, restore and failed migration.
5. Supply chain: pin CI actions to reviewed immutable SHAs; build the Xray AAR from a reviewed commit; validate all third-party downloads, generate SBOM and provenance, scan dependencies and verify release signing. Maintain GPL/AGPL compliance. The existing GPG signing flow is not itself proof of a reproducible build.
6. Connection policy: enforce authentication/encryption first, then compare latency/loss and stability; use bounded probes, backoff, hysteresis, per-network history and no insecure automatic fallback. Test under simulated delay/loss, failed DNS, radio transitions and load. Add balanced, secure and advanced presets with common security requirements.
7. Performance: benchmark cold/warm connection time, throughput, packet loss, p50/p95 latency, CPU, RSS, energy and reconnect time against unmodified baseline on the same device/network. Optimize MTU, cache, session reuse and concurrency only with measurable results.
8. UI/monitoring: show real verified connection state, reason codes, active protocol, DNS/IPv6 policy, route and leak status, and resource metrics. Never show a generic "Protected" indicator before verification and lockdown checks have passed. Keep diagnostic logging privacy-preserving and off by default.

## Status matrix

- Code candidate included: Android transport hardening, backup defaults, generated local proxy constraints, Aether TLS verification, build overlay integrity.
- Not implemented: full kill switch, DNS/IPv6 leak-proof routing, Keystore migration, encrypted manual backup, universal profile validator, complete Xray audit, CI immutable pins/SBOM/provenance, intelligent failover, performance tuning and UX/dashboard.
- Tested here: patch structure and patch-helper unit tests only; full source checkout, APK build, real network and Android validation were unavailable.

## References

- https://github.com/patterniha/PattNG/tree/1c24df0e73e8199e864314c90a008c258ce2a830
- https://github.com/patterniha/Aether/tree/d58f9d568083129ce2c767c85054021eb3ee6a38
- https://developer.android.com/identity/data/autobackup
- https://developer.android.com/privacy-and-security/security-config
- https://docs.rs/boring/latest/boring/ssl/struct.ConnectConfiguration.html
