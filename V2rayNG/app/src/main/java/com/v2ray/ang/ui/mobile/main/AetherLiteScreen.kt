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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.AppConfig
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

private val Night = Color(0xFF08121C)
private val Panel = Color(0xFF122231)
private val Mint = Color(0xFF67E8CC)
private val Muted = Color(0xFF9AACBD)
private val Pale = Color(0xFFE5F0F7)

private suspend fun storeLiteProfile(
    transport: AetherTransport, family: AetherIpVersion, gateway: String, endpoint: AetherEndpoint?,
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
    // Strict Mode in the shared engine does not yet support Aether. Pin verification is native
    // and mandatory regardless of this preference.
    check(MmkvManager.encodeSettings(ConnectionSecurity.PREF_STRICT, false))
    check(MmkvManager.encodeRoutingRulesets(mutableListOf(
        RulesetItem(id = "lite-global", remarks = "All traffic through MASQUE",
            port = "0-65535", outboundTag = AppConfig.TAG_PROXY),
    )))
    MmkvManager.encodeServerConfig(AetherLiteProfile.GUID,
        AetherLiteProfile.build(transport, family, gateway, endpoint))
}

private fun classify(line: String): String? = when {
    line.contains("CERTIFICATE_VERIFY_FAILED", ignoreCase = true) ||
        line.contains("tls pin:", ignoreCase = true) -> "Gateway certificate verification failed. Try the other trusted gateway identity; verification remains mandatory."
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
    var transport by remember { mutableStateOf(AetherTransport.HTTP3) }
    var family by remember { mutableStateOf(AetherIpVersion.DUAL) }
    var gateway by remember { mutableStateOf(AetherLiteProfile.GATEWAY) }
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
    val verified = service.isRunning && (test?.delayMillis ?: -1L) >= 0L

    LaunchedEffect(Unit) {
        try {
            val saved = withContext(Dispatchers.IO) { MmkvManager.decodeServerConfig(AetherLiteProfile.GUID) }
            if (saved != null && saved.configType == EConfigType.AETHER) {
                transport = AetherTransport.fromString(saved.aetherTransport)
                family = AetherIpVersion.fromString(saved.aetherIpVersion)
                gateway = saved.aetherMasqueSni.takeIf { it == AetherLiteProfile.ALTERNATE_GATEWAY }
                    ?: AetherLiteProfile.GATEWAY
                endpoint = AetherEndpoint.of(saved.server, saved.serverPort)?.takeIf { AetherLiteProfile.supports(family, it) }
            }
            identityReady = AetherIdentityManager.status(ctx, AetherProtocol.MASQUE).primary != null
            loaded = true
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
        endpoint = null
        notice = ""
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
                check(editor.activeSession() == null) { "Stop the existing Aether session first." }
                identityReady = AetherIdentityManager.status(ctx, AetherProtocol.MASQUE).primary != null
                if (!identityReady) {
                    stage = "Registering free WARP identity"
                    val keys = AetherKeysSettings(kind = AetherKeyKind.MASQUE)
                    val registered = AetherIdentityManager.renew(ctx, keys.kind, AetherKeys.arguments(keys), keys.exit, capture)
                    identityReady = registered?.all { it.identity != null } == true && registered.isNotEmpty()
                    check(identityReady) { reason.get() ?: "WARP registration failed." }
                }
                if (scanOnly || endpoint == null) {
                    stage = "Scanning MASQUE gateways"
                    val found = AetherScanner.scan(ctx, AetherLiteProfile.build(transport, family, gateway), capture)
                    check(found != null) { reason.get() ?: "No validated gateway selected. Try another IP family or HTTP transport." }
                    check(AetherLiteProfile.supports(family, found.endpoint)) { "Scanner returned an unexpected address family." }
                    endpoint = found.endpoint
                }
                stage = "Saving profile"
                val guid = storeLiteProfile(transport, family, gateway, endpoint)
                mainViewModel.updateSelectedGuid(guid)
                if (scanOnly) notice = "Gateway selected. Tap Connect to verify the connection."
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
                            service.isRunning -> "VPN active · not verified"
                            else -> "Disconnected"
                        }, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                        Text("TLS public-key pins enforced", color = Muted, fontSize = 12.sp)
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
                        LiteOptions(listOf("WARP", "Access"), if (gateway == AetherLiteProfile.GATEWAY) 0 else 1, editable) {
                            gateway = if (it == 0) AetherLiteProfile.GATEWAY else AetherLiteProfile.ALTERNATE_GATEWAY
                            resetEndpoint()
                        }
                        Text(gateway, color = Muted, fontSize = 11.sp)
                        HorizontalDivider(color = Color(0xFF284052))
                        Text("Endpoint", color = Muted, fontSize = 12.sp)
                        Text(endpoint?.toString() ?: "Automatic · scan required", color = Pale, fontSize = 15.sp)
                        OutlinedButton(onClick = { begin(true) }, enabled = editable,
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
                Text("IPv4/IPv6 gateway selection is independent of VPN traffic routing. HTTP/2 may not carry all UDP traffic. Leak protection has not been device-verified.",
                    color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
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
