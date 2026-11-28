package com.core.selfmastery.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.core.selfmastery.CoreApp
import com.core.selfmastery.core.data.ThemeMode
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.theme.LocalCoreMotion
import kotlinx.coroutines.launch

/**
 * One-time, skippable setup. It introduces the offline promise, asks for a name
 * and a personal reason, then lets the owner choose a theme and motion comfort.
 *
 * Nothing here needs a network, an account or a permission. Every value can be
 * changed later in Settings.
 */
@Composable
fun OnboardingScreen(
    initialName: String,
    initialPledge: String,
    initialTheme: ThemeMode,
    initialReduceMotion: Boolean,
) {
    val context = LocalContext.current
    val repo = (context.applicationContext as CoreApp).container.settingsRepository
    val scope = rememberCoroutineScope()
    val motion = LocalCoreMotion.current

    var step by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf(initialName) }
    var pledge by rememberSaveable { mutableStateOf(initialPledge) }
    var theme by rememberSaveable { mutableStateOf(initialTheme) }
    var reduceMotion by rememberSaveable { mutableStateOf(initialReduceMotion) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun save(skip: Boolean) {
        if (saving) return
        saving = true
        error = null
        scope.launch {
            runCatching {
                if (!skip) {
                    repo.setDisplayName(name.trim())
                    repo.setPledgeText(pledge.trim())
                    repo.setThemeMode(theme)
                    repo.setReduceMotion(reduceMotion)
                }
                repo.setOnboardingComplete(true)
            }.onFailure {
                saving = false
                error = "Could not save your setup. Try again."
            }
        }
    }

    BackHandler(enabled = step > 0) { step-- }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceContainerLow,
                        MaterialTheme.colorScheme.background,
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "CORE SELF MASTERY",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 3.sp,
                    )
                    Text(
                        "Set the foundation",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                TextButton(onClick = { save(skip = true) }, enabled = !saving) {
                    Text("Skip")
                }
            }

            Spacer(Modifier.height(18.dp))

            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val forward = targetState > initialState
                    val enter = slideInHorizontally(
                        animationSpec = tween(motion.ms(260)),
                        initialOffsetX = { if (forward) it / 5 else -it / 5 },
                    ) + fadeIn(tween(motion.ms(220)))
                    val exit = slideOutHorizontally(
                        animationSpec = tween(motion.ms(220)),
                        targetOffsetX = { if (forward) -it / 5 else it / 5 },
                    ) + fadeOut(tween(motion.ms(180)))
                    enter togetherWith exit
                },
                label = "onboardingStep",
                modifier = Modifier.weight(1f),
            ) { current ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    when (current) {
                        0 -> WelcomeStep()
                        1 -> IdentityStep(
                            name = name,
                            onName = { name = it.take(40) },
                            pledge = pledge,
                            onPledge = { pledge = it.take(240) },
                        )
                        else -> RhythmStep(
                            theme = theme,
                            onTheme = { theme = it },
                            reduceMotion = reduceMotion,
                            onReduceMotion = { reduceMotion = it },
                        )
                    }
                }
            }

            if (error != null) {
                Text(
                    error.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step-- },
                        enabled = !saving,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Back")
                    }
                }
                Button(
                    onClick = {
                        if (step < 2) step++ else save(skip = false)
                    },
                    enabled = !saving,
                    modifier = Modifier.weight(if (step > 0) 1f else 1.6f),
                ) {
                    Text(
                        when {
                            saving -> "Saving…"
                            step < 2 -> "Continue"
                            else -> "Enter CORE"
                        }
                    )
                    if (step == 2 && !saving) {
                        Spacer(Modifier.size(6.dp))
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    } else if (step < 2) {
                        Spacer(Modifier.size(6.dp))
                        Icon(Icons.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "No account. No cloud. No tracking.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun WelcomeStep() {
    Text(
        "Mastery is a system,\nnot a mood.",
        style = MaterialTheme.typography.displaySmall,
        fontWeight = FontWeight.Bold,
    )
    Spacer(Modifier.height(10.dp))
    Text(
        "CORE keeps your discipline, body, mind and recovery in one private place.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(22.dp))
    PromiseRow(
        icon = Icons.Outlined.Lock,
        title = "Offline by design",
        body = "Your data stays on this phone. The app has no internet permission.",
    )
    Spacer(Modifier.height(10.dp))
    PromiseRow(
        icon = Icons.Outlined.Person,
        title = "Owner-controlled",
        body = "No account, no ads, no engagement tricks. You decide what is tracked.",
    )
    Spacer(Modifier.height(10.dp))
    PromiseRow(
        icon = Icons.Outlined.Check,
        title = "Built for real days",
        body = "Small actions, honest numbers, and a clear next step — even on low-end phones.",
    )
}

@Composable
private fun IdentityStep(
    name: String,
    onName: (String) -> Unit,
    pledge: String,
    onPledge: (String) -> Unit,
) {
    Text(
        "Make it personal.",
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
    )
    Spacer(Modifier.height(6.dp))
    Text(
        "A name and a reason turn an app into a commitment.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(18.dp))
    OutlinedTextField(
        value = name,
        onValueChange = onName,
        label = { Text("What should CORE call you?") },
        placeholder = { Text("Your name or callsign") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(14.dp))
    OutlinedTextField(
        value = pledge,
        onValueChange = onPledge,
        label = { Text("Your reason") },
        placeholder = { Text("Why does this matter to you?") },
        supportingText = { Text("Shown on Home. Keep it honest and short.") },
        minLines = 3,
        maxLines = 5,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun RhythmStep(
    theme: ThemeMode,
    onTheme: (ThemeMode) -> Unit,
    reduceMotion: Boolean,
    onReduceMotion: (Boolean) -> Unit,
) {
    Text(
        "Set your rhythm.",
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
    )
    Spacer(Modifier.height(6.dp))
    Text(
        "You can change all of this later in Settings.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(18.dp))

    CoreCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Outlined.Palette,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.size(10.dp))
            Column {
                Text("Appearance", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Match your light, or choose a side.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.values().forEach { mode ->
                FilterChip(
                    selected = theme == mode,
                    onClick = { onTheme(mode) },
                    label = {
                        Text(
                            when (mode) {
                                ThemeMode.SYSTEM -> "Auto"
                                ThemeMode.DARK -> "Dark"
                                ThemeMode.LIGHT -> "Light"
                            }
                        )
                    },
                )
            }
        }
    }

    Spacer(Modifier.height(12.dp))
    CoreCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Reduce motion", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Fewer animations and a calmer screen. Recommended on slower phones.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = reduceMotion, onCheckedChange = onReduceMotion)
        }
    }

    Spacer(Modifier.height(12.dp))
    CoreCard {
        Text("Your first win", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(4.dp))
        Text(
            "On Home, check in once today. That single tap starts the streak — no perfect day required.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PromiseRow(icon: ImageVector, title: String, body: String) {
    CoreCard {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.size(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(2.dp))
                Text(
                    body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
