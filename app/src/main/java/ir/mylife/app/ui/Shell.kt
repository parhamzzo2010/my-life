package ir.mylife.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class Messages @Inject constructor() {
    private val channel = Channel<String>(Channel.BUFFERED)
    val flow = channel.receiveAsFlow()
    fun show(text: String) { channel.trySend(text) }
}

abstract class BaseViewModel(protected val messages: Messages) : ViewModel() {
    protected fun <T> Flow<T>.state(): StateFlow<T?> = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    protected fun safely(success: String? = null, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                success?.let(messages::show)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val own = e.message?.takeIf { msg -> msg.any { it in '\u0600'..'\u06FF' } }
                messages.show(own ?: "انجام نشد. دوباره تلاش کنید.")
            }
        }
    }
}

enum class Destination(val route: String, val title: String, val short: String, val icon: ImageVector) {
    DASHBOARD("dashboard", "داشبورد", "داشبورد", Icons.Rounded.SpaceDashboard),
    PLANNER("planner", "برنامهٔ هفتگی", "برنامه", Icons.Rounded.EventNote),
    MONEY("money", "مدیریت مالی", "مالی", Icons.Rounded.AccountBalanceWallet),
    LEARNING("learning", "یادگیری و دستاوردها", "یادگیری", Icons.Rounded.School),
    PURCHASES("purchases", "دفتر خرید", "خرید", Icons.Rounded.ShoppingBag),
    SLEEP("sleep", "پیگیری خواب", "خواب", Icons.Rounded.Bedtime),
    REVIEW("review", "مرور هفتگی", "مرور", Icons.Rounded.Insights),
    SETTINGS("settings", "تنظیمات", "تنظیمات", Icons.Rounded.Settings),
}

private val primaryDestinations = listOf(
    Destination.DASHBOARD,
    Destination.PLANNER,
    Destination.MONEY,
    Destination.LEARNING,
)
private val secondaryDestinations = listOf(
    Destination.PURCHASES,
    Destination.SLEEP,
    Destination.REVIEW,
    Destination.SETTINGS,
)

@Composable
private fun BottomDestinationItem(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val selectedColor by animateColorAsState(
        targetValue = if (selected) Color(0xFF3478E8) else Color.Transparent,
        animationSpec = tween(if (LocalReducedMotion.current) 0 else 260, easing = FastOutSlowInEasing),
        label = "bottom-nav-selection",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(if (LocalReducedMotion.current) 0 else 220),
        label = "bottom-nav-content",
    )
    Column(
        modifier
            .semantics { this.selected = selected }
            .press(role = Role.Tab, onClick = onClick)
            .clip(RoundedCornerShape(19.dp))
            .background(selectedColor)
            .padding(horizontal = 3.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = title, modifier = Modifier.size(23.dp), tint = contentColor)
        Spacer(Modifier.height(3.dp))
        Text(
            title,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun BottomNavigationDock(
    current: String?,
    onSelect: (Destination) -> Unit,
    onMore: () -> Unit,
) {
    val glass = LocalGlass.current
    val shape = RoundedCornerShape(27.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .clip(shape)
            .background(glass.surface)
            .border(1.dp, Brush.linearGradient(glass.edge), shape)
            .padding(horizontal = 7.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        primaryDestinations.forEach { destination ->
            BottomDestinationItem(
                title = destination.short,
                icon = destination.icon,
                selected = current == destination.route,
                modifier = Modifier.weight(1f),
            ) { onSelect(destination) }
        }
        BottomDestinationItem(
            title = "بیشتر",
            icon = Icons.Rounded.GridView,
            selected = current != null && secondaryDestinations.any { it.route == current },
            modifier = Modifier.weight(1f),
            onClick = onMore,
        )
    }
}

@Composable
private fun MoreDestinationsSheet(
    onSelect: (Destination) -> Unit,
    onDismiss: () -> Unit,
) {
    val glass = LocalGlass.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = if (glass.dark) Color(0xFF29242F) else Color(0xFFF9F7FC),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = glass.muted.copy(alpha = 0.55f)) },
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("بخش‌های بیشتر", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            secondaryDestinations.chunked(2).forEach { rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowItems.forEach { destination ->
                        val tileShape = RoundedCornerShape(20.dp)
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(tileShape)
                                .background(glass.surface)
                                .border(1.dp, Brush.linearGradient(glass.edge), tileShape)
                                .press { onSelect(destination) }
                                .padding(vertical = 17.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(destination.icon, null, Modifier.size(27.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(7.dp))
                            Text(destination.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun AppShell(messages: Messages, dateStore: AppDateStore) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val snackbar = remember { SnackbarHostState() }
    val dateOverride by dateStore.override.collectAsStateWithLifecycle()
    var showMore by remember { mutableStateOf(false) }
    LaunchedEffect(messages) { messages.flow.collect { snackbar.showSnackbar(it) } }
    val duration = if (LocalReducedMotion.current) 0 else 320

    fun open(destination: Destination) {
        showMore = false
        nav.navigate(destination.route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    CompositionLocalProvider(LocalDateOverride provides dateOverride) {
        Backdrop {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        Surface(color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground) {
                            NavHost(
                                navController = nav,
                                startDestination = Destination.DASHBOARD.route,
                                modifier = Modifier.fillMaxSize(),
                                enterTransition = {
                                    fadeIn(tween(duration, easing = FastOutSlowInEasing)) +
                                        slideInHorizontally(tween(duration, easing = FastOutSlowInEasing)) { it / 14 }
                                },
                                exitTransition = {
                                    fadeOut(tween(if (duration == 0) 0 else 210)) +
                                        slideOutHorizontally(tween(if (duration == 0) 0 else 210, easing = FastOutSlowInEasing)) { -it / 24 }
                                },
                                popEnterTransition = {
                                    fadeIn(tween(duration, easing = FastOutSlowInEasing)) +
                                        slideInHorizontally(tween(duration, easing = FastOutSlowInEasing)) { -it / 14 }
                                },
                                popExitTransition = {
                                    fadeOut(tween(if (duration == 0) 0 else 210)) +
                                        slideOutHorizontally(tween(if (duration == 0) 0 else 210, easing = FastOutSlowInEasing)) { it / 24 }
                                },
                            ) {
                                composable(Destination.DASHBOARD.route) { DashboardScreen(::open) }
                                composable(Destination.PLANNER.route) { PlannerScreen() }
                                composable(Destination.MONEY.route) { MoneyScreen() }
                                composable(Destination.LEARNING.route) { LearningScreen() }
                                composable(Destination.PURCHASES.route) { PurchaseScreen() }
                                composable(Destination.SLEEP.route) { SleepScreen() }
                                composable(Destination.REVIEW.route) { ReviewScreen() }
                                composable(Destination.SETTINGS.route) { SettingsScreen() }
                            }
                        }
                        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
                    }
                    BottomNavigationDock(
                        current = entry?.destination?.route,
                        onSelect = ::open,
                        onMore = { showMore = true },
                    )
                }
            }
        }
    }

    if (showMore) MoreDestinationsSheet(onSelect = ::open, onDismiss = { showMore = false })
}
