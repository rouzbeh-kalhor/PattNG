# Aether Lite 0.3.1 review: reference profile and rescan recovery

The reported working PattNG Anti-Sanction profile uses MASQUE H2, Dual, Web gateway identity, full Chrome fingerprint, and Psiphon direct with US requested. Lite retains this generated preset, with gateway pinning enabled when a preset is selected. The reported peer is not hardcoded. Compatibility choices in stored manual profiles are preserved until a preset is selected; no recovery automatically disables authentication.

- All generated Lite starts and reloads explicitly request a fresh native scan, even Smart Connect; no fixed peer and no use of the native last-connection ring on startup. Aether keeps its in-process retry/strike/exclusion mechanism. Fresh scanning may still choose the same responding address; it does not guarantee a distinct working address.
- For Lite Psiphon-chain sessions only, bounded early child-start retries (three attempts, ten seconds between failures) keep the MASQUE carrier and its strike tracker alive. The final failed attempt still ends the chain; watchdog recovery starts a fresh scan. No automatic WARP-only or direct Internet fallback is added to the reference chain.
- Log native info for generated Lite sessions, and report Psiphon early-exit status when available without dumping configuration or keys. Allow up to 300 seconds of warm-up before the watchdog begins failure counting on a live chained child; dead children are still eligible for recovery immediately.
- The reference chain blocks UDP/443 before the global proxy routing rule, matching that aspect of the supplied configuration. WARP-only mode is unchanged. No new regional direct-routing bypasses are copied. The user must reselect the preset/connect once for saved routing settings to be regenerated.
- Native overlay remains pinned to the same reviewed Aether source, with one additional exact-source patch to psiphon.rs. The working original and Lite differ in identity storage, gateway authentication and routing; the reported logs establish failures but not a single proven root cause.

## Validation

CI runs Kotlin regression tests, compile and ARM64 review APK packaging. Not run locally: Android SDK/NDK build, emulator or device validation, real gateway outage, cold/warm startup, Psiphon startup retry, stop racing reload, DNS/UDP leak check. Review artifact is not a production release; no signing-key or release publication change.
