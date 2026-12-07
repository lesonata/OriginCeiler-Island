package dev.unvoid.originceiler

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme as materialDarkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme as materialLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme
import top.yukonga.miuix.kmp.theme.platformDynamicColors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val model: MainViewModel = viewModel()
            val state by model.state.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val dark = when (state.appThemeMode) {
                2 -> false
                1 -> true
                else -> systemDark
            }
            val systemColors = platformDynamicColors(dark)
            val defaultColors = if (dark) darkColorScheme() else lightColorScheme()
            val colors = if (state.monetColors) systemColors else defaultColors
            val density = LocalDensity.current
            val context = LocalContext.current
            val appColors = if (state.monetColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else if (dark) {
                materialDarkColorScheme(
                    primary = Color(0xFF2785FF), onPrimary = Color.White,
                    primaryContainer = Color(0xFF223E63), onPrimaryContainer = Color(0xFFD5E5FF),
                    background = Color(0xFF171717), surface = Color(0xFF171717),
                    surfaceContainer = Color(0xFF202020), onSurface = Color(0xE6FFFFFF),
                    onSurfaceVariant = Color(0xA6FFFFFF), outlineVariant = Color(0x26FFFFFF)
                )
            } else {
                materialLightColorScheme(
                    primary = Color(0xFF0061CC), onPrimary = Color.White,
                    primaryContainer = Color(0xFFD5E5FF), onPrimaryContainer = Color(0xFF001B3D),
                    background = Color(0xFFF5F5F5), surface = Color(0xFFF5F5F5),
                    surfaceContainer = Color.White
                )
            }
            val scale = (state.uiScale / 100f).coerceIn(0.8f, 1.25f)
            CompositionLocalProvider(LocalDensity provides Density(density.density * scale, density.fontScale * scale)) {
                MiuixTheme(colors = colors) {
                    MaterialTheme(colorScheme = appColors, typography = originTypography()) {
                        OriginIconsApp(state, model)
                    }
                }
            }
        }
    }
}

@Composable
private fun OriginIconsApp(state: UiState, model: MainViewModel) {
    val context = LocalContext.current
    remember { Onboarding.init(context) }
    val onboarding = Onboarding.visible
    Scaffold(modifier = Modifier.fillMaxSize(), containerColor = OriginBgDark) {
        Box(modifier = Modifier.fillMaxSize()) {
            OriginToolboxNavigation(state, model)
            AnimatedVisibility(visible = onboarding, enter = fadeIn(), exit = fadeOut(tween(600))) {
                OnboardingScreen(state, model) {}
            }
            OverlayDialog(
                show = state.showIntro && !onboarding,
                title = "Root access required",
                summary = "Grant root access before using OriginCeiler Island, then enable the module in LSPosed and soft-reboot.",
                onDismissRequest = null
            ) {
                OriginButton(
                    text = "Grant root access",
                    onClick = model::acceptIntro,
                    modifier = Modifier.fillMaxWidth(),
                    primary = true
                )
            }
        }
    }
}

@Composable
internal fun ToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = OriginTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(description, color = OriginTextSecondary, fontSize = 12.sp)
        }
        Spacer(Modifier.width(14.dp))
        OriginSwitch(
            checked = checked,
            onCheckedChange = onChange
        )
    }
}

@Composable
internal fun DrawableImage(drawable: Drawable, description: String?, modifier: Modifier = Modifier) {
    val bitmap = remember(drawable) { drawableBitmap(drawable).asImageBitmap() }
    Image(
        bitmap = bitmap,
        contentDescription = description,
        modifier = modifier,
        contentScale = ContentScale.FillBounds
    )
}

private fun drawableBitmap(drawable: Drawable): Bitmap {
    val bitmap = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
    drawable.setBounds(0, 0, 192, 192)
    drawable.draw(Canvas(bitmap))
    return bitmap
}
