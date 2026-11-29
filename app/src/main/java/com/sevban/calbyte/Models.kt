package com.sevban.calbyte

enum class Meal(val label: String) {
    BREAKFAST("Kahvaltı"),
    LUNCH("Öğle"),
    DINNER("Akşam"),
    SNACK("Atıştırmalık")
}

data class FoodEntry(
    val id: Long,
    val date: String,
    val meal: Meal,
    val name: String,
    val kcal: Int,
    val protein: Int,
    val carbs: Int,
    val fat: Int
)

data class Profile(
    val isMale: Boolean,
    val heightCm: Int,
    val birthYear: Int
)