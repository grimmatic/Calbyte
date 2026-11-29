package com.sevban.calbyte

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
fun SettingsScreen(vm: CalorieViewModel, onClose: () -> Unit) {
    val saved = vm.profile
    var isMale by remember { mutableStateOf(saved?.isMale ?: true) }
    var height by remember { mutableStateOf(saved?.heightCm?.toString() ?: "") }
    var birthYear by remember { mutableStateOf(saved?.birthYear?.toString() ?: "") }

    val h = height.toIntOrNull()
    val by = birthYear.toIntOrNull()
    val valid = h != null && h in 120..230 && by != null && by in 1930..(LocalDate.now().year - 10)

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
                Text("Profil", style = MaterialTheme.typography.titleLarge)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = isMale, onClick = { isMale = true }, label = { Text("Erkek") })
                FilterChip(selected = !isMale, onClick = { isMale = false }, label = { Text("Kadın") })
            }
            NumberField("Boy (cm)", height, { height = it }, Modifier.fillMaxWidth())
            NumberField("Doğum yılı", birthYear, { birthYear = it }, Modifier.fillMaxWidth())

            Button(
                enabled = valid,
                onClick = { vm.saveProfile(Profile(isMale, h!!, by!!)) }
            ) { Text("Kaydet") }

            val tdee = vm.tdee
            when {
                vm.profile == null -> Text("Kaydedince tahmini günlük harcaman burada görünür.")
                tdee == null -> Text("Harcama tahmini için en az bir kilo kaydı gerekli.")
                else -> Text(
                    "Tahmini günlük harcama (BMR × 1.2, sedanter): $tdee kcal",
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}