package com.v2ray.ang.ui.mobile.main

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.AppConfig
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.R
import com.v2ray.ang.core.AetherCoreManager
import com.v2ray.ang.core.AetherIdentityManager
import com.v2ray.ang.core.AetherKeys
import com.v2ray.ang.core.AetherKeysSettings
import com.v2ray.ang.core.AetherScanner
import com.v2ray.ang.dto.AetherEndpoint
import com.v2ray.ang.dto.entities.RulesetItem
import com.v2ray.ang.enums.*
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.security.ConnectionSecurity
import com.v2ray.ang.ui.mobile.main.component.MainDestination
import com.v2ray.ang.vm.AetherEditorRepository
import com.v2ray.ang.vm.MainViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicReference
import java.util.Locale

private val Night = Color(0xFF08121C)
private val Panel = Color(0xFF122231)
private val Mint = Color(0xFF67E8CC)
private val Muted = Color(0xFF9AACBD)
private val Pale = Color(0xFFE5F0F7)

private suspend fun storeLiteProfile(
    transport: AetherTransport, family: AetherIpVersion, gateway: String, endpoint: AetherEndpoint?,
    scanMode: AetherScanMode, psiphon: Boolean, country: String, autoReconnect: Boolean,
    verifyGateway: Boolean, smartConnect: Boolean,
) = withContext(Dispatchers.IO) {
    // This is the independently installed Lite package, never the original PattNG storage.
    check(MmkvManager.encodeSettings(AppConfig.PREF_MODE, AppConfig.VPN))
    check(MmkvManager.encodeSettings(AppConfig.PREF_ROOT_MODE_ENABLE, false))
    check(MmkvManager.encodeSettings(AppConfig.PREF_USE_HEV_TUNNEL, false))
    check(MmkvManager.encodeSettings(AppConfig.PREF_IPV6_ENABLED, true))
    check(MmkvManager.encodeSettings(AppConfig.PREF_PER_APP_PROXY, false))
    check(MmkvManager.encodeSettings(AppConfig.PREF_PROXY_SHARING, false))
    check(MmkvManager.encodeSettings(AppConfig.PREF_ROUTE_ONLY_ENABLED, false))
    check(MmkvManager.encodeSettings(AppConfig.PREF_VPN_BYPASS_LAN, "2"))
    // Strict Mode in the shared engine does not yet support Aether. The dedicated
    // MASQUE gateway verification setting is separate from the shared Xray policy.
    check(MmkvManager.encodeSettings(ConnectionSecurity.PREF_STRICT, false))
    check(MmkvManager.encodeSettings(AppConfig.PREF_LITE_AUTO_RECONNECT, autoReconnect))
    check(MmkvManager.encodeSettings(AppConfig.PREF_LITE_LAST_SCAN, endpoint?.toString()))
    check(MmkvManager.encodeRoutingRulesets(mutableListOf(
        RulesetItem(id = "lite-global", remarks = "All traffic through MASQUE",
            port = "0-65535", outboundTag = AppConfig.TAG_PROXY),
    )))
    MmkvManager.encodeServerConfig(AetherLiteProfile.GUID,
        AetherLiteProfile.build(transport, family, gateway, endpoint, scanMode, psiphon, country, verifyGateway, smartConnect))
}

private fun classify(line: String): String? = when {
    line.contains("CERTIFICATE_VERIFY_FAILED", ignoreCase = true) ||
        line.contains("tls pin:", ignoreCase = true) -> "Gateway certificate verification failed. Check gateway identity and TLS verification setting."
    line.contains("network is unreachable", ignoreCase = true) -> "Network unreachable. Check your active network and selected IP family."
    line.contains("timed out", ignoreCase = true) -> "The gateway or registration request timed out."
    else -> null
}

@Composable
internal fun AetherLiteScreen(
    mainViewModel: MainViewModel,
    onAction: (MainAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
) {
    val ctx = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val service by mainViewModel.uiState.collectAsStateWithLifecycle()
    val editor = remember(ctx) { AetherEditorRepository(ctx) }
    var transport by remember { mutableStateOf(AetherTransport.HTTP2) }
    var family by remember { mutableStateOf(AetherIpVersion.V4) }
    var gateway by remember { mutableStateOf(AetherLiteProfile.ALTERNATE_GATEWAY) }
    var scanMode by remember { mutableStateOf(AetherScanMode.BALANCED) }
    var psiphon by remember { mutableStateOf(false) }
    var country by remember { mutableStateOf("") }
    var regions by remember { mutableStateOf<List<String>>(emptyList()) }
    var autoReconnect by remember { mutableStateOf(true) }
    var verifyGateway by remember { mutableStateOf(true) }
    var smartConnect by remember { mutableStateOf(true) }
    var endpoint by remember { mutableStateOf<AetherEndpoint?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var identityReady by remember { mutableStateOf(false) }
    var stage by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    var operation by remember { mutableStateOf<Job?>(null) }
    var starting by remember { mutableStateOf(false) }
    val busy = operation != null
    val editable = loaded && !busy && !starting && !service.isRunning
    val test = (service.status as? MainStatus.ConnectionTest)?.result
    val verified = service.isRunning && service.liteHealth.startsWith("Healthy")

    LaunchedEffect(Unit) {
        try {
            val saved = withContext(Dispatchers.IO) { MmkvManager.decodeServerConfig(AetherLiteProfile.GUID) }
            if (saved != null && saved.configType == EConfigType.AETHER) {
                // Preserve an explicit compatibility choice; unmarked legacy profiles stay manual.
                verifyGateway = saved.aetherLiteVerifyGateway ?: true
                smartConnect = saved.aetherLiteSmartConnect == true && verifyGateway
                transport = AetherTransport.fromString(saved.aetherTransport)
                family = AetherIpVersion.fromString(saved.aetherIpVersion)
                gateway = saved.aetherMasqueSni.takeIf { it in AetherLiteProfile.GATEWAYS }
                    ?: AetherLiteProfile.ALTERNATE_GATEWAY
                scanMode = AetherScanMode.fromString(saved.aetherScanMode)
                psiphon = AetherPsiphon.fromString(saved.aetherPsiphon) == AetherPsiphon.CHAIN
                country = (if (psiphon) saved.aetherPsiphonRegion else saved.aetherExitLoc)
                    .orEmpty().takeIf { it in AetherLiteProfile.countries }.orEmpty()
                // The old v0.2 endpoint becomes a display-only scan candidate, never a forced peer.
                endpoint = (AetherEndpoint.parse(MmkvManager.decodeSettingsString(AppConfig.PREF_LITE_LAST_SCAN))
                    ?: AetherEndpoint.of(saved.server, saved.serverPort))
                    ?.takeIf { AetherLiteProfile.supports(family, it) }
            }
            identityReady = AetherIdentityManager.status(ctx, AetherProtocol.MASQUE).primary != null
            autoReconnect = MmkvManager.decodeSettingsBool(AppConfig.PREF_LITE_AUTO_RECONNECT, true)
            loaded = true
            regions = runCatching { editor.psiphonRegions() }.getOrDefault(emptyList())
                .filter { it in AetherLiteProfile.countries }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) {
            notice = "Local profile could not be read. Open diagnostics."
            // A failed encrypted read must not silently reset or overwrite the profile.
        }
    }
    LaunchedEffect(starting, service.isRunning) {
        if (service.isRunning) starting = false
        else if (starting) {
            delay(35_000)
            starting = false
            notice = "VPN start not confirmed. Check VPN permission and diagnostics."
            onAction(MainAction.RefreshServiceState)
        }
    }

    fun resetEndpoint() {
        smartConnect = false
        endpoint = null
        notice = ""
    }

    fun applySmartPreset() {
        if (!editable) return
        transport = AetherTransport.HTTP2
        family = AetherIpVersion.V4
        gateway = AetherLiteProfile.ALTERNATE_GATEWAY
        scanMode = AetherScanMode.BALANCED
        psiphon = false
        country = ""
        autoReconnect = true
        verifyGateway = true
        resetEndpoint()
        smartConnect = true
    }

    fun applyPreset(preset: AetherLiteProfile.Preset) {
        if (!editable) return
        transport = preset.transport
        family = preset.family
        gateway = preset.gateway
        scanMode = preset.scanMode
        psiphon = preset.psiphon
        country = preset.country
        resetEndpoint()
    }

    fun begin(scanOnly: Boolean) {
        if (!editable) return
        notice = ""
        val reason = AtomicReference<String?>(null)
        val capture: (String) -> Unit = { line -> classify(line)?.let(reason::set) }
        operation = scope.launch {
            try {
                stage = "Preparing"
                check(editor.isCoreAvailable()) { "Aether core unavailable on this device." }
                check(!psiphon || editor.isPsiphonAvailable()) { "Psiphon is not included in this build." }
                check(editor.activeSession() == null) { "Stop the existing Aether session first." }
                identityReady = AetherIdentityManager.status(ctx, AetherProtocol.MASQUE).primary != null
                if (!identityReady) {
                    stage = "Registering free WARP identity"
                    val keys = AetherKeysSettings(kind = AetherKeyKind.MASQUE)
                    val registered = AetherIdentityManager.renew(ctx, keys.kind, AetherKeys.arguments(keys), keys.exit, capture)
                    identityReady = registered?.all { it.identity != null } == true && registered.isNotEmpty()
                    check(identityReady) { reason.get() ?: "WARP registration failed." }
                }
                // Connect lets the service's single native session scan or verify its cache.
                // Manual scan remains available without creating a second session on the same identity.
                if (scanOnly) {
                    stage = "Scanning MASQUE gateways"
                    val found = AetherScanner.scan(ctx, AetherLiteProfile.build(transport, family, gateway, scanMode = scanMode, psiphon = psiphon, country = country, verifyGateway = verifyGateway), capture)
                    check(found != null) { reason.get() ?: "No validated gateway selected. Try another IP family or HTTP transport." }
                    check(AetherLiteProfile.supports(family, found.endpoint)) { "Scanner returned an unexpected address family." }
                    endpoint = found.endpoint
                }
                stage = "Saving profile"
                val guid = storeLiteProfile(transport, family, gateway, endpoint, scanMode, psiphon, country, autoReconnect, verifyGateway, smartConnect)
                mainViewModel.updateSelectedGuid(guid)
                if (scanOnly) notice = "Scan candidate found. Connect will select a live gateway using your chosen TLS policy."
                else {
                    starting = true
                    onAction(MainAction.ToggleService)
                }
            } catch (e: CancellationException) {
                notice = "Operation cancelled."
                throw e
            } catch (e: IllegalStateException) {
                notice = reason.get() ?: e.message?.takeIf { it.length <= 180 } ?: "Operation failed. Open diagnostics."
                starting = false
            } catch (_: Exception) {
                notice = reason.get() ?: "Operation failed. Open diagnostics."
                starting = false
            } finally {
                stage = ""
                operation = null
            }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Mint, onPrimary = Night, surface = Panel, onSurface = Pale,
        background = Night, onBackground = Pale, secondary = Muted,
    )) {
        Scaffold(containerColor = Night, contentWindowInsets = WindowInsets.safeDrawing) { insets ->
            Column(
                Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF102B36), Night, Night)))
                    .padding(insets).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(15.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("aether.", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Pale)
                        Text("LITE   /   MASQUE", fontSize = 12.sp, letterSpacing = 2.sp, color = Mint)
                    }
                    TextButton(onClick = { onNavigate(MainDestination.Logcat) }) { Text("Logs") }
                }
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(28.dp)) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(118.dp).border(2.dp, if (verified) Mint else Color(0xFF476476), CircleShape)
                            .background(Color(0xFF0D1B27), CircleShape), contentAlignment = Alignment.Center) {
                            Text(if (busy || starting) "···" else if (service.isRunning) "●" else "○", fontSize = 62.sp, color = Mint)
                        }
                        Text(when {
                            busy -> stage
                            starting -> "Starting VPN"
                            verified -> "Connection verified"
                            service.isRunning && service.status is MainStatus.Connecting -> "Connecting / recovering"
                            service.isRunning -> "VPN active · checking"
                            else -> "Disconnected"
                        }, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(if (verifyGateway) R.string.lite_gateway_verified else R.string.lite_gateway_unverified),
                            color = if (verifyGateway) Muted else Color(0xFFFFC078), fontSize = 12.sp)
                        if (!verifyGateway) Text(stringResource(R.string.lite_gateway_warning),
                            color = Color(0xFFFFC078), fontSize = 11.sp)
                        if (service.isRunning) {
                            Text(service.liteHealth.ifBlank { "Waiting for first health check" },
                                color = if (verified) Mint else Muted, fontSize = 12.sp)
                        }
                        if (busy || starting) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Mint)
                        Button(
                            onClick = {
                                when {
                                    busy -> operation?.cancel()
                                    service.isRunning -> onAction(MainAction.ToggleService)
                                    else -> begin(false)
                                }
                            },
                            enabled = loaded && (!starting || service.isRunning),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                            shape = RoundedCornerShape(16.dp),
                        ) { Text(if (busy) "Cancel" else if (service.isRunning) "Disconnect" else "Connect", fontSize = 17.sp) }
                        if (service.isRunning) {
                            OutlinedButton(
                                onClick = { onAction(MainAction.TestCurrentServer) },
                                enabled = !service.isTesting,
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(if (service.isTesting) "Checking…" else "Verify connection") }
                            if (test != null) {
                                Text(if (test.delayMillis >= 0) "Latency: "+test.delayMillis+" ms" else "Connection check failed", color = if (verified) Mint else Muted)
                                test.ipAddress?.let { Text("Exit IP: "+it, color = Pale, fontSize = 13.sp) }
                            }
                        }
                    }
                }
                Text(stringResource(R.string.lite_presets), fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = smartConnect, onClick = { applySmartPreset() }, enabled = editable,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Column(Modifier.padding(vertical = 5.dp)) {
                                Text(stringResource(R.string.lite_smart_connect))
                                Text(stringResource(R.string.lite_smart_hint), fontSize = 11.sp)
                            } },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Mint, selectedLabelColor = Night),
                        )
                        AetherLiteProfile.Preset.entries.forEach { preset ->
                            val selected = !smartConnect && transport == preset.transport && family == preset.family &&
                                gateway == preset.gateway && scanMode == preset.scanMode &&
                                psiphon == preset.psiphon && country == preset.country
                            FilterChip(
                                selected = selected, onClick = { applyPreset(preset) }, enabled = editable,
                                modifier = Modifier.fillMaxWidth(),
                                label = {
                                    Column(Modifier.padding(vertical = 5.dp)) {
                                        Text(stringResource(if (preset.psiphon) R.string.lite_preset_anti_sanction
                                            else R.string.lite_preset_maximum_speed))
                                        Text(if (preset.psiphon) "WARP + Psiphon · US · H2 · Dual · Web"
                                            else "WARP · H2 · Dual · Web", fontSize = 11.sp)
                                    }
                                },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Mint, selectedLabelColor = Night),
                            )
                        }
                        Text(stringResource(R.string.lite_presets_hint), color = Muted, fontSize = 11.sp)
                    }
                }
                Text("Connection", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("MASQUE transport", color = Muted, fontSize = 12.sp)
                        LiteOptions(listOf("HTTP/3", "HTTP/2"), if (transport == AetherTransport.HTTP3) 0 else 1, editable) {
                            transport = if (it == 0) AetherTransport.HTTP3 else AetherTransport.HTTP2
                            resetEndpoint()
                        }
                        Text("Gateway IP family", color = Muted, fontSize = 12.sp)
                        LiteOptions(listOf("IPv4", "IPv6", "Dual"), when (family) {
                            AetherIpVersion.V4 -> 0
                            AetherIpVersion.V6 -> 1
                            AetherIpVersion.DUAL -> 2
                        }, editable) {
                            family = listOf(AetherIpVersion.V4, AetherIpVersion.V6, AetherIpVersion.DUAL)[it]
                            resetEndpoint()
                        }
                        Text("Gateway identity", color = Muted, fontSize = 12.sp)
                        LiteOptions(listOf("Access", "WARP", "Web"), AetherLiteProfile.GATEWAYS.indexOf(gateway), editable) {
                            gateway = AetherLiteProfile.GATEWAYS[it]
                            resetEndpoint()
                        }
                        Text(gateway, color = Muted, fontSize = 11.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.lite_gateway_verify), color = Pale, fontSize = 14.sp)
                                Text(stringResource(R.string.lite_gateway_verify_hint), color = Muted, fontSize = 11.sp)
                            }
                            Switch(checked = verifyGateway, enabled = editable, onCheckedChange = {
                                verifyGateway = it
                                resetEndpoint()
                            })
                        }
                        Text("Scan mode", color = Muted, fontSize = 12.sp)
                        LiteOptions(listOf("Balanced", "Verified"), if (scanMode == AetherScanMode.BALANCED) 0 else 1, editable) {
                            scanMode = if (it == 0) AetherScanMode.BALANCED else AetherScanMode.VERIFIED
                            resetEndpoint()
                        }
                        Text("Connection mode", color = Muted, fontSize = 12.sp)
                        LiteOptions(listOf("WARP", "WARP + Psiphon"), if (psiphon) 1 else 0, editable) {
                            psiphon = it == 1
                            country = ""
                            resetEndpoint()
                        }
                        Text("Exit country", color = Muted, fontSize = 12.sp)
                        LiteCountryPicker(country, if (psiphon) regions else AetherLiteProfile.countries.toList(), editable) {
                            country = it
                            resetEndpoint()
                        }
                        Text(if (psiphon) "Requested Psiphon exit; availability depends on server list."
                            else "WARP country filter; a matching exit is not guaranteed.",
                            color = Muted, fontSize = 11.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Auto reconnect", color = Pale, fontSize = 14.sp)
                                Text("Background checks every 30 seconds", color = Muted, fontSize = 11.sp)
                            }
                            Switch(checked = autoReconnect, enabled = editable, onCheckedChange = { autoReconnect = it })
                        }
                        HorizontalDivider(color = Color(0xFF284052))
                        Text("Endpoint", color = Muted, fontSize = 12.sp)
                        Text("Automatic · native scan and recovery", color = Pale, fontSize = 15.sp)
                        endpoint?.let { Text("Last manual scan candidate: " + it.toString(), color = Muted, fontSize = 12.sp) }
                        OutlinedButton(onClick = { begin(true) }, enabled = editable && !smartConnect,
                            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                            Text("Scan endpoints")
                        }
                    }
                }
                if (notice.isNotBlank()) {
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(14.dp)) {
                        Text(notice, Modifier.padding(14.dp), color = Pale, fontSize = 13.sp)
                    }
                }
                Text(if (identityReady) "WARP identity available" else "WARP identity created on first scan or connect",
                    color = Muted, fontSize = 12.sp)
                Text("Health checks use HTTPS through the local VPN proxy. Country availability, UDP support, and leak protection still require device verification.",
                    color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                OutlinedButton(
                    onClick = { onNavigate(MainDestination.CheckUpdate) },
                    enabled = loaded && !busy && !starting && !service.isRunning,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.update_check_for_update)) }
                Text(stringResource(R.string.lite_installed_version, BuildConfig.VERSION_NAME),
                    color = Muted, fontSize = 11.sp)
                if (service.isRunning) Text(stringResource(R.string.lite_update_disconnect), color = Muted, fontSize = 11.sp)
                Text("Independent, unofficial Cloudflare WARP client · Aether + Xray · Review build",
                    color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
            }
        }
    }
}

@Composable
private fun LiteOptions(labels: List<String>, selected: Int, enabled: Boolean, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.forEachIndexed { index, label ->
            FilterChip(
                selected = selected == index,
                onClick = { onSelect(index) },
                label = { Text(label, fontSize = 12.sp) },
                enabled = enabled,
                modifier = Modifier.weight(1f),
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Mint, selectedLabelColor = Night),
            )
        }
    }
}

@Composable
private fun LiteCountryPicker(value: String, codes: List<String>, enabled: Boolean, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    fun name(code: String): String = if (code.isEmpty()) "Automatic / any country" else
        Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.ENGLISH) + " (" + code + ")"
    val options = (codes.filter { it in AetherLiteProfile.countries } +
        listOfNotNull(value.takeIf { it.isNotEmpty() })).distinct().sortedBy { name(it) }
    Box {
        OutlinedButton(onClick = { expanded = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text(name(value))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 360.dp)) {
            (listOf("") + options).forEach { code ->
                DropdownMenuItem(text = { Text(name(code)) }, onClick = {
                    expanded = false
                    onSelect(code)
                })
            }
        }
    }
}
