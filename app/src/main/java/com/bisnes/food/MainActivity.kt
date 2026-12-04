package com.bisnes.food

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Modo normal: mantener visibles la barra de estado y la navegación del sistema.
        // Android reserva automáticamente esas zonas y evita que los controles queden debajo.
        WindowCompat.setDecorFitsSystemWindows(window, true)
        window.statusBarColor = android.graphics.Color.rgb(11, 17, 24)
        window.navigationBarColor = android.graphics.Color.rgb(11, 17, 24)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF35D0A0),
                    secondary = Color(0xFF69DFC0),
                    background = Color(0xFF0B1118),
                    surface = Color(0xFF151F2B),
                    onPrimary = Color(0xFF06251D),
                    onBackground = Color.White,
                    onSurface = Color.White
                )
            ) {
                // Respeta también las zonas de cámaras frontales, notch y perforaciones.
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    App()
                }
            }
        }
    }
}

@Composable
private fun App() {
    val context = LocalContext.current
    val store = remember { AppStore(context.applicationContext) }
    var showSplash by rememberSaveable { mutableStateOf(true) }

    if (showSplash) {
        // La hoja que imprime el splash usa los datos reales (si hay); si no, un pedido de ejemplo.
        val report = remember { buildSplashReport(store.calculate()) }
        FoodSplashScreen(report) { showSplash = false }
    } else {
        MainScreen(store)
    }
}
