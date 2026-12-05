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

/**
 * Variante de un plato: otra cantidad por comensal (p. ej. "Arroz blanco extra" 360 g).
 * Tiene su propia unidad de medida: un plato por peso puede tener una variante por unidades.
 */
data class DishVariant(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val amount: Double,
    val measureType: MeasureType = MeasureType.WEIGHT
)

/** Plato: la cantidad por comensal puede expresarse en gramos o unidades. Puede tener variantes. */
data class Dish(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val grams: Double,
    val measureType: MeasureType = MeasureType.WEIGHT,
    val variants: List<DishVariant> = emptyList()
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
    /** Variante elegida por plato (dishId -> variantId). Sin entrada = cantidad normal del plato. */
    val variantByDish: Map<String, String> = emptyMap(),
    val recipeIds: List<String> = emptyList(),
    /** Sobrescrituras de comensales por plato. Si no existe, se usa el total del comedor. */
    val peopleByDish: Map<String, Int> = emptyMap()
)

data class ResultLine(
    val dishName: String,
    val gramsPerPerson: Double,
    val totalGrams: Double,
    val variant: String? = null,
    val measureType: MeasureType = MeasureType.WEIGHT,
    /** Comensales que consumen este plato; 0 indica dato antiguo/no especificado. */
    val people: Int = 0
)

data class ComedorResult(val name: String, val comensales: Int, val lines: List<ResultLine>)

/** Pedido calculado y guardado en el historial. */
data class SavedOrder(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long,
    val results: List<ComedorResult>
)

private const val MAX_HISTORY = 50

fun fmtDateTime(millis: Long): String =
    SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(millis))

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
    private val appContext = context.applicationContext
    private val prefs = context.getSharedPreferences("comedores_store", Context.MODE_PRIVATE)
    private var lastBackup = ""

    /** El usuario eligió no activar el respaldo en archivo (no se vuelve a pedir en cada inicio). */
    var backupSkipped by mutableStateOf(prefs.getBoolean("backupSkipped", false))
        private set

    val dishes = mutableStateListOf<Dish>()
    val comedores = mutableStateListOf<Comedor>()
    val recipes = mutableStateListOf<Recipe>()

    /** Historial de pedidos calculados (el más reciente primero). */
    val history = mutableStateListOf<SavedOrder>()

    /** Menú de comida del día: ids de los productos disponibles para los comedores. */
    val menuIds = mutableStateListOf<String>()
    var menuDate by mutableStateOf("")
        private set

    /** Verdadero si falta definir el menú de hoy (primer uso o día nuevo). */
    fun needsMenu(): Boolean = menuIds.isEmpty() || menuDate != todayKey()

    init {
        // Primera vez: no hay platos; la app pide registrarlos. Si hay acceso al archivo de
        // respaldo, se recuperan los platos guardados (por ejemplo tras reinstalar la app).
        if (prefs.contains("dishes")) load()
        loadHistory()
        syncBackup()
    }

    fun skipBackup() {
        backupSkipped = true
        prefs.edit().putBoolean("backupSkipped", true).apply()
    }

    /* ---------- Respaldo de platos en archivo ---------- */

    private fun dishToJson(d: Dish): JSONObject {
        val va = JSONArray()
        d.variants.forEach {
            va.put(JSONObject().put("id", it.id).put("name", it.name).put("amount", it.amount).put("measureType", it.measureType.name))
        }
        return JSONObject().put("id", d.id).put("name", d.name).put("grams", d.grams)
            .put("measureType", d.measureType.name).put("variants", va)
    }

    private fun dishFromJson(o: JSONObject): Dish {
        val id = o.getString("id")
        val type = runCatching { MeasureType.valueOf(o.optString("measureType", "WEIGHT")) }.getOrDefault(MeasureType.WEIGHT)
        // Solo variantes agregadas a mano. Se descartan las "<plato> extra" que creó la migración
        // automática anterior (id "<plato>-extra"); las manuales siempre tienen otro id.
        // Las variantes guardadas antes de tener unidad propia usan la del plato.
        val variants = if (o.has("variants")) {
            val va = o.getJSONArray("variants")
            List(va.length()) { i ->
                val v = va.getJSONObject(i)
                DishVariant(
                    id = v.getString("id"),
                    name = v.getString("name"),
                    amount = v.getDouble("amount"),
                    measureType = runCatching { MeasureType.valueOf(v.getString("measureType")) }.getOrDefault(type)
                )
            }.filter { it.id != "$id-extra" }
        } else emptyList()
        return Dish(
            id = id,
            name = o.getString("name"),
            grams = o.getDouble("grams"),
            measureType = type,
            variants = variants
        )
    }

    private fun dishesJson(): String {
        val da = JSONArray()
        dishes.forEach { da.put(dishToJson(it)) }
        return JSONObject().put("app", "ComidasEstec").put("version", 2).put("dishes", da).toString(2)
    }

    private fun parseDishes(text: String): List<Dish>? = runCatching {
        val da = JSONObject(text).getJSONArray("dishes")
        List(da.length()) { i -> dishFromJson(da.getJSONObject(i)) }
    }.getOrNull()

    /** Escribe el archivo solo si hay acceso y los platos cambiaron desde la última vez. */
    private fun backupDishes() {
        val json = dishesJson()
        if (json == lastBackup || !BackupFile.hasAccess(appContext)) return
        if (BackupFile.write(json)) lastBackup = json
    }

    /**
     * Recupera del archivo los platos que falten (por nombre) y deja el archivo al día.
     * Si el archivo existe pero está dañado, no se sobrescribe hasta el próximo cambio de platos.
     */
    fun syncBackup() {
        if (!BackupFile.hasAccess(appContext)) return
        val text = BackupFile.read()
        if (text != null) {
            val fromFile = parseDishes(text) ?: return
            var added = false
            fromFile.forEach { f ->
                if (dishes.none { it.name.trim().equals(f.name.trim(), ignoreCase = true) }) {
                    dishes.add(f)
                    added = true
                }
            }
            if (added) { save(); return }
        }
        backupDishes()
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
        for (i in 0 until da.length()) dishes.add(dishFromJson(da.getJSONObject(i)))
        val ca = JSONArray(prefs.getString("comedores", "[]"))
        for (i in 0 until ca.length()) {
            val o = ca.getJSONObject(i)
            val ids = o.getJSONArray("dishIds")
            val dishIds = List(ids.length()) { ids.getString(it) }
            val vmap = mutableMapOf<String, String>()
            o.optJSONObject("variants")?.let { vo -> vo.keys().forEach { k -> vmap[k] = vo.getString(k) } }
            comedores.add(
                Comedor(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    comensales = o.getInt("comensales"),
                    dishIds = dishIds,
                    variantByDish = vmap,
                    recipeIds = runCatching { val ra = o.getJSONArray("recipeIds"); List(ra.length()) { ra.getString(it) } }.getOrDefault(emptyList()),
                    peopleByDish = runCatching { val po = o.getJSONObject("peopleByDish"); buildMap { po.keys().forEach { key -> put(key, po.getInt(key)) } } }.getOrDefault(emptyMap())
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
        dishes.forEach { da.put(dishToJson(it)) }
        val ca = JSONArray()
        comedores.forEach { c ->
            ca.put(
                JSONObject().put("id", c.id).put("name", c.name).put("comensales", c.comensales)
                    .put("dishIds", JSONArray(c.dishIds)).put("variants", JSONObject(c.variantByDish))
                    .put("recipeIds", JSONArray(c.recipeIds)).put("peopleByDish", JSONObject(c.peopleByDish))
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
        backupDishes()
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
            // Si se borró una variante que algún comedor tenía elegida, vuelve a la cantidad normal.
            val valid = d.variants.map { it.id }.toSet()
            for (k in comedores.indices) {
                val c = comedores[k]
                val chosen = c.variantByDish[d.id]
                if (chosen != null && chosen !in valid) comedores[k] = c.copy(variantByDish = c.variantByDish - d.id)
            }
            save()
        }
    }

    fun deleteDish(id: String) {
        dishes.removeAll { it.id == id }
        menuIds.remove(id)
        for (i in recipes.indices) recipes[i] = recipes[i].copy(ingredients = recipes[i].ingredients.filterNot { it.dishId == id })
        for (i in comedores.indices) {
            val c = comedores[i]
            if (id in c.dishIds || id in c.variantByDish) {
                comedores[i] = c.copy(dishIds = c.dishIds - id, variantByDish = c.variantByDish - id)
            }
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
            if (kept != c.dishIds) comedores[i] = c.copy(dishIds = kept, variantByDish = c.variantByDish.filterKeys { it in kept })
        }
        save()
    }

    /* ---------- Comedores ---------- */

    /** Agrega un comedor vacío y devuelve su id para poder abrirlo en la pantalla. */
    fun addComedor(): String {
        val c = Comedor(name = "Comedor ${comedores.size + 1}")
        comedores.add(c)
        save()
        return c.id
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

    /* ---------- Historial de pedidos ---------- */

    private fun orderToJson(o: SavedOrder): JSONObject {
        val ra = JSONArray()
        o.results.forEach { r ->
            val la = JSONArray()
            r.lines.forEach { l ->
                la.put(
                    JSONObject().put("dish", l.dishName).put("per", l.gramsPerPerson).put("total", l.totalGrams)
                        .put("variant", l.variant).put("type", l.measureType.name).put("people", l.people)
                )
            }
            ra.put(JSONObject().put("name", r.name).put("comensales", r.comensales).put("lines", la))
        }
        return JSONObject().put("id", o.id).put("time", o.timestamp).put("results", ra)
    }

    private fun orderFromJson(o: JSONObject): SavedOrder {
        val ra = o.getJSONArray("results")
        val results = List(ra.length()) { i ->
            val r = ra.getJSONObject(i)
            val la = r.getJSONArray("lines")
            ComedorResult(
                name = r.getString("name"),
                comensales = r.getInt("comensales"),
                lines = List(la.length()) { j ->
                    val l = la.getJSONObject(j)
                    ResultLine(
                        dishName = l.getString("dish"),
                        gramsPerPerson = l.getDouble("per"),
                        totalGrams = l.getDouble("total"),
                        variant = l.optString("variant", "").takeIf { it.isNotBlank() },
                        measureType = runCatching { MeasureType.valueOf(l.getString("type")) }.getOrDefault(MeasureType.WEIGHT),
                        people = l.optInt("people", r.getInt("comensales"))
                    )
                }
            )
        }
        return SavedOrder(id = o.getString("id"), timestamp = o.getLong("time"), results = results)
    }

    private fun loadHistory() {
        history.clear()
        runCatching {
            val ha = JSONArray(prefs.getString("history", "[]"))
            for (i in 0 until ha.length()) history.add(orderFromJson(ha.getJSONObject(i)))
        }
    }

    // El historial se guarda aparte para no reescribirlo con cada cambio de un comedor.
    private fun saveHistory() {
        val ha = JSONArray()
        history.forEach { ha.put(orderToJson(it)) }
        prefs.edit().putString("history", ha.toString()).apply()
    }

    /** Guarda el pedido calculado. Si es idéntico al último, solo se actualiza su fecha. */
    fun saveOrder(results: List<ComedorResult>) {
        val now = System.currentTimeMillis()
        val last = history.firstOrNull()
        if (last != null && last.results == results) {
            history[0] = last.copy(timestamp = now)
        } else {
            history.add(0, SavedOrder(timestamp = now, results = results))
            while (history.size > MAX_HISTORY) history.removeAt(history.lastIndex)
        }
        saveHistory()
    }

    fun deleteOrder(id: String) {
        history.removeAll { it.id == id }
        saveHistory()
    }

    /* ---------- Avisos antes de calcular ---------- */

    private fun chosenVariant(c: Comedor, d: Dish): DishVariant? =
        c.variantByDish[d.id]?.let { vid -> d.variants.firstOrNull { it.id == vid } }

    /** Hay al menos un comedor con comensales y un plato con cantidad. */
    fun hasCalculableData(): Boolean = comedores.any { c ->
        c.dishIds.mapNotNull { dish(it) }.any { d -> (c.peopleByDish[d.id] ?: c.comensales) > 0 && (chosenVariant(c, d)?.amount ?: d.grams) > 0.0 }
    }

    private fun namesList(names: List<String>): String {
        val shown = names.take(4).joinToString(", ")
        return if (names.size > 4) "$shown y ${names.size - 4} más" else shown
    }

    private fun comedorLabel(c: Comedor) = c.name.ifBlank { "Comedor sin nombre" }

    /** Motivos que IMPIDEN calcular: comedores sin comensales o sin platos marcados. */
    fun blockers(): List<String> {
        val out = mutableListOf<String>()
        val noPeople = comedores.filter { it.comensales <= 0 }.map { comedorLabel(it) }
        if (noPeople.isNotEmpty()) out += "Sin comensales: ${namesList(noPeople)}"
        val noDishes = comedores.filter { c -> c.dishIds.none { dish(it) != null } }.map { comedorLabel(it) }
        if (noDishes.isNotEmpty()) out += "Sin platos marcados: ${namesList(noDishes)}"
        return out
    }

    /** Avisos que se pueden ignorar: platos sin cantidad o repetidos en el menú. */
    fun warnings(): List<String> {
        val out = mutableListOf<String>()

        val noQty = comedores.flatMap { c ->
            c.dishIds.mapNotNull { dish(it) }
                .filter { d -> (chosenVariant(c, d)?.amount ?: d.grams) <= 0.0 }
                .map { it.name }
        }.distinct()
        if (noQty.isNotEmpty()) out += "Platos sin cantidad (saldrán en 0): ${namesList(noQty)}"

        val repeated = menuIds.mapNotNull { dish(it) }
            .groupBy { it.name.trim().lowercase() }
            .filter { it.value.size > 1 }
            .map { it.value.first().name }
        if (repeated.isNotEmpty()) out += "Platos repetidos en el menú: ${namesList(repeated)}"
        return out
    }

    /* ---------- Cálculo: comensales × cantidad ---------- */

    fun calculate(): List<ComedorResult> = comedores.map { c ->
        val expanded = mutableListOf<ResultLine>()
        c.dishIds.mapNotNull { dish(it) }.forEach { d ->
            val variant = c.variantByDish[d.id]?.let { vid -> d.variants.firstOrNull { it.id == vid } }
            val amount = variant?.amount ?: d.grams
            val type = variant?.measureType ?: d.measureType
            val people = (c.peopleByDish[d.id] ?: c.comensales).coerceIn(0, c.comensales.coerceAtLeast(0))
            expanded.add(ResultLine(d.name, amount, amount * people, variant?.name, type, people))
        }
        val merged = expanded.groupBy { it.dishName to it.measureType }.map { (_, same) ->
            same.first().copy(
                gramsPerPerson = same.sumOf { it.gramsPerPerson },
                totalGrams = same.sumOf { it.totalGrams },
                variant = same.firstNotNullOfOrNull { it.variant }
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
            val extra = l.variant?.let { " ($it)" } ?: ""
            appendLine("  • ${l.dishName}: ${fmtQuantity(l.totalGrams, l.measureType)} (${fmtQuantity(l.gramsPerPerson, l.measureType)} por comensal × ${l.people})$extra")
        }
        appendLine()
    }
    appendLine("TOTALES")
    totalsOf(results).forEach { t -> appendLine("  • ${t.dishName}: ${fmtQuantity(t.total, t.measureType)}") }
}
