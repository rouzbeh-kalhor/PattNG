# Aether Lite — experimental Android client

For the current engineering handoff, verified CI results, open issues and next steps, see [PROJECT-HANDOFF.md](PROJECT-HANDOFF.md).

A separate installable APK built from the tested PattNG review source, with a dedicated MASQUE-only mobile screen. This is an unofficial Cloudflare WARP client, not a Cloudflare product. It retains the upstream licenses and copyright notices; it is not a from-scratch implementation.

- Package: com.rouzka.aetherlite.review. The existing PattNG branches and installations are not modified.
- MASQUE HTTP/3 and HTTP/2, IPv4/IPv6/dual endpoint scan via the real Aether scanner.
- Registers only a free MASQUE identity on first use and retains it in private storage. Existing Aether native identity files are not fully Keystore-encrypted.
- Connect uses the actual Android VpnService and the pinned Aether/Xray native cores. UI reports service state separately from a successful proxied connectivity check. Explicit check may contact configured public test/IP services.
- Three explicit gateway SNI choices (Access, WARP, Web) are available. v0.2.2 adds a user-controlled gateway verification option; see below. No automatic trust-on-first-use, silent downgrade or claim of live connectivity is made.
- Scan cancellation uses the existing process lifecycle. Do not scan while a VPN session is running on the same identity.
- The app is intended for full-tunnel IPv4 and IPv6 traffic (separate from gateway address family); actual DNS/IPv6 leak and UDP tests are required. Standard mode is used because the shared engine's Strict Mode does not yet support Aether.
- Includes Psiphon for optional country selection; Lyrebird remains omitted. Shares the original Kotlin sources and Xray core, so this is a focused UI and smaller dependency set, not a minimal standalone core or measured binary-size claim.
- CI uses an ARM64 debug-signed APK with independently verified package/label, existing regression suite and added profile tests. Install separately. Debug signing can differ across runs; do not delete the original or assume review upgrades work.
- Build: Actions → Aether Lite review build → aether-lite-arm64-review. Only publish a production release after device tests and stable signing.

No device/network test or completed CI run is asserted by this document.

## 0.2 review

Fresh installs default to HTTP/2, dual gateway family, Access SNI and Balanced scanning. Existing saved selections remain intact. Chrome fingerprint is explicit, using the existing typed generator rather than imported shell commands. The Web SNI is available, but mandatory certificate pins can reject it. WARP country is a native exit filter; Psiphon requests a final exit region from the signed bundled/remembered server list. Neither promises that a country is available. The app deliberately does not inherit direct routes or cleartext policy from external JSON profiles.

The VPN service checks the local proxied HTTPS path every 30 seconds after initial warm-up (first check after 10 seconds, up to 90 seconds of warm-up grace). Three failed checks, or an exited Aether child, permit a single in-place reload with a 30/60/120/240-second bounded cooldown. It shares the existing network-handover gate and stops checking on deliberate disconnect or VPN teardown. Auto reconnect is enabled by default and can be turned off before connecting. Probe destinations are gstatic generate_204 and Cloudflare trace, without direct fallback. A successful response proves this probe, not general leak safety. Full service/OS termination, VPN permission revocation and unrecoverable Xray reload failures remain outside the watchdog; Android Always-on VPN is needed for system-level recovery. A connected UI is not a leak-test result.

New profile and policy tests are included; device tests and CI results must be checked separately. Debug signing may differ between APKs.

## 0.2.1 device-log hotfix

The device log at 02:07:03 on December 6 showed ENOENT when the editor unpacked the signed Psiphon server list before the native identity directory existed. The list writer now creates and verifies that directory, uses unique temporary files, and retains the previous entries if replacement fails. Signature verification is unchanged.

At 02:07:57 the selected H2 gateway failed TLS verification. The exact peer key is not known from that log; no new certificate pins are trusted. Aether emits one explicit SPKI mismatch warning per process when the peer key is not in the existing pin set. Missing pins and mismatched pins remain fail-closed.

In v0.2 the automatically selected candidate was saved as a forced --peer. The pinned Aether source deliberately does not abandon a forced peer. In 0.2.1 the generated Lite profile leaves the gateway automatic; manual scan results are display-only, and Connect starts the native session's own authenticated cache verification/scanning. Existing generated v0.2 profiles, including direct service starts, also drop the old forced-peer argument. Native cached MASQUE peers respect the explicitly requested address family. User-selected SNI, transport and country filter are not silently changed. The native cache and gateway-strike logic are retained; there is no guarantee of a reachable gateway. Health-check summary events are logged without raw traffic or secrets.

Tests cover directory initialization, invalid-directory failure, and legacy peer migration. No successful live TLS handshake, DNS leak, or phone recovery result is asserted. DNS timeouts are evidence of an unavailable path at the recorded moment, not proof the DNS resolver itself is defective.


## 0.2.2 review

Gateway verification is now selectable for the dedicated Lite MASQUE profile and defaults off on new profile saves at the user's explicit request. TLS encryption remains, but off means **no server certificate authentication** and possible MITM. Turning it on restores the existing public-key pins for both H2 and H3; the scanner and session follow the same choice. The native default is pinned unless the explicit Lite compatibility flag is passed. Team and explicit pinning still require pins. Registration/API/DoH HTTPS verification is unchanged. No untrusted pin was added. This is not a confirmed connectivity fix.

Presets: Maximum Speed (WARP, H2, Dual, Web, Balanced, Chrome), Anti-Sanction (same plus Psiphon direct, US, bundled signed list). The gateway is automatic, verification choice is preserved. These intentionally do not replicate raw commands, forced IPs, or domestic/direct bypass routes. No country or speed is guaranteed.

### Update channel

The Check for update button reads this repository's dedicated signed ARM64 review releases. It downloads an exact versioned APK via HTTPS, checks package, version and same signing certificate, and invokes Android's installer. Users must grant permission and approve installation. It will report missing release or signing mismatch rather than installing an unrelated APK. No automatic install or downgrade is attempted.

Publishing requires stable private signing material configured as four repository Actions secrets: AETHER_LITE_SIGNING_KEY_B64 (base64 keystore bytes), AETHER_LITE_KEYSTORE_PASSWORD, AETHER_LITE_KEY_PASSWORD and AETHER_LITE_KEY_ALIAS. After device validation, run the Aether Lite review build on apps/aether-lite with publish_update=true. The publish job requires the build to pass, signs the exact CI artifact, verifies it and creates a dedicated immutable prerelease. It fails if any secret is missing. Keep an offline key backup. Never commit signing material. Initial random debug-signed APKs may not upgrade in place; a one-time installation signed by the stable key is required. Review channel is not production-signed software. Existing ordinary CI artifacts remain downloadable but are not the update feed. See PROJECT-HANDOFF.md for validation status and next steps.
