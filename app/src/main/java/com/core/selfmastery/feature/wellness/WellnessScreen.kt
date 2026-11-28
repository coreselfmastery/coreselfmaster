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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.util.StoicQuotes
import com.core.selfmastery.navigation.Destinations

@Composable
fun WellnessScreen(onNavigate: (String) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
    ) {
        item {
            ScreenHeader(
                title = "Wellness",
                subtitle = "The mind and body are one machine. Maintain both.",
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
                WellnessTile(
                    icon = Icons.Outlined.Air,
                    title = "Breathing",
                    modifier = Modifier.weight(1f),
                ) { onNavigate(Destinations.BREATHING) }
                WellnessTile(
                    icon = Icons.Outlined.SelfImprovement,
                    title = "Meditation",
                    modifier = Modifier.weight(1f),
                ) { onNavigate(Destinations.MEDITATION) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 10.dp)) {
                WellnessTile(
                    icon = Icons.Outlined.Bedtime,
                    title = "Sleep & recovery",
                    modifier = Modifier.weight(1f),
                ) { onNavigate(Destinations.SLEEP) }
                WellnessTile(
                    icon = Icons.Outlined.WaterDrop,
                    title = "Hydration",
                    modifier = Modifier.weight(1f),
                ) { onNavigate(Destinations.HYDRATION) }
            }
        }
        item {
            WellnessTile(
                icon = Icons.Outlined.Restaurant,
                title = "Nutrition",
                wide = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
            ) { onNavigate(Destinations.NUTRITION) }
        }

        item {
            SectionHeader("Today's stoic counsel")
            CoreCard {
                Text(
                    "\u201C${StoicQuotes.forDate().text}\u201D",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    "— ${StoicQuotes.forDate().author}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun WellnessTile(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    wide: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.padding(if (wide) 18.dp else 16.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
    }
}
