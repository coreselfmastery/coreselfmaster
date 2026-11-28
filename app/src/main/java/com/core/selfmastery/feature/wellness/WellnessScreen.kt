package com.core.selfmastery.feature.wellness

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.CoreClickableCard
import com.core.selfmastery.core.design.components.IconBadge
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.util.StoicQuotes
import com.core.selfmastery.navigation.Destinations

/**
 * Wellness hub: breathing, meditation, sleep, hydration and nutrition in one
 * calm grid. Each tile is a real navigation target, not a placeholder.
 */
@Composable
fun WellnessScreen(onNavigate: (String) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, bottom = 28.dp,
        ),
    ) {
        item {
            ScreenHeader(
                eyebrow = "WELLNESS",
                title = "Mind & body",
                subtitle = "The mind and body are one machine. Maintain both.",
            )
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 6.dp),
            ) {
                WellnessTile(
                    icon = Icons.Outlined.Air,
                    title = "Breathing",
                    subtitle = "7 guided techniques",
                    modifier = Modifier.weight(1f),
                ) { onNavigate(Destinations.BREATHING) }
                WellnessTile(
                    icon = Icons.Outlined.SelfImprovement,
                    title = "Meditation",
                    subtitle = "7 practices",
                    modifier = Modifier.weight(1f),
                ) { onNavigate(Destinations.MEDITATION) }
            }
        }
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 10.dp),
            ) {
                WellnessTile(
                    icon = Icons.Outlined.Bedtime,
                    title = "Sleep",
                    subtitle = "Wind-down & journal",
                    modifier = Modifier.weight(1f),
                ) { onNavigate(Destinations.SLEEP) }
                WellnessTile(
                    icon = Icons.Outlined.WaterDrop,
                    title = "Hydration",
                    subtitle = "Bottle & 7-day chart",
                    modifier = Modifier.weight(1f),
                ) { onNavigate(Destinations.HYDRATION) }
            }
        }
        item {
            CoreClickableCard(
                onClick = { onNavigate(Destinations.NUTRITION) },
                modifier = Modifier.padding(top = 10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconBadge(Icons.Outlined.Restaurant, size = 44.dp)
                    Column(Modifier.weight(1f)) {
                        Text("Nutrition", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Log meals with calories and protein. Simple sums, no food database.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            SectionHeader("Today's stoic counsel")
            CounselCard()
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun WellnessTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    CoreClickableCard(onClick = onClick, modifier = modifier) {
        IconBadge(icon, size = 42.dp)
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun CounselCard() {
    val accent = MaterialTheme.colorScheme.primary
    val quote = StoicQuotes.forDate()
    CoreCard {
        Text("\u201C", style = MaterialTheme.typography.displaySmall, color = accent, modifier = Modifier.height(34.dp))
        Text(quote.text, style = MaterialTheme.typography.bodyLarge)
        Text("— ${quote.author}", style = MaterialTheme.typography.labelLarge, color = accent)
    }
}
