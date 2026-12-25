package com.droidrate.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidrate.app.data.model.DeviceSpec
import com.droidrate.app.data.model.RatingResult
import com.droidrate.app.data.model.SupportState
import com.droidrate.app.data.repository.AppState
import com.droidrate.app.domain.CatalogMatcher
import com.droidrate.app.domain.RatingEngine
import com.droidrate.app.ui.components.Pill
import com.droidrate.app.ui.components.SectionCard
import com.droidrate.app.ui.theme.scoreColor

@Composable
fun CatalogScreen(
    state: AppState,
    onSelectDevice: (String) -> Unit,
    onRateMyPhone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(query, state.catalog) {
        CatalogMatcher.search(query, state.catalog.devices, limit = 80)
    }
    val ownRating = remember(state.catalog, state.socCatalog, state.detected) {
        val detected = state.detected ?: return@remember null
        val match = CatalogMatcher.match(detected, state.catalog.devices)
        RatingEngine.rate(match?.spec, detected, state.socCatalog, matchedBy = match?.reason ?: "Device probe")
    }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text("Device catalog", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            text = "Search ${state.catalog.devices.size} devices to rate any phone or compare with yours.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("e.g. Pixel 9 Pro, Galaxy S24, OnePlus 13…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onRateMyPhone, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.MyLocation, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Rate my phone")
            }
        }
        Spacer(Modifier.height(10.dp))

        val selected = state.rating?.device
        if (state.selectedDeviceId != null && selected != null && ownRating != null) {
            ComparisonCard(selected = state.rating, own = ownRating)
            Spacer(Modifier.height(12.dp))
        }

        if (results.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Text("No devices match \"$query\"", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(results, key = { it.id }) { device ->
                    CatalogItem(
                        device = device,
                        isSelected = state.selectedDeviceId == device.id || selected?.id == device.id,
                        socCatalog = state.socCatalog,
                        onClick = { onSelectDevice(device.id) },
                    )
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun CatalogItem(
    device: DeviceSpec,
    isSelected: Boolean,
    socCatalog: com.droidrate.app.data.model.SocTierCatalog,
    onClick: () -> Unit,
) {
    val rating = remember(device, socCatalog) {
        RatingEngine.rate(device, null, socCatalog, matchedBy = "Catalog preview")
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = device.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    text = listOfNotNull(device.soc, device.releaseDate.takeIf { it.isNotBlank() }).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill(
                        text = when (rating.support.securityUpdates) {
                            SupportState.ACTIVE -> "Security active"
                            SupportState.ENDED -> "Security ended"
                            SupportState.UNKNOWN -> "Security unknown"
                        }
                    )
                    if (rating.support.discontinued) Pill("Discontinued")
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = RatingEngine.fmt(rating.overallScore),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = scoreColor(rating.overallScore),
                )
                Text(text = "/ 10.0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ComparisonCard(selected: RatingResult, own: RatingResult) {
    SectionCard(title = "Comparison", subtitle = "${selected.displayName} vs. your ${own.displayName}") {
        Row(modifier = Modifier.fillMaxWidth()) {
            ScoreColumn("Selected", selected, Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            ScoreColumn("Your phone", own, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        selected.categories.forEach { cat ->
            val mine = own.categories.firstOrNull { it.id == cat.id }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(cat.title, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text(RatingEngine.fmt(cat.score), color = scoreColor(cat.score), fontWeight = FontWeight.Bold)
                Text(" / ", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(mine?.score?.let { RatingEngine.fmt(it) } ?: "—", color = mine?.score?.let { scoreColor(it) } ?: MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ScoreColumn(label: String, rating: RatingResult, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = RatingEngine.fmt(rating.overallScore),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = scoreColor(rating.overallScore),
            )
            Text(rating.tier.label, style = MaterialTheme.typography.labelSmall)
        }
    }
}
