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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Splash animado:
 *  1) Una calculadora "teclea" los precios de la comida (12.50 + 8.75 + 6.00 = 27.25)
 *  2) Una impresora imprime el ticket con los datos y llama a onFinished()
 *
 * Uso:
 *   var showSplash by remember { mutableStateOf(true) }
 *   if (showSplash) FoodSplashScreen { showSplash = false } else HomeScreen()
 */
@Composable
fun FoodSplashScreen(onFinished: () -> Unit) {
    var phase by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0B1118), Color(0xFF142B2B)))),
        contentAlignment = Alignment.Center
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        AnimatedContent(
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
        Spacer(Modifier.height(34.dp))
        Text("Creado por Herlan Avila Peña", color = Color(0xFF9BAAB8), fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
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
/*  FASE 2: IMPRESORA + TICKET                                         */
/* ------------------------------------------------------------------ */

@Composable
private fun PrinterPhase(onDone: () -> Unit) {
    val paperHeight = 300.dp
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        delay(300)
        progress.animateTo(1f, tween(2600, easing = LinearEasing))
        delay(1100)
        onDone()
    }

    val infinite = rememberInfiniteTransition(label = "printer")
    val shake by infinite.animateFloat(
        initialValue = -1.2f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(tween(60), RepeatMode.Reverse),
        label = "shake"
    )
    val led by infinite.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(350), RepeatMode.Reverse),
        label = "led"
    )
    val printing = progress.value in 0.001f..0.999f

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = if (printing || progress.value == 0f) "Imprimiendo tu pedido…" else "¡Listo! 🍽️",
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF5D4037)
        )
        Spacer(Modifier.height(20.dp))

        Box(
            modifier = Modifier.width(260.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            // Papel saliendo (se dibuja primero, la impresora lo tapa en la ranura)
            Box(
                modifier = Modifier
                    .padding(top = 92.dp)
                    .width(200.dp)
                    .height(paperHeight * progress.value)
                    .clipToBounds()
            ) {
                Receipt(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(paperHeight)
                        .wrapContentHeight(align = Alignment.Bottom, unbounded = true)
                        .height(paperHeight)
                )
            }

            // Cuerpo de la impresora
            Box(
                modifier = Modifier
                    .offset(x = if (printing) shake.dp else 0.dp)
                    .size(width = 260.dp, height = 110.dp)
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
                        fontSize = 12.sp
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
        }
    }
}

@Composable
private fun Receipt(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(Color(0xFFFFFDF6))
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            "🍽️ SABOR EXPRESS",
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = Color(0xFF212121)
        )
        ReceiptText("Ticket #0427", center = true)
        ReceiptText("- - - - - - - - - - - - -", center = true)
        ReceiptRow("🍕 Pizza", "12.50")
        ReceiptRow("🍔 Burger", "8.75")
        ReceiptRow("🥗 Ensalada", "6.00")
        ReceiptText("- - - - - - - - - - - - -", center = true)
        ReceiptRow("TOTAL", "27.25", bold = true)
        Spacer(Modifier.height(4.dp))

        Canvas(
            Modifier
                .fillMaxWidth()
                .height(34.dp)
        ) {
            val pattern = listOf(3f, 2f, 1f, 3f, 1f, 2f, 2f, 1f, 3f, 2f)
            var x = 0f
            var i = 0
            while (x < size.width) {
                val w = pattern[i % pattern.size] * 3f
                if (i % 2 == 0) {
                    drawRect(Color(0xFF222222), Offset(x, 0f), Size(w, size.height))
                }
                x += w
                i++
            }
        }
        ReceiptText("¡Buen provecho!", center = true)
    }
}

@Composable
private fun ReceiptText(text: String, center: Boolean = false) {
    Text(
        text,
        modifier = Modifier.fillMaxWidth(),
        textAlign = if (center) TextAlign.Center else TextAlign.Start,
        fontFamily = FontFamily.Monospace,
        fontSize = 12.sp,
        color = Color(0xFF424242)
    )
}

@Composable
private fun ReceiptRow(name: String, price: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        val weight = if (bold) FontWeight.Bold else FontWeight.Normal
        val size = if (bold) 14.sp else 12.sp
        Text(name, fontFamily = FontFamily.Monospace, fontWeight = weight, fontSize = size, color = Color(0xFF212121))
        Text("$$price", fontFamily = FontFamily.Monospace, fontWeight = weight, fontSize = size, color = Color(0xFF212121))
    }
}
