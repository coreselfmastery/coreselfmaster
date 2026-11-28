package com.core.selfmastery.feature.library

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
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Waves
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
fun LibraryScreen(onNavigate: (String) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
    ) {
        item {
            ScreenHeader(
                title = "Library",
                subtitle = "Sound is a tool. Choose it deliberately.",
            )
        }

        item {
            LibraryTile(
                icon = Icons.Outlined.MusicNote,
                title = "Music player",
                description = "Your imported files, playlists by category, sleep timer and lock-screen controls.",
                modifier = Modifier.padding(top = 8.dp),
            ) { onNavigate(Destinations.MUSIC) }
        }

        item {
            LibraryTile(
                icon = Icons.Outlined.Waves,
                title = "Soundscapes & mixer",
                description = "White, pink and brown noise — mix layers with individual volumes for sleep or focus.",
            ) { onNavigate(Destinations.SOUNDCAPES) }
        }

        item {
            LibraryTile(
                icon = Icons.Outlined.GraphicEq,
                title = "Frequencies & binaural",
                description = "432–963 Hz tones and binaural presets. Headphones recommended. Listening experiences, not medical treatment.",
            ) { onNavigate(Destinations.FREQUENCIES) }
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
private fun LibraryTile(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.padding(8.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
