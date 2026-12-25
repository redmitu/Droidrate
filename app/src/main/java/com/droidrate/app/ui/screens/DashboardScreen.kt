package com.droidrate.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidrate.app.data.model.RatingResult
import com.droidrate.app.data.repository.AppState
import com.droidrate.app.data.repository.OnlineStatus
import com.droidrate.app.domain.RatingEngine
import com.droidrate.app.ui.components.CategoryBar
import com.droidrate.app.ui.components.ScoreRing
import com.droidrate.app.ui.components.SectionCard
import com.droidrate.app.ui.components.StatusChips
import com.droidrate.app.ui.theme.HeroGradientEnd
import com.droidrate.app.ui.theme.HeroGradientMid
import com.droidrate.app.ui.theme.HeroGradientStart
import com.droidrate.app.ui.theme.scoreColor

@Composable
fun DashboardScreen(
    state: AppState,
    onRefresh: () -> Unit,
    onOpenBreakdown: () -> Unit,
    onOpenSpecs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rating = state.rating
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (rating == null) {
            BoxLoading()
            return@Column
        }

        HeroCard(rating, state, onRefresh)

        StatusChips(rating.support)

        SectionCard(
            title = "Hardware vs. final score",
            subtitle = "How update status and discontinuation adjust the hardware-only rating",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Metric(label = "Hardware", value = RatingEngine.fmt(rating.hardwareScore))
                Metric(label = "Support impact", value = "${if (rating.supportAdjustment >= 0) "+" else ""}${RatingEngine.fmt(rating.supportAdjustment)}",
                    tint = scoreColor(if (rating.supportAdjustment >= -0.5) 9.0 else 2.0))
                Metric(label = "Final", value = RatingEngine.fmt(rating.overallScore), tint = scoreColor(rating.overallScore))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Confidence: ${(rating.confidence * 100).toInt()}% · ${rating.matchedBy}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionCard(
            title = "Category breakdown",
            subtitle = "Weighted toward performance, display, camera and update status",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                rating.categories.forEach { CategoryBar(it) }
            }
            Spacer(Modifier.height(12.dp))
            Button(onClick = onOpenBreakdown, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("See all ${rating.options.size} rated options")
            }
        }

        if (rating.warnings.isNotEmpty()) {
            SectionCard(title = "Things to know", subtitle = "Lifecycle and support findings") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rating.warnings.forEach { warning ->
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = scoreColor(4.0),
                                modifier = Modifier.padding(top = 2.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(text = warning, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        SectionCard(title = "Highlights") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rating.highlights.forEach {
                    Text(text = "• $it", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        if (!rating.wikipediaSummary.isNullOrBlank()) {
            SectionCard(title = "From Wikipedia", subtitle = state.wikipediaUrl ?: "") {
                Text(text = rating.wikipediaSummary, style = MaterialTheme.typography.bodyMedium)
            }
        }

        OutlinedButton(onClick = onOpenSpecs, modifier = Modifier.fillMaxWidth()) {
            Text("Full spec sheet & detected hardware")
        }

        DataStatusFooter(state)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun HeroCard(rating: RatingResult, state: AppState, onRefresh: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(listOf(HeroGradientStart, HeroGradientMid, HeroGradientEnd))
                )
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "DROIDRATE",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onRefresh) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "Refresh online catalog",
                        tint = androidx.compose.ui.graphics.Color.White,
                    )
                }
            }
            Text(
                text = rating.displayName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = androidx.compose.ui.graphics.Color.White,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            val sub = listOfNotNull(
                rating.device?.soc?.takeIf { it.isNotBlank() },
                rating.detected?.androidVersion?.let { "Android $it" },
            ).joinToString(" · ")
            if (sub.isNotBlank()) {
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.82f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
            Spacer(Modifier.height(12.dp))
            ScoreRing(
                score = rating.overallScore,
                label = rating.tier.label,
                size = 200.dp,
            )
        }
    }
}

@Composable
private fun Metric(label: String, value: String, tint: androidx.compose.ui.graphics.Color? = null) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = tint ?: MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DataStatusFooter(state: AppState) {
    val dot = when (state.onlineStatus) {
        OnlineStatus.ONLINE -> scoreColor(9.0)
        OnlineStatus.CACHED -> scoreColor(6.5)
        OnlineStatus.OFFLINE -> scoreColor(4.5)
        OnlineStatus.LOADING -> MaterialTheme.colorScheme.outline
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(dot, RoundedCornerShape(50)),
        )
        Column {
            Text(text = state.sourceLabel, style = MaterialTheme.typography.labelLarge)
            val detail = buildList {
                if (state.catalogUpdated.isNotBlank()) add("Catalog updated ${state.catalogUpdated}")
                state.cacheAgeHours?.let { add("cached $it h ago") }
                add("${state.catalog.devices.size} devices")
            }.joinToString(" · ")
            Text(text = detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (!state.message.isNullOrBlank()) {
        Text(
            text = state.message,
            style = MaterialTheme.typography.bodySmall,
            color = scoreColor(4.5),
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun BoxLoading() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text("Detecting hardware and checking the online catalog…", style = MaterialTheme.typography.bodyMedium)
    }
}
