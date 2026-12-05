package com.bisnes.food

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Splash animado:
 *  1) Una calculadora "teclea" los precios de la comida (12.50 + 8.75 + 6.00 = 27.25)
 *  2) Una impresora imprime una hoja entera con el pedido (como el PDF de la app) y llama a onFinished()
 *
 * [report] son los datos que se imprimen. Si es null (o no hay datos útiles) se usa un pedido de ejemplo.
 *
 * Uso:
 *   var showSplash by remember { mutableStateOf(true) }
 *   if (showSplash) FoodSplashScreen(report) { showSplash = false } else HomeScreen()
 */
@Composable
fun FoodSplashScreen(report: SplashReport? = null, onFinished: () -> Unit) {
    var phase by remember { mutableIntStateOf(0) }
    val sheet = remember(report) { report ?: reportOf(sampleSplashResults()) }

    // El degradado ocupa toda la pantalla; el contenido respeta barras del sistema y recortes.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0B1118), Color(0xFF142B2B))))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            // Zona de animación: ocupa todo el espacio libre por encima de la firma.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                AnimatedContent(
                    modifier = Modifier.fillMaxSize(),
                    targetState = phase,
                    transitionSpec = {
                        (fadeIn(tween(400)) + scaleIn(initialScale = 0.92f)) togetherWith
                                (fadeOut(tween(250)) + scaleOut(targetScale = 0.92f))
                    },
                    label = "phase"
                ) { p ->
                    if (p == 0) CalculatorPhase(onDone = { phase = 1 })
                    else PrinterPhase(report = sheet, onDone = onFinished)
                }
            }

            // Firma fija en el borde inferior: no participa en la animación de las fases.
            Text(
                "Creado por Herlan Avila Peña",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 22.dp),
                textAlign = TextAlign.Center,
                color = Color(0xFF9BAAB8),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/**
 * Dibuja [content] con un tamaño de diseño fijo y lo reduce (nunca lo amplía) para que
 * quepa entero en el espacio disponible. Así nada se corta en pantallas pequeñas.
 */
@Composable
private fun FitToArea(
    designWidth: Dp,
    designHeight: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val fit = minOf(1f, maxWidth / designWidth, maxHeight / designHeight)
        Box(
            modifier = Modifier
                .requiredSize(designWidth, designHeight)
                .graphicsLayer {
                    scaleX = fit
                    scaleY = fit
                },
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

/** Tamaño de texto en dp: no cambia con la escala de fuente del sistema (el diseño es fijo). */
@Composable
private fun Dp.fixedSp(): TextUnit {
    val density = LocalDensity.current
    return with(density) { this@fixedSp.toSp() }
}

/* ------------------------------------------------------------------ */
/*  FASE 1: CALCULADORA                                                */
/* ------------------------------------------------------------------ */

private val foodEmojis = listOf("🍕", "🍔", "🥗")

@Composable
private fun CalculatorPhase(onDone: () -> Unit) {
    val keys = listOf(
        "7", "8", "9", "÷",
        "4", "5", "6", "×",
        "1", "2", "3", "−",
        "0", ".", "=", "+"
    )
    val script = listOf("1", "2", ".", "5", "0", "+", "8", ".", "7", "5", "+", "6", ".", "0", "0", "=")

    var expr by remember { mutableStateOf("") }
    var pressed by remember { mutableStateOf<String?>(null) }
    var total by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        delay(500)
        for (k in script) {
            pressed = k
            delay(90)
            when (k) {
                "=" -> {
                    items++
                    val sum = expr.split("+").sumOf { it.toDouble() }
                    total = String.format(Locale.US, "%.2f", sum)
                }
                "+" -> {
                    items++
                    expr += k
                }
                else -> expr += k
            }
            delay(90)
            pressed = null
            delay(40)
        }
        delay(900)
        onDone()
    }

    // Se escala para que quepa en pantallas pequeñas sin cortarse.
    FitToArea(designWidth = 290.dp, designHeight = 460.dp, modifier = Modifier.fillMaxSize()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Comida que va "apareciendo" con cada producto sumado
            Row(
                modifier = Modifier.height(64.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                foodEmojis.forEachIndexed { i, emoji ->
                    AnimatedVisibility(
                        visible = i < items,
                        enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn()
                    ) {
                        Text(emoji, fontSize = 40.sp)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .width(290.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFF263238))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Pantalla
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFC5E1A5))
                        .padding(10.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    if (total != null) {
                        Text(
                            expr,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            color = Color(0xFF33691E),
                            maxLines = 1
                        )
                    }
                    Text(
                        text = total ?: expr.ifEmpty { "0" },
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (total != null) 34.sp else 24.sp,
                        color = Color(0xFF1B3A0F),
                        maxLines = 1
                    )
                }

                // Teclado
                keys.chunked(4).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { label ->
                            CalcKey(label, pressed == label, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalcKey(label: String, pressed: Boolean, modifier: Modifier = Modifier) {
    val isOp = label in listOf("÷", "×", "−", "+", "=")
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "keyScale"
    )
    val bg by animateColorAsState(
        targetValue = when {
            pressed -> Color(0xFFFFB74D)
            isOp -> Color(0xFFFF7043)
            else -> Color(0xFF455A64)
        },
        label = "keyBg"
    )
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .scale(scale)
            .clip(RoundedCornerShape(14.dp))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Medium)
    }
}

/* ------------------------------------------------------------------ */
/*  FASE 2: IMPRESORA + COMPROBANTE                                    */
/* ------------------------------------------------------------------ */

// Medidas de diseño (dp). Todo el conjunto se escala si la pantalla es pequeña.
private val PrinterWidth = 396.dp
private val PrinterHeight = 110.dp
private val SlotBottom = 96.dp      // borde inferior de la ranura dentro de la impresora
private val PrinterLift = 38.dp     // cuánto sube la impresora mientras imprime
private val SlotWidth = 352.dp       // ancho de la ranura de la impresora
private val PaperWidth = 330.dp      // hoja más angosta que la ranura: sale por dentro de ella
private val PaperHeight = 380.dp     // hoja entera (proporción vertical)
private val TitleHeight = 30.dp
private val TitleGap = 18.dp
private val SceneHeight = SlotBottom + PaperHeight
private val PrinterDesignHeight = TitleHeight + TitleGap + SceneHeight + 2.dp

@Composable
private fun PrinterPhase(report: SplashReport, onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        delay(300)
        progress.animateTo(1f, tween(3000, easing = LinearEasing))
        delay(1500)
        onDone()
    }

    val infinite = rememberInfiniteTransition(label = "printer")
    val led by infinite.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(350), RepeatMode.Reverse),
        label = "led"
    )
    val printing by remember { derivedStateOf { progress.value in 0.001f..0.999f } }
    val finished by remember { derivedStateOf { progress.value >= 0.999f } }

    FitToArea(
        designWidth = PrinterWidth,
        designHeight = PrinterDesignHeight,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Título: reservado por encima de la escena; la impresora nunca llega hasta él.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(TitleHeight),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (finished) "¡Listo! 🍽️" else "Imprimiendo tu pedido…",
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    fontSize = 18.dp.fixedSp(),
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.3.sp,
                    color = Color(0xFFE0F2F1)
                )
            }
            Spacer(Modifier.height(TitleGap))

            Box(modifier = Modifier.size(width = PrinterWidth, height = SceneHeight)) {
                // Cuerpo de la impresora: sube mientras imprime.
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .graphicsLayer { translationY = PrinterLift.toPx() * (1f - progress.value) }
                        .size(width = PrinterWidth, height = PrinterHeight)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF37474F))
                ) {
                    // Pantallita
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(16.dp)
                            .size(width = 110.dp, height = 28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF1B2A30)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "TICKET",
                            color = Color(0xFF80CBC4),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.dp.fixedSp()
                        )
                    }
                    // LED
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(20.dp)
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(
                                if (printing) Color(0xFF66BB6A).copy(alpha = led) else Color(0xFF66BB6A)
                            )
                    )
                    // Ranura
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp)
                            .width(SlotWidth)
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF101010))
                    )
                }

                // Papel: se dibuja DESPUÉS de la impresora (por delante), arrancando justo en el
                // borde inferior de la ranura. Así la impresora nunca tapa el contenido.
                // - La ventana (clip) crece hacia abajo con el progreso.
                // - El comprobante se desliza con el papel, sin deformarse.
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = SlotBottom)
                        .graphicsLayer { translationY = PrinterLift.toPx() * (1f - progress.value) }
                        .size(width = PaperWidth, height = PaperHeight)
                        .drawWithContent {
                            clipRect(bottom = size.height * progress.value) {
                                this@drawWithContent.drawContent()
                            }
                        }
                ) {
                    Sheet(
                        report = report,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { translationY = -(1f - progress.value) * size.height }
                    )
                }
            }
        }
    }
}

// Hoja en blanco y negro: fondo blanco, tinta negra.
private val PaperColor = Color.White
private val InkColor = Color.Black
private val SoftGray = Color(0xFF777777)
private val ZebraColor = Color(0xFFF0F0F0)
private val RuleColor = Color(0xFFDDDDDD)

private const val MAX_PRODUCTS = 5   // columnas de producto que caben en la hoja
private const val MAX_ROWS = 7       // comedores que caben en la hoja

/* ------------------------------------------------------------------ */
/*  DATOS DE LA HOJA                                                   */
/* ------------------------------------------------------------------ */

data class SplashRow(val name: String, val comensales: String, val cells: List<String>)

/** Contenido de la hoja que imprime el splash (mismo formato que el PDF del pedido). */
data class SplashReport(
    val dateTime: String,
    val headers: List<String>,
    val rows: List<SplashRow>,
    val totals: List<Pair<String, String>>
)

/**
 * Construye la hoja a partir de un cálculo real. Devuelve null si no hay comedores con
 * comensales y productos con cantidad (en ese caso el splash usa un pedido de ejemplo).
 */
fun buildSplashReport(results: List<ComedorResult>): SplashReport? {
    val usable = results
        .filter { it.comensales > 0 }
        .map { r -> r.copy(lines = r.lines.filter { it.gramsPerPerson > 0.0 }) }
        .filter { it.lines.isNotEmpty() }
    return if (usable.isEmpty()) null else reportOf(usable)
}

private fun reportOf(usable: List<ComedorResult>): SplashReport {
    val shown = usable.take(MAX_ROWS)
    val products = shown.flatMap { it.lines }.map { it.dishName }.distinct().take(MAX_PRODUCTS)
    val rows = shown.map { r ->
        SplashRow(
            name = r.name,
            comensales = r.comensales.toString(),
            cells = products.map { p ->
                r.lines.firstOrNull { it.dishName == p }?.let { fmtQuantity(it.totalGrams, it.measureType) } ?: "—"
            }
        )
    }
    val totals = totalsOf(shown)
        .filter { it.dishName in products }
        .sortedBy { products.indexOf(it.dishName) }
        .map { it.dishName to fmtQuantity(it.total, it.measureType) }
    return SplashReport(
        dateTime = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date()),
        headers = products,
        rows = rows,
        totals = totals
    )
}

/** Pedido de ejemplo (cantidades por comensal × comensales) para cuando aún no hay datos. */
private fun sampleSplashResults(): List<ComedorResult> {
    fun w(name: String, perPerson: Double, n: Int, variant: String? = null) =
        ResultLine(name, perPerson, perPerson * n, variant, MeasureType.WEIGHT)
    fun u(name: String, n: Int) = ResultLine(name, 1.0, n.toDouble(), null, MeasureType.UNIT)

    val arroz = "Arroz blanco"; val potaje = "Potaje colorado"; val cerdo = "Cerdo asado"
    val ensalada = "Ensalada de Col"; val malanga = "Malanga hervida"
    return listOf(
        ComedorResult("Comedor 1", 296, listOf(w(arroz, 230.0, 296), w(potaje, 240.0, 296), u(cerdo, 296), w(ensalada, 68.0, 296))),
        ComedorResult("Comedor 2", 109, listOf(w(arroz, 230.0, 109), w(potaje, 240.0, 109), u(cerdo, 109), w(ensalada, 68.0, 109))),
        ComedorResult("Comedor 4", 54, listOf(w(arroz, 230.0, 54), w(potaje, 240.0, 54), u(cerdo, 54), w(ensalada, 68.0, 54), w(malanga, 90.0, 54))),
        ComedorResult("Fertilizantes", 17, listOf(w(arroz, 230.0, 17), w(potaje, 240.0, 17), u(cerdo, 17), w(ensalada, 68.0, 17))),
        ComedorResult("Cocina", 26, listOf(w(arroz, 230.0, 26), w(potaje, 240.0, 26), w(ensalada, 68.0, 26), w(malanga, 90.0, 26))),
        ComedorResult("Cece", 7, listOf(w(arroz, 230.0, 7), w(potaje, 240.0, 7), w(malanga, 90.0, 7))),
        ComedorResult("Charola", 38, listOf(w(arroz, 360.0, 38, variant = "Arroz blanco extra"), w(potaje, 240.0, 38), u(cerdo, 38), w(ensalada, 68.0, 38), w(malanga, 90.0, 38)))
    )
}

/* ------------------------------------------------------------------ */
/*  HOJA IMPRESA                                                       */
/* ------------------------------------------------------------------ */

@Composable
private fun Sheet(report: SplashReport, modifier: Modifier = Modifier) {
    // Con muchas columnas el texto es más pequeño; con pocas se puede agrandar.
    val dense = report.headers.size >= 5
    val fs = if (dense) 6.5.dp.fixedSp() else 7.5.dp.fixedSp()
    val weights = listOf(1.45f, 1.2f) + report.headers.map { 1.1f }

    Column(modifier = modifier.background(PaperColor).padding(horizontal = 10.dp)) {
        Spacer(Modifier.height(12.dp))
        Text(
            "COMIDAS ESTEC · PEDIDO DE ALIMENTOS",
            fontSize = 10.dp.fixedSp(),
            fontWeight = FontWeight.Black,
            color = InkColor,
            maxLines = 1
        )
        Text(report.dateTime, fontSize = 6.5.dp.fixedSp(), color = SoftGray, maxLines = 1)
        Spacer(Modifier.height(8.dp))

        // Cabecera (negra con texto blanco, esquinas redondeadas como en el PDF)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(InkColor),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val titles = listOf("Comedor", "Comensales") + report.headers
            titles.forEachIndexed { i, t ->
                SheetCell(t, weights[i], fs, bold = true, color = Color.White, maxLines = 2)
            }
        }

        // Filas con fondo alterno
        report.rows.forEachIndexed { index, row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
                    .background(if (index % 2 == 0) ZebraColor else PaperColor)
                    .drawBehind {
                        val sw = 0.5.dp.toPx()
                        drawLine(
                            color = RuleColor,
                            start = Offset(0f, size.height - sw / 2f),
                            end = Offset(size.width, size.height - sw / 2f),
                            strokeWidth = sw
                        )
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                SheetCell(row.name, weights[0], fs, bold = true, color = InkColor, maxLines = 2)
                SheetCell(row.comensales, weights[1], fs, bold = false, color = InkColor, maxLines = 1)
                row.cells.forEachIndexed { i, c ->
                    SheetCell(c, weights[i + 2], fs, bold = false, color = InkColor, maxLines = 1)
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("TOTALES GENERALES", fontSize = 8.dp.fixedSp(), fontWeight = FontWeight.Bold, color = InkColor, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        report.totals.forEach { (name, value) ->
            Text(
                "$name: $value",
                modifier = Modifier.padding(vertical = 1.dp),
                fontSize = 7.dp.fixedSp(),
                color = InkColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Pie fijo al fondo de la hoja, como en el PDF
        Spacer(Modifier.weight(1f))
        Text("Generado por Comidas Estec · Herlan Avila Peña", fontSize = 6.dp.fixedSp(), color = SoftGray, maxLines = 1)
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun RowScope.SheetCell(
    text: String,
    weight: Float,
    fontSize: TextUnit,
    bold: Boolean,
    color: Color,
    maxLines: Int
) {
    Text(
        text = text,
        modifier = Modifier.weight(weight).padding(horizontal = 3.dp),
        fontSize = fontSize,
        lineHeight = fontSize * 1.2f,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
    )
}
