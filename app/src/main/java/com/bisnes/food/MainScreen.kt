package com.bisnes.food

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import kotlinx.coroutines.delay
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import java.util.UUID

private val BgColor = Color(0xFF0B1118)
private val SurfaceColor = Color(0xFF151F2B)
private val SurfaceAlt = Color(0xFF1C2937)
private val Accent = Color(0xFF35D0A0)
private val Muted = Color(0xFF9BAAB8)
private const val DEVELOPER_WHATSAPP = "5363832551"

/**
 * Flujo tras el splash:
 *  0) acceso al archivo de respaldo de platos (si no está concedido ni omitido)
 *  1) si no hay platos (primera vez): pantalla para registrarlos
 *  2) menú del día -> comedores con comensales -> platos de cada comedor
 */
@Composable
fun MainScreen(store: AppStore) {
    val context = LocalContext.current
    var stage by rememberSaveable {
        mutableStateOf(
            when {
                !store.backupSkipped && !BackupFile.hasAccess(context) -> 0
                store.dishes.isEmpty() -> 1
                else -> 2
            }
        )
    }
    var showBackup by remember { mutableStateOf(false) }

    BackHandler(enabled = showBackup) { showBackup = false }

    when {
        stage == 0 || showBackup -> BackupAccessScreen(store) {
            showBackup = false
            if (stage == 0) stage = if (store.dishes.isEmpty()) 1 else 2
        }
        stage == 1 -> DishesSetupScreen(store) { stage = 2 }
        else -> MainFlow(store, onOpenBackup = { showBackup = true })
    }
}

@Composable
private fun MainFlow(store: AppStore, onOpenBackup: () -> Unit) {
    var selectedSection by remember { mutableIntStateOf(0) }   // botón marcado en la barra
    var contentSection by remember { mutableIntStateOf(0) }    // pantalla visible: cambia cuando termina la animación
    var results by remember { mutableStateOf<List<ComedorResult>?>(null) }
    var editingMenu by remember { mutableStateOf(false) }
    var resultsDate by remember { mutableStateOf<Long?>(null) }
    // Tras el splash: si no hay menú de hoy, se pide primero el menú del día.
    val needsMenu = store.needsMenu()

    BackHandler(enabled = editingMenu || results != null || selectedSection != 0) {
        when {
            editingMenu -> editingMenu = false
            results != null -> { results = null; resultsDate = null }
            else -> selectedSection = 0
        }
    }

    when {
        needsMenu || editingMenu -> MenuSetupScreen(
            store = store,
            isFirst = needsMenu,
            onDone = { editingMenu = false }
        )
        results != null -> ResultsScreen(results!!, date = resultsDate, onBack = { results = null; resultsDate = null })
        else -> Scaffold(
            containerColor = BgColor,
            topBar = {
                Row(
                    Modifier.fillMaxWidth().background(BgColor).padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("COMIDAS ESTEC", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        Text(
                            when (contentSection) {
                                0 -> "Gestión de comedores"
                                1 -> "Catálogo de platos"
                                2 -> "Historial de pedidos"
                                else -> "Sobre el desarrollador"
                            },
                            color = Muted, fontSize = 12.sp
                        )
                    }
                }
            },
            bottomBar = {
                CurvedNavBar(
                    items = NavEntries,
                    selected = selectedSection,
                    onSelect = { selectedSection = it },
                    onArrived = { contentSection = it }
                )
            }
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize()) {
                when (contentSection) {
                    0 -> ComedoresTab(store, onEditMenu = { editingMenu = true }) {
                        // Cada cálculo queda guardado en el historial
                        val calculated = store.calculate()
                        store.saveOrder(calculated)
                        resultsDate = null
                        results = calculated
                    }
                    1 -> PlatosTab(store, onOpenBackup)
                    2 -> HistoryScreen(
                        store = store,
                        onOpen = { order -> resultsDate = order.timestamp; results = order.results }
                    )
                    else -> AboutDeveloperScreen()
                }
            }
        }
    }
}

@Composable
private fun AboutDeveloperScreen() {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 30.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            item {
                Column(Modifier.fillMaxWidth().background(SurfaceColor, RoundedCornerShape(26.dp)).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(96.dp).background(Color(0xFF173B36), RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                        Text("</>", color = Accent, fontSize = 30.sp, fontWeight = FontWeight.Black)
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("HERLAN AVILA PEÑA", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    Spacer(Modifier.height(5.dp))
                    Text("El Tizza", color = Accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(14.dp))
                    Text("DESARROLLADOR INDEPENDIENTE", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp,
                        modifier = Modifier.background(Accent.copy(alpha = .10f), RoundedCornerShape(30.dp)).padding(horizontal = 13.dp, vertical = 7.dp))
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("¡Hola!", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "Soy Herlan Avila Peña, conocido como El Tizza. Soy desarrollador independiente de aplicaciones móviles y me apasiona la tecnología, la programación y la creación de soluciones digitales que faciliten la vida de las personas.\n\n" +
                        "Desarrollo proyectos en mis tiempos libres, combinando creatividad, aprendizaje y dedicación para convertir ideas en aplicaciones útiles y prácticas.\n\n" +
                        "Comidas Estec nació con el propósito de facilitar la organización de los comedores y el cálculo de las cantidades de alimentos necesarias, haciendo esta tarea más sencilla, rápida y cómoda. Gracias por utilizar mi aplicación y apoyar este proyecto.",
                        color = Muted, fontSize = 14.sp, lineHeight = 23.sp
                    )
                }
            }
            item {
                Button(
                    onClick = {
                        try {
                            val message = Uri.encode("Hola Herlan, estoy utilizando Comidas Estec y quisiera contactar contigo.")
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$DEVELOPER_WHATSAPP?text=$message")))
                        } catch (_: Exception) {
                            Toast.makeText(context, "No se pudo abrir WhatsApp. Comprueba que esté instalado.", Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(17.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366), contentColor = Color(0xFF06251D))
                ) { Text("Contactar por WhatsApp", fontWeight = FontWeight.ExtraBold) }
            }
            item {
                Column(Modifier.fillMaxWidth().background(SurfaceColor, RoundedCornerShape(18.dp)).padding(17.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Aplicación", color = Muted); Text("Comidas Estec", color = Color.White, fontWeight = FontWeight.Bold) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Versión", color = Muted); Text("1.0.0", color = Color.White, fontWeight = FontWeight.Bold) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Año", color = Muted); Text("2026", color = Color.White, fontWeight = FontWeight.Bold) }
                }
            }
            item {
                Text("«Las mejores ideas comienzan con ganas de crear»", color = Accent, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Text("Creado con dedicación por Herlan Avila Peña", color = Muted, fontSize = 11.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/*  BARRA DE NAVEGACIÓN CURVA (círculo que salta al botón activo)      */
/* ------------------------------------------------------------------ */

private class NavEntry(val label: String, val icon: ImageVector)

private val NavEntries = listOf(
    NavEntry("Comedores", Icons.Outlined.Home),
    NavEntry("Platos", Icons.Outlined.Restaurant),
    NavEntry("Historial", Icons.Outlined.History),
    NavEntry("Desarrollador", Icons.Outlined.Info)
)

private val NavBarColor = Color.White
private val NavIconColor = Color(0xFF1A2230)
private val NavCircleTop = Color(0xFF2EC79A)
private val NavCircleBottom = Color(0xFF0E6B5A)

@Composable
private fun CurvedNavBar(items: List<NavEntry>, selected: Int, onSelect: (Int) -> Unit, onArrived: (Int) -> Unit) {
    val density = LocalDensity.current
    val topExtra = 22.dp      // espacio sobre la barra donde asoma el círculo
    val barHeight = 64.dp
    val circleSize = 50.dp
    val notchHalf = 50.dp     // medio ancho de la curva
    val notchDepth = 40.dp    // profundidad de la curva
    val circleCenterY = 8.dp  // centro del círculo respecto al borde superior de la barra

    BoxWithConstraints(Modifier.fillMaxWidth().height(topExtra + barHeight)) {
        val widthPx = with(density) { maxWidth.toPx() }
        val itemW = widthPx / items.size
        val target = (selected + 0.5f) * itemW
        val cx = remember(itemW) { Animatable(target) }   // posición horizontal de la curva
        val scale = remember { Animatable(1f) }            // tamaño del círculo (0 = escondido)
        var shown by remember { mutableIntStateOf(selected) } // botón que muestra el círculo

        // Al cambiar de botón: el círculo se encoge, la curva se desliza y el círculo "salta" en el nuevo sitio.
        LaunchedEffect(selected, itemW) {
            if (shown == selected && abs(cx.value - target) < 1f) return@LaunchedEffect
            coroutineScope {
                val slide = launch { cx.animateTo(target, tween(420, easing = FastOutSlowInEasing)) }
                scale.animateTo(0f, tween(150))
                slide.join()
                shown = selected
                onArrived(selected) // la curva llegó: ahora sí se abre la pantalla
                scale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 380f))
            }
        }

        val topPx = with(density) { topExtra.toPx() }
        val halfPx = with(density) { notchHalf.toPx() }
        val depthPx = with(density) { notchDepth.toPx() }
        val circlePx = with(density) { circleSize.toPx() }
        val circleCenterPx = with(density) { circleCenterY.toPx() }

        // Fondo blanco con la curva
        Canvas(Modifier.fillMaxSize()) {
            val c = cx.value
            val path = Path().apply {
                moveTo(0f, topPx)
                lineTo(c - halfPx, topPx)
                cubicTo(c - halfPx * 0.4f, topPx, c - halfPx * 0.7f, topPx + depthPx, c, topPx + depthPx)
                cubicTo(c + halfPx * 0.7f, topPx + depthPx, c + halfPx * 0.4f, topPx, c + halfPx, topPx)
                lineTo(size.width, topPx)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(path, NavBarColor)
        }

        // Iconos (el del botón activo se funde con el círculo)
        Row(Modifier.padding(top = topExtra).height(barHeight).fillMaxWidth()) {
            items.forEachIndexed { i, item ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(i) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = NavIconColor,
                        modifier = Modifier.graphicsLayer {
                            alpha = if (i == shown) 1f - scale.value.coerceIn(0f, 1f) else 1f
                        }
                    )
                }
            }
        }

        // Círculo con degradado
        Box(
            Modifier
                .offset { IntOffset((cx.value - circlePx / 2).roundToInt(), (topPx + circleCenterPx - circlePx / 2).roundToInt()) }
                .size(circleSize)
                .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
                .background(Brush.linearGradient(listOf(NavCircleTop, NavCircleBottom)), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(items[shown].icon, contentDescription = null, tint = Color.White)
        }
    }
}

/* ------------------------------------------------------------------ */
/*  PESTAÑA COMEDORES                                                  */
/* ------------------------------------------------------------------ */

@Composable
private fun ComedoresTab(store: AppStore, onEditMenu: () -> Unit, onCalculate: () -> Unit) {
    var warnings by remember { mutableStateOf<List<String>?>(null) }
    var blockers by remember { mutableStateOf<List<String>?>(null) }
    // Solo un comedor se muestra completo a la vez; los demás quedan minimizados.
    var expandedId by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    // Al agregar o abrir un comedor, se desplaza la lista para verlo completo (2 items fijos antes de los comedores).
    LaunchedEffect(expandedId) {
        val idx = store.comedores.indexOfFirst { it.id == expandedId }
        if (idx >= 0) listState.animateScrollToItem(2 + idx)
    }
    Column(Modifier.fillMaxSize()) {
        Text(
            "Tus comedores",
            fontSize = 24.sp,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp)
        )
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = SurfaceAlt), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(14.dp)) {
                            Text("COMEDORES", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Text(store.comedores.size.toString(), color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black)
                        }
                    }
                    Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = SurfaceAlt), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(14.dp)) {
                            Text("COMENSALES", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Text(store.comedores.sumOf { it.comensales }.toString(), color = Accent, fontSize = 25.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
            item { MenuSummaryCard(store, onEditMenu) }
            items(store.comedores, key = { it.id }) { c ->
                ComedorCard(
                    c = c,
                    store = store,
                    expanded = c.id == expandedId,
                    onExpand = { expandedId = c.id },
                    onCollapse = { expandedId = null }
                )
            }
            if (store.comedores.isEmpty()) {
                item { Text("Aún no hay comedores. Agrega el primero y marca qué lleva del menú.", color = Muted, fontSize = 14.sp) }
            }
            item {
                OutlinedButton(onClick = { expandedId = store.addComedor() }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = Accent)) {
                    Text("＋ Agregar comedor", fontWeight = FontWeight.Bold)
                }
            }
        }
        if (store.comedores.isNotEmpty()) {
            Button(
                onClick = {
                    val stop = store.blockers()
                    if (stop.isNotEmpty()) {
                        blockers = stop // no se puede calcular
                    } else {
                        val found = store.warnings()
                        if (found.isEmpty()) onCalculate() else warnings = found
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp).height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF06251D))
            ) { Text("Calcular", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        }
    }

    blockers?.let { stop ->
        AlertDialog(
            onDismissRequest = { blockers = null },
            title = { Text("No se puede calcular todavía") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    stop.forEach { Text("• $it") }
                    Text("Completa o elimina esos comedores para poder calcular.", fontSize = 12.sp, color = Color.Gray)
                }
            },
            confirmButton = { TextButton(onClick = { blockers = null }) { Text("Entendido") } }
        )
    }

    warnings?.let { found ->
        val canGo = store.hasCalculableData()
        AlertDialog(
            onDismissRequest = { warnings = null },
            title = { Text("Revisa antes de calcular") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    found.forEach { Text("• $it") }
                    Text(
                        if (canGo) "Puedes continuar: el pedido se calculará tal como está."
                        else "Con esto todavía no hay nada que calcular.",
                        fontSize = 12.sp, color = Color.Gray
                    )
                }
            },
            confirmButton = {
                if (canGo) TextButton(onClick = { warnings = null; onCalculate() }) { Text("Calcular de todas formas") }
            },
            dismissButton = { TextButton(onClick = { warnings = null }) { Text("Revisar") } }
        )
    }
}

@Composable
private fun MenuSummaryCard(store: AppStore, onEditMenu: () -> Unit) {
    val menu = store.menuIds.mapNotNull { store.dish(it) }
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceAlt),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Menú de hoy", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White)
                    Text(todayLabel(), fontSize = 12.sp, color = Muted)
                }
                TextButton(onClick = onEditMenu) { Text("Editar menú", color = Accent, fontWeight = FontWeight.Bold) }
            }
            if (menu.isEmpty()) {
                Text("Todavía no has seleccionado platos para el menú.", color = Muted, fontSize = 13.sp)
            } else {
                Text(menu.joinToString("   •   ") { it.name }, color = Color.White.copy(alpha = .88f), fontSize = 13.sp, lineHeight = 21.sp)
            }
        }
    }
}

/** Texto con la cantidad por comensal del plato y cuántas variantes tiene. */
private fun dishInfo(d: Dish): String {
    if (d.grams == 0.0) return "⚠ Falta cantidad"
    val base = if (d.measureType == MeasureType.UNIT) "${fmtNum(d.grams)} unidades por comensal" else "${fmtG(d.grams)} por comensal"
    return when (d.variants.size) {
        0 -> base
        1 -> "$base · 1 variante"
        else -> "$base · ${d.variants.size} variantes"
    }
}

private fun qtyText(type: MeasureType, amount: Double): String =
    if (type == MeasureType.WEIGHT) fmtG(amount) else "${fmtNum(amount)} ud."

@Composable
private fun VariantOption(label: String, qty: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(10.dp))
        Text(label, Modifier.weight(1f).padding(vertical = 8.dp), fontSize = 14.sp)
        Text(qty, color = if (selected) Accent else Color.Gray, fontSize = 13.sp)
    }
}

/** Un comedor está listo cuando tiene nombre, comensales y al menos un plato del menú marcado. */
private fun comedorReady(c: Comedor, store: AppStore): Boolean =
    c.name.isNotBlank() && c.comensales > 0 && c.dishIds.any { store.dish(it) != null }

@Composable
private fun ComedorCard(c: Comedor, store: AppStore, expanded: Boolean, onExpand: () -> Unit, onCollapse: () -> Unit) {
    val ready = comedorReady(c, store)
    if (expanded) {
        ComedorCardExpanded(c, store, ready, onDone = onCollapse)
    } else {
        // Minimizado: verde si está listo, naranja si todavía le falta algo. Se toca para volver a editarlo.
        val tone = if (ready) Accent else Color(0xFFFFB74D)
        Card(
            colors = CardDefaults.cardColors(containerColor = if (ready) Accent.copy(alpha = .14f) else SurfaceColor),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth().clickable(onClick = onExpand)
        ) {
            Row(
                Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (ready) "✓" else "⚠", color = tone, fontWeight = FontWeight.Black, fontSize = 16.sp)
                Spacer(Modifier.width(10.dp))
                Text(
                    c.name.ifBlank { "Comedor sin nombre" },
                    color = tone, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                    maxLines = 1, modifier = Modifier.weight(1f)
                )
                Text(
                    if (ready) "${c.comensales} comensales" else "Incompleto",
                    color = tone, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                )
                IconButton(onClick = onExpand) {
                    Icon(Icons.Default.Edit, contentDescription = "Editar comedor", tint = tone)
                }
            }
        }
    }
}

@Composable
private fun ComedorCardExpanded(c: Comedor, store: AppStore, ready: Boolean, onDone: () -> Unit) {
    val menu = store.menuIds.mapNotNull { store.dish(it) }
    val selected = menu.filter { it.id in c.dishIds }

    fun setSelection(ids: Set<String>) {
        // Se conserva el orden del menú; al quitar un plato se olvida su variante.
        val order = menu.filter { it.id in ids }.map { it.id }
        store.updateComedor(c.copy(dishIds = order, variantByDish = c.variantByDish.filterKeys { it in order }, peopleByDish = c.peopleByDish.filterKeys { it in order }))
    }

    var editingPeopleDish by remember { mutableStateOf<Dish?>(null) }
    var peopleDraft by remember { mutableStateOf("") }

    // Solo una opción por plato: la cantidad normal (null) o una de sus variantes.
    fun setVariant(dishId: String, variantId: String?) {
        val m = if (variantId == null) c.variantByDish - dishId else c.variantByDish + (dishId to variantId)
        store.updateComedor(c.copy(variantByDish = m))
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceColor),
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

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Lleva del menú", fontWeight = FontWeight.SemiBold, color = Color.White, modifier = Modifier.weight(1f))
                val all = menu.isNotEmpty() && selected.size == menu.size
                TextButton(onClick = { setSelection(if (all) emptySet() else menu.map { it.id }.toSet()) }) {
                    Text(if (all) "Quitar todo" else "Todo el menú", color = Accent, fontSize = 13.sp)
                }
            }

            menu.forEach { d ->
                val checked = d.id in c.dishIds
                val chosen = c.variantByDish[d.id]?.let { vid -> d.variants.firstOrNull { it.id == vid } }
                val amount = chosen?.amount ?: d.grams
                val type = chosen?.measureType ?: d.measureType
                var variantMenuExpanded by remember(d.id) { mutableStateOf(false) }
                Row(
                    Modifier.fillMaxWidth().clickable {
                        val now = c.dishIds.toSet()
                        setSelection(if (checked) now - d.id else now + d.id)
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = checked, onCheckedChange = null)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                        Text(d.name, fontWeight = FontWeight.SemiBold, color = Color.White)
                        if (checked) {
                            Text(
                                chosen?.name ?: "Cantidad normal",
                                fontSize = 11.sp,
                                color = Accent,
                                modifier = Modifier
                                    .padding(top = 3.dp)
                                    .background(Accent.copy(alpha = .10f), RoundedCornerShape(20.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                            val assignedPeople = (c.peopleByDish[d.id] ?: c.comensales)
                                .coerceIn(0, c.comensales.coerceAtLeast(0))
                            Text("$assignedPeople comensales", fontSize = 11.sp, color = Muted,
                                modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                    Text(
                        text = if (amount == 0.0) "⚠ sin cantidad" else qtyText(type, amount),
                        color = if (chosen != null || amount == 0.0) Accent else Color.Gray,
                        fontSize = 14.sp
                    )
                    Box {
                        IconButton(
                            onClick = { variantMenuExpanded = true },
                            enabled = checked,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Opciones de ${d.name}",
                                tint = if (checked) Accent else Muted
                            )
                        }
                        DropdownMenu(
                            expanded = variantMenuExpanded,
                            onDismissRequest = { variantMenuExpanded = false },
                            modifier = Modifier.background(SurfaceAlt)
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text("Cantidad normal", color = Color.White)
                                        Text(qtyText(d.measureType, d.grams), color = Muted, fontSize = 12.sp)
                                    }
                                },
                                onClick = {
                                    setVariant(d.id, null)
                                    variantMenuExpanded = false
                                },
                                trailingIcon = {
                                    if (chosen == null) Text("✓", color = Accent)
                                }
                            )
                            d.variants.forEach { variant ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(variant.name, color = Color.White)
                                            Text(qtyText(variant.measureType, variant.amount), color = Muted, fontSize = 12.sp)
                                        }
                                    },
                                    onClick = {
                                        setVariant(d.id, variant.id)
                                        variantMenuExpanded = false
                                    },
                                    trailingIcon = {
                                        if (chosen?.id == variant.id) Text("✓", color = Accent)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Cambiar comensales", color = Color.White) },
                                onClick = {
                                    peopleDraft = (c.peopleByDish[d.id] ?: c.comensales).toString()
                                    editingPeopleDish = d
                                    variantMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            if (!ready) {
                Text("Para terminar: pon un nombre, los comensales y marca al menos un plato.", color = Muted, fontSize = 12.sp)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { store.deleteComedor(c.id) }) {
                    Text("Eliminar", color = Color(0xFFC62828))
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = onDone,
                    enabled = ready,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF06251D))
                ) { Text("✓ Listo", fontWeight = FontWeight.Bold) }
            }
        }
    }
    editingPeopleDish?.let { dish ->
        AlertDialog(
            onDismissRequest = { editingPeopleDish = null },
            title = { Text("Comensales de ${dish.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Indica cuántos comensales consumirán este plato. Máximo: ${c.comensales}.", color = Muted)
                    OutlinedTextField(
                        value = peopleDraft,
                        onValueChange = { raw -> peopleDraft = raw.filter(Char::isDigit).take(6) },
                        label = { Text("Comensales") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val count = (peopleDraft.toIntOrNull() ?: 0).coerceIn(0, c.comensales.coerceAtLeast(0))
                    val overrides = if (count == c.comensales) c.peopleByDish - dish.id
                        else c.peopleByDish + (dish.id to count)
                    store.updateComedor(c.copy(peopleByDish = overrides))
                    editingPeopleDish = null
                }) { Text("Guardar", color = Accent) }
            },
            dismissButton = {
                TextButton(onClick = { editingPeopleDish = null }) { Text("Cancelar") }
            }
        )
    }
}

/* ------------------------------------------------------------------ */
/*  RESPALDO DE PLATOS EN ARCHIVO                                      */
/* ------------------------------------------------------------------ */

@Composable
private fun BackupAccessScreen(store: AppStore, onFinished: () -> Unit) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(BackupFile.hasAccess(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = BackupFile.hasAccess(context)
    }

    // Al volver de Ajustes se detecta el permiso sin que el usuario tenga que pulsar nada.
    LaunchedEffect(Unit) {
        while (true) {
            granted = BackupFile.hasAccess(context)
            delay(500)
        }
    }
    // Con acceso: se recuperan los platos guardados (si los hay) y se continúa.
    LaunchedEffect(granted) {
        if (granted) {
            store.syncBackup()
            onFinished()
        }
    }

    Column(
        Modifier.fillMaxSize().background(BgColor).padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("💾", fontSize = 52.sp)
        Spacer(Modifier.height(14.dp))
        Text("Respaldo de platos", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(12.dp))
        Text(
            "Tus platos se guardan en un archivo del teléfono (${BackupFile.displayPath()}). " +
                "Así, si desinstalas y vuelves a instalar la app, tus platos se recuperan solos.",
            color = Muted, fontSize = 14.sp, lineHeight = 21.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R)
                "Se abrirá Ajustes: activa «Permitir gestionar todos los archivos» para Comidas Estec y vuelve a la app."
            else "Android te pedirá permiso de almacenamiento.",
            color = Muted, fontSize = 13.sp, lineHeight = 19.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) BackupFile.openAllFilesSettings(context)
                else launcher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF06251D))
        ) { Text("Permitir acceso", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        TextButton(onClick = { store.skipBackup(); onFinished() }) {
            Text("Ahora no (los platos se borrarán si desinstalas)", color = Muted, fontSize = 13.sp)
        }
    }
}

/* ------------------------------------------------------------------ */
/*  PRIMERA VEZ: REGISTRAR PLATOS                                      */
/* ------------------------------------------------------------------ */

@Composable
private fun DishesSetupScreen(store: AppStore, onContinue: () -> Unit) {
    val context = LocalContext.current
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Dish?>(null) }
    var toDelete by remember { mutableStateOf<Dish?>(null) }
    val backupOn = remember { BackupFile.hasAccess(context) }

    Column(Modifier.fillMaxSize().background(BgColor)) {
        Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 4.dp)) {
            Text("Registra tus platos", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
            Text("Paso 1 · Catálogo de platos", color = Muted, fontSize = 12.sp)
        }
        Text(
            if (store.dishes.isEmpty())
                "Todavía no tienes platos. Registra cada plato con su cantidad por comensal (en gramos o en unidades). Cada día elegirás de aquí el menú."
            else "Puedes seguir agregando platos o continuar al menú del día.",
            color = Muted, fontSize = 13.sp, lineHeight = 19.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
        )
        Text(
            if (backupOn) "💾 Se guardan también en ${BackupFile.displayPath()}"
            else "⚠ Sin respaldo en archivo: si desinstalas la app se borrarán los platos.",
            color = if (backupOn) Accent else Muted, fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
        )
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(store.dishes, key = { it.id }) { d ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceColor),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(d.name, fontWeight = FontWeight.SemiBold, color = Color.White)
                            Text(
                                dishInfo(d),
                                fontSize = 13.sp, color = if (d.grams == 0.0) Accent else Muted
                            )
                        }
                        IconButton(onClick = { editing = d }) { Icon(Icons.Default.Edit, contentDescription = "Editar", tint = Accent) }
                        IconButton(onClick = { toDelete = d }) { Icon(Icons.Default.Delete, contentDescription = "Eliminar") }
                    }
                }
            }
        }
        OutlinedButton(
            onClick = { creating = true },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Accent)
        ) { Text("＋ Registrar plato", fontWeight = FontWeight.Bold) }
        Button(
            onClick = onContinue,
            enabled = store.dishes.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp).height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF06251D))
        ) { Text(if (store.dishes.isEmpty()) "Registra al menos un plato" else "Continuar al menú del día", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
    }

    if (creating) DishDialog(null, onDismiss = { creating = false }) {
        store.addDish(it)
        creating = false
    }
    editing?.let { d -> DishDialog(d, onDismiss = { editing = null }) {
        store.updateDish(it)
        editing = null
    } }
    toDelete?.let { d ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Eliminar plato") },
            text = { Text("¿Eliminar ${d.name}?") },
            confirmButton = { TextButton(onClick = { store.deleteDish(d.id); toDelete = null }) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancelar") } }
        )
    }
}

/* ------------------------------------------------------------------ */
/*  MENÚ DEL DÍA                                                       */
/* ------------------------------------------------------------------ */

@Composable
private fun MenuSetupScreen(store: AppStore, isFirst: Boolean, onDone: () -> Unit) {
    val selected = remember { mutableStateListOf<String>().apply { addAll(store.menuIds) } }
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Dish?>(null) }

    Column(Modifier.fillMaxSize().background(BgColor)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 10.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(Modifier.width(10.dp))
            Column {
                Text("Menú del día", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                Text(todayLabel(), color = Muted, fontSize = 12.sp)
            }
        }
        Text(
            if (isFirst) "Selecciona los platos en el orden en que quieres que aparezcan en los resultados y en el PDF. Después podrás agregar los comedores y elegir qué lleva cada uno."
            else "Marca los platos disponibles hoy. Si quitas uno, se quitará también de los comedores que lo llevaban.",
            color = Muted, fontSize = 13.sp, lineHeight = 19.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
        )
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(store.dishes, key = { it.id }) { d ->
                val checked = d.id in selected
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceColor),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().clickable { if (checked) selected.remove(d.id) else selected.add(d.id) }
                ) {
                    Row(Modifier.padding(start = 10.dp, top = 4.dp, bottom = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = checked, onCheckedChange = null)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(d.name, fontWeight = FontWeight.SemiBold, color = Color.White)
                            Text(
                                dishInfo(d),
                                fontSize = 13.sp, color = if (d.grams == 0.0) Accent else Muted
                            )
                        }
                        IconButton(onClick = { editing = d }) {
                            Icon(Icons.Default.Edit, contentDescription = "Editar cantidad", tint = Accent)
                        }
                    }
                }
            }
            item {
                OutlinedButton(
                    onClick = { creating = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Accent)
                ) { Text("＋ Registrar plato nuevo", fontWeight = FontWeight.Bold) }
            }
        }
        Button(
            onClick = {
                store.setMenu(selected.toList())
                onDone()
            },
            enabled = selected.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp).height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF06251D))
        ) {
            Text(
                if (selected.isEmpty()) "Selecciona al menos un plato" else "Confirmar menú (${selected.size})",
                fontSize = 17.sp, fontWeight = FontWeight.Bold
            )
        }
    }

    if (creating) DishDialog(null, onDismiss = { creating = false }) { d ->
        store.addDish(d)
        selected.add(d.id)
        creating = false
    }
    editing?.let { d -> DishDialog(d, onDismiss = { editing = null }) {
        store.updateDish(it)
        editing = null
    } }
}

/* ------------------------------------------------------------------ */
/*  PESTAÑA PLATOS (registro independiente)                            */
/* ------------------------------------------------------------------ */

@Composable
private fun PlatosTab(store: AppStore, onOpenBackup: () -> Unit) {
    val context = LocalContext.current
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Dish?>(null) }
    var toDelete by remember { mutableStateOf<Dish?>(null) }

    Column(Modifier.fillMaxSize()) {
        Text(
            "Administra productos por peso o unidades",
            fontSize = 13.sp, color = Muted,
            modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
        )
        if (!BackupFile.hasAccess(context)) {
            OutlinedButton(
                onClick = onOpenBackup,
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Accent)
            ) { Text("💾  Activar respaldo de platos", fontWeight = FontWeight.Bold) }
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(store.dishes, key = { it.id }) { d ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceColor),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(d.name, fontWeight = FontWeight.SemiBold, color = Color.White)
                            val info = dishInfo(d)
                            Text(info, fontSize = 13.sp, color = if (d.grams == 0.0) Accent else Muted)
                        }
                        IconButton(onClick = { editing = d }) {
                            Icon(Icons.Default.Edit, contentDescription = "Editar", tint = Accent)
                        }
                        IconButton(onClick = { toDelete = d }) {
                            Icon(Icons.Default.Delete, contentDescription = "Eliminar")
                        }
                    }
                }
            }
            if (store.dishes.isEmpty()) {
                item { Text("Todavía no hay productos registrados.", color = Muted, modifier = Modifier.padding(12.dp)) }
            }
        }
        Button(
            onClick = { creating = true },
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF06251D)),
            shape = RoundedCornerShape(16.dp)
        ) { Text("＋ Registrar producto", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
    }

    if (creating) DishDialog(null, onDismiss = { creating = false }) {
        store.addDish(it)
        creating = false
    }
    editing?.let { d -> DishDialog(d, onDismiss = { editing = null }) {
        store.updateDish(it)
        editing = null
    } }
    toDelete?.let { d ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Eliminar producto") },
            text = { Text("¿Eliminar ${d.name}?") },
            confirmButton = {
                TextButton(onClick = { store.deleteDish(d.id); toDelete = null }) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancelar") } }
        )
    }
}

private class VariantDraft(val id: String, name: String, amount: String, type: MeasureType) {
    var name by mutableStateOf(name)
    var amount by mutableStateOf(amount)
    var type by mutableStateOf(type)
}

@Composable
private fun DishDialog(initial: Dish?, onDismiss: () -> Unit, onSave: (Dish) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var grams by remember { mutableStateOf(initial?.grams?.takeIf { it > 0 }?.let { fmtNum(it) } ?: "") }
    var measureType by remember { mutableStateOf(initial?.measureType ?: MeasureType.WEIGHT) }
    val drafts = remember {
        mutableStateListOf<VariantDraft>().apply {
            initial?.variants?.forEach { add(VariantDraft(it.id, it.name, fmtNum(it.amount), it.measureType)) }
        }
    }

    fun amountOf(v: VariantDraft): Double? = v.amount.replace(',', '.').toDoubleOrNull()
    val quantity = grams.replace(',', '.').toDoubleOrNull()
    // Una fila de variante vacía se ignora; si tiene algo, necesita nombre y cantidad mayor que 0.
    val variantsValid = drafts.all { v ->
        (v.name.isBlank() && v.amount.isBlank()) || (v.name.isNotBlank() && (amountOf(v) ?: 0.0) > 0.0)
    }
    val valid = name.isNotBlank() && quantity != null && quantity > 0 && variantsValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Registrar plato" else "Editar plato") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it },
                    label = { Text("Nombre del plato") }, singleLine = true)
                Text("¿Cómo se controla este plato?", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { measureType = MeasureType.WEIGHT },
                        modifier = Modifier.weight(1f)) { Text(if (measureType == MeasureType.WEIGHT) "✓ Por peso" else "Por peso") }
                    OutlinedButton(onClick = { measureType = MeasureType.UNIT },
                        modifier = Modifier.weight(1f)) { Text(if (measureType == MeasureType.UNIT) "✓ Por unidades" else "Por unidades") }
                }
                OutlinedTextField(value = grams, onValueChange = { grams = it },
                    label = { Text(if (measureType == MeasureType.WEIGHT) "Cantidad por comensal (gramos)" else "Unidades por comensal") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))

                Text("Variantes (opcional)", fontWeight = FontWeight.SemiBold)
                Text(
                    "Otras cantidades de este plato, cada una en peso o en unidades (por ejemplo «Frijol extra» 2 unidades). En cada comedor se elige una sola.",
                    fontSize = 12.sp, color = Color.Gray
                )
                drafts.forEach { v ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = v.name, onValueChange = { v.name = it },
                                label = { Text("Nombre de la variante") }, singleLine = true, modifier = Modifier.weight(1f))
                            IconButton(onClick = { drafts.remove(v) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Quitar variante")
                            }
                        }
                        // Cada variante tiene su propia unidad, independiente de la del plato
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { v.type = MeasureType.WEIGHT }, modifier = Modifier.weight(1f)) {
                                Text(if (v.type == MeasureType.WEIGHT) "✓ Por peso" else "Por peso")
                            }
                            OutlinedButton(onClick = { v.type = MeasureType.UNIT }, modifier = Modifier.weight(1f)) {
                                Text(if (v.type == MeasureType.UNIT) "✓ Por unidades" else "Por unidades")
                            }
                        }
                        OutlinedTextField(value = v.amount, onValueChange = { v.amount = it },
                            label = { Text(if (v.type == MeasureType.WEIGHT) "Cantidad por comensal (gramos)" else "Unidades por comensal") },
                            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth())
                    }
                }
                OutlinedButton(
                    onClick = { drafts.add(VariantDraft(UUID.randomUUID().toString(), "", "", measureType)) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("＋ Agregar variante") }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                val variants = drafts.filter { it.name.isNotBlank() }
                    .map { DishVariant(it.id, it.name.trim(), amountOf(it)!!, it.type) }
                onSave(Dish(id = initial?.id ?: UUID.randomUUID().toString(), name = name.trim(),
                    grams = quantity!!, measureType = measureType, variants = variants))
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

/* ------------------------------------------------------------------ */
/*  HISTORIAL DE PEDIDOS                                               */
/* ------------------------------------------------------------------ */

@Composable
private fun HistoryScreen(store: AppStore, onOpen: (SavedOrder) -> Unit) {
    var toDelete by remember { mutableStateOf<SavedOrder?>(null) }

    Column(Modifier.fillMaxSize()) {
        Text(
            "Se guarda cada vez que pulsas Calcular",
            fontSize = 13.sp, color = Muted,
            modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
        )
        if (store.history.isEmpty()) {
            Text(
                "Aún no hay pedidos. Cuando calcules uno aparecerá aquí.",
                color = Muted, fontSize = 14.sp, modifier = Modifier.padding(24.dp)
            )
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(store.history, key = { it.id }) { order ->
                val totals = totalsOf(order.results)
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceColor),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().clickable { onOpen(order) }
                ) {
                    Row(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(fmtDateTime(order.timestamp), fontWeight = FontWeight.Bold, color = Color.White)
                            Text(
                                "${order.results.size} comedores · ${order.results.sumOf { it.comensales }} comensales",
                                fontSize = 13.sp, color = Accent
                            )
                            Text(
                                totals.take(3).joinToString(" · ") { "${it.dishName} ${fmtQuantity(it.total, it.measureType)}" } +
                                    if (totals.size > 3) " …" else "",
                                fontSize = 12.sp, color = Muted, lineHeight = 17.sp
                            )
                        }
                        IconButton(onClick = { toDelete = order }) {
                            Icon(Icons.Default.Delete, contentDescription = "Eliminar pedido")
                        }
                    }
                }
            }
        }
    }

    toDelete?.let { order ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Eliminar pedido") },
            text = { Text("¿Eliminar el pedido del ${fmtDateTime(order.timestamp)}?") },
            confirmButton = { TextButton(onClick = { store.deleteOrder(order.id); toDelete = null }) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancelar") } }
        )
    }
}

/* ------------------------------------------------------------------ */
/*  RESULTADOS                                                         */
/* ------------------------------------------------------------------ */

@Composable
private fun ResultsScreen(results: List<ComedorResult>, date: Long? = null, onBack: () -> Unit) {
    val context = LocalContext.current
    BackHandler(onBack = onBack)
    val totals = totalsOf(results)

    Column(
        Modifier
            .fillMaxSize()
            .background(BgColor)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
                    val file = PdfExport.create(context, results, date?.let { java.util.Date(it) } ?: java.util.Date())
                    PdfExport.share(context, file)
                } catch (e: Exception) {
                    Toast.makeText(context, "No se pudo crear el PDF", Toast.LENGTH_LONG).show()
                }
            }, colors = ButtonDefaults.buttonColors(containerColor = SurfaceAlt, contentColor = Color.White), shape = RoundedCornerShape(12.dp)) { Text("PDF") }
            Spacer(Modifier.width(6.dp))
            Button(onClick = {
                try { PdfExport.print(context, results, date?.let { java.util.Date(it) } ?: java.util.Date()) }
                catch (_: Exception) { Toast.makeText(context, "No se pudo abrir el servicio de impresión", Toast.LENGTH_LONG).show() }
            }, colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF06251D)), shape = RoundedCornerShape(12.dp)) { Text("Imprimir", fontWeight = FontWeight.Bold) }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceAlt),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("RESUMEN DEL PEDIDO", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                        Text("${results.sumOf { it.comensales }} comensales", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black)
                        Text("${results.size} comedores  ·  ${totals.size} alimentos diferentes", color = Muted, fontSize = 13.sp)
                        if (date != null) Text("Guardado · ${fmtDateTime(date)}", color = Muted, fontSize = 11.sp)
                    }
                }
            }
            items(results) { r ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceColor),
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
                                        else "${fmtQuantity(l.gramsPerPerson, l.measureType)} × ${l.people}" +
                                                (l.variant?.let { " · $it" } ?: ""),
                                        fontSize = 13.sp,
                                        color = if (l.gramsPerPerson == 0.0 || l.variant != null) Accent else Color.Gray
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
                    colors = CardDefaults.cardColors(containerColor = SurfaceAlt),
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
