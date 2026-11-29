package com.sevban.calbyte

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Settings

internal val trLocale: Locale = Locale.forLanguageTag("tr-TR")

private const val PAGE_COUNT = 100_000
private const val START_PAGE = 50_000
private val fullFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy, EEEE", trLocale)

private enum class Screen { DAY, MONTH, WEIGHT, SETTINGS }

private fun dateLabel(date: LocalDate): String {
    val today = LocalDate.now()
    return when (date) {
        today -> "Bugün"
        today.minusDays(1) -> "Dün"
        today.plusDays(1) -> "Yarın"
        else -> date.format(
            DateTimeFormatter.ofPattern(
                if (date.year == today.year) "d MMM, EEE" else "d MMM yyyy",
                trLocale
            )
        )
    }
}

@Composable
fun CalorieScreen(vm: CalorieViewModel) {
    var screen by remember { mutableStateOf(Screen.DAY) }

    BackHandler(enabled = screen != Screen.DAY) { screen = Screen.DAY }

    when (screen) {
        Screen.DAY -> DayScreen(
            vm = vm,
            onOpenMonth = { screen = Screen.MONTH },
            onOpenWeight = { screen = Screen.WEIGHT },
            onOpenSettings = { screen = Screen.SETTINGS }
        )
        Screen.MONTH -> MonthScreen(
            vm = vm,
            onPickDay = { vm.selectDate(it); screen = Screen.DAY },
            onOpenWeight = { screen = Screen.WEIGHT }
        )
        Screen.WEIGHT -> WeightScreen(vm = vm, onClose = { screen = Screen.DAY })
        Screen.SETTINGS -> SettingsScreen(vm = vm, onClose = { screen = Screen.DAY })
    }
}


@Composable
private fun DayScreen(
    vm: CalorieViewModel,
    onOpenMonth: () -> Unit,
    onOpenWeight: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    var showBudget by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<FoodEntry?>(null) }
    var weightEditDate by remember { mutableStateOf<LocalDate?>(null) }

    val base = remember { LocalDate.now() }
    fun pageFor(date: LocalDate) = START_PAGE + ChronoUnit.DAYS.between(base, date).toInt()
    fun dateFor(page: Int): LocalDate = base.plusDays((page - START_PAGE).toLong())

    val pagerState = rememberPagerState(
        initialPage = pageFor(vm.selectedDate),
        pageCount = { PAGE_COUNT }
    )
    val scope = rememberCoroutineScope()

    LaunchedEffect(pagerState.settledPage) {
        vm.selectDate(dateFor(pagerState.settledPage))
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            BottomAppBar(
                actions = {
                    IconButton(onClick = {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                    }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Önceki gün") }

                    TextButton(onClick = onOpenMonth) {
                        Text("${dateLabel(vm.selectedDate)} ▾", style = MaterialTheme.typography.titleMedium)
                    }

                    IconButton(onClick = {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    }) { Icon(Icons.AutoMirrored.Filled.ArrowForward, "Sonraki gün") }

                    IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, "Profil") }
                },
                floatingActionButton = {
                    FloatingActionButton(onClick = { showAdd = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Kalori ekle")
                    }
                }
            )
        }
    ) { padding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.padding(padding).fillMaxSize()
        ) { page ->
            val date = dateFor(page)
            val items = vm.entriesOn(date)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { Text(date.format(fullFmt), style = MaterialTheme.typography.titleSmall) }
                item { BudgetCard(items, vm.budget) { showBudget = true } }
                item {
                    WeightCard(
                        weight = vm.weights[date.toString()],
                        onEdit = { weightEditDate = date },
                        onOpenChart = onOpenWeight
                    )
                }
                Meal.entries.forEach { meal ->
                    item(key = meal.name) {
                        MealSection(
                            meal = meal,
                            items = items.filter { it.meal == meal },
                            onEdit = { editing = it },
                            onDelete = vm::deleteEntry
                        )
                    }
                }
            }
        }
    }

    if (showAdd) {
        EntryDialog(
            initial = null,
            onDismiss = { showAdd = false },
            onSave = { meal, name, kcal, p, c, f ->
                vm.addEntry(meal, name, kcal, p, c, f)
                showAdd = false
            }
        )
    }

    editing?.let { e ->
        EntryDialog(
            initial = e,
            onDismiss = { editing = null },
            onSave = { meal, name, kcal, p, c, f ->
                vm.updateEntry(
                    e.copy(
                        meal = meal,
                        name = name.ifBlank { meal.label },
                        kcal = kcal, protein = p, carbs = c, fat = f
                    )
                )
                editing = null
            }
        )
    }

    if (showBudget) {
        BudgetDialog(
            current = vm.budget,
            onDismiss = { showBudget = false },
            onSave = { vm.updateBudget(it); showBudget = false }
        )
    }

    weightEditDate?.let { d ->
        WeightDialog(
            initial = vm.weights[d.toString()],
            onDismiss = { weightEditDate = null },
            onSave = { vm.setWeight(d, it); weightEditDate = null },
            onDelete = { vm.removeWeight(d); weightEditDate = null }
        )
    }
}

@Composable
private fun BudgetCard(day: List<FoodEntry>, budget: Int, onEdit: () -> Unit) {
    val consumed = day.sumOf { it.kcal }
    val remaining = budget - consumed
    val over = remaining < 0
    val progress = if (budget > 0) (consumed.toFloat() / budget).coerceIn(0f, 1f) else 0f
    val color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onEdit)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("$consumed / $budget kcal", style = MaterialTheme.typography.headlineSmall)
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(10.dp),
                color = color
            )
            Text(
                if (over) "${-remaining} kcal aşıldı" else "$remaining kcal kaldı",
                color = color,
                fontWeight = FontWeight.Medium
            )
            Text(
                "Protein ${day.sumOf { it.protein }}g · Karb ${day.sumOf { it.carbs }}g · Yağ ${day.sumOf { it.fat }}g",
                style = MaterialTheme.typography.bodyMedium
            )
            Text("Bütçeyi değiştirmek için dokun", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun MealSection(
    meal: Meal,
    items: List<FoodEntry>,
    onEdit: (FoodEntry) -> Unit,
    onDelete: (Long) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(meal.label, style = MaterialTheme.typography.titleMedium)
                Text("${items.sumOf { it.kcal }} kcal", style = MaterialTheme.typography.titleMedium)
            }
            if (items.isEmpty()) {
                Text("Henüz bir şey yok", style = MaterialTheme.typography.bodySmall)
            }
            items.forEach { e ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(e.name)
                        if (e.protein + e.carbs + e.fat > 0) {
                            Text(
                                "P ${e.protein}g · K ${e.carbs}g · Y ${e.fat}g",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    Text("${e.kcal} kcal")
                    IconButton(onClick = { onEdit(e) }) {
                        Icon(Icons.Default.Edit, contentDescription = "Düzenle")
                    }
                    IconButton(onClick = { onDelete(e.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Sil")
                    }
                }
            }
        }
    }
}


@Composable
private fun MonthScreen(
    vm: CalorieViewModel,
    onPickDay: (LocalDate) -> Unit,
    onOpenWeight: () -> Unit
) {
    val ym = vm.visibleMonth
    val totals = vm.kcalByDate()
    val today = LocalDate.now()

    val offset = ym.atDay(1).dayOfWeek.value - 1
    val cells: List<LocalDate?> =
        List<LocalDate?>(offset) { null } + (1..ym.lengthOfMonth()).map { ym.atDay(it) }
    val padded: List<LocalDate?> = cells + List<LocalDate?>((7 - cells.size % 7) % 7) { null }

    val recorded = (1..ym.lengthOfMonth())
        .map { totals[ym.atDay(it).toString()] ?: 0 }
        .filter { it > 0 }
    val avg = if (recorded.isEmpty()) 0 else recorded.sum() / recorded.size
    val weightDays = (1..ym.lengthOfMonth()).count { vm.weights.containsKey(ym.atDay(it).toString()) }

    Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(horizontal = 12.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { vm.shiftMonth(-1) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Önceki ay")
                }
                Text(
                    ym.format(DateTimeFormatter.ofPattern("LLLL yyyy", trLocale)),
                    style = MaterialTheme.typography.titleLarge
                )
                IconButton(onClick = { vm.shiftMonth(1) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, "Sonraki ay")
                }
            }

            Row(Modifier.fillMaxWidth()) {
                listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz").forEach {
                    Text(
                        it,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            padded.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    week.forEach { d ->
                        DayCell(
                            date = d,
                            kcal = d?.let { totals[it.toString()] } ?: 0,
                            weight = d?.let { vm.weights[it.toString()] },
                            budget = vm.budget,
                            isToday = d == today,
                            isSelected = d == vm.selectedDate,
                            onClick = { d?.let(onPickDay) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                "Kalori kaydı ${recorded.size} gün · günlük ortalama $avg kcal",
                style = MaterialTheme.typography.bodyMedium
            )
            Text("Kilo kaydı $weightDays gün", style = MaterialTheme.typography.bodyMedium)
            Text(
                "Kırmızı kalori: bütçe aşıldı · renkli kg: kilo kaydı",
                style = MaterialTheme.typography.labelSmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onPickDay(today) }) { Text("Bugüne git") }
                OutlinedButton(onClick = onOpenWeight) { Text("Kilo grafiği") }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate?,
    kcal: Int,
    weight: Double?,
    budget: Int,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (date == null) {
        Spacer(modifier.height(68.dp))
        return
    }
    val shape = RoundedCornerShape(10.dp)
    var m = modifier.height(68.dp).padding(2.dp).clip(shape)
    if (isToday) m = m.background(MaterialTheme.colorScheme.primaryContainer)
    if (isSelected) m = m.border(2.dp, MaterialTheme.colorScheme.primary, shape)

    Column(
        modifier = m.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            date.dayOfMonth.toString(),
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal
        )
        if (kcal > 0) {
            Text(
                kcal.toString(),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                color = if (kcal > budget) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (weight != null) {
            Text(
                "${fmtKg(weight)}kg",
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
    }
}


@Composable
internal  fun NumberField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter(Char::isDigit)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
    )
}

@Composable
private fun EntryDialog(
    initial: FoodEntry?,
    onDismiss: () -> Unit,
    onSave: (Meal, String, Int, Int, Int, Int) -> Unit
) {
    var meal by remember { mutableStateOf(initial?.meal ?: Meal.BREAKFAST) }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var kcal by remember { mutableStateOf(initial?.kcal?.toString() ?: "") }
    var protein by remember { mutableStateOf(initial?.protein?.takeIf { it > 0 }?.toString() ?: "") }
    var carbs by remember { mutableStateOf(initial?.carbs?.takeIf { it > 0 }?.toString() ?: "") }
    var fat by remember { mutableStateOf(initial?.fat?.takeIf { it > 0 }?.toString() ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Kalori ekle" else "Kaydı düzenle") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Meal.entries.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { m ->
                            FilterChip(
                                selected = meal == m,
                                onClick = { meal = m },
                                label = { Text(m.label) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Ne yedin? (opsiyonel)") },
                    singleLine = true
                )
                NumberField("Kalori (kcal)", kcal, { kcal = it }, Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField("Protein", protein, { protein = it }, Modifier.weight(1f))
                    NumberField("Karb", carbs, { carbs = it }, Modifier.weight(1f))
                    NumberField("Yağ", fat, { fat = it }, Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = kcal.toIntOrNull() != null,
                onClick = {
                    onSave(
                        meal, name, kcal.toInt(),
                        protein.toIntOrNull() ?: 0,
                        carbs.toIntOrNull() ?: 0,
                        fat.toIntOrNull() ?: 0
                    )
                }
            ) { Text(if (initial == null) "Ekle" else "Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("İptal") } }
    )
}

@Composable
private fun BudgetDialog(current: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var value by remember { mutableStateOf(current.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Günlük kalori bütçesi") },
        text = { NumberField("kcal", value, { value = it }, Modifier.fillMaxWidth()) },
        confirmButton = {
            TextButton(
                enabled = (value.toIntOrNull() ?: 0) > 0,
                onClick = { onSave(value.toInt()) }
            ) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("İptal") } }
    )
}