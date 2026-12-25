package com.droidrate.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidrate.app.data.local.DarkTheme
import com.droidrate.app.data.repository.AppState
import com.droidrate.app.data.repository.OnlineStatus
import com.droidrate.app.ui.components.SectionCard
import com.droidrate.app.ui.components.KeyValueRow

@Composable
fun SettingsScreen(
    state: AppState,
    onToggleOnline: (Boolean) -> Unit,
    onToggleWikipedia: (Boolean) -> Unit,
    onThemeChange: (DarkTheme) -> Unit,
    onCatalogUrlChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = state.settings
    val uriHandler = LocalUriHandler.current
    var urlDraft by rememberSaveable(settings?.catalogUrl) {
        mutableStateOf(settings?.catalogUrl.orEmpty())
    }
    var showUrlEditor by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        SectionCard(title = "Internet & data sources", subtitle = "Hardware rating is enriched via the online catalog") {
            ToggleRow(
                title = "Online catalog lookup",
                subtitle = "Fetch the latest device specs and update policies over HTTPS",
                checked = settings?.onlineLookupEnabled ?: true,
                onCheckedChange = onToggleOnline,
            )
            ToggleRow(
                title = "Wikipedia context",
                subtitle = "Attach a short sourced summary for matched devices",
                checked = settings?.useWikipedia ?: true,
                onCheckedChange = onToggleWikipedia,
            )
            Spacer(Modifier.height(10.dp))
            KeyValueRow("Status", when (state.onlineStatus) {
                OnlineStatus.ONLINE -> "Connected to online catalog"
                OnlineStatus.CACHED -> "Using cached online catalog"
                OnlineStatus.OFFLINE -> "Offline bundled catalog"
                OnlineStatus.LOADING -> "Checking…"
            })
            KeyValueRow("Catalog updated", state.catalogUpdated.ifBlank { "—" })
            KeyValueRow("Devices", "${state.catalog.devices.size}")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onRefresh, modifier = Modifier.weight(1f)) { Text("Refresh") }
                OutlinedButton(onClick = onClearCache, modifier = Modifier.weight(1f)) { Text("Clear cache") }
            }
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = { showUrlEditor = !showUrlEditor }) {
                Text(if (showUrlEditor) "Hide custom catalog URL" else "Use a custom catalog URL")
            }
            if (showUrlEditor) {
                OutlinedTextField(
                    value = urlDraft,
                    onValueChange = { urlDraft = it },
                    label = { Text("HTTPS URL to devices.json") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Button(onClick = { onCatalogUrlChange(urlDraft) }) { Text("Save & refresh") }
            }
        }

        SectionCard(title = "Appearance", subtitle = "Legacy (Holo) uses the Android 2.0–5.1.1 Holo look.") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DarkTheme.entries.forEach { theme ->
                    FilterChip(
                        selected = settings?.darkTheme == theme,
                        onClick = { onThemeChange(theme) },
                        label = {
                            Text(
                                when (theme) {
                                    DarkTheme.SYSTEM -> "System"
                                    DarkTheme.LIGHT -> "Light"
                                    DarkTheme.DARK -> "Dark"
                                    DarkTheme.LEGACY -> "Legacy (Holo)"
                                }
                            )
                        },
                    )
                }
            }
        }

        SectionCard(title = "Privacy & methodology") {
            Text(
                text = "Droidrate requests INTERNET access only. No accounts, analytics, location, " +
                    "contacts or device identifiers are collected or transmitted. Hardware readings stay on your phone; " +
                    "only the online catalog and Wikipedia are queried to enrich the rating.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = { uriHandler.openUri("https://github.com/redmitu/Droidrate/blob/main/docs/SCORING.md") }) {
                Text("Scoring methodology (docs/SCORING.md)")
            }
            TextButton(onClick = { uriHandler.openUri("https://github.com/redmitu/Droidrate/blob/main/docs/DATA_SOURCES.md") }) {
                Text("Data sources & accuracy (docs/DATA_SOURCES.md)")
            }
            TextButton(onClick = { uriHandler.openUri("https://github.com/redmitu/Droidrate") }) {
                Text("Source code on GitHub")
            }
        }

        SectionCard(title = "About Droidrate", subtitle = "Version 1.0.0 · Android 6.0 (API 23) → latest Android") {
            Text(
                text = "Rates any Android device from 0.0 to 10.0 across 10 weighted categories and " +
                    "dozens of individual hardware and support options, with clear penalties for " +
                    "discontinued hardware and ended OS or security updates.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
