package com.droidrate.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidrate.app.data.model.OptionScore
import com.droidrate.app.data.model.OptionSource
import com.droidrate.app.data.model.RatingResult
import com.droidrate.app.domain.RatingEngine
import com.droidrate.app.ui.components.CategoryBar
import com.droidrate.app.ui.components.Pill
import com.droidrate.app.ui.components.SectionCard
import com.droidrate.app.ui.theme.scoreColor

@Composable
fun BreakdownScreen(rating: RatingResult?, modifier: Modifier = Modifier) {
    var showOptions by rememberSaveable { mutableStateOf(true) }
    var collapsedCategories by rememberSaveable { mutableStateOf(listOf<String>()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (rating == null) {
            Text("Rating is being calculated…", style = MaterialTheme.typography.bodyMedium)
            return@Column
        }

        Text(
            text = "Every category and option",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Final score ${RatingEngine.fmt(rating.overallScore)}/10.0 = weighted average of 10 categories, " +
                "each built from individually scored hardware and support options.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = showOptions,
                onClick = { showOptions = true },
                label = { Text("All ${rating.options.size} options") },
            )
            FilterChip(
                selected = !showOptions,
                onClick = { showOptions = false },
                label = { Text("Categories only") },
            )
        }

        SectionCard(title = "Weighted categories", subtitle = "Weights add up to 100%") {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                rating.categories.forEach { category ->
                    CategoryBar(category)
                    Text(
                        text = category.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (showOptions) {
            rating.categories.forEach { category ->
                val opts = rating.options.filter { it.id.startsWith("${category.id}.") }
                SectionCard(
                    title = category.title,
                    subtitle = "${RatingEngine.fmt(category.score)}/10 · weight ${RatingEngine.fmt(category.weightPercent)}% · ${opts.size} options",
                ) {
                    val isOpen = category.id !in collapsedCategories
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                collapsedCategories = if (isOpen) collapsedCategories + category.id
                                else collapsedCategories - category.id
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isOpen) "Hide option details" else "Show option details",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            if (isOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    AnimatedVisibility(visible = isOpen) {
                        Column {
                            opts.forEachIndexed { index, option ->
                                OptionRow(option)
                                if (index < opts.lastIndex) HorizontalDivider(Modifier.padding(vertical = 8.dp))
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun OptionRow(option: OptionScore) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = option.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(
                    text = option.value.ifBlank { "Not reported" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Pill(sourceLabel(option.source))
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = scoreColor(option.score).copy(alpha = 0.15f),
            ) {
                Text(
                    text = RatingEngine.fmt(option.score),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = scoreColor(option.score),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${option.explanation} · ${RatingEngine.fmt(option.weightInCategory * 100)}% of category",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun sourceLabel(source: OptionSource): String = when (source) {
    OptionSource.CATALOG -> "Catalog"
    OptionSource.DEVICE -> "Device"
    OptionSource.ESTIMATE -> "Estimate"
    OptionSource.POLICY -> "Policy"
}
