# Aether Lite — engineering handoff

Snapshot: 2026-12-06. Recheck GitHub HEAD and CI before relying on this dated snapshot.

## Resume in a new session

Repository: rouzbeh-kalhor/PattNG. Active branch: apps/aether-lite. Read this file, AETHER-LITE.md, AGENTS.md and applicable scoped guides. Inspect current branch HEAD, recent diffs, GitHub Actions jobs and artifacts. Work only on the Lite branch; do not modify the original app or security/hardening-v0.1 without authorization. Prefer direct repository operations when authorized. Use small tested changes, non-force updates, exact commit/run links and keep this handoff current. Never store secrets, identities, raw user traffic or signing keys here.

## Product and constraints

Unofficial experimental Android MASQUE client derived from PattNG/v2rayNG. Goal: simple, fast, reliable one-click VPN with H2/H3, IPv4/IPv6, scanning, optional exit region and automatic recovery. Keep advanced controls secondary. Independent ARM64 debug package com.rouzka.aetherlite.review; original installation remains separate. Preserve upstream licenses. No production signing or device-verified stable release. Debug signing may differ between builds.

## Milestones and verified CI

| Version | Functional commit | Run | Result |
| --- | --- | --- | --- |
| 0.1 | 264ab0da915bc9dc521b8153e166d65ac1e94b0c | [47571867965](https://github.com/rouzbeh-kalhor/PattNG/actions/runs/47571867965) | Success |
| 0.2 | 3f07289fed67ea61c64c9a79cadb7f30c0be118e | [47575789560](https://github.com/rouzbeh-kalhor/PattNG/actions/runs/47575789560) | Success; device errors reported |
| 0.2.1 | c99d9e0292a84d88d60a2c5f42bc86a0eda88d4b | [47578842863](https://github.com/rouzbeh-kalhor/PattNG/actions/runs/47578842863) | SUCCESS on attempt 2; APK verified by CI |

Latest successful functional artifact: [ARM64 review ZIP](https://github.com/rouzbeh-kalhor/PattNG/actions/runs/47578842863/artifacts/15957902035), 59,415,194 bytes; expires 2026-12-12 23:03:47 UTC. [JUnit reports](https://github.com/rouzbeh-kalhor/PattNG/actions/runs/47578842863/artifacts/15958590768). Attempt 1 failed on Gradle plugin resolution for org.jetbrains.kotlin.android 2.5.0, before compilation; retry without source changes succeeded. Do not downgrade Kotlin based on that transient failure. Documentation-only commits do not change the functional APK. The device has not yet validated v0.2.1.

## Architecture and implemented features

Android VpnService/TUN -> Xray routing -> local Aether listener -> MASQUE -> internet, optionally Psiphon inside WARP. Native upstream access uses Xray secondary inbound/exit-node. Not a standalone core. Loopback listeners. v0.2.2 introduces an explicit optional MASQUE gateway authentication policy; see the v0.2.2 section below. API/DoH HTTPS remains authenticated. Free MASQUE registration retained in private native files, not fully Keystore-encrypted.

Fresh defaults: H2, Dual, Access SNI (cloudflareaccess.com), Balanced, Chrome fingerprint, WARP-only, automatic country, auto reconnect enabled. Choices: H3; IPv4/IPv6/Dual; WARP (consumer-masque.cloudflareclient.com) or Web (www.cloudflare.com) SNI; Verified scan; WARP + Psiphon; country filter/region. WARP country is a filter, not guaranteed assignment. Psiphon region comes from signed/remembered server list. Outer gateway family is independent of inner TUN family. No silent direct routing copied from sample configs.

v0.2 added service-owned HTTPS health check via local proxy, no direct fallback. First check after 10s, up to 90s warm-up grace; subsequent checks approximately every 30s. Three failures or native child death can trigger shared handover reload, backoff 30/60/120/240s. Manual disconnect cancels checks. Full OS/service termination is not covered; Android Always-on may assist. Running VPN service is not proof of healthy internet.

v0.2.1 fixes Psiphon list directory creation and safe file replacement; removes forced peer for generated Lite profile, including migration at service start; preserves manual scanner as display-only candidate, Connect uses native verified cache/scanner; restricts cached gateways by chosen IP family; adds one explicit SPKI mismatch warning per process and bounded LiteHealth summary logs. Existing native cache/strike logic handles automatic gateway abandonment. No ranked multi-candidate scanner yet. Mandatory TLS pins unchanged in v0.2.1.

## Source map

Paths relative to V2rayNG/app/src/main/java/com/v2ray/ang/:
- ui/mobile/main/AetherLiteScreen.kt, AetherLiteProfile.kt: UI, defaults, typed profile, scanner and identity setup.
- ui/mobile/main/MainActivity.kt, MainContract.kt; vm/MainViewModel.kt, MainRepository.kt: service state and health IPC.
- core/AetherIdentityManager.kt, AetherKeys.kt: registration and private identities.
- core/AetherScanner.kt, AetherCoreManager.kt, AetherCore.kt: native CLI arguments, scanner, listeners and processes.
- core/CoreServiceManager.kt, LiteHealthPolicy.kt, LiteEndpointPolicy.kt; service/NetworkMonitor.kt, CoreVpnService.kt: watchdog, forced-peer migration, lifecycle/handover.
- core/PsiphonServerList.kt, vm/AetherEditorRepository.kt: signed list and region extraction.
- core/CoreConfigManager.kt, handler/MmkvManager.kt: Xray configuration and storage.

Root: security/aether.patch and security/apply_aether.py enforce exact native baseline and reviewed patches. .github/workflows/test.yml is Lite build, not upstream release. Uses pinned AndroidLibXrayLite 21404f2ab5732072b6fde1607366e82a050dadf4, Aether d58f9d568083129ce2c767c85054021eb3ee6a38 and HEV 75dbc1e9ace6c70d3d1b94df7c283efe1de7effc. Read actual gitlinks, workflow and Gradle catalog for versions. Includes Psiphon, excludes Lyrebird. JUnit tests include AetherLiteProfileTest, LiteHealthPolicyTest, LiteEndpointPolicyTest, PsiphonServerListTest. CI verifies native libraries, package, signature, checksum and provenance; device behavior is separate.

## Known issues and device evidence

- 2026-12-06 02:07:03: Psiphon ENOENT writing files/aether/psiphon-servers.txt temporary file before work directory exists. Source-confirmed; v0.2.1 adds regression tests and fixes directory creation. Device check pending.
- 02:07:57: H2 TLS CERTIFICATE_VERIFY_FAILED before validation. Exact cause not established; v0.2.1 adds diagnostic warning. Investigate actual peer certificate, expected pins, scanner/session mismatch and SNI. Do not add observed untrusted pins or trust on first use. v0.2.2 allows user-selected compatibility mode; never silently downgrade an enabled choice. Any pin rotation needs independently authenticated evidence.
- v0.2 scanner stored selected IP as --peer; native forced peer cannot be abandoned. Fixed in v0.2.1 for generated profile. Test actual recovery.
- 02:08:01: DoH timeout after TLS error. Likely unavailable tunnel at that moment, not proof resolver is faulty. Local accepted [tun -> proxy] log is not an end-to-end success. IPv6 accepted logs do not prove IPv6 leak safety. mux/blackhole warnings are separate compatibility debt.
- User reported upstream working H2/Dual/Balanced/Web SNI/Chrome-like TLS configs (WARP and Psiphon US). This is compatibility evidence, not proof of functioning under hardened pinning. Desired Lite default is Access/H2/Dual. Keep typed config, not raw shell commands; do not copy domestic/private/BitTorrent direct routes.
- Strict Mode does not support Aether yet; actual kill switch, DNS/IPv6 leaks, UDP, stable signing, identity encryption, stale health across reloads, lifecycle/state restoration and localization need further review. Never claim these verified.

## Next task (in order)

1. Install v0.2.1 ARM64 review APK and test first launch, Psiphon region picker, manual scan, default WARP H2/Dual/Access/Automatic, Verify connection, HTTPS and actual exit IP. Preserve original app. Debug signing mismatch may require separate test install or consent before data loss.
2. If TLS fails, collect timestamped native lines around tls pin, CERTIFICATE_VERIFY_FAILED, MASQUE tunnel ended and LiteHealth. Avoid raw traffic logs and credentials. Compare one variable at a time (SNI, H2/H3, IPv4/IPv6, explicit gateway verification selection); do not silently downgrade an enabled choice.
3. Verify Psiphon exit independently; test short network outage, Wi-Fi/mobile handover, screen-off and manual disconnect, bounded recovery, no false Healthy. Test IPv4, IPv6, DNS, UDP and lockdown independently. Record real results. Check current CI and artifact expiration.
4. Only after stabilizing connection: v0.3 smart transport/family selection, verified multi-candidate scanner/cache, measured failover and per-network memory. Later: security/leak protection, stable signing, MTU/DNS inside tunnel, battery/CPU/RAM optimization, dashboard and advanced settings. No roadmap feature is shipped merely because it is listed. Do not remove Xray until equivalent routing/TUN/DNS behavior is demonstrated.

For future sessions: "Continue rouzbeh-kalhor/PattNG on apps/aether-lite. Read PROJECT-HANDOFF.md, AETHER-LITE.md and AGENTS.md. Verify latest HEAD/Actions; continue the first unresolved step and update the handoff after changes."


## 0.2.2 — user-requested compatibility, presets, update channel

Device log at 10:30:54 on December 6 explicitly reports peer public-key mismatch followed by H2 CERTIFICATE_VERIFY_FAILED. Psiphon stops before readiness at 10:29:52; DNS-over-HTTPS timeouts are downstream symptoms or a separate connectivity issue, not confirmed DNS root cause.

- The user explicitly requested default-off gateway certificate verification to prioritize compatibility. Aether Lite generated profiles now save aetherLiteVerifyGateway=false by default; the UI has a visible switch and warning. TLS remains encrypted but with verification off the gateway is not authenticated; MITM is possible. Only the dedicated Lite package's typed MASQUE profile emits --lite-unverified-gateway. Both scan and session use the same setting. Native default without the explicit flag is pinned, and team/explicit --tls-verify override compatibility. Existing legacy profiles launched without saving remain pinned until the next scan/connect saves the new setting. API/DoH HTTPS authority validation, registration, and Xray allowInsecure policy are unchanged. No pins from untrusted network observations were added.
- Maximum Speed: H2 / dual / Web SNI / balanced / Chrome / WARP. Anti-Sanction: same plus Psiphon direct, bundled signed list, US region. These are typed presets based on the user's known configs; no forced peer, raw CLI, direct domestic routes or private credentials copied. Presets preserve the TLS verification switch. Selection becomes stored when scanning or connecting. Availability and connection success require phone testing.
- Lite-only updater reads dedicated aether-lite-vX.Y.Z releases from this repository, checks the exact ARM64 APK name and canonical HTTPS URL, downloads to private cache, requires strictly newer version, matching package and installed signing certificate, then delegates installation to Android with explicit permission/confirmation. It never uses upstream PattNG assets. Disconnection required on the Lite screen; Android lockdown may block access. No signed release is published yet. Ordinary push CI continues to produce temporary debug APK artifacts. Workflow dispatch publish_update=true, after successful build, signs and publishes a unique prerelease using secrets AETHER_LITE_SIGNING_KEY_B64, AETHER_LITE_KEYSTORE_PASSWORD, AETHER_LITE_KEY_PASSWORD, AETHER_LITE_KEY_ALIAS. Set up a private, backed-up stable key once in GitHub Actions settings; never commit it or use an ephemeral/public debug key for release. Existing random debug-signed APKs may require a one-time migration/reinstall; same-key future upgrades retain data. Review APK is still debuggable, not production release. No overwrite of published tags. No secrets or release assets have been configured by this change.
- CI target is 0.2.2-lite-review, versionCode base 766. Added profile/scan/session argument and update release-policy regression tests; native overlay hunk baseline was compared to the pinned source. Recheck actual workflow status and device behavior before claiming success. Update test: signed v0.2.2 install, higher-version release detection, wrong package/signer/downgrade rejection, permission and cancel path, same-key update preserving profile and WARP identity. Runtime validation pending.
