# Aether Lite — experimental Android client

A separate installable APK built from the tested PattNG review source, with a dedicated MASQUE-only mobile screen. This is an unofficial Cloudflare WARP client, not a Cloudflare product. It retains the upstream licenses and copyright notices; it is not a from-scratch implementation.

- Package: com.rouzka.aetherlite.review. The existing PattNG branches and installations are not modified.
- MASQUE HTTP/3 and HTTP/2, IPv4/IPv6/dual endpoint scan via the real Aether scanner.
- Registers only a free MASQUE identity on first use and retains it in private storage. Existing Aether native identity files are not fully Keystore-encrypted.
- Connect uses the actual Android VpnService and the pinned Aether/Xray native cores. UI reports service state separately from a successful proxied connectivity check. Explicit check may contact configured public test/IP services.
- Two explicit gateway SNI choices correspond to the upstream service name and a name mentioned in its embedded pin set. Pin verification stays mandatory; a missing or rotated pin, blocked network, or TLS failure may prevent connection. No trust-on-first-use, insecure fallback, or claim of live connectivity is made.
- Scan cancellation uses the existing process lifecycle. Do not scan while a VPN session is running on the same identity.
- The app is intended for full-tunnel IPv4 and IPv6 traffic (separate from gateway address family); actual DNS/IPv6 leak and UDP tests are required. Standard mode is used because the shared engine's Strict Mode does not yet support Aether.
- Omits Psiphon and Lyrebird native binaries from the Lite CI build. Shares the original Kotlin sources and Xray core, so this is a focused UI and smaller dependency set, not a minimal standalone core or measured binary-size claim.
- CI uses an ARM64 debug-signed APK with independently verified package/label, existing regression suite and added profile tests. Install separately. Debug signing can differ across runs; do not delete the original or assume review upgrades work.
- Build: Actions → Aether Lite review build → aether-lite-arm64-review. Only publish a production release after device tests and stable signing.

No device/network test or completed CI run is asserted by this document.
