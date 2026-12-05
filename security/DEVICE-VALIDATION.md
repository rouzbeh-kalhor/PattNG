# Review APK acceptance checklist

This branch is experimental. A successful CI run is a build gate, not evidence that the VPN prevents leaks. Do not merge this branch into the default branch or publish a production release until device validation is recorded.

## Build verification
- Workflow: Hardening review build (.github/workflows/test.yml), branch security/hardening-v0.1.
- Verify that the run's head SHA matches the reviewed commit.
- Require successful source verification, Kotlin regression tests, native build, APK signature inspection, and artifact completeness checks.
- Download pattng-arm64-review from that run and verify SHA256SUMS in the extracted artifact.
- The APK uses a debug signature and independent application ID com.patterniha.pattng.review, labeled PattNG Review. Do not uninstall the original application or erase its data. Prefer a disposable ARM64 device or isolated profile. Only one VPN can be active in the same Android user/profile; test on a controlled network with the original VPN stopped. The review app does not import the original installation's private storage or Keystore keys. Future CI debug signatures may differ, so review-to-review upgrades are not yet guaranteed.

## Device and network validation
Record device model, Android release, APK SHA256, network type, selected protocol and test result. Use test-only credentials and endpoints that you control; never include private keys, subscription URLs, raw configs or unredacted captures in public reports. Compare baseline and candidate under identical conditions.

| Test | Expected outcome |
| --- | --- |
| Valid TLS server, wrong hostname, untrusted or expired certificate | Valid connection succeeds; invalid certificates fail; no silent downgrade |
| Valid and invalid MASQUE public-key pin | Valid pin succeeds; invalid or missing pin fails |
| Strict mode without system Always-on and Lockdown | Startup refuses |
| Strict mode with Lockdown and supported numeric-IP profile | Successful connection and no unexpected direct user-traffic packets |
| IPv4, IPv6 and DNS; TCP and UDP | No unexpected cleartext or direct egress; test DNS with a unique controlled hostname |
| Wi-Fi to cellular, cellular to Wi-Fi, loss and restoration | Reconnect without unintended direct user traffic |
| Core crash, app stop, device reboot, sleep and wake | With OS Lockdown enabled, covered apps cannot bypass VPN |
| Strict route policy and unavailable balancer members | No direct fallback; group traffic blocked if no qualifying member |
| LAN sharing and local proxy | No unintended listener exposure; unauthorized connections rejected where auth is required |
| Legacy MMKV profile migration, corrupted record, app restart | Existing profiles retained; corrupted records rejected; no silent reset |
| Same-install encrypted backup, tampered backup, wrong key | Only authenticated compatible backup restores; no restore of unauthenticated data |
| Standard and Strict VPN modes | Test supported modes independently; Strict does not yet support Aether or arbitrary custom profiles |

Observe the physical network from a controlled access point or gateway, not only from the device's VPN interface. Use separate capture files for each scenario. Distinguish documented tunnel-establishment and OS traffic from user traffic. A successful IP lookup alone is not a leak test. Document exclusions and residual uncertainty; do not claim universal leak prevention.

## Performance
Compare cold connection, warm reconnect, throughput, RTT p50/p95, CPU, RSS and battery drain under the same device, transport and load. Run repeated trials. Low-power probe mode reduces configured probe frequency, not measured battery drain. Do not tune MTU or memory settings without baseline and candidate measurements.

## Record
- CI status: pending until observed.
- Device status: not tested.
- Production signing and release: not authorized by successful review build alone.
- Rollback: stop the test app, preserve the original installation and data, and return to the last independently verified build. Encrypted records/backups require the original installation's Keystore keys.
