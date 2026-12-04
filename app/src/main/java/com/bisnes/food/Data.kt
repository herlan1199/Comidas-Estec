package com.bisnes.food

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject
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

data class Comedor(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val comensales: Int = 0,
    val dishIds: List<String> = emptyList(),
    val extraRice: Boolean = false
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

/* ---------- Almacén con persistencia ---------- */

class AppStore(context: Context) {
    private val prefs = context.getSharedPreferences("comedores_store", Context.MODE_PRIVATE)

    val dishes = mutableStateListOf<Dish>()
    val comedores = mutableStateListOf<Comedor>()

    init {
        if (prefs.contains("dishes")) load() else seed()
    }

    /** Datos iniciales. Las cantidades 0.0 deben completarse en la pestaña de productos. */
    private fun seed() {
        fun d(name: String, grams: Double, rice: Boolean = false, unit: Boolean = false): Dish =
            Dish(name = name, grams = grams, isRice = rice,
                measureType = if (unit) MeasureType.UNIT else MeasureType.WEIGHT).also { dishes.add(it) }

        val arrozBlanco = d("Arroz blanco", 230.0, true)
        val arrozMoro = d("Arroz moro", 230.0, true)
        val potajeColorado = d("Potaje colorado", 240.0)
        val potajeNegro = d("Potaje negro", 200.0)
        val cerdo = d("Cerdo asado", 0.0, unit = true)
        val malanga = d("Malanga hervida", 0.0, unit = true)
        val polloAsado = d("Pollo asado", 0.0, unit = true)
        val calabaza = d("Calabaza hervida", 0.0)
        val sopaPollo = d("Sopa de pollo", 0.0)
        val carneRes = d("Carne de res asada", 0.0, unit = true)
        val ensalada = d("Ensalada", 0.0)
        val polloFrito = d("Pollo frito", 0.0, unit = true)

        comedores.add(Comedor(name = "Comedor 1", comensales = 300,
            dishIds = listOf(arrozBlanco.id, potajeColorado.id, cerdo.id, malanga.id)))
        comedores.add(Comedor(name = "Comedor 2", comensales = 109,
            dishIds = listOf(arrozBlanco.id, potajeNegro.id, polloAsado.id, calabaza.id)))
        comedores.add(Comedor(name = "Comedor 5", comensales = 54,
            dishIds = listOf(arrozMoro.id, sopaPollo.id, carneRes.id, ensalada.id)))
        comedores.add(Comedor(name = "Comedor fertilizantes", comensales = 12,
            dishIds = listOf(arrozMoro.id, polloFrito.id, ensalada.id)))
        save()
    }

    private fun load() {
        dishes.clear()
        comedores.clear()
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
                    extraRice = o.getBoolean("extraRice")
                )
            )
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
            )
        }
        prefs.edit().putString("dishes", da.toString()).putString("comedores", ca.toString()).apply()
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
        for (i in comedores.indices) {
            val c = comedores[i]
            if (id in c.dishIds) comedores[i] = c.copy(dishIds = c.dishIds - id)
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

    /* ---------- Cálculo: comensales × cantidad ---------- */

    fun calculate(): List<ComedorResult> = comedores.map { c ->
        val lines = c.dishIds.mapNotNull { dish(it) }.map { d ->
            val extra = c.extraRice && d.isRice
            val g = if (extra) d.extraGrams else d.grams
            ResultLine(d.name, g, g * c.comensales, extra, d.measureType)
        }
        ComedorResult(c.name.ifBlank { "Comedor" }, c.comensales, lines)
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
