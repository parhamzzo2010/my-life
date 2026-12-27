package ir.mylife.app.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode(val label: String) { SYSTEM("مطابق گوشی"), LIGHT("روشن"), DARK("تیره") }

@Singleton
class ThemeStore @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(ThemeMode.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: ThemeMode.SYSTEM)
    val mode: StateFlow<ThemeMode> = state
    fun set(value: ThemeMode) {
        prefs.edit().putString("theme", value.name).apply()
        state.value = value
    }
}

/** Colors that Material's scheme has no slot for. */
data class Glass(
    val backdrop: Color,
    val blobs: List<Color>,
    val surface: Color,
    val edge: List<Color>,
    val tints: List<Color>,
    val muted: Color,
    val positive: Color,
    val negative: Color,
    val dark: Boolean,
)

private val lightGlass = Glass(
    backdrop = Color(0xFFF4F2F8),
    blobs = listOf(Color(0xFFBFD3FC), Color(0xFFF3CDE4), Color(0xFFB3E6DD)),
    surface = Color(0xB8FFFFFF),
    edge = listOf(Color(0xFFFFFFFF), Color(0xFFBFD6FF), Color(0xFFFFCBE3), Color(0xFFC4F1E2)),
    tints = listOf(Color(0xFFFFEBC9), Color(0xFFFFDCEB), Color(0xFFE5DDFF), Color(0xFFD9F2E9), Color(0xFFDCE8FF)),
    muted = Color(0xFF676B86),
    positive = Color(0xFF12806A),
    negative = Color(0xFFC53A2B),
    dark = false,
)

private val darkGlass = Glass(
    backdrop = Color(0xFF1C1820),
    blobs = listOf(Color(0xFF34345A), Color(0xFF4A2A41), Color(0xFF1E4440)),
    surface = Color(0xC82B2631),
    edge = listOf(Color(0x40FFFFFF), Color(0x557E9BE0), Color(0x55D488B0), Color(0x5572BFA8)),
    tints = listOf(Color(0xFF4A3B22), Color(0xFF4A2837), Color(0xFF373056), Color(0xFF213F38), Color(0xFF28364F)),
    muted = Color(0xFFB4AFC0),
    positive = Color(0xFF6FD6BC),
    negative = Color(0xFFFF9A8B),
    dark = true,
)

val LocalGlass = staticCompositionLocalOf { lightGlass }
val LocalReducedMotion = staticCompositionLocalOf { false }

val coral = Brush.verticalGradient(listOf(Color(0xFFF2674A), Color(0xFFD93A2B)))
val azure = Brush.verticalGradient(listOf(Color(0xFF3B82EE), Color(0xFF1F5FD6)))

/** Vazirmatn is added to assets by the CI workflow; the system Persian font is the fallback. */
private fun vazirmatn(context: Context): FontFamily {
    val files = context.assets.list("fonts")?.toSet().orEmpty()
    val regular = "Vazirmatn-Regular.ttf"
    val bold = "Vazirmatn-Bold.ttf"
    if (regular !in files || bold !in files) return FontFamily.Default
    return FontFamily(
        Font("fonts/$regular", context.assets, FontWeight.Normal),
        Font("fonts/$bold", context.assets, FontWeight.Bold),
    )
}

private fun typography(family: FontFamily): Typography {
    val t = Typography()
    fun TextStyle.fa() = copy(fontFamily = family, letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified)
    return Typography(
        displayLarge = t.displayLarge.fa(), displayMedium = t.displayMedium.fa(), displaySmall = t.displaySmall.fa(),
        headlineLarge = t.headlineLarge.fa(), headlineMedium = t.headlineMedium.fa(), headlineSmall = t.headlineSmall.fa(),
        titleLarge = t.titleLarge.fa().copy(fontWeight = FontWeight.Bold),
        titleMedium = t.titleMedium.fa().copy(fontWeight = FontWeight.Bold), titleSmall = t.titleSmall.fa(),
        bodyLarge = t.bodyLarge.fa(), bodyMedium = t.bodyMedium.fa(), bodySmall = t.bodySmall.fa(),
        labelLarge = t.labelLarge.fa(), labelMedium = t.labelMedium.fa(), labelSmall = t.labelSmall.fa(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyLifeTheme(dark: Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val glass = if (dark) darkGlass else lightGlass
    val scheme = if (dark) {
        darkColorScheme(
            primary = Color(0xFF8DB4FF), onPrimary = Color(0xFF17213A), background = glass.backdrop,
            onBackground = Color(0xFFF1EDF6), surface = Color(0xFF29242F), onSurface = Color(0xFFF1EDF6),
            surfaceContainerLow = Color(0xFF29242F), surfaceContainerHigh = Color(0xFF322C39),
            onSurfaceVariant = glass.muted, error = glass.negative,
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF2563D9), onPrimary = Color.White, background = glass.backdrop,
            onBackground = Color(0xFF191B38), surface = Color(0xFFFBF9FD), onSurface = Color(0xFF191B38),
            surfaceContainerLow = Color(0xFFFBF9FD), surfaceContainerHigh = Color(0xFFF6F3FA),
            onSurfaceVariant = glass.muted, error = glass.negative,
        )
    }
    val type = remember { typography(vazirmatn(context)) }
    val reduced = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    MaterialTheme(colorScheme = scheme, typography = type) {
        CompositionLocalProvider(
            LocalGlass provides glass,
            LocalReducedMotion provides reduced,
            LocalRippleConfiguration provides null,
            LocalLayoutDirection provides LayoutDirection.Rtl,
            content = content,
        )
    }
}

/** Soft color washes drawn with radial gradients: no blur, cheap on weak GPUs. */
@Composable
fun Backdrop(content: @Composable () -> Unit) {
    val glass = LocalGlass.current
    Box(
        Modifier
            .background(glass.backdrop)
            .drawBehind {
                val spots = listOf(Offset(size.width, size.height * 0.08f), Offset(0f, size.height * 0.4f), Offset(size.width * 0.85f, size.height))
                spots.forEachIndexed { i, c ->
                    val radius = size.width * 0.95f
                    drawCircle(Brush.radialGradient(listOf(glass.blobs[i], Color.Transparent), c, radius), radius, c)
                }
            },
    ) { content() }
}
