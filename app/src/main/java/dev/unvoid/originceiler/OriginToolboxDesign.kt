package dev.unvoid.originceiler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.vibrancy
import kotlinx.coroutines.launch

internal val OriginBgDark: Color @Composable get() = MaterialTheme.colorScheme.background
internal val OriginCardBg: Color @Composable get() = MaterialTheme.colorScheme.surfaceContainer
internal val OriginCardStroke: Color @Composable get() = MaterialTheme.colorScheme.outlineVariant
internal val OriginAccent: Color @Composable get() = MaterialTheme.colorScheme.primary
internal val OriginAccentContainer: Color @Composable get() = MaterialTheme.colorScheme.primaryContainer
internal val OriginAccentPressed: Color @Composable get() = MaterialTheme.colorScheme.primary
internal val OriginTextPrimary: Color @Composable get() = MaterialTheme.colorScheme.onSurface
internal val OriginTextSecondary: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
internal val OriginTextTertiary: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
internal val OriginTextDisabled: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
internal val OriginFillGray: Color @Composable get() = MaterialTheme.colorScheme.surfaceContainerHighest
internal val OriginDivider: Color @Composable get() = MaterialTheme.colorScheme.outlineVariant
internal val OriginGreen = Color(0xFF2ECC71)
internal val OriginRed = Color(0xFFFF3636)

internal fun originTypography(): Typography {
    val base = Typography()
    fun TextStyle.tight() = copy(letterSpacing = 0.sp, lineHeight = 1.32.em)
    return base.copy(
        displayLarge = base.displayLarge.tight(), displayMedium = base.displayMedium.tight(), displaySmall = base.displaySmall.tight(),
        headlineLarge = base.headlineLarge.tight(), headlineMedium = base.headlineMedium.tight(), headlineSmall = base.headlineSmall.tight(),
        titleLarge = base.titleLarge.tight(), titleMedium = base.titleMedium.tight(), titleSmall = base.titleSmall.tight(),
        bodyLarge = base.bodyLarge.tight(), bodyMedium = base.bodyMedium.tight(), bodySmall = base.bodySmall.tight(),
        labelLarge = base.labelLarge.tight(), labelMedium = base.labelMedium.tight(), labelSmall = base.labelSmall.tight()
    )
}

internal val LocalInGroup = staticCompositionLocalOf { false }

@Composable
internal fun GroupHeader(title: String) {
    Text(
        text = title,
        color = OriginTextSecondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 8.dp)
    )
}

@Composable
internal fun SettingsGroup(
    title: String? = null,
    footer: String? = null,
    rows: List<@Composable () -> Unit>
) {
    if (rows.isEmpty()) return
    Column(Modifier.fillMaxWidth()) {
        if (title != null) GroupHeader(title)
        OriginCardGroup {
            CompositionLocalProvider(LocalInGroup provides true) {
                rows.forEachIndexed { index, row ->
                    if (index > 0) OriginCardDivider(startIndentDp = 18f)
                    row()
                }
            }
        }
        if (footer != null) {
            Text(
                footer,
                color = OriginTextTertiary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
internal fun GroupActionRow(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    val view = LocalView.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) {
                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                onClick()
            }
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (enabled) OriginAccent else OriginTextDisabled,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private data class AppScope(
    val id: String,
    val title: String,
    val summary: String,
    val packageName: String
)

private val appScopes = listOf(
    AppScope("island", "Origin Island", "Live Updates and flashlight controls", "com.vivo.systemuiplugin")
)

private data class MainTab(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val mainTabs = listOf(
    MainTab("Home", Icons.Default.Home),
    MainTab("Modules", Icons.Default.Apps),
    MainTab("Settings", Icons.Default.Settings)
)

@Composable
internal fun OriginCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    insidePadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    val cardModifier = if (onClick != null) {
        modifier
            .clip(shape)
            .background(OriginCardBg, shape)
            .clickable(onClick = onClick)
            .padding(insidePadding)
    } else {
        modifier
            .clip(shape)
            .background(OriginCardBg, shape)
            .padding(insidePadding)
    }
    Column(modifier = cardModifier, content = content)
}

@Composable
internal fun OriginCardGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(shape)
            .background(OriginCardBg, shape),
        content = content
    )
}

@Composable
internal fun OriginCardDivider(startIndentDp: Float = 16f) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startIndentDp.dp, end = 16.dp)
            .height(0.75.dp)
            .background(OriginDivider)
    )
}

@Composable
internal fun OriginButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 450f),
        label = "btnScale"
    )

    val shape = RoundedCornerShape(24.dp)
    val bgModifier = if (primary) {
        Modifier.background(
            brush = Brush.verticalGradient(
                colors = if (enabled) listOf(OriginAccentPressed, OriginAccent)
                else listOf(OriginAccentPressed.copy(alpha = 0.35f), OriginAccent.copy(alpha = 0.35f))
            ),
            shape = shape
        )
    } else {
        Modifier.background(if (enabled) OriginFillGray else OriginFillGray.copy(alpha = 0.35f), shape)
    }

    val accent = OriginAccent
    val shadowModifier = if (primary && enabled) {
        Modifier.graphicsLayer {
            shadowElevation = 8.dp.toPx()
            spotShadowColor = accent.copy(alpha = 0.4f)
            ambientShadowColor = accent.copy(alpha = 0.2f)
            this.shape = shape
            clip = false
        }
    } else Modifier

    val contentColor = if (primary) MaterialTheme.colorScheme.onPrimary else OriginTextPrimary

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(shadowModifier)
            .height(48.dp)
            .clip(shape)
            .then(bgModifier)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) contentColor else contentColor.copy(alpha = 0.35f),
            fontSize = 15.sp,
            fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
internal fun OriginSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    if (LocalLiquidControls.current) {
        LiquidSlider(value, onValueChange, valueRange, modifier, enabled)
        return
    }
    val accent = OriginAccent
    val inactiveTrack = OriginFillGray
    val thumbFill = OriginBgDark
    var isDragging by remember { mutableStateOf(false) }
    val glowProgress by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
        label = "glowProgress"
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (isDragging) 1.25f else 1.0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "thumbScale"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        val widthPx = constraints.maxWidth.toFloat()
        val thumbRadiusPx = with(density) { 9.dp.toPx() }
        val usableWidth = (widthPx - thumbRadiusPx * 2f).coerceAtLeast(1f)

        val fraction = ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
        val thumbCenterXPx = thumbRadiusPx + fraction * usableWidth

        fun updateFromX(x: Float) {
            val clampedX = (x - thumbRadiusPx).coerceIn(0f, usableWidth)
            val newFraction = clampedX / usableWidth
            val newValue = valueRange.start + newFraction * (valueRange.endInclusive - valueRange.start)
            onValueChange(newValue)
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(enabled, valueRange, usableWidth) {
                    if (!enabled) return@pointerInput
                    detectTapGestures(
                        onPress = { offset ->
                            isDragging = true
                            updateFromX(offset.x)
                            tryAwaitRelease()
                            isDragging = false
                        }
                    )
                }
                .pointerInput(enabled, valueRange, usableWidth) {
                    if (!enabled) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            updateFromX(offset.x)
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false },
                        onHorizontalDrag = { change, _ ->
                            updateFromX(change.position.x)
                        }
                    )
                }
        ) {
            val centerY = size.height / 2f
            val trackHeight = 4.dp.toPx()
            val trackRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)

            drawRoundRect(
                color = if (enabled) inactiveTrack else inactiveTrack.copy(alpha = 0.4f),
                topLeft = Offset(thumbRadiusPx, centerY - trackHeight / 2f),
                size = Size(usableWidth, trackHeight),
                cornerRadius = trackRadius
            )

            val activeWidth = (thumbCenterXPx - thumbRadiusPx).coerceAtLeast(0f)
            if (activeWidth > 0f) {
                drawRoundRect(
                    color = if (enabled) accent else accent.copy(alpha = 0.4f),
                    topLeft = Offset(thumbRadiusPx, centerY - trackHeight / 2f),
                    size = Size(activeWidth, trackHeight),
                    cornerRadius = trackRadius
                )
            }

            val glowRadius = 14.dp.toPx() + 10.dp.toPx() * glowProgress
            val glowAlpha = if (enabled) (0.28f + 0.37f * glowProgress) else 0f
            if (glowAlpha > 0f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = glowAlpha),
                            accent.copy(alpha = glowAlpha * 0.35f),
                            Color.Transparent
                        ),
                        center = Offset(thumbCenterXPx, centerY),
                        radius = glowRadius
                    ),
                    radius = glowRadius,
                    center = Offset(thumbCenterXPx, centerY)
                )
            }

            val scaledR = thumbRadiusPx * thumbScale
            val outerStrokeWidth = 3.dp.toPx()
            val thumbRingColor = if (enabled) accent else accent.copy(alpha = 0.4f)

            drawCircle(
                color = thumbFill,
                radius = (scaledR - outerStrokeWidth / 2f).coerceAtLeast(1f),
                center = Offset(thumbCenterXPx, centerY),
                style = Fill
            )
            drawCircle(
                color = thumbRingColor,
                radius = scaledR - outerStrokeWidth / 2f,
                center = Offset(thumbCenterXPx, centerY),
                style = Stroke(width = outerStrokeWidth)
            )
        }
    }
}

@Composable
internal fun ValueSlider(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    suffix: String,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val body: @Composable ColumnScope.() -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, color = OriginTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text("${value.toInt()}$suffix", color = OriginAccent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(4.dp))
        OriginSlider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.fillMaxWidth()
        )
    }
    if (LocalInGroup.current) {
        Column(modifier.fillMaxWidth().spotlight(title, RoundedCornerShape(0.dp)).padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 8.dp), content = body)
    } else {
        OriginCard(
            modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).spotlight(title),
            insidePadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            content = body
        )
    }
}

@Composable
internal fun Toggle(
    title: String,
    summary: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val toggle = {
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        onChange(!checked)
    }
    val row: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = OriginTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                if (summary.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(summary, color = OriginTextSecondary, fontSize = 12.5.sp)
                }
            }
            Spacer(Modifier.width(14.dp))
            OriginSwitch(
                checked = checked,
                onCheckedChange = onChange
            )
        }
    }
    if (LocalInGroup.current) {
        Box(modifier.fillMaxWidth().spotlight(title, RoundedCornerShape(0.dp)).clickable(onClick = toggle).padding(horizontal = 18.dp, vertical = 14.dp)) { row() }
    } else {
        OriginCard(
            modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).spotlight(title),
            onClick = toggle,
            insidePadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
        ) { row() }
    }
}

@Composable
internal fun OriginToolboxNavigation(state: UiState, model: MainViewModel) {
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedScope = appScopes.firstOrNull { it.id == selectedId }
    val pagerState = rememberPagerState(pageCount = { mainTabs.size })
    val coroutineScope = rememberCoroutineScope()
    BackHandler(selectedScope != null) { selectedId = null }
    LaunchedEffect(Spotlight.scopeId) {
        Spotlight.scopeId?.let { selectedId = it }
        Spotlight.scopeId = null
    }

    val homeListState = rememberLazyListState()
    val modulesListState = rememberLazyListState()
    val settingsListState = rememberLazyListState()
    val navigationBackdrop = rememberLayerBackdrop()

    CompositionLocalProvider(LocalLiquidControls provides false) {
        Box(Modifier.fillMaxSize().background(OriginBgDark)) {
            AnimatedContent(
                targetState = selectedScope,
                transitionSpec = {
                    if (targetState != null) {
                        (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 5 } + fadeOut())
                    } else {
                        (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { it / 5 } + fadeOut())
                    }
                },
                label = "screen",
                modifier = Modifier.fillMaxSize().layerBackdrop(navigationBackdrop)
            ) { scope ->
                if (scope == null) {
                    HorizontalPager(state = pagerState, beyondViewportPageCount = 1, modifier = Modifier.fillMaxSize()) { page ->
                        when (page) {
                            0 -> HomeScreen(state, homeListState) { coroutineScope.launch { pagerState.animateScrollToPage(1) } }
                            1 -> ModulesScreen(modulesListState) { selectedId = it }
                            else -> SettingsScreen(state, settingsListState, model)
                        }
                    }
                } else {
                    ScopeScreen(scope, state, model) { selectedId = null }
                }
            }

            AnimatedVisibility(
                visible = selectedScope == null,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                if (state.liquidGlassBar) {
                    val navigationModifier = Modifier
                        .fillMaxWidth(0.68f)
                        .widthIn(max = 288.dp)
                        .navigationBarsPadding()
                        .padding(bottom = 6.dp)
                    LiquidBottomTabs(
                        selectedTabIndex = { pagerState.targetPage },
                        onTabSelected = { coroutineScope.launch { pagerState.animateScrollToPage(it) } },
                        backdrop = navigationBackdrop,
                        tabsCount = mainTabs.size,
                        modifier = navigationModifier
                    ) {
                        mainTabs.forEachIndexed { index, tab ->
                            LiquidBottomTab(onClick = { coroutineScope.launch { pagerState.animateScrollToPage(index) } }) {
                                Icon(tab.icon, tab.title, Modifier.size(21.dp), tint = OriginTextPrimary)
                                Text(tab.title, color = OriginTextPrimary, fontSize = 11.sp)
                            }
                        }
                    }
                } else {
                    OriginBlurNavigationBar(
                        selectedTabIndex = pagerState.currentPage,
                        onTabSelected = { coroutineScope.launch { pagerState.animateScrollToPage(it) } },
                        backdrop = navigationBackdrop
                    )
                }
            }
        }
    }
}

@Composable
internal fun OriginBlurNavigationBar(
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier
) {
    val containerColor = OriginCardBg.copy(alpha = 0.8f)
    val dividerColor = OriginDivider

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBackdrop(
                backdrop = backdrop,
                shape = { RectangleShape },
                effects = {
                    vibrancy()
                    blur(28.dp.toPx())
                },
                onDrawSurface = {
                    drawRect(containerColor)
                    drawRect(
                        color = dividerColor,
                        topLeft = Offset.Zero,
                        size = Size(size.width, 0.75.dp.toPx())
                    )
                }
            )
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            mainTabs.forEachIndexed { index, tab ->
                val selected = selectedTabIndex == index
                val contentColor = if (selected) OriginAccent else OriginTextSecondary
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onTabSelected(index) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.title,
                            modifier = Modifier.size(22.dp),
                            tint = contentColor
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = tab.title,
                            color = contentColor,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(state: UiState, listState: LazyListState, onOpenModules: () -> Unit) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(top = 28.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { ParticleHero() }
        item { ModuleStatusCard(state.moduleActive, onOpenModules) }
        item { GroupHeader("System information") }
        item { SystemInformationCard() }
        item { GroupHeader("Battery") }
        item { BatteryInformationCard() }
    }
}

@Composable
private fun ModuleStatusCard(active: Boolean?, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val cardPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp)
    when (active) {
        true -> {
            val greenBg = OriginGreen.copy(alpha = 0.14f)
            val greenBorder = OriginGreen.copy(alpha = 0.32f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(shape)
                    .background(greenBg, shape)
                    .border(1.dp, greenBorder, shape)
                    .clickable(onClick = onClick)
                    .padding(cardPadding)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                        tint = OriginGreen
                    )
                    Spacer(Modifier.width(18.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Module active",
                            color = OriginTextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "OriginCeiler framework hooked",
                            color = OriginTextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
        false -> {
            val redBg = OriginRed.copy(alpha = 0.14f)
            val redBorder = OriginRed.copy(alpha = 0.32f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(shape)
                    .background(redBg, shape)
                    .border(1.dp, redBorder, shape)
                    .clickable(onClick = onClick)
                    .padding(cardPadding)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                        tint = OriginRed
                    )
                    Spacer(Modifier.width(18.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Module not active",
                            color = OriginTextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Not active",
                            color = OriginRed,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
        null -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(shape)
                    .background(OriginCardBg, shape)
                    .border(1.dp, OriginCardStroke, shape)
                    .clickable(onClick = onClick)
                    .padding(cardPadding)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                        tint = OriginTextSecondary
                    )
                    Spacer(Modifier.width(18.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Module status",
                            color = OriginTextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Checking…",
                            color = OriginTextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemInformationCard() {
    val rows = listOf(
        "Device" to "${Build.MANUFACTURER} ${Build.MODEL}",
        "Android" to Build.VERSION.RELEASE,
        "API level" to Build.VERSION.SDK_INT.toString(),
        "Build" to Build.DISPLAY
    )
    InformationCard(rows)
}

@Composable
private fun BatteryInformationCard() {
    val context = LocalContext.current
    var battery by remember { mutableStateOf<Intent?>(null) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                battery = intent
            }
        }
        battery = context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { context.unregisterReceiver(receiver) }
    }
    val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    val status = when (battery?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)) {
        BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
        BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
        BatteryManager.BATTERY_STATUS_FULL -> "Full"
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
        else -> "Unavailable"
    }
    val temperature = battery?.takeIf { it.hasExtra(BatteryManager.EXTRA_TEMPERATURE) }
        ?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
    val voltage = battery?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1) ?: -1
    InformationCard(listOf(
        "Charge" to if (level >= 0 && scale > 0) "${(level * 100 / scale).coerceIn(0, 100)}%" else "Unavailable",
        "Status" to status,
        "Temperature" to (temperature?.let { "${it / 10f} °C" } ?: "Unavailable"),
        "Voltage" to if (voltage > 0) "${voltage / 1000f} V" else "Unavailable"
    ))
}

@Composable
private fun InformationCard(rows: List<Pair<String, String>>) {
    OriginCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        insidePadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp)
    ) {
        rows.forEachIndexed { index, row ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(row.first, color = OriginTextSecondary, fontSize = 14.sp)
                Spacer(Modifier.width(24.dp))
                Text(
                    row.second,
                    color = OriginTextPrimary,
                    modifier = Modifier.weight(1f, fill = false),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (index < rows.lastIndex) Box(Modifier.fillMaxWidth().height(0.75.dp).background(OriginDivider))
        }
    }
}

@Composable
private fun ModulesScreen(listState: LazyListState, onOpenScope: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(query) {
        if (query.isBlank()) appScopes else appScopes.filter {
            it.title.contains(query, true) || it.summary.contains(query, true) || it.packageName.contains(query, true) ||
                tr(it.title).contains(query, true) || tr(it.summary).contains(query, true)
        }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(top = 28.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SectionTitle("Modules", "Select an application to configure") }
        item { ModuleSearchField(query, onQueryChange = { query = it }) }
        if (filtered.isNotEmpty()) {
            item {
                SettingsGroup(rows = filtered.map { scope -> @Composable { ModuleRow(scope) { onOpenScope(scope.id) } } })
            }
        }
        if (filtered.isEmpty()) {
            item {
                Text("Nothing found", modifier = Modifier.fillMaxWidth().padding(40.dp), color = OriginTextSecondary, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun ModuleSearchField(query: String, onQueryChange: (String) -> Unit) {
    val shape = RoundedCornerShape(23.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(46.dp)
            .clip(shape)
            .background(OriginCardBg, shape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Search, null, Modifier.size(19.dp), tint = OriginTextSecondary)
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f),
            textStyle = TextStyle(color = OriginTextPrimary, fontSize = 15.sp),
            singleLine = true,
            cursorBrush = SolidColor(OriginAccent),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text("Search modules", color = OriginTextTertiary, fontSize = 15.sp)
                    field()
                }
            }
        )
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(OriginFillGray)
                    .clickable { onQueryChange("") },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Close, "Clear", Modifier.size(14.dp), tint = OriginTextSecondary)
            }
        }
    }
}

@Composable
private fun ModuleRow(scope: AppScope, onClick: () -> Unit) {
    val icon = applicationIcon(scope.packageName)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            DrawableImage(icon, scope.title, Modifier.size(42.dp).clip(RoundedCornerShape(11.dp)))
        } else {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(11.dp)).background(OriginFillGray), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Apps, scope.title, Modifier.size(22.dp), tint = OriginTextSecondary)
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(scope.title, color = OriginTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(scope.summary, color = OriginTextSecondary, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Default.KeyboardArrowRight, null, Modifier.size(22.dp), tint = OriginTextTertiary)
    }
}

@Composable
private fun SettingsScreen(state: UiState, listState: LazyListState, model: MainViewModel) {
    val context = LocalContext.current
    val version = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "1.0.0"
    }
    val themes = listOf("Auto", "Dark", "Light")
    var showDebug by remember { mutableStateOf(false) }
    var showSupport by remember { mutableStateOf(false) }
    top.yukonga.miuix.kmp.overlay.OverlayDialog(
        show = showDebug,
        title = tr("Debug menu"),
        summary = tr("Welcome screen version") + ": " + (Onboarding.storedVersion(context) ?: "—"),
        onDismissRequest = { showDebug = false }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OriginButton(
                text = "Restart first-time setup",
                onClick = {
                    showDebug = false
                    Onboarding.restart(context)
                },
                modifier = Modifier.fillMaxWidth()
            )
            OriginButton(text = "Close", onClick = { showDebug = false }, modifier = Modifier.fillMaxWidth(), primary = false)
        }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(top = 28.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SectionTitle("Settings", "Appearance and application information") }
        item {
            SettingsGroup(
                title = "Appearance",
                rows = listOf(
                    { ThemeSegmentRow(state.appThemeMode, themes, model::setAppThemeMode) },
                    { Toggle("System colors", "Use Android Monet colors throughout the application", state.monetColors, model::setMonetColors) },
                    { ValueSlider("Interface scale", state.uiScale, 80f..125f, "%", model::setUiScale) },
                    { Toggle("Liquid Glass navigation", "Refraction and transparency for the navigation panel", state.liquidGlassBar, model::setLiquidGlassBar) },
                    { Toggle("Show the old icon pack menu in home screen tweaks", "The classic icon pack picker under BBK Launcher", state.legacyIconPackMenu, model::setLegacyIconPackMenu) }
                )
            )
        }
        item {
            SettingsGroup(
                title = "About",
                rows = buildList {
                    add {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Version", color = OriginTextPrimary, modifier = Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Text(version, color = OriginTextSecondary, fontSize = 14.sp)
                        }
                    }
                    add {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_URL))) }
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("GitHub repository", color = OriginTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                Spacer(Modifier.height(2.dp))
                                Text("github.com/lesonata/OriginCeiler-Island", color = OriginTextSecondary, fontSize = 12.5.sp)
                            }
                            Icon(Icons.Default.KeyboardArrowRight, null, Modifier.size(22.dp), tint = OriginTextTertiary)
                        }
                    }
                    add {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { showSupport = !showSupport }
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Support development", color = OriginTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                Spacer(Modifier.height(2.dp))
                                Text("WeChat QR code and QQ contact", color = OriginTextSecondary, fontSize = 12.5.sp)
                            }
                            Icon(
                                Icons.Default.KeyboardArrowRight, null,
                                Modifier.size(22.dp).rotate(if (showSupport) 90f else 0f),
                                tint = OriginTextTertiary
                            )
                        }
                    }
                    if (showSupport) add { SupportPanel() }
                    add {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { showDebug = true }
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Debug menu", color = OriginTextPrimary, modifier = Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Icon(Icons.Default.KeyboardArrowRight, null, Modifier.size(22.dp), tint = OriginTextTertiary)
                        }
                    }
                }
            )
        }
    }
}

@Composable
internal fun SupportPanel(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    Column(
        modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(R.drawable.donate_wechat),
            contentDescription = "WeChat donation QR code",
            modifier = Modifier.width(196.dp).clip(RoundedCornerShape(16.dp)),
            contentScale = ContentScale.FillWidth
        )
        Spacer(Modifier.height(10.dp))
        Text("Scan with WeChat. Thank you", color = OriginTextSecondary, fontSize = 12.5.sp)
        Spacer(Modifier.height(16.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(OriginFillGray)
                .clickable {
                    runCatching {
                        val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("QQ", "1448339369"))
                    }
                    copied = true
                }
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("QQ 1448339369", color = OriginTextPrimary, modifier = Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(if (copied) "Copied" else "Copy", color = OriginAccent, fontSize = 13.sp)
        }
    }
}

@Composable
internal fun ThemeSegmentRow(selected: Int, names: List<String>, onSelect: (Int) -> Unit, title: String = "Theme") {
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
        Text(title, color = OriginTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(10.dp))
        val shape = RoundedCornerShape(12.dp)
        Row(
            Modifier.fillMaxWidth().clip(shape).background(OriginFillGray, shape).padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            names.forEachIndexed { index, name ->
                val active = selected == index
                Box(
                    Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) OriginCardBg else Color.Transparent)
                        .clickable { onSelect(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        name,
                        color = if (active) OriginAccent else OriginTextSecondary,
                        fontSize = 14.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun applicationIcon(packageName: String): Drawable? {
    val packageManager = LocalContext.current.packageManager
    return remember(packageManager, packageName) {
        runCatching { packageManager.getApplicationIcon(packageName) }.getOrNull()
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String? = null) {
    Column(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = OriginTextPrimary, textAlign = TextAlign.Center)
        if (subtitle != null) {
            Spacer(Modifier.height(6.dp))
            Text(subtitle, fontSize = 14.sp, color = OriginTextSecondary, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ScopeScreen(scope: AppScope, state: UiState, model: MainViewModel, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Box(
            modifier = Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                Icon(Icons.Default.ArrowBack, "Back", tint = OriginTextPrimary)
            }
            Text(
                scope.title,
                color = OriginTextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 56.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(
                onClick = { model.restartScope(scope.packageName, scope.title) },
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                Icon(Icons.Default.Refresh, "Restart ${scope.title}", tint = OriginAccent)
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    scope.summary,
                    color = OriginTextSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp)
                )
            }
            if (scope.id == "island") {
                item {
                    SettingsGroup("Origin Island", rows = buildList {
                        add { Toggle("Live Updates", "Use Vivo's native OriginIsland pipeline", state.liveUpdatesInOriginIsland, model::setLiveUpdatesInOriginIsland) }
                        add { Toggle("All progress notifications", "Convert progress notifications to Vivo SuperX", state.allProgressInOriginIsland, model::setAllProgressInOriginIsland) }
                        add { Toggle("Flashlight controls", "Brightness control in an expanded island", state.flashlightInOriginIsland, model::setFlashlightInOriginIsland) }
                        add { Toggle("Calls", "Show current calls in the island with the call's own buttons", state.callsInOriginIsland, model::setCallsInOriginIsland) }
                        add { Toggle("One-time codes", "Show verification codes in the island with a copy button", state.otpInOriginIsland, model::setOtpInOriginIsland) }
                        add { Toggle("Messages", "Chat and message notifications slide into the island for a few seconds, tap to open", state.messagesInOriginIsland, model::setMessagesInOriginIsland) }
                        if (state.messagesInOriginIsland) {
                            add { Toggle("Hide system banners", "The message is already on the island, so the heads-up banner stays away. Off brings the stock banner back.", state.hideMessageBanners, model::setHideMessageBanners) }
                        }
                    })
                }
                if (state.messagesInOriginIsland) {
                    item {
                        MessageIslandColorSection(state, model)
                    }
                }
            }
        }
    }
}
