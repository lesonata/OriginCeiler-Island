package dev.unvoid.originceiler

import android.content.ContentResolver
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.HsvHueSlider
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 消息上岛背景色与字体颜色的编解码、对比度自适应计算及配置面板 UI。
 * 约定：`0` 表示「自适应默认」，非 `0` 表示用户指定的 ARGB 颜色值。
 */
object MessageIslandColors {
    const val AUTO = 0
    private const val MIN_BG_ALPHA = 0x33 // 20% 最低不透明度，防止背景完全透明看不见

    data class ColorPreset(val color: Int, val label: String)

    data class ResolvedColors(
        val cardBgColor: Int,
        /** 收起态胶囊背景色；0 表示保持系统默认胶囊黑色底。 */
        val capsuleBgColor: Int,
        val primaryTextColor: Int,
        val bodyTextColor: Int,
        val subtitleTextColor: Int,
        /** 收起态胶囊文字与消息图标颜色；0 表示保持系统默认白色。 */
        val capsuleTextColor: Int
    )

    val BG_PRESETS: List<ColorPreset> = listOf(
        ColorPreset(AUTO, "自适应"),
        ColorPreset(0xF0000000.toInt(), "纯黑"),
        ColorPreset(0xEB1E222B.toInt(), "深灰"),
        ColorPreset(0xF2FFFFFF.toInt(), "纯白"),
        ColorPreset(0xEBF1F5F9.toInt(), "柔雾白"),
        ColorPreset(0xEB0F2942.toInt(), "深海蓝"),
        ColorPreset(0xEB1D4ED8.toInt(), "海洋蓝"),
        ColorPreset(0xEB0E7490.toInt(), "青碧"),
        ColorPreset(0xEB065F46.toInt(), "松石绿"),
        ColorPreset(0xEB3B1D6E.toInt(), "暗夜紫"),
        ColorPreset(0xEB881337.toInt(), "玫瑰红"),
        ColorPreset(0xEB78350F.toInt(), "琥珀棕"),
    )

    val TEXT_PRESETS: List<ColorPreset> = listOf(
        ColorPreset(AUTO, "自适应"),
        ColorPreset(0xFFFFFFFF.toInt(), "纯白"),
        ColorPreset(0xFF141414.toInt(), "炭黑"),
        ColorPreset(0xFFE2E8F0.toInt(), "银灰"),
        ColorPreset(0xFF60A5FA.toInt(), "天蓝"),
        ColorPreset(0xFF22D3EE.toInt(), "青色"),
        ColorPreset(0xFF34D399.toInt(), "薄荷绿"),
        ColorPreset(0xFFFBBF24.toInt(), "琥珀黄"),
        ColorPreset(0xFFFB923C.toInt(), "珊瑚橙"),
        ColorPreset(0xFFF472B6.toInt(), "樱花粉"),
        ColorPreset(0xFFC084FC.toInt(), "浅紫"),
        ColorPreset(0xFFF87171.toInt(), "绯红"),
    )

    /** 编码为无符号十进制字符串，避免负号在 `settings put global` 中被误判为命令行参数。 */
    fun encodeSetting(color: Int): String {
        if (color == AUTO) return "0"
        val normalized = ensureMinAlpha(color, MIN_BG_ALPHA)
        return (normalized.toLong() and 0xFFFFFFFFL).toString()
    }

    fun decodeSetting(raw: String?): Int {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty() || text == "0" || text.equals("null", ignoreCase = true)) return AUTO
        if (text.startsWith("#")) {
            return parseHexColor(text) ?: AUTO
        }
        val parsed = text.toLongOrNull()?.toInt() ?: return AUTO
        return if (parsed == AUTO) AUTO else ensureMinAlpha(parsed, MIN_BG_ALPHA)
    }

    fun parseHexColor(input: String): Int? {
        val hex = input.trim().removePrefix("#")
        return when (hex.length) {
            6 -> hex.toLongOrNull(16)?.let { (0xFF000000L or it).toInt() }
            8 -> hex.toLongOrNull(16)?.toInt()?.let { if (it == 0) null else ensureMinAlpha(it, MIN_BG_ALPHA) }
            else -> null
        }
    }

    fun formatHex(color: Int, includeAlpha: Boolean): String {
        val unsigned = color.toLong() and 0xFFFFFFFFL
        return if (includeAlpha) {
            "#%08X".format(unsigned)
        } else {
            "#%06X".format(unsigned and 0xFFFFFFL)
        }
    }

    fun ensureMinAlpha(color: Int, minAlpha: Int = MIN_BG_ALPHA): Int {
        val alpha = (color ushr 24) and 0xFF
        val safeAlpha = if (alpha < minAlpha) minAlpha else alpha
        return (safeAlpha shl 24) or (color and 0x00FFFFFF)
    }

    fun readBgColor(resolver: ContentResolver): Int =
        runCatching { decodeSetting(Settings.Global.getString(resolver, OriginIslandLiveUpdatesHook.SETTING_MSG_BG_COLOR)) }
            .getOrDefault(AUTO)

    fun readTextColor(resolver: ContentResolver): Int =
        runCatching { decodeSetting(Settings.Global.getString(resolver, OriginIslandLiveUpdatesHook.SETTING_MSG_TEXT_COLOR)) }
            .getOrDefault(AUTO)

    /** 计算颜色相对亮度（0..1）；对半透明色按黑色底做合成估算以保证在状态栏区域可读。 */
    fun luminanceOf(color: Int): Float {
        val a = ((color ushr 24) and 0xFF) / 255f
        val r = (((color ushr 16) and 0xFF) / 255f) * a
        val g = (((color ushr 8) and 0xFF) / 255f) * a
        val b = ((color and 0xFF) / 255f) * a
        return 0.299f * r + 0.587f * g + 0.114f * b
    }

    fun isLightColor(color: Int): Boolean = luminanceOf(color) > 0.52f

    fun multiplyAlpha(color: Int, factor: Float): Int {
        val baseAlpha = ((color ushr 24) and 0xFF).let { if (it == 0) 255 else it }
        val nextAlpha = (baseAlpha * factor.coerceIn(0f, 1f)).roundToInt().coerceIn(0, 255)
        return (nextAlpha shl 24) or (color and 0x00FFFFFF)
    }

    /**
     * 综合「页面采样背景色 + 用户自定义背景色 + 用户自定义字体色」给出收起态胶囊与展开态卡片的最终颜色。
     */
    fun resolve(sampledBg: Int, customBg: Int, customText: Int): ResolvedColors {
        val cardBg = if (customBg != AUTO) {
            ensureMinAlpha(customBg, MIN_BG_ALPHA)
        } else {
            (sampledBg and 0x00FFFFFF) or 0xCC000000.toInt()
        }
        val referenceForAutoText = if (customBg != AUTO) cardBg else sampledBg
        val lightBg = isLightColor(referenceForAutoText)

        val primaryText = if (customText != AUTO) {
            ensureMinAlpha(customText, 0xCC)
        } else {
            if (lightBg) 0xE6000000.toInt() else 0xFFFFFFFF.toInt()
        }

        val bodyText = if (customText != AUTO) {
            multiplyAlpha(primaryText, 0.88f)
        } else {
            if (lightBg) 0xB3000000.toInt() else 0xCCFFFFFF.toInt()
        }

        val subtitleText = if (customText != AUTO) {
            multiplyAlpha(primaryText, 0.66f)
        } else {
            if (lightBg) 0x8A000000.toInt() else 0x99FFFFFF.toInt()
        }

        val capsuleBg = if (customBg != AUTO) cardBg else AUTO
        val capsuleText = when {
            customText != AUTO -> primaryText
            customBg != AUTO -> primaryText
            else -> AUTO
        }

        return ResolvedColors(
            cardBgColor = cardBg,
            capsuleBgColor = capsuleBg,
            primaryTextColor = primaryText,
            bodyTextColor = bodyText,
            subtitleTextColor = subtitleText,
            capsuleTextColor = capsuleText
        )
    }

    /** 纯 Kotlin RGB <-> HSV 转换，方便单元测试在无 Android 运行时下验证。 */
    fun argbToHsv(color: Int): FloatArray {
        val r = ((color ushr 16) and 0xFF) / 255f
        val g = ((color ushr 8) and 0xFF) / 255f
        val b = (color and 0xFF) / 255f
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC
        var h = when {
            delta == 0f -> 0f
            maxC == r -> 60f * (((g - b) / delta) % 6f)
            maxC == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        if (h < 0f) h += 360f
        val s = if (maxC == 0f) 0f else delta / maxC
        return floatArrayOf(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), maxC.coerceIn(0f, 1f))
    }

    fun hsvToArgb(alpha: Int, hue: Float, saturation: Float, value: Float): Int {
        val h = ((hue % 360f) + 360f) % 360f
        val s = saturation.coerceIn(0f, 1f)
        val v = value.coerceIn(0f, 1f)
        val c = v * s
        val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
        val m = v - c
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val aByte = alpha.coerceIn(0, 255)
        val rByte = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val gByte = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val bByte = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
        return (aByte shl 24) or (rByte shl 16) or (gByte shl 8) or bByte
    }
}

@Composable
internal fun MessageIslandColorSection(state: UiState, model: MainViewModel) {
    val previewResolved = remember(state.messageIslandBgColor, state.messageIslandTextColor) {
        MessageIslandColors.resolve(
            sampledBg = 0xCC1A1D24.toInt(),
            customBg = state.messageIslandBgColor,
            customText = state.messageIslandTextColor
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GroupHeader("Message island appearance")

        // 1. 双态实时预览卡片（收起态胶囊 + 展开态消息卡片）
        OriginCard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            insidePadding = PaddingValues(16.dp)
        ) {
            Text(
                text = "Live preview",
                color = OriginTextSecondary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(OriginFillGray.copy(alpha = 0.55f))
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 收起态胶囊预览
                    val capsuleBg = if (previewResolved.capsuleBgColor != MessageIslandColors.AUTO) {
                        Color(previewResolved.capsuleBgColor)
                    } else {
                        Color(0xFF0A0A0A)
                    }
                    val capsuleFg = if (previewResolved.capsuleTextColor != MessageIslandColors.AUTO) {
                        Color(previewResolved.capsuleTextColor)
                    } else {
                        Color.White
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(capsuleBg)
                            .border(0.75.dp, OriginDivider, RoundedCornerShape(50))
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChatBubble,
                            contentDescription = null,
                            tint = capsuleFg,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        androidx.compose.material3.Text(
                            text = "今晚一起吃饭吗？有空回我一下",
                            color = capsuleFg,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // 展开态消息卡片预览
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color(previewResolved.cardBgColor))
                            .border(0.75.dp, OriginDivider, RoundedCornerShape(24.dp))
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF07C160)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ChatBubble,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            androidx.compose.material3.Text(
                                text = "微信",
                                color = Color(previewResolved.subtitleTextColor),
                                fontSize = 11.5.sp,
                                maxLines = 1
                            )
                            androidx.compose.material3.Text(
                                text = "好友消息",
                                color = Color(previewResolved.primaryTextColor),
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            androidx.compose.material3.Text(
                                text = "今晚一起吃饭吗？有空回我一下",
                                color = Color(previewResolved.bodyTextColor),
                                fontSize = 13.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 2. 背景颜色选择（预设 + 自定义调色 + 透明度）
        IslandColorPickerCard(
            title = "Message background color",
            subtitle = "Applies to both the collapsed message capsule and expanded message card",
            selectedColor = state.messageIslandBgColor,
            presets = MessageIslandColors.BG_PRESETS,
            allowAlpha = true,
            defaultCustomSeed = 0xEB1D4ED8.toInt(),
            onColorSelected = model::setMessageIslandBgColor
        )

        // 3. 字体颜色选择（预设 + 自定义调色）
        IslandColorPickerCard(
            title = "Message font color",
            subtitle = "Text and capsule icon color for incoming message notifications",
            selectedColor = state.messageIslandTextColor,
            presets = MessageIslandColors.TEXT_PRESETS,
            allowAlpha = false,
            defaultCustomSeed = 0xFFFFFFFF.toInt(),
            onColorSelected = model::setMessageIslandTextColor
        )

        if (state.messageIslandBgColor != MessageIslandColors.AUTO ||
            state.messageIslandTextColor != MessageIslandColors.AUTO
        ) {
            SettingsGroup(
                rows = listOf {
                    GroupActionRow(
                        text = "Reset message colors",
                        onClick = model::resetMessageIslandColors
                    )
                }
            )
        }
    }
}

@Composable
private fun IslandColorPickerCard(
    title: String,
    subtitle: String,
    selectedColor: Int,
    presets: List<MessageIslandColors.ColorPreset>,
    allowAlpha: Boolean,
    defaultCustomSeed: Int,
    onColorSelected: (Int) -> Unit
) {
    val view = LocalView.current
    var showCustom by remember { mutableStateOf(false) }

    val seedColor = if (selectedColor != MessageIslandColors.AUTO) selectedColor else defaultCustomSeed
    val initialHsv = remember(seedColor) { MessageIslandColors.argbToHsv(seedColor) }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1]) }
    var brightness by remember { mutableFloatStateOf(initialHsv[2]) }
    var alphaPercent by remember {
        mutableFloatStateOf(
            if (allowAlpha) (((seedColor ushr 24) and 0xFF) * 100f / 255f).coerceIn(20f, 100f) else 100f
        )
    }
    var hexInput by remember(selectedColor) {
        mutableStateOf(
            if (selectedColor == MessageIslandColors.AUTO) ""
            else MessageIslandColors.formatHex(selectedColor, allowAlpha)
        )
    }

    LaunchedEffect(selectedColor) {
        if (selectedColor != MessageIslandColors.AUTO) {
            val hsv = MessageIslandColors.argbToHsv(selectedColor)
            hue = hsv[0]
            saturation = hsv[1]
            brightness = hsv[2]
            if (allowAlpha) {
                alphaPercent = (((selectedColor ushr 24) and 0xFF) * 100f / 255f).coerceIn(20f, 100f)
            }
            hexInput = MessageIslandColors.formatHex(selectedColor, allowAlpha)
        }
    }

    fun emitHsvChange(newH: Float = hue, newS: Float = saturation, newV: Float = brightness, newAlphaPct: Float = alphaPercent) {
        val alphaByte = if (allowAlpha) ((newAlphaPct.coerceIn(20f, 100f) / 100f) * 255f).roundToInt() else 255
        val argb = MessageIslandColors.hsvToArgb(alphaByte, newH, newS, newV)
        hexInput = MessageIslandColors.formatHex(argb, allowAlpha)
        onColorSelected(argb)
    }

    OriginCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        insidePadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = OriginTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = OriginTextSecondary, fontSize = 12.5.sp)
            }
            Spacer(Modifier.width(10.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (showCustom) OriginAccentContainer else OriginFillGray)
                    .clickable {
                        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                        showCustom = !showCustom
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    tint = if (showCustom) OriginAccent else OriginTextSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Custom",
                    color = if (showCustom) OriginAccent else OriginTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(presets) { preset ->
                val isSelected = selectedColor == preset.color
                val isAuto = preset.color == MessageIslandColors.AUTO
                val swatchColor = if (isAuto) OriginCardBg else Color(preset.color)
                val checkTint = if (!isAuto && MessageIslandColors.isLightColor(preset.color)) Color.Black else Color.White

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable {
                        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                        onColorSelected(preset.color)
                    }
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(
                                BorderStroke(
                                    if (isSelected) 2.5.dp else 1.dp,
                                    if (isSelected) OriginAccent else OriginDivider
                                ),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = preset.label,
                                tint = if (isAuto) OriginAccent else checkTint,
                                modifier = Modifier.size(18.dp)
                            )
                        } else if (isAuto) {
                            androidx.compose.material3.Text(
                                text = "A",
                                color = OriginAccent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    androidx.compose.material3.Text(
                        text = preset.label,
                        color = if (isSelected) OriginAccent else OriginTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        AnimatedVisibility(visible = showCustom) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Box(Modifier.fillMaxWidth().height(0.75.dp).background(OriginDivider))
                Spacer(Modifier.height(14.dp))

                // Hex 颜色输入行
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(if (selectedColor == MessageIslandColors.AUTO) Color(seedColor) else Color(selectedColor))
                            .border(1.dp, OriginDivider, CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(OriginFillGray)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        BasicTextField(
                            value = hexInput,
                            onValueChange = { raw ->
                                val cleaned = raw.uppercase().filter { it in "0123456789ABCDEF#" }.take(9)
                                hexInput = cleaned
                                val normalized = if (cleaned.startsWith("#")) cleaned else "#$cleaned"
                                MessageIslandColors.parseHexColor(normalized)?.let { parsed ->
                                    val finalColor = if (allowAlpha) parsed else (0xFF000000.toInt() or (parsed and 0x00FFFFFF))
                                    onColorSelected(finalColor)
                                }
                            },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = OriginTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(OriginAccent),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (hexInput.isEmpty()) {
                                        androidx.compose.material3.Text(
                                            text = if (allowAlpha) "#E61D4ED8 / #1D4ED8" else "#FFFFFF",
                                            color = OriginTextTertiary,
                                            fontSize = 13.5.sp
                                        )
                                    }
                                    inner()
                                }
                            }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text("Hue", color = OriginTextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                HsvHueSlider(
                    currentHue = hue.coerceIn(0f, 360f),
                    onHueChanged = { normalizedHue ->
                        val nextHue = (normalizedHue * 360f).coerceIn(0f, 360f)
                        hue = nextHue
                        if (saturation < 0.05f) saturation = 0.75f
                        if (brightness < 0.08f) brightness = 0.85f
                        emitHsvChange(newH = nextHue)
                    }
                )

                Spacer(Modifier.height(12.dp))
                InlinePercentSlider(
                    label = "Colour saturation",
                    percent = saturation * 100f,
                    range = 0f..100f,
                    onChange = { pct ->
                        saturation = (pct / 100f).coerceIn(0f, 1f)
                        emitHsvChange(newS = saturation)
                    }
                )

                Spacer(Modifier.height(6.dp))
                InlinePercentSlider(
                    label = "Brightness",
                    percent = brightness * 100f,
                    range = 0f..100f,
                    onChange = { pct ->
                        brightness = (pct / 100f).coerceIn(0f, 1f)
                        emitHsvChange(newV = brightness)
                    }
                )

                if (allowAlpha) {
                    Spacer(Modifier.height(6.dp))
                    InlinePercentSlider(
                        label = "Opacity",
                        percent = alphaPercent,
                        range = 20f..100f,
                        onChange = { pct ->
                            alphaPercent = pct.coerceIn(20f, 100f)
                            emitHsvChange(newAlphaPct = alphaPercent)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun InlinePercentSlider(
    label: String,
    percent: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = OriginTextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            androidx.compose.material3.Text(
                "${percent.roundToInt()}%",
                color = OriginAccent,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        OriginSlider(
            value = percent,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
