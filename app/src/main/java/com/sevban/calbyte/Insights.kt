package com.sevban.calbyte

import java.time.LocalDate
import kotlin.math.roundToInt

object Insights {
    private const val KCAL_PER_KG = 7700.0
    private const val SEDENTARY = 1.2

    data class WeekSummary(val loggedDays: Int, val deficitKcal: Int) {
        val kg: Double get() = deficitKcal / KCAL_PER_KG
    }

    fun tdee(p: Profile, kg: Double, today: LocalDate = LocalDate.now()): Int {
        val age = today.year - p.birthYear
        val bmr = 10 * kg + 6.25 * p.heightCm - 5 * age + if (p.isMale) 5 else -161
        return (bmr * SEDENTARY).roundToInt()
    }

    fun latestWeight(weights: Map<String, Double>): Double? =
        weights.maxByOrNull { it.key }?.value

    fun kcalByDate(entries: List<FoodEntry>): Map<String, Int> =
        entries.groupBy { it.date }.mapValues { (_, l) -> l.sumOf { it.kcal } }

    fun weekSummary(entries: List<FoodEntry>, tdee: Int, today: LocalDate): WeekSummary {
        val totals = kcalByDate(entries)
        val days = (1..7).map { today.minusDays(it.toLong()).toString() }.filter { it in totals }
        return WeekSummary(days.size, days.sumOf { tdee - totals.getValue(it) })
    }

    fun streakEndingYesterday(entries: List<FoodEntry>, today: LocalDate): Int {
        val logged = entries.map { it.date }.toSet()
        var n = 0
        var d = today.minusDays(1)
        while (d.toString() in logged) { n++; d = d.minusDays(1) }
        return n
    }
}