package com.droidrate.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale
import com.droidrate.app.data.model.RatingResult
import com.droidrate.app.ui.components.KeyValueRow
import com.droidrate.app.ui.components.SectionCard
import com.droidrate.app.ui.components.StatusChips

@Composable
fun SpecsScreen(rating: RatingResult?, stateSource: String, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Spec sheet", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (rating == null) {
            Text("Waiting for device data…", style = MaterialTheme.typography.bodyMedium)
            return@Column
        }

        StatusChips(rating.support)

        val spec = rating.device
        if (spec != null) {
            SectionCard(title = spec.displayName, subtitle = "$stateSource · Released ${spec.releaseDate.ifBlank { "unknown" }}") {
                KeyValueRow("Codename", spec.codename)
                KeyValueRow("SoC", spec.soc)
                KeyValueRow("CPU", spec.cpu)
                KeyValueRow("GPU", spec.gpu)
                KeyValueRow("RAM", "${spec.ramGb} GB ${spec.ramType}".trim())
                KeyValueRow("Storage", "${spec.storageGb} GB ${spec.storageType} · ${if (spec.expandableStorage) "microSD" else "No microSD"}".trim())
                KeyValueRow("Display", "${spec.display.sizeInches} in ${spec.display.panel}, ${spec.display.refreshHz} Hz, ${spec.display.resolution}, ${spec.display.peakNits} nits".trim())
                KeyValueRow("Protection", spec.display.protection)
                KeyValueRow("Main camera", "${spec.camera.mainMp} MP, OIS: ${spec.camera.ois}")
                KeyValueRow("Ultra-wide", "${spec.camera.ultrawideMp} MP")
                KeyValueRow("Telephoto", if (spec.camera.telephotoMp > 0) "${spec.camera.telephotoMp} MP (${spec.camera.telephotoZoom}x)" else "None")
                KeyValueRow("Front camera", "${spec.camera.frontMp} MP")
                KeyValueRow("Video", spec.camera.video)
                KeyValueRow("Battery", "${spec.battery.capacityMah} mAh · ${spec.battery.wiredW} W wired · ${"%.1f".format(Locale.US, spec.battery.wirelessW).removeSuffix(".0")} W wireless")
                KeyValueRow("Network", spec.connectivity.network)
                KeyValueRow("Wi-Fi / BT", "${spec.connectivity.wifi} · Bluetooth ${spec.connectivity.bluetooth}")
                KeyValueRow("NFC / USB", "${if (spec.connectivity.nfc) "NFC" else "No NFC"} · ${spec.connectivity.usb}")
                KeyValueRow("Build", "${spec.build.ipRating} · ${spec.build.frame} / ${spec.build.back}")
                KeyValueRow("Weight / thickness", "${spec.build.weightG} g · ${spec.build.thicknessMm} mm")
                KeyValueRow("Biometrics", spec.build.biometrics)
                KeyValueRow("Sensors", spec.sensors.joinToString(", "))
                KeyValueRow("Launch price", spec.launchPriceUsd?.let { "$$it" } ?: "—")
                if (spec.notes.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(spec.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            SectionCard(title = "Update status & policy", subtitle = "Discontinued = no longer sold new; support dates are official windows") {
                KeyValueRow("OS updates", supportText(rating.support.osUpdates, rating.support.osUpdatesUntil))
                KeyValueRow("Security updates", supportText(rating.support.securityUpdates, rating.support.securityUpdatesUntil))
                KeyValueRow("Availability", if (rating.support.discontinued) "Discontinued" else "Currently sold")
                KeyValueRow("Policy", rating.support.policy.ifBlank { "Not published" })
            }
        }

        val detected = rating.detected
        if (detected != null) {
            SectionCard(title = "Live readings from this phone", subtitle = "Read directly from Android without extra permissions") {
                KeyValueRow("Manufacturer / model", "${detected.manufacturer} ${detected.model}".trim())
                KeyValueRow("Build identifiers", listOf(detected.device, detected.product, detected.hardware, detected.board).filter { it.isNotBlank() }.joinToString(" · "))
                KeyValueRow("Android", "${detected.androidVersion} (API ${detected.apiLevel})")
                KeyValueRow("Security patch", detected.securityPatchLevel.ifBlank { "Not reported" })
                KeyValueRow("CPU", "${detected.cpuCores} cores · ${if (detected.cpuMaxFreqMhz > 0) "${detected.cpuMaxFreqMhz} MHz max" else "frequency not exposed"} · ${detected.cpuArch}")
                KeyValueRow("RAM", "${detected.totalRamMb / 1024} GB total")
                KeyValueRow("Storage", "${detected.internalStorageGb} GB internal")
                KeyValueRow("Screen", "${detected.screenWidthPx}x${detected.screenHeightPx} px · ${detected.densityDpi} dpi · ${detected.refreshHz ?: "?"} Hz")
                KeyValueRow("Camera count", detected.cameraCount.toString())
                KeyValueRow("Wi-Fi", detected.wifiFeatures.joinToString(", "))
                KeyValueRow("Bluetooth / NFC", "${detected.hasBluetooth} / ${detected.hasNfc}")
                KeyValueRow("Sensors", "${detected.sensors.size} reported")
                KeyValueRow("Emulator", if (detected.isEmulator) "Yes" else "No")
            }
        }

        TextButton(onClick = { uriHandler.openUri("https://github.com/redmitu/Droidrate/blob/main/docs/SCORING.md") }) {
            Text("Read the scoring methodology")
        }
        Spacer(Modifier.height(16.dp))
    }
}

private fun supportText(state: com.droidrate.app.data.model.SupportState, until: String?): String {
    val label = when (state) {
        com.droidrate.app.data.model.SupportState.ACTIVE -> "Active"
        com.droidrate.app.data.model.SupportState.ENDED -> "Ended"
        com.droidrate.app.data.model.SupportState.UNKNOWN -> "Unknown"
    }
    return if (until != null) "$label (until $until)" else label
}
