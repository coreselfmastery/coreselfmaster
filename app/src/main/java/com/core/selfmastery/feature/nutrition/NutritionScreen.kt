package com.core.selfmastery.feature.nutrition

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.data.NutritionRepository
import com.core.selfmastery.core.database.entity.MealEntry
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.EmptyState
import com.core.selfmastery.core.design.components.PillChip
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.util.TimeUtils
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NutritionUiState(
    val today: List<MealEntry> = emptyList(),
    val caloriesToday: Int = 0,
    val proteinToday: Int = 0,
)

class NutritionViewModel(container: AppContainer) : ViewModel() {
    private val repo: NutritionRepository = container.nutritionRepository

    val uiState: StateFlow<NutritionUiState> = combine(
        repo.observeToday(),
        repo.observeRecent(),
    ) { today, _ ->
        NutritionUiState(
            today = today,
            caloriesToday = today.mapNotNull { it.calories }.sum(),
            proteinToday = today.mapNotNull { it.proteinG }.sum(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NutritionUiState())

    fun add(mealType: String, description: String, calories: Int?, protein: Int?) =
        viewModelScope.launch { repo.add(mealType, description, calories, protein) }

    fun delete(id: Long) = viewModelScope.launch { repo.delete(id) }

    companion object {
        val Factory = VM.factory { NutritionViewModel(it) }
    }
}

private val MealTypes = listOf("BREAKFAST", "LUNCH", "DINNER", "SNACK")

@Composable
fun NutritionScreen(onNavigate: (String) -> Unit) {
    val vm: NutritionViewModel = viewModel(factory = NutritionViewModel.Factory)
    val state by vm.uiState.collectAsStateWithLifecycle()

    var mealType by rememberSaveable { mutableStateOf("BREAKFAST") }
    var description by rememberSaveable { mutableStateOf("") }
    var calories by rememberSaveable { mutableStateOf("") }
    var protein by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
                IconButton(onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.WELLNESS) }) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("Nutrition", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Fuel the build.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            CoreCard(Modifier.padding(top = 14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "${state.caloriesToday}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text("kcal today", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "${state.proteinToday}g",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text("protein today", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item { SectionHeader("Log a meal") }
        item {
            CoreCard {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MealTypes.forEach { type ->
                            PillChip(
                                text = type.lowercase().replaceFirstChar { it.uppercase() },
                                selected = mealType == type,
                                onClick = { mealType = type },
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("What did you eat?") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = calories,
                            onValueChange = { calories = it.filter(Char::isDigit).take(5) },
                            label = { Text("kcal (optional)") },
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = protein,
                            onValueChange = { protein = it.filter(Char::isDigit).take(3) },
                            label = { Text("protein g") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = {
                            vm.add(
                                mealType,
                                description,
                                calories.toIntOrNull(),
                                protein.toIntOrNull(),
                            )
                            description = ""
                            calories = ""
                            protein = ""
                        },
                        enabled = description.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Save meal") }
                }
            }
        }

        item { SectionHeader("Today's meals") }
        if (state.today.isEmpty()) {
            item {
                CoreCard { EmptyState(Icons.Outlined.Restaurant, "No meals logged yet") }
            }
        } else {
            items(state.today.size, key = { state.today[it].id }) { index ->
                val meal = state.today[index]
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                meal.description,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                buildString {
                                    append(meal.mealType.lowercase().replaceFirstChar { it.uppercase() })
                                    append(" • ")
                                    append(TimeUtils.formatTime(meal.timestamp))
                                    if (meal.calories != null) append(" • ${meal.calories} kcal")
                                    if (meal.proteinG != null) append(" • ${meal.proteinG}g protein")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { vm.delete(meal.id) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item {
            Text(
                "Totals are simple sums of what you log — estimates, not medical advice.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 10.dp),
            )
        }
    }
}
