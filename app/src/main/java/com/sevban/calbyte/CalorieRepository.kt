package com.sevban.calbyte

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class CalorieRepository(context: Context) {
    private val prefs = context.getSharedPreferences("calbyte", Context.MODE_PRIVATE)

    var budget: Int
        get() = prefs.getInt("budget", 2000)
        set(value) { prefs.edit().putInt("budget", value).apply() }

    fun loadWeights(): Map<String, Double> {
        val o = JSONObject(prefs.getString("weights", "{}") ?: "{}")
        return o.keys().asSequence().associateWith { o.getDouble(it) }
    }

    fun saveWeights(map: Map<String, Double>) {
        val o = JSONObject()
        map.forEach { (date, kg) -> o.put(date, kg) }
        prefs.edit().putString("weights", o.toString()).apply()
    }

    fun loadEntries(): List<FoodEntry> {
        val arr = JSONArray(prefs.getString("entries", "[]") ?: "[]")
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            FoodEntry(
                id = o.getLong("id"),
                date = o.getString("date"),
                meal = Meal.valueOf(o.getString("meal")),
                name = o.getString("name"),
                kcal = o.getInt("kcal"),
                protein = o.getInt("protein"),
                carbs = o.getInt("carbs"),
                fat = o.getInt("fat")
            )
        }
    }

    fun saveEntries(list: List<FoodEntry>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("date", e.date)
                put("meal", e.meal.name)
                put("name", e.name)
                put("kcal", e.kcal)
                put("protein", e.protein)
                put("carbs", e.carbs)
                put("fat", e.fat)
            })
        }
        prefs.edit().putString("entries", arr.toString()).apply()
    }
}