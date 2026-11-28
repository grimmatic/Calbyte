package com.sevban.calbyte

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

internal fun fmtKg(v: Double): String = String.format(trLocale, "%.1f", v)

private val detailFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy, EEEE", trLocale)


@Composable
fun WeightCard(weight: Double?, onEdit: () -> Unit, onOpenChart: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onEdit)) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Kilo", style = MaterialTheme.typography.labelMedium)
                if (weight != null) {
                    Text("${fmtKg(weight)} kg", style = MaterialTheme.typography.titleMedium)
                } else {
                    Text("Kayıt yok · eklemek için dokun", style = MaterialTheme.typography.bodyMedium)
                }
            }
            TextButton(onClick = onOpenChart) { Text("Grafik") }
        }
    }
}

@Composable
fun WeightDialog(
    initial: Double?,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit,
    onDelete: () -> Unit
) {
    var text by remember { mutableStateOf(initial?.let { fmtKg(it) } ?: "") }
    val parsed = text.replace(',', '.').toDoubleOrNull()
    val valid = parsed != null && parsed in 20.0..400.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kilo (kg)") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { v -> text = v.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                label = { Text("kg") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { parsed?.let(onSave) }) { Text("Kaydet") }
        },
        dismissButton = {
            Row {
                if (initial != null) TextButton(onClick = onDelete) { Text("Sil") }
                TextButton(onClick = onDismiss) { Text("İptal") }
            }
        }
    )
}


@Composable
fun WeightScreen(vm: CalorieViewModel, onClose: () -> Unit) {
    var days by remember { mutableStateOf(30) }
    var selectedIdx by remember(days) { mutableStateOf<Int?>(null) }

    val all = vm.weights.entries
        .map { LocalDate.parse(it.key) to it.value }
        .sortedBy { it.first }
    val cutoff = LocalDate.now().minusDays(days.toLong())
    val shown = if (days == 0) all else all.filter { !it.first.isBefore(cutoff) }

    Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(horizontal = 16.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") }
                Text("Kilo değişimi", style = MaterialTheme.typography.titleLarge)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("30 gün" to 30, "90 gün" to 90, "Tümü" to 0).forEach { (label, d) ->
                    FilterChip(selected = days == d, onClick = { days = d }, label = { Text(label) })
                }
            }

            if (shown.isEmpty()) {
                Text("Bu aralıkta kilo kaydı yok. Günlük ekrandaki Kilo kartına dokunarak ekleyebilirsin.")
            } else {
                val first = shown.first().second
                val last = shown.last().second
                val delta = last - first

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard("Başlangıç", "${fmtKg(first)} kg", Modifier.weight(1f))
                    StatCard("Son", "${fmtKg(last)} kg", Modifier.weight(1f))
                    StatCard("Değişim", String.format(trLocale, "%+.1f kg", delta), Modifier.weight(1f))
                }

                if (shown.size < 2) {
                    Text("Grafik için bu aralıkta en az 2 kayıt gerekli.")
                } else {
                    val minW = shown.minOf { it.second }
                    val maxW = shown.maxOf { it.second }
                    val pad = ((maxW - minW) * 0.15).coerceAtLeast(0.5)
                    val loInt = floor(minW - pad).toInt()
                    var hiInt = ceil(maxW + pad).toInt()
                    hiInt += (3 - (hiInt - loInt) % 3) % 3
                    val step = (hiInt - loInt) / 3
                    val lo = loInt.toDouble()
                    val hi = hiInt.toDouble()

                    val sel = selectedIdx?.let { shown.getOrNull(it) }
                    val prev = selectedIdx?.let { shown.getOrNull(it - 1) }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            if (sel != null) {
                                Text(
                                    "${sel.first.format(detailFmt)} · ${fmtKg(sel.second)} kg",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                if (prev != null) {
                                    Text(
                                        "Önceki kayda göre " +
                                                String.format(trLocale, "%+.1f kg", sel.second - prev.second),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            } else {
                                Text(
                                    "Detay için bir noktaya dokun",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }

                    Row(Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.width(44.dp).height(200.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            for (i in 0..3) {
                                Text((hiInt - step * i).toString(), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        WeightChart(
                            points = shown,
                            lo = lo,
                            hi = hi,
                            selected = selectedIdx,
                            onSelect = { selectedIdx = it },
                            modifier = Modifier.weight(1f).height(200.dp)
                        )
                    }

                    val fmt = DateTimeFormatter.ofPattern("d MMM yyyy", trLocale)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 44.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(shown.first().first.format(fmt), style = MaterialTheme.typography.labelSmall)
                        Text(shown.last().first.format(fmt), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier.padding(12.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.titleMedium)
        }
    }
}

private fun xPos(day: LocalDate, firstDay: Long, span: Float, w: Float, inset: Float): Float =
    inset + (w - 2 * inset) * ((day.toEpochDay() - firstDay).toFloat() / span)

@Composable
private fun WeightChart(
    points: List<Pair<LocalDate, Double>>,
    lo: Double,
    hi: Double,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val surfaceColor = MaterialTheme.colorScheme.surface
    val firstDay = points.first().first.toEpochDay()
    val span = (points.last().first.toEpochDay() - firstDay).coerceAtLeast(1).toFloat()

    Canvas(
        modifier = modifier.pointerInput(points, selected) {
            detectTapGestures { tap ->
                val w = size.width.toFloat()
                val inset = 8.dp.toPx()
                val nearest = points.indices.minByOrNull { i ->
                    abs(xPos(points[i].first, firstDay, span, w, inset) - tap.x)
                }
                onSelect(if (nearest == selected) null else nearest)
            }
        }
    ) {
        val w = size.width
        val h = size.height
        val inset = 8.dp.toPx()

        for (i in 0..3) {
            val y = h * i / 3f
            drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
        }

        fun yOf(v: Double) = h * (1f - ((v - lo) / (hi - lo)).toFloat())

        val path = Path()
        points.forEachIndexed { i, (d, v) ->
            val x = xPos(d, firstDay, span, w, inset)
            if (i == 0) path.moveTo(x, yOf(v)) else path.lineTo(x, yOf(v))
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        points.forEach { (d, v) ->
            drawCircle(
                lineColor,
                radius = 4.dp.toPx(),
                center = Offset(xPos(d, firstDay, span, w, inset), yOf(v))
            )
        }

        selected?.let { i ->
            val (d, v) = points[i]
            val x = xPos(d, firstDay, span, w, inset)
            val y = yOf(v)
            drawLine(lineColor.copy(alpha = 0.4f), Offset(x, 0f), Offset(x, h), strokeWidth = 1.dp.toPx())
            drawCircle(lineColor, radius = 8.dp.toPx(), center = Offset(x, y))
            drawCircle(surfaceColor, radius = 4.dp.toPx(), center = Offset(x, y))
        }
    }
}