# Aether Lite 0.3.0 review

This is an experimental Android adaptation of the Windows Full-suite short observations, not a production or device-validated release.

- Clean installations select Smart Connect. Existing profiles preserve explicit settings until the user selects the Smart Connect preset.
- The initial profile uses A11 (MASQUE H2/IPv4, balanced, low resource). The existing native cache is permitted on the initial profile; the Windows A11 reference used a fresh scan.
- A watchdog-claimed recovery rotates C04 (WG over MASQUE H2, verified, dual), T06 (WG over MASQUE H2, balanced, dual), C03 (nested MASQUE H2, verified, dual), then A11. Ordinary handover reuses the active profile; a new explicit start starts with A11.
- All Smart candidates require gateway pinning and keep the original local bind address and VPN routing. Manual settings remain manual. No direct or unverified fallback is added.
- The Android core includes platform-specific patches and Xray transport; Windows observations do not prove Android performance, 24-hour stability, provider availability, UDP correctness, or leak protection.
- Native identity/cache management remains in its existing owner. Nested protocols may need additional identity registration. No bulk registration or deletion of keys is added.
- No secret signing keys, diagnostic exports, or personal network logs are committed. The review CI produces an ARM64 debug APK only; no signed release is published.

## Required validation

Run CI unit tests and APK build. On a device, test cold and warm starts, confirmed watchdog recovery, stop racing recovery, handover, screen-off, nested identity registration, network loss and reconnection, IPv4/IPv6/DNS/UDP behavior, and Android Always-on VPN with Block connections without VPN. No device or long-duration validation is claimed before measured evidence.
