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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.GenericShape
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Splash animado:
 *  1) Una calculadora "teclea" los precios de la comida (12.50 + 8.75 + 6.00 = 27.25)
 *  2) Una impresora imprime el comprobante (tabla del pedido) y llama a onFinished()
 *
 * Uso:
 *   var showSplash by remember { mutableStateOf(true) }
 *   if (showSplash) FoodSplashScreen { showSplash = false } else HomeScreen()
 */
@Composable
fun FoodSplashScreen(onFinished: () -> Unit) {
    var phase by remember { mutableIntStateOf(0) }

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
                    .padding(horizontal = 16.dp, vertical = 8.dp)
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
                    else PrinterPhase(onDone = onFinished)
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
private val PrinterWidth = 260.dp
private val PrinterHeight = 110.dp
private val SlotBottom = 96.dp      // borde inferior de la ranura dentro de la impresora
private val PrinterLift = 38.dp     // cuánto sube la impresora mientras imprime
private val PaperWidth = 240.dp
private val PaperHeight = 190.dp
private val TitleHeight = 30.dp
private val TitleGap = 18.dp
private val SceneHeight = SlotBottom + PaperHeight
private val PrinterDesignHeight = TitleHeight + TitleGap + SceneHeight + 2.dp

@Composable
private fun PrinterPhase(onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        delay(300)
        progress.animateTo(1f, tween(2600, easing = LinearEasing))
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
                            .width(216.dp)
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
                    Receipt(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { translationY = -(1f - progress.value) * size.height }
                    )
                    // Sombra suave bajo la ranura
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(8.dp)
                            .background(
                                Brush.verticalGradient(listOf(Color(0x44000000), Color.Transparent))
                            )
                    )
                }
            }
        }
    }
}

private val PaperColor = Color(0xFFFFFDF6)
private val InkColor = Color(0xFF212121)
private val GridColor = Color(0xFF455A64)

/** Borde inferior dentado, como un papel rasgado. */
private val TornEdgeShape = GenericShape { size, _ ->
    val teeth = 24
    val tw = size.width / teeth
    val th = tw * 0.6f
    moveTo(0f, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width, size.height - th)
    for (i in 0 until teeth) {
        val x = size.width - i * tw
        lineTo(x - tw / 2f, size.height)
        lineTo(x - tw, size.height - th)
    }
    close()
}

private val receiptRows = listOf(
    listOf("Comedor", "Arroz", "Frijol", "Cerdo"),
    listOf("Comensal", "Blanco", "Negro", "Asado"),
    listOf("#1 · 200", "46 kg", "40 kg", "200"),
    listOf("#2 · 100", "23 kg", "20 kg", "100"),
    listOf("#4 · 50", "11.50 kg", "10 kg", "50")
)

// Anchos relativos de columna: suficientes para "11.50 kg" y "#1 · 200" en 10 dp monoespaciado.
private val receiptWeights = listOf(1.3f, 1.3f, 1.0f, 0.9f)
private val ReceiptRowHeight = 24.dp

@Composable
private fun Receipt(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(TornEdgeShape)
            .background(PaperColor)
            .padding(horizontal = 10.dp)
    ) {
        Spacer(Modifier.height(14.dp))

        // Tabla con bordes y separaciones de celda
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, GridColor)
        ) {
            receiptRows.forEachIndexed { r, cells ->
                ReceiptTableRow(
                    cells = cells,
                    isHeader = r < 2,
                    background = when (r) {
                        0 -> Color(0xFFE6E0CE)
                        1 -> Color(0xFFF1ECDC)
                        else -> Color.Transparent
                    },
                    bottomLine = when (r) {
                        receiptRows.lastIndex -> 0.dp
                        1 -> 1.5.dp
                        else -> 1.dp
                    }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Código de barras decorativo (sin texto)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(26.dp)
        ) {
            val pattern = listOf(3f, 2f, 1f, 3f, 1f, 2f, 2f, 1f, 3f, 2f)
            var x = 0f
            var i = 0
            while (x < size.width) {
                val w = pattern[i % pattern.size] * 2.4f
                if (i % 2 == 0) {
                    drawRect(Color(0xFF222222), Offset(x, 0f), Size(minOf(w, size.width - x), size.height))
                }
                x += w
                i++
            }
        }
    }
}

@Composable
private fun ReceiptTableRow(
    cells: List<String>,
    isHeader: Boolean,
    background: Color,
    bottomLine: Dp
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ReceiptRowHeight)
            .background(background)
            .drawBehind {
                val sw = bottomLine.toPx()
                if (sw > 0f) {
                    drawLine(
                        color = GridColor,
                        start = Offset(0f, size.height - sw / 2f),
                        end = Offset(size.width, size.height - sw / 2f),
                        strokeWidth = sw
                    )
                }
            }
    ) {
        cells.forEachIndexed { i, text ->
            Box(
                modifier = Modifier
                    .weight(receiptWeights[i])
                    .fillMaxHeight()
                    .drawBehind {
                        if (i < cells.lastIndex) {
                            val sw = 1.dp.toPx()
                            drawLine(
                                color = GridColor,
                                start = Offset(size.width - sw / 2f, 0f),
                                end = Offset(size.width - sw / 2f, size.height),
                                strokeWidth = sw
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = text,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 10.dp.fixedSp(),
                    color = InkColor
                )
            }
        }
    }
}
