package com.bisnes.food

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.UUID

private val BgColor = Color(0xFFFFF8EE)
private val Accent = Color(0xFFE65100)

@Composable
fun MainScreen(store: AppStore) {
    var tab by remember { mutableIntStateOf(0) }
    var results by remember { mutableStateOf<List<ComedorResult>?>(null) }

    val res = results
    if (res != null) {
        ResultsScreen(res, onBack = { results = null })
        return
    }

    Scaffold(
        containerColor = BgColor,
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0, onClick = { tab = 0 },
                    icon = { Text("🏢") }, label = { Text("Comedores") }
                )
                NavigationBarItem(
                    selected = tab == 1, onClick = { tab = 1 },
                    icon = { Text("🍲") }, label = { Text("Platos") }
                )
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (tab == 0) ComedoresTab(store) { results = store.calculate() }
            else PlatosTab(store)
        }
    }
}

/* ------------------------------------------------------------------ */
/*  PESTAÑA COMEDORES                                                  */
/* ------------------------------------------------------------------ */

@Composable
private fun ComedoresTab(store: AppStore, onCalculate: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Text(
            "Comedores",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp)
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(store.comedores, key = { it.id }) { c -> ComedorCard(c, store) }
            item {
                OutlinedButton(onClick = { store.addComedor() }, modifier = Modifier.fillMaxWidth()) {
                    Text("➕ Agregar comedor")
                }
            }
        }
        Button(
            onClick = onCalculate,
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp)
        ) { Text("Calcular", fontSize = 18.sp) }
    }
}

@Composable
private fun ComedorCard(c: Comedor, store: AppStore) {
    var menuOpen by remember { mutableStateOf(false) }
    var showNewDish by remember { mutableStateOf(false) }
    val selected = c.dishIds.mapNotNull { store.dish(it) }
    val available = store.dishes.filter { it.id !in c.dishIds }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = c.name,
                    onValueChange = { store.updateComedor(c.copy(name = it)) },
                    label = { Text("Comedor") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = if (c.comensales == 0) "" else c.comensales.toString(),
                    onValueChange = { v ->
                        val n = v.filter(Char::isDigit).take(6).toIntOrNull() ?: 0
                        store.updateComedor(c.copy(comensales = n))
                    },
                    label = { Text("Comensales") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(124.dp)
                )
            }

            selected.forEach { d ->
                val extra = c.extraRice && d.isRice
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(d.name, Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Text(
                        text = if (d.grams == 0.0) "⚠ sin cantidad"
                        else if (d.measureType == MeasureType.WEIGHT) fmtG(if (extra) d.extraGrams else d.grams) else "${fmtNum(d.grams)} ud.",
                        color = if (extra || d.grams == 0.0) Accent else Color.Gray,
                        fontSize = 14.sp
                    )
                    IconButton(onClick = { store.updateComedor(c.copy(dishIds = c.dishIds - d.id)) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Quitar plato")
                    }
                }
            }

            // Norma extra: solo aparece si el comedor tiene algún arroz
            val rice = selected.firstOrNull { it.isRice }
            if (rice != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = c.extraRice,
                        onCheckedChange = { store.updateComedor(c.copy(extraRice = it)) }
                    )
                    Text("Norma extra de arroz (${fmtG(rice.extraGrams)})")
                }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    OutlinedButton(onClick = { menuOpen = true }) { Text("➕ Agregar producto") }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        available.forEach { d ->
                            DropdownMenuItem(
                                text = { Text("${d.name}  ·  ${if (d.measureType == MeasureType.WEIGHT) fmtG(d.grams) else fmtNum(d.grams) + " ud."}") },
                                onClick = {
                                    store.updateComedor(c.copy(dishIds = c.dishIds + d.id))
                                    menuOpen = false
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("📝 Registrar producto nuevo…", fontWeight = FontWeight.Bold) },
                            onClick = {
                                menuOpen = false
                                showNewDish = true
                            }
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { store.deleteComedor(c.id) }) {
                    Text("Eliminar", color = Color(0xFFC62828))
                }
            }
        }
    }

    if (showNewDish) {
        DishDialog(
            initial = null,
            onDismiss = { showNewDish = false },
            onSave = { d ->
                store.addDish(d)
                store.updateComedor(c.copy(dishIds = c.dishIds + d.id)) // se agrega solo al comedor
                showNewDish = false
            }
        )
    }
}

/* ------------------------------------------------------------------ */
/*  PESTAÑA PLATOS (registro independiente)                            */
/* ------------------------------------------------------------------ */

@Composable
private fun PlatosTab(store: AppStore) {
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Dish?>(null) }
    var toDelete by remember { mutableStateOf<Dish?>(null) }

    Column(Modifier.fillMaxSize()) {
        Text(
            "Productos y cantidades",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp)
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(store.dishes, key = { it.id }) { d ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(d.name, fontWeight = FontWeight.SemiBold)
                            val info = when {
                                d.grams == 0.0 -> "⚠ Falta cantidad"
                                d.measureType == MeasureType.UNIT -> "${fmtNum(d.grams)} unidades por comensal"
                                d.isRice -> "${fmtG(d.grams)} por comensal · norma extra ${fmtG(d.extraGrams)}"
                                else -> "${fmtG(d.grams)} por comensal"
                            }
                            Text(
                                info,
                                fontSize = 13.sp,
                                color = if (d.grams == 0.0) Accent else Color.Gray
                            )
                        }
                        IconButton(onClick = { editing = d }) {
                            Icon(Icons.Default.Edit, contentDescription = "Editar")
                        }
                        IconButton(onClick = { toDelete = d }) {
                            Icon(Icons.Default.Delete, contentDescription = "Eliminar")
                        }
                    }
                }
            }
        }
        Button(
            onClick = { creating = true },
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp)
        ) { Text("➕ Registrar producto", fontSize = 16.sp) }
    }

    if (creating) {
        DishDialog(null, onDismiss = { creating = false }) {
            store.addDish(it)
            creating = false
        }
    }
    editing?.let { d ->
        DishDialog(d, onDismiss = { editing = null }) {
            store.updateDish(it)
            editing = null
        }
    }
    toDelete?.let { d ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Eliminar plato") },
            text = { Text("¿Eliminar \"${d.name}\"? También se quitará de los comedores que lo usen.") },
            confirmButton = {
                TextButton(onClick = {
                    store.deleteDish(d.id)
                    toDelete = null
                }) { Text("Eliminar", color = Color(0xFFC62828)) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun DishDialog(initial: Dish?, onDismiss: () -> Unit, onSave: (Dish) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var grams by remember { mutableStateOf(initial?.grams?.takeIf { it > 0 }?.let { fmtNum(it) } ?: "") }
    var isRice by remember { mutableStateOf(initial?.isRice ?: false) }
    var extra by remember { mutableStateOf(fmtNum(initial?.extraGrams ?: 360.0)) }
    var measureType by remember { mutableStateOf(initial?.measureType ?: MeasureType.WEIGHT) }

    val quantity = grams.replace(',', '.').toDoubleOrNull()
    val e = extra.replace(',', '.').toDoubleOrNull()
    val valid = name.isNotBlank() && quantity != null && quantity > 0 &&
            (measureType == MeasureType.UNIT || !isRice || (e != null && e > 0))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Registrar producto" else "Editar producto") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it },
                    label = { Text("Nombre del producto") }, singleLine = true)
                Text("¿Cómo se controla este producto?", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { measureType = MeasureType.WEIGHT; isRice = isRice && true },
                        modifier = Modifier.weight(1f)) { Text(if (measureType == MeasureType.WEIGHT) "✓ Por peso" else "Por peso") }
                    OutlinedButton(onClick = { measureType = MeasureType.UNIT; isRice = false },
                        modifier = Modifier.weight(1f)) { Text(if (measureType == MeasureType.UNIT) "✓ Por unidades" else "Por unidades") }
                }
                OutlinedTextField(value = grams, onValueChange = { grams = it },
                    label = { Text(if (measureType == MeasureType.WEIGHT) "Cantidad por comensal (gramos)" else "Unidades por comensal") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                if (measureType == MeasureType.WEIGHT) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isRice, onCheckedChange = { isRice = it })
                        Text("Es arroz (permite norma extra)")
                    }
                    if (isRice) OutlinedTextField(value = extra, onValueChange = { extra = it },
                        label = { Text("Gramaje con norma extra (g)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                onSave(Dish(id = initial?.id ?: UUID.randomUUID().toString(), name = name.trim(),
                    grams = quantity!!, isRice = measureType == MeasureType.WEIGHT && isRice,
                    extraGrams = e ?: 360.0, measureType = measureType))
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

/* ------------------------------------------------------------------ */
/*  RESULTADOS                                                         */
/* ------------------------------------------------------------------ */

@Composable
private fun ResultsScreen(results: List<ComedorResult>, onBack: () -> Unit) {
    val context = LocalContext.current
    BackHandler(onBack = onBack)
    val totals = totalsOf(results)

    Column(
        Modifier
            .fillMaxSize()
            .background(BgColor)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("← Volver") }
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, buildShareText(results))
                }
                context.startActivity(Intent.createChooser(intent, "Compartir cálculo"))
            }) { Text("Texto") }
            Spacer(Modifier.width(8.dp))
            Button(onClick = {
                try {
                    val file = PdfExport.create(context, results)
                    PdfExport.share(context, file)
                } catch (e: Exception) {
                    Toast.makeText(context, "No se pudo crear el PDF", Toast.LENGTH_LONG).show()
                }
            }) { Text("PDF") }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(results) { r ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "${r.name} · ${r.comensales} comensales",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                        r.lines.forEach { l ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(l.dishName, fontWeight = FontWeight.Medium)
                                    Text(
                                        text = if (l.gramsPerPerson == 0.0) "⚠ sin cantidad"
                                        else "${fmtQuantity(l.gramsPerPerson, l.measureType)} × ${r.comensales}" +
                                                if (l.extra) " · norma extra" else "",
                                        fontSize = 13.sp,
                                        color = if (l.gramsPerPerson == 0.0 || l.extra) Accent else Color.Gray
                                    )
                                }
                                Text(fmtQuantity(l.totalGrams, l.measureType), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE0B2)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Totales (todos los comedores)", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        totals.forEach { total ->
                            Row(Modifier.fillMaxWidth()) {
                                Text(total.dishName, Modifier.weight(1f))
                                Text(fmtQuantity(total.total, total.measureType), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
