package com.bisnes.food

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class MeasureType { WEIGHT, UNIT }

/** Producto/plato: la cantidad por comensal puede expresarse en gramos o unidades. */
data class Dish(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val grams: Double,
    val isRice: Boolean = false,
    val extraGrams: Double = 360.0, // norma extra (solo se usa si isRice)
    val measureType: MeasureType = MeasureType.WEIGHT
)

data class RecipeIngredient(
    val dishId: String,
    val amountPerPerson: Double
)

data class Recipe(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val ingredients: List<RecipeIngredient>
)

data class Comedor(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val comensales: Int = 0,
    val dishIds: List<String> = emptyList(),
    val extraRice: Boolean = false,
    val recipeIds: List<String> = emptyList()
)

data class ResultLine(
    val dishName: String,
    val gramsPerPerson: Double,
    val totalGrams: Double,
    val extra: Boolean,
    val measureType: MeasureType = MeasureType.WEIGHT
)

data class ComedorResult(val name: String, val comensales: Int, val lines: List<ResultLine>)

/* ---------- Formato ---------- */

fun fmtNum(d: Double): String =
    if (d % 1.0 == 0.0) String.format(Locale.US, "%.0f", d) else d.toString()

fun fmtG(d: Double): String = "${fmtNum(d)} g"

fun fmtKg(grams: Double): String = String.format(Locale.US, "%.2f kg", grams / 1000.0)

/** Clave del día actual (aaaa-MM-dd) para saber si el menú guardado es de hoy. */
fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

/** Fecha legible del día actual, p. ej. "04/12/2026". */
fun todayLabel(): String = SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date())

/* ---------- Almacén con persistencia ---------- */

class AppStore(context: Context) {
    private val prefs = context.getSharedPreferences("comedores_store", Context.MODE_PRIVATE)

    val dishes = mutableStateListOf<Dish>()
    val comedores = mutableStateListOf<Comedor>()
    val recipes = mutableStateListOf<Recipe>()

    /** Menú de comida del día: ids de los productos disponibles para los comedores. */
    val menuIds = mutableStateListOf<String>()
    var menuDate by mutableStateOf("")
        private set

    /** Verdadero si falta definir el menú de hoy (primer uso o día nuevo). */
    fun needsMenu(): Boolean = menuIds.isEmpty() || menuDate != todayKey()

    init {
        if (prefs.contains("dishes")) load() else seed()
    }

    /** Datos iniciales: solo el catálogo de productos. Las cantidades 0.0 deben completarse al armar el menú o en Platos. Los comedores se agregan después de definir el menú del día. */
    private fun seed() {
        fun d(name: String, grams: Double, rice: Boolean = false, unit: Boolean = false): Dish =
            Dish(name = name, grams = grams, isRice = rice,
                measureType = if (unit) MeasureType.UNIT else MeasureType.WEIGHT).also { dishes.add(it) }

        d("Arroz blanco", 230.0, true)
        d("Arroz moro", 230.0, true)
        d("Potaje colorado", 240.0)
        d("Potaje negro", 200.0)
        d("Cerdo asado", 0.0, unit = true)
        d("Malanga hervida", 0.0, unit = true)
        d("Pollo asado", 0.0, unit = true)
        d("Calabaza hervida", 0.0)
        d("Sopa de pollo", 0.0)
        d("Carne de res asada", 0.0, unit = true)
        d("Ensalada", 0.0)
        d("Pollo frito", 0.0, unit = true)

        save()
    }

    private fun load() {
        dishes.clear()
        comedores.clear()
        recipes.clear()
        menuIds.clear()
        val ma = JSONArray(prefs.getString("menuIds", "[]"))
        for (i in 0 until ma.length()) menuIds.add(ma.getString(i))
        menuDate = prefs.getString("menuDate", "") ?: ""
        val da = JSONArray(prefs.getString("dishes", "[]"))
        for (i in 0 until da.length()) {
            val o = da.getJSONObject(i)
            dishes.add(
                Dish(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    grams = o.getDouble("grams"),
                    isRice = o.getBoolean("rice"),
                    extraGrams = o.getDouble("extra"),
                    measureType = runCatching { MeasureType.valueOf(o.optString("measureType", "WEIGHT")) }.getOrDefault(MeasureType.WEIGHT)
                )
            )
        }
        val ca = JSONArray(prefs.getString("comedores", "[]"))
        for (i in 0 until ca.length()) {
            val o = ca.getJSONObject(i)
            val ids = o.getJSONArray("dishIds")
            comedores.add(
                Comedor(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    comensales = o.getInt("comensales"),
                    dishIds = List(ids.length()) { ids.getString(it) },
                    extraRice = o.optBoolean("extraRice", false),
                    recipeIds = runCatching { val ra = o.getJSONArray("recipeIds"); List(ra.length()) { ra.getString(it) } }.getOrDefault(emptyList())
                )
            )
        }
        val ra = JSONArray(prefs.getString("recipes", "[]"))
        for (i in 0 until ra.length()) {
            val ro = ra.getJSONObject(i)
            val ia = ro.optJSONArray("ingredients") ?: JSONArray()
            val ingredients = (0 until ia.length()).map { j ->
                val io = ia.getJSONObject(j)
                RecipeIngredient(io.getString("dishId"), io.getDouble("amountPerPerson"))
            }
            recipes.add(Recipe(ro.getString("id"), ro.getString("name"), ingredients))
        }
    }

    private fun save() {
        val da = JSONArray()
        dishes.forEach {
            da.put(
                JSONObject().put("id", it.id).put("name", it.name).put("grams", it.grams)
                    .put("rice", it.isRice).put("extra", it.extraGrams).put("measureType", it.measureType.name)
            )
        }
        val ca = JSONArray()
        comedores.forEach { c ->
            ca.put(
                JSONObject().put("id", c.id).put("name", c.name).put("comensales", c.comensales)
                    .put("dishIds", JSONArray(c.dishIds)).put("extraRice", c.extraRice)
                    .put("recipeIds", JSONArray(c.recipeIds))
            )
        }
        val ra = JSONArray()
        recipes.forEach { recipe ->
            val ingredients = JSONArray()
            recipe.ingredients.forEach { ingredients.put(JSONObject().put("dishId", it.dishId).put("amountPerPerson", it.amountPerPerson)) }
            ra.put(JSONObject().put("id", recipe.id).put("name", recipe.name).put("ingredients", ingredients))
        }
        prefs.edit().putString("dishes", da.toString()).putString("comedores", ca.toString()).putString("recipes", ra.toString())
            .putString("menuIds", JSONArray(menuIds.toList()).toString()).putString("menuDate", menuDate).apply()
    }

    /* ---------- Platos ---------- */

    fun dish(id: String): Dish? = dishes.firstOrNull { it.id == id }

    fun addDish(d: Dish) {
        dishes.add(d)
        save()
    }

    fun updateDish(d: Dish) {
        val i = dishes.indexOfFirst { it.id == d.id }
        if (i >= 0) {
            dishes[i] = d
            save()
        }
    }

    fun deleteDish(id: String) {
        dishes.removeAll { it.id == id }
        menuIds.remove(id)
        for (i in recipes.indices) recipes[i] = recipes[i].copy(ingredients = recipes[i].ingredients.filterNot { it.dishId == id })
        for (i in comedores.indices) {
            val c = comedores[i]
            if (id in c.dishIds) comedores[i] = c.copy(dishIds = c.dishIds - id)
        }
        save()
    }

    /* ---------- Menú del día ---------- */

    /** Guarda el menú de hoy y quita de los comedores los productos que ya no están en el menú. */
    fun setMenu(ids: List<String>) {
        val clean = ids.filter { id -> dishes.any { it.id == id } }.distinct()
        menuIds.clear()
        menuIds.addAll(clean)
        menuDate = todayKey()
        for (i in comedores.indices) {
            val c = comedores[i]
            val kept = c.dishIds.filter { it in menuIds }
            if (kept != c.dishIds) comedores[i] = c.copy(dishIds = kept)
        }
        save()
    }

    /* ---------- Comedores ---------- */

    fun addComedor() {
        comedores.add(Comedor(name = "Comedor ${comedores.size + 1}"))
        save()
    }

    fun updateComedor(c: Comedor) {
        val i = comedores.indexOfFirst { it.id == c.id }
        if (i >= 0) {
            comedores[i] = c
            save()
        }
    }

    fun deleteComedor(id: String) {
        comedores.removeAll { it.id == id }
        save()
    }

    fun recipe(id: String): Recipe? = recipes.firstOrNull { it.id == id }
    fun addRecipe(recipe: Recipe) { recipes.add(recipe); save() }
    fun updateRecipe(recipe: Recipe) { val i = recipes.indexOfFirst { it.id == recipe.id }; if (i >= 0) { recipes[i] = recipe; save() } }
    fun deleteRecipe(id: String) { recipes.removeAll { it.id == id }; for (i in comedores.indices) comedores[i] = comedores[i].copy(recipeIds = comedores[i].recipeIds - id); save() }

    /* ---------- Cálculo: comensales × cantidad ---------- */

    fun calculate(): List<ComedorResult> = comedores.map { c ->
        val expanded = mutableListOf<ResultLine>()
        c.dishIds.mapNotNull { dish(it) }.forEach { d ->
            val extra = c.extraRice && d.isRice
            val amount = if (extra) d.extraGrams else d.grams
            expanded.add(ResultLine(d.name, amount, amount * c.comensales, extra, d.measureType))
        }
        val merged = expanded.groupBy { it.dishName to it.measureType }.map { (_, same) ->
            same.first().copy(
                gramsPerPerson = same.sumOf { it.gramsPerPerson },
                totalGrams = same.sumOf { it.totalGrams },
                extra = same.any { it.extra }
            )
        }
        ComedorResult(c.name.ifBlank { "Comedor" }, c.comensales, merged)
    }
}

/** Total por plato sumando todos los comedores. */
fun totalsOf(results: List<ComedorResult>): List<TotalLine> =
    results.flatMap { it.lines }
        .groupBy { it.dishName to it.measureType }
        .map { (key, lines) -> TotalLine(key.first, lines.sumOf { it.totalGrams }, key.second) }

data class TotalLine(val dishName: String, val total: Double, val measureType: MeasureType)

fun fmtQuantity(value: Double, type: MeasureType): String =
    if (type == MeasureType.WEIGHT) fmtKg(value) else "${fmtNum(value)} ud."

fun buildShareText(results: List<ComedorResult>): String = buildString {
    results.forEach { r ->
        appendLine("${r.name} — ${r.comensales} comensales")
        r.lines.forEach { l ->
            val extra = if (l.extra) " (norma extra)" else ""
            appendLine("  • ${l.dishName}: ${fmtQuantity(l.totalGrams, l.measureType)} (${fmtQuantity(l.gramsPerPerson, l.measureType)} por comensal × ${r.comensales})$extra")
        }
        appendLine()
    }
    appendLine("TOTALES")
    totalsOf(results).forEach { t -> appendLine("  • ${t.dishName}: ${fmtQuantity(t.total, t.measureType)}") }
}
