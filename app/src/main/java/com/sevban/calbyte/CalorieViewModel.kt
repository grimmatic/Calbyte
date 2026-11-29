package com.sevban.calbyte

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import java.time.LocalDate
import java.time.YearMonth

class CalorieViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = CalorieRepository(app)

    var entries by mutableStateOf(repo.loadEntries())
        private set
    var budget by mutableStateOf(repo.budget)
        private set
    var selectedDate by mutableStateOf(LocalDate.now())
        private set
    var visibleMonth by mutableStateOf(YearMonth.now())
        private set
    var weights by mutableStateOf(repo.loadWeights())
        private set
    var profile by mutableStateOf(repo.loadProfile())
        private set

    val dayEntries: List<FoodEntry>
        get() = entries.filter { it.date == selectedDate.toString() }


    fun kcalByDate(): Map<String, Int> =
        entries.groupBy { it.date }.mapValues { (_, list) -> list.sumOf { it.kcal } }

    fun selectDate(date: LocalDate) {
        selectedDate = date
        visibleMonth = YearMonth.from(date)
    }

    fun shiftDay(days: Long) = selectDate(selectedDate.plusDays(days))
    fun shiftMonth(months: Long) { visibleMonth = visibleMonth.plusMonths(months) }

    fun updateBudget(value: Int) {
        budget = value
        repo.budget = value
    }

    fun addEntry(meal: Meal, name: String, kcal: Int, protein: Int, carbs: Int, fat: Int) {
        val entry = FoodEntry(
            id = System.currentTimeMillis(),
            date = selectedDate.toString(),
            meal = meal,
            name = name.ifBlank { meal.label },
            kcal = kcal, protein = protein, carbs = carbs, fat = fat
        )
        entries = entries + entry
        repo.saveEntries(entries)
    }


    fun updateEntry(updated: FoodEntry) {
        entries = entries.map { if (it.id == updated.id) updated else it }
        repo.saveEntries(entries)
    }

    fun deleteEntry(id: Long) {
        entries = entries.filter { it.id != id }
        repo.saveEntries(entries)
    }

    fun entriesOn(date: LocalDate): List<FoodEntry> =
        entries.filter { it.date == date.toString() }

    fun setWeight(date: LocalDate, kg: Double) {
        weights = weights + (date.toString() to kg)
        repo.saveWeights(weights)
    }

    fun removeWeight(date: LocalDate) {
        weights = weights - date.toString()
        repo.saveWeights(weights)
    }

    fun saveProfile(p: Profile) {
        profile = p
        repo.saveProfile(p)
    }

    val tdee: Int?
        get() {
            val p = profile ?: return null
            val kg = Insights.latestWeight(weights) ?: return null
            return Insights.tdee(p, kg)
        }
}