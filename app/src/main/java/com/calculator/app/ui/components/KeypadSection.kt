package com.calculator.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calculator.app.ui.CalculatorAction
import com.calculator.app.ui.theme.CalculatorColors
import com.calculator.app.ui.theme.LocalCalculatorColors
import com.calculator.app.ui.theme.dropdownColors
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private fun trigLabel(base: String, isInvMode: Boolean, isHypMode: Boolean): String = buildString {
    append(base)
    if (isHypMode) append("h")
    if (isInvMode) append("⁻¹")
}

private fun trigFontSize(isInvMode: Boolean, isHypMode: Boolean, normalSp: Float, oneModSp: Float, bothModSp: Float) = when {
    isInvMode && isHypMode -> bothModSp.sp
    isInvMode || isHypMode -> oneModSp.sp
    else -> normalSp.sp
}

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

private data class KeyFrame(
    val x: Dp,
    val y: Dp,
    val width: Dp,
    val height: Dp,
    val cornerRadius: Dp
)

@Composable
private fun MorphingKeyButton(
    stdFrame: KeyFrame,
    sciFrame: KeyFrame,
    progressState: State<Float>,
    backgroundColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    text: String? = null,
    icon: ImageVector? = null,
    stdFontSp: Float = 0f,
    sciFontSp: Float = 0f,
    stdIconDp: Float = 0f,
    sciIconDp: Float = 0f,
    fontWeight: FontWeight = FontWeight.SemiBold
) {
    val density = LocalDensity.current
    val baseFontSp = remember(stdFontSp, sciFontSp) { maxOf(stdFontSp, sciFontSp, 1f) }
    val baseIconDp = remember(stdIconDp, sciIconDp) { maxOf(stdIconDp, sciIconDp, 1f) }

    val stdXPx = with(density) { stdFrame.x.toPx() }
    val stdYPx = with(density) { stdFrame.y.toPx() }
    val stdWPx = with(density) { stdFrame.width.toPx() }
    val stdHPx = with(density) { stdFrame.height.toPx() }
    val stdRPx = with(density) { stdFrame.cornerRadius.toPx() }

    val sciXPx = with(density) { sciFrame.x.toPx() }
    val sciYPx = with(density) { sciFrame.y.toPx() }
    val sciWPx = with(density) { sciFrame.width.toPx() }
    val sciHPx = with(density) { sciFrame.height.toPx() }
    val sciRPx = with(density) { sciFrame.cornerRadius.toPx() }

    val morphShape = remember(stdRPx, sciRPx, progressState) {
        object : Shape {
            override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
                val p = progressState.value.coerceIn(0f, 1f)
                val maxR = minOf(size.width, size.height) * 0.5f
                val r = lerpFloat(stdRPx, sciRPx, p).coerceIn(0f, maxR)
                return Outline.Rounded(
                    RoundRect(
                        left = 0f,
                        top = 0f,
                        right = size.width,
                        bottom = size.height,
                        cornerRadius = CornerRadius(r, r)
                    )
                )
            }
        }
    }

    val contentScaleProvider = remember(icon, stdFontSp, sciFontSp, stdIconDp, sciIconDp, baseFontSp, baseIconDp, progressState) {
        {
            val p = progressState.value.coerceIn(0f, 1f)
            if (icon != null) {
                lerpFloat(stdIconDp, sciIconDp, p) / baseIconDp
            } else {
                lerpFloat(stdFontSp, sciFontSp, p) / baseFontSp
            }
        }
    }

    CalculatorButton(
        modifier = Modifier
            .offset {
                val p = progressState.value.coerceIn(0f, 1f)
                IntOffset(
                    x = lerpFloat(stdXPx, sciXPx, p).roundToInt(),
                    y = lerpFloat(stdYPx, sciYPx, p).roundToInt()
                )
            }
            .layout { measurable, _ ->
                val p = progressState.value.coerceIn(0f, 1f)
                val w = lerpFloat(stdWPx, sciWPx, p).roundToInt().coerceAtLeast(1)
                val h = lerpFloat(stdHPx, sciHPx, p).roundToInt().coerceAtLeast(1)
                val placeable = measurable.measure(Constraints.fixed(w, h))
                layout(w, h) {
                    placeable.place(0, 0)
                }
            },
        text = text,
        icon = icon,
        iconSize = if (icon != null) baseIconDp.dp else 24.dp,
        backgroundColor = backgroundColor,
        contentColor = contentColor,
        fontSize = if (text != null) baseFontSp.sp else 24.sp,
        fontWeight = fontWeight,
        shape = morphShape,
        contentScaleProvider = contentScaleProvider,
        onClick = onClick
    )
}

@Composable
private fun ZoomingKeyButton(
    frame: KeyFrame,
    appearProgressState: State<Float>,
    enabled: Boolean,
    backgroundColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    text: String? = null,
    icon: ImageVector? = null,
    fontSizeSp: Float = 16f,
    iconSizeDp: Float = 20f,
    fontWeight: FontWeight = FontWeight.SemiBold
) {
    CalculatorButton(
        modifier = Modifier
            .offset(x = frame.x, y = frame.y)
            .size(width = frame.width, height = frame.height)
            .graphicsLayer {
                val clamped = appearProgressState.value.coerceIn(0f, 1f)
                val zoomScale = lerpFloat(0.76f, 1f, clamped)
                scaleX = zoomScale
                scaleY = zoomScale
                alpha = clamped
            },
        text = text,
        icon = icon,
        iconSize = iconSizeDp.dp,
        backgroundColor = backgroundColor,
        contentColor = contentColor,
        fontSize = fontSizeSp.sp,
        fontWeight = fontWeight,
        shapeCornerRadius = frame.cornerRadius,
        enabled = enabled,
        onClick = onClick
    )
}

@Composable
private fun TrigonometryDropdownButton(
    frame: KeyFrame,
    appearProgressState: State<Float>,
    enabled: Boolean,
    isInvMode: Boolean,
    isHypMode: Boolean,
    compactLabel: Boolean,
    useCapsuleStyle: Boolean,
    colors: CalculatorColors,
    onAction: (CalculatorAction) -> Unit,
    fontScale: Float = 1f,
    externalExpanded: Boolean? = null,
    onExternalToggle: (() -> Unit)? = null
) {
    var localExpanded by remember { mutableStateOf(false) }
    val isExpanded = externalExpanded ?: localExpanded
    val chevronRotationState = animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "trigChevronRotation"
    )

    LaunchedEffect(enabled) {
        if (!enabled && localExpanded) {
            localExpanded = false
        }
    }

    val isAccent = isExpanded || isHypMode
    val bgColor = if (isAccent) colors.operatorKeyBg else colors.functionKeyBg
    val fgColor = if (isAccent) colors.operatorKeyText else colors.functionKeyText

    Box(
        modifier = Modifier
            .offset(x = frame.x, y = frame.y)
            .size(width = frame.width, height = frame.height)
            .graphicsLayer {
                val clamped = appearProgressState.value.coerceIn(0f, 1f)
                val zoomScale = lerpFloat(0.76f, 1f, clamped)
                scaleX = zoomScale
                scaleY = zoomScale
                alpha = clamped
            }
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(frame.cornerRadius))
                .then(
                    if (enabled) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true)
                        ) {
                            if (onExternalToggle != null) {
                                onExternalToggle()
                            } else {
                                localExpanded = !localExpanded
                            }
                        }
                    } else {
                        Modifier
                    }
                ),
            color = bgColor,
            shape = RoundedCornerShape(frame.cornerRadius),
            border = if (isAccent) BorderStroke(1.dp, colors.operatorKeyText.copy(alpha = 0.55f)) else null
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = ((if (compactLabel) 6f else 10f) * fontScale).dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                // Crisp right-triangle icon (standard Trigonometry symbol)
                Canvas(
                    modifier = Modifier.size(((if (compactLabel) 13f else 15f) * fontScale).dp)
                ) {
                    val path = Path().apply {
                        moveTo(size.width * 0.12f, size.height * 0.88f)
                        lineTo(size.width * 0.88f, size.height * 0.88f)
                        lineTo(size.width * 0.12f, size.height * 0.12f)
                        close()
                    }
                    drawPath(
                        path = path,
                        color = fgColor,
                        style = Stroke(
                            width = size.width * 0.14f,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                Spacer(modifier = Modifier.width(((if (compactLabel) 5f else 7f) * fontScale).dp))

                Text(
                    text = if (compactLabel) "Trig" else "Trigonometry",
                    color = fgColor,
                    fontSize = ((if (compactLabel) 13f else 14f) * fontScale).sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.width((3f * fontScale).dp))

                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Open Trigonometry Menu",
                    tint = fgColor,
                    modifier = Modifier
                        .size(((if (compactLabel) 16f else 18f) * fontScale).dp)
                        .graphicsLayer { rotationZ = chevronRotationState.value }
                )
            }
        }

        if (externalExpanded == null && (enabled || localExpanded)) {
            val dropdownColors = colors.dropdownColors()
            val menuShapeCorner = if (useCapsuleStyle) 22.dp else 16.dp
            val menuBtnCorner = if (useCapsuleStyle) 21.dp else 10.dp

            DropdownMenu(
                expanded = localExpanded,
                onDismissRequest = { localExpanded = false },
                offset = DpOffset(0.dp, 8.dp),
                shape = RoundedCornerShape(menuShapeCorner),
                containerColor = dropdownColors.containerBg,
                tonalElevation = 0.dp,
                shadowElevation = 16.dp,
                border = BorderStroke(1.dp, dropdownColors.borderColor),
                modifier = Modifier.width(272.dp)
            ) {
                TrigonometryGridContent(
                    isInvMode = isInvMode,
                    isHypMode = isHypMode,
                    menuBtnCorner = menuBtnCorner,
                    buttonHeight = 42.dp,
                    fontScale = 1f,
                    colors = colors,
                    onAction = onAction,
                    onCloseMenu = { localExpanded = false }
                )
            }
        }
    }
}

@Composable
private fun TrigonometryGridContent(
    isInvMode: Boolean,
    isHypMode: Boolean,
    menuBtnCorner: Dp,
    buttonHeight: Dp,
    fontScale: Float,
    colors: CalculatorColors,
    onAction: (CalculatorAction) -> Unit,
    onCloseMenu: () -> Unit
) {
    val dropdownColors = colors.dropdownColors()
    // 2 rows x 4 columns:
    // Row 1: [2nd], [sin], [cos], [tan]
    // Row 2: [hyp], [csc], [sec], [cot]
    val menuTrigFont = (trigFontSize(isInvMode, isHypMode, normalSp = 14.5f, oneModSp = 12.5f, bothModSp = 11f).value * fontScale).sp
    val padH = (10f * fontScale).dp
    val padV = (6f * fontScale).dp
    val gap = (6f * fontScale).dp
    Column(
        modifier = Modifier.padding(horizontal = padH, vertical = padV),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        // Row 1: [2nd], [sin], [cos], [tan]
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            CalculatorButton(
                modifier = Modifier.weight(1f).height(buttonHeight),
                text = "2nd",
                backgroundColor = if (isInvMode) colors.equalsKeyBg else dropdownColors.itemBg,
                contentColor = if (isInvMode) colors.equalsKeyText else colors.textPrimary,
                fontSize = (13.5f * fontScale).sp,
                fontWeight = FontWeight.Bold,
                shapeCornerRadius = menuBtnCorner,
                onClick = { onAction(CalculatorAction.ToggleInvMode) }
            )
            listOf("sin", "cos", "tan").forEach { base ->
                val label = trigLabel(base, isInvMode, isHypMode)
                CalculatorButton(
                    modifier = Modifier.weight(1f).height(buttonHeight),
                    text = label,
                    backgroundColor = dropdownColors.itemBg,
                    contentColor = colors.textPrimary,
                    fontSize = menuTrigFont,
                    fontWeight = FontWeight.SemiBold,
                    shapeCornerRadius = menuBtnCorner,
                    onClick = {
                        onCloseMenu()
                        onAction(CalculatorAction.ScientificFunction("$label("))
                    }
                )
            }
        }

        // Row 2: [hyp], [csc], [sec], [cot]
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            CalculatorButton(
                modifier = Modifier.weight(1f).height(buttonHeight),
                text = "hyp",
                backgroundColor = if (isHypMode) colors.equalsKeyBg else dropdownColors.itemBg,
                contentColor = if (isHypMode) colors.equalsKeyText else colors.textPrimary,
                fontSize = (13.5f * fontScale).sp,
                fontWeight = FontWeight.Bold,
                shapeCornerRadius = menuBtnCorner,
                onClick = { onAction(CalculatorAction.ToggleHypMode) }
            )
            listOf("csc", "sec", "cot").forEach { base ->
                val label = trigLabel(base, isInvMode, isHypMode)
                CalculatorButton(
                    modifier = Modifier.weight(1f).height(buttonHeight),
                    text = label,
                    backgroundColor = dropdownColors.itemBg,
                    contentColor = colors.textPrimary,
                    fontSize = menuTrigFont,
                    fontWeight = FontWeight.SemiBold,
                    shapeCornerRadius = menuBtnCorner,
                    onClick = {
                        onCloseMenu()
                        onAction(CalculatorAction.ScientificFunction("$label("))
                    }
                )
            }
        }
    }
}

@Composable
fun KeypadSection(
    onAction: (CalculatorAction) -> Unit,
    isScientificMode: Boolean,
    isDegreeMode: Boolean,
    isInvMode: Boolean,
    isHypMode: Boolean = false,
    modeSwitchCount: Int = 0,
    modifier: Modifier = Modifier,
    isLandscape: Boolean = false,
    availableKeypadHeight: Dp? = null,
    fontScale: Float = 1f,
    horizontalPaddingOverride: Dp? = null,
    useInlineTrigMenu: Boolean = false
) {
    val colors = LocalCalculatorColors.current
    val configuration = LocalConfiguration.current
    val screenHeightDp = configuration.screenHeightDp
    val useCapsuleStyle = rememberAreAppIconsRound()
    val ops = remember { listOf("÷", "×", "−", "+") }
    val row789 = remember { listOf("7", "8", "9") }
    val row456 = remember { listOf("4", "5", "6") }
    val row123 = remember { listOf("1", "2", "3") }

    // Single synchronized morph clock: 0f = Standard layout (4x5), 1f = Scientific layout
    // Kept as a State<Float> so morph frames drive layout/graphicsLayer directly with 0 recompositions.
    val morphProgressState = animateFloatAsState(
        targetValue = if (isScientificMode) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "keypadLayoutMorph"
    )

    if (isLandscape) {
        // ==========================================
        // LANDSCAPE KEYPAD: Standard (4x5) <-> Scientific (7x5)
        // Standard keys glide smoothly from Cols 0..3 into Cols 3..6
        // ==========================================
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 2.dp)
                .clipToBounds()
        ) {
            val totalW = maxWidth
            val totalH = maxHeight

            // Standard Landscape (4 cols x 5 rows)
            val stdColGap = 6.dp
            val stdRowGap = 4.dp
            val stdColW = (totalW - stdColGap * 3) / 4
            val stdMainH = (totalH - stdRowGap * 4) / 5

            fun stdCell(row: Int, col: Int): KeyFrame = KeyFrame(
                x = (stdColW + stdColGap) * col,
                y = (stdMainH + stdRowGap) * row,
                width = stdColW,
                height = stdMainH,
                cornerRadius = if (useCapsuleStyle) minOf(stdColW, stdMainH) / 2 else 11.dp
            )

            // Scientific Landscape (7 cols x 5 rows: Left 3 cols = Sci controls, Right 4 cols = Standard keys)
            val sciColGap = 4.dp
            val sciRowGap = 4.dp
            val sciColW = (totalW - sciColGap * 6) / 7
            val sciMainH = (totalH - sciRowGap * 4) / 5

            fun sciCell(row: Int, col: Int, spanCols: Int = 1): KeyFrame {
                val w = sciColW * spanCols + sciColGap * (spanCols - 1)
                return KeyFrame(
                    x = (sciColW + sciColGap) * col,
                    y = (sciMainH + sciRowGap) * row,
                    width = w,
                    height = sciMainH,
                    cornerRadius = if (useCapsuleStyle) minOf(w, sciMainH) / 2 else 10.dp
                )
            }

            // 1. Scientific-only keys in Columns 0..2 (always composed below Standard keys for 0-stutter first morph)
            val angleFrame = sciCell(0, 0, spanCols = 2)
            AngleModeToggleSwitch(
                isDegreeMode = isDegreeMode,
                onToggle = { onAction(CalculatorAction.ToggleAngleMode) },
                colors = colors,
                useCapsuleStyle = useCapsuleStyle,
                enabled = isScientificMode,
                modifier = Modifier
                    .offset(x = angleFrame.x, y = angleFrame.y)
                    .size(width = angleFrame.width, height = angleFrame.height)
                    .graphicsLayer {
                        val p = morphProgressState.value.coerceIn(0f, 1f)
                        val sciScale = lerpFloat(0.76f, 1f, p)
                        scaleX = sciScale
                        scaleY = sciScale
                        alpha = p
                    }
            )
            ZoomingKeyButton(
                frame = sciCell(0, 2),
                appearProgressState = morphProgressState,
                enabled = isScientificMode,
                text = "2nd",
                backgroundColor = if (isInvMode) colors.operatorKeyBg else colors.functionKeyBg,
                contentColor = if (isInvMode) colors.operatorKeyText else colors.functionKeyText,
                fontSizeSp = 14f,
                fontWeight = FontWeight.Bold,
                onClick = { onAction(CalculatorAction.ToggleInvMode) }
            )

            TrigonometryDropdownButton(
                frame = sciCell(1, 0, spanCols = 2),
                appearProgressState = morphProgressState,
                enabled = isScientificMode,
                isInvMode = isInvMode,
                isHypMode = isHypMode,
                compactLabel = true,
                useCapsuleStyle = useCapsuleStyle,
                colors = colors,
                onAction = onAction
            )
            ZoomingKeyButton(
                frame = sciCell(1, 2),
                appearProgressState = morphProgressState,
                enabled = isScientificMode,
                text = if (isInvMode) "2ˣ" else "10ˣ",
                backgroundColor = colors.functionKeyBg,
                contentColor = colors.functionKeyText,
                fontSizeSp = 14.5f,
                fontWeight = FontWeight.Medium,
                onClick = { onAction(CalculatorAction.ScientificFunction(if (isInvMode) "2^(" else "10^(")) }
            )

            ZoomingKeyButton(
                frame = sciCell(2, 0),
                appearProgressState = morphProgressState,
                enabled = isScientificMode,
                text = if (isInvMode) "eˣ" else "ln",
                backgroundColor = colors.functionKeyBg,
                contentColor = colors.functionKeyText,
                fontSizeSp = 15f,
                fontWeight = FontWeight.Medium,
                onClick = { onAction(CalculatorAction.ScientificFunction(if (isInvMode) "e^(" else "ln(")) }
            )
            ZoomingKeyButton(
                frame = sciCell(2, 1),
                appearProgressState = morphProgressState,
                enabled = isScientificMode,
                text = if (isInvMode) "logₓy" else "log",
                backgroundColor = colors.functionKeyBg,
                contentColor = colors.functionKeyText,
                fontSizeSp = if (isInvMode) 13f else 15f,
                fontWeight = FontWeight.Medium,
                onClick = { if (isInvMode) onAction(CalculatorAction.LogBaseY) else onAction(CalculatorAction.ScientificFunction("log(")) }
            )
            ZoomingKeyButton(
                frame = sciCell(2, 2),
                appearProgressState = morphProgressState,
                enabled = isScientificMode,
                text = if (isInvMode) "ˣ√y" else "xʸ",
                backgroundColor = colors.functionKeyBg,
                contentColor = colors.functionKeyText,
                fontSizeSp = if (isInvMode) 14.5f else 16f,
                fontWeight = FontWeight.Medium,
                onClick = { if (isInvMode) onAction(CalculatorAction.YthRoot) else onAction(CalculatorAction.Operator("^")) }
            )

            ZoomingKeyButton(
                frame = sciCell(3, 0),
                appearProgressState = morphProgressState,
                enabled = isScientificMode,
                text = "e",
                backgroundColor = colors.functionKeyBg,
                contentColor = colors.functionKeyText,
                fontSizeSp = 17f,
                fontWeight = FontWeight.Medium,
                onClick = { onAction(CalculatorAction.ConstantE) }
            )
            ZoomingKeyButton(
                frame = sciCell(3, 1),
                appearProgressState = morphProgressState,
                enabled = isScientificMode,
                text = if (isInvMode) "³√" else "√",
                backgroundColor = colors.functionKeyBg,
                contentColor = colors.functionKeyText,
                fontSizeSp = 17f,
                fontWeight = FontWeight.Medium,
                onClick = { if (isInvMode) onAction(CalculatorAction.CubeRoot) else onAction(CalculatorAction.SquareRoot) }
            )
            ZoomingKeyButton(
                frame = sciCell(3, 2),
                appearProgressState = morphProgressState,
                enabled = isScientificMode,
                text = if (isInvMode) "x³" else "x²",
                backgroundColor = colors.functionKeyBg,
                contentColor = colors.functionKeyText,
                fontSizeSp = 15.5f,
                fontWeight = FontWeight.Medium,
                onClick = { if (isInvMode) onAction(CalculatorAction.PowerCube) else onAction(CalculatorAction.Square) }
            )

            ZoomingKeyButton(
                frame = sciCell(4, 0),
                appearProgressState = morphProgressState,
                enabled = isScientificMode,
                text = "π",
                backgroundColor = colors.functionKeyBg,
                contentColor = colors.functionKeyText,
                fontSizeSp = 17f,
                fontWeight = FontWeight.Medium,
                onClick = { onAction(CalculatorAction.ConstantPi) }
            )
            ZoomingKeyButton(
                frame = sciCell(4, 1),
                appearProgressState = morphProgressState,
                enabled = isScientificMode,
                text = if (isInvMode) "|x|" else "!",
                backgroundColor = colors.functionKeyBg,
                contentColor = colors.functionKeyText,
                fontSizeSp = if (isInvMode) 15f else 18f,
                fontWeight = FontWeight.Medium,
                onClick = { if (isInvMode) onAction(CalculatorAction.ScientificFunction("abs(")) else onAction(CalculatorAction.Factorial) }
            )
            ZoomingKeyButton(
                frame = sciCell(4, 2),
                appearProgressState = morphProgressState,
                enabled = isScientificMode,
                text = "Ans",
                backgroundColor = colors.functionKeyBg,
                contentColor = colors.functionKeyText,
                fontSizeSp = 15f,
                fontWeight = FontWeight.SemiBold,
                onClick = { onAction(CalculatorAction.Answer) }
            )

            // 2. Shared 4x5 Standard buttons glide from Cols 0..3 into Cols 3..6
            MorphingKeyButton(stdCell(0, 0), sciCell(0, 3), morphProgressState, colors.clearKeyBg, colors.clearKeyText, { onAction(CalculatorAction.ClearAll) }, text = "AC", stdFontSp = 21f, sciFontSp = 21f, fontWeight = FontWeight.Bold)
            MorphingKeyButton(stdCell(0, 1), sciCell(0, 4), morphProgressState, colors.functionKeyBg, colors.functionKeyText, { onAction(CalculatorAction.ParenthesisOpen) }, text = "(", stdFontSp = 20f, sciFontSp = 22f, fontWeight = FontWeight.Medium)
            MorphingKeyButton(stdCell(0, 2), sciCell(0, 5), morphProgressState, colors.functionKeyBg, colors.functionKeyText, { onAction(CalculatorAction.ParenthesisClose) }, text = ")", stdFontSp = 20f, sciFontSp = 22f, fontWeight = FontWeight.Medium)

            ops.forEachIndexed { r, op ->
                MorphingKeyButton(stdCell(r, 3), sciCell(r, 6), morphProgressState, colors.operatorKeyBg, colors.operatorKeyText, { onAction(CalculatorAction.Operator(op)) }, text = op, stdFontSp = 24f, sciFontSp = 25f, fontWeight = FontWeight.Medium)
            }

            row789.forEachIndexed { idx, d ->
                MorphingKeyButton(stdCell(1, idx), sciCell(1, 3 + idx), morphProgressState, colors.numberKeyBg, colors.numberKeyText, { onAction(CalculatorAction.Number(d)) }, text = d, stdFontSp = 22f, sciFontSp = 24f)
            }
            row456.forEachIndexed { idx, d ->
                MorphingKeyButton(stdCell(2, idx), sciCell(2, 3 + idx), morphProgressState, colors.numberKeyBg, colors.numberKeyText, { onAction(CalculatorAction.Number(d)) }, text = d, stdFontSp = 22f, sciFontSp = 24f)
            }
            row123.forEachIndexed { idx, d ->
                MorphingKeyButton(stdCell(3, idx), sciCell(3, 3 + idx), morphProgressState, colors.numberKeyBg, colors.numberKeyText, { onAction(CalculatorAction.Number(d)) }, text = d, stdFontSp = 22f, sciFontSp = 24f)
            }

            MorphingKeyButton(stdCell(4, 0), sciCell(4, 3), morphProgressState, colors.numberKeyBg, colors.numberKeyText, { onAction(CalculatorAction.Number("0")) }, text = "0", stdFontSp = 22f, sciFontSp = 24f)
            MorphingKeyButton(stdCell(4, 1), sciCell(4, 4), morphProgressState, colors.numberKeyBg, colors.numberKeyText, { onAction(CalculatorAction.Decimal) }, text = ".", stdFontSp = 24f, sciFontSp = 26f, fontWeight = FontWeight.Bold)
            MorphingKeyButton(stdCell(4, 2), sciCell(4, 5), morphProgressState, colors.functionKeyBg, colors.functionKeyText, { onAction(CalculatorAction.Percentage) }, text = "%", stdFontSp = 21f, sciFontSp = 22f, fontWeight = FontWeight.SemiBold)
            MorphingKeyButton(stdCell(4, 3), sciCell(4, 6), morphProgressState, colors.equalsKeyBg, colors.equalsKeyText, { onAction(CalculatorAction.Calculate) }, text = "=", stdFontSp = 25f, sciFontSp = 26f, fontWeight = FontWeight.Bold)
        }
    } else {
        // ==========================================
        // PORTRAIT KEYPAD: Standard (4x5) <-> Scientific (5x7)
        // Standard keys smoothly resize & glide into Scientific Cols 1..4 Rows 2..6
        // ==========================================
        val sciRowSpacing = if (availableKeypadHeight != null) (4f * fontScale).dp.coerceAtLeast(2.5.dp) else if (screenHeightDp < 680) 4.dp else 5.dp
        val sciColSpacing = if (availableKeypadHeight != null) (4f * fontScale).dp.coerceAtLeast(2.5.dp) else 4.dp
        val stdRowSpacing = if (availableKeypadHeight != null) (7f * fontScale).dp.coerceAtLeast(4.dp) else 10.dp
        val stdColSpacing = if (availableKeypadHeight != null) (7f * fontScale).dp.coerceAtLeast(4.dp) else 10.dp

        val sciUtilityHeight = if (availableKeypadHeight != null) {
            (availableKeypadHeight * 0.115f).coerceIn(22.dp, 38.dp)
        } else {
            when {
                screenHeightDp < 620 -> 32.dp
                screenHeightDp < 680 -> 35.dp
                else -> 38.dp
            }
        }
        val sciKeypadHeight = availableKeypadHeight ?: when {
            screenHeightDp < 620 -> 334.dp
            screenHeightDp < 680 -> 366.dp
            screenHeightDp < 760 -> 398.dp
            else -> 428.dp
        }
        val stdKeypadHeight = availableKeypadHeight ?: when {
            screenHeightDp < 620 -> 330.dp
            screenHeightDp < 680 -> 360.dp
            screenHeightDp < 760 -> 390.dp
            else -> 420.dp
        }
        val keypadHPadding = horizontalPaddingOverride ?: 10.dp

        val density = LocalDensity.current
        val stdKeypadHeightPx = with(density) { stdKeypadHeight.toPx() }
        val sciKeypadHeightPx = with(density) { sciKeypadHeight.toPx() }
        val sciMainButtonHeight = (sciKeypadHeight - 4.dp - sciUtilityHeight * 2 - sciRowSpacing * 6) / 5
        val stdButtonHeight = (stdKeypadHeight - 4.dp - stdRowSpacing * 4) / 5

        var isInlineTrigExpanded by remember { mutableStateOf(false) }
        LaunchedEffect(isScientificMode, useInlineTrigMenu) {
            if (!isScientificMode || !useInlineTrigMenu) {
                isInlineTrigExpanded = false
            }
        }

        // Outer box animates height on the layout pass only while BoxWithConstraints receives a fixed
        // height (sciKeypadHeight), preventing SubcomposeLayout re-subcomposition on morph frames.
        Box(
            modifier = modifier
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    val p = morphProgressState.value.coerceIn(0f, 1f)
                    val h = lerpFloat(stdKeypadHeightPx, sciKeypadHeightPx, p).roundToInt().coerceAtLeast(1)
                    val placeable = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
                    layout(placeable.width, h) {
                        placeable.place(0, 0)
                    }
                }
                .clipToBounds()
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(align = Alignment.Top, unbounded = true)
                    .height(sciKeypadHeight)
                    .padding(horizontal = keypadHPadding, vertical = 2.dp)
            ) {
                val totalWidth = maxWidth
                val sciColWidth = (totalWidth - sciColSpacing * 4) / 5
                val stdColWidth = (totalWidth - stdColSpacing * 3) / 4

                fun stdCell(row: Int, col: Int): KeyFrame = KeyFrame(
                    x = (stdColWidth + stdColSpacing) * col,
                    y = (stdButtonHeight + stdRowSpacing) * row,
                    width = stdColWidth,
                    height = stdButtonHeight,
                    cornerRadius = if (useCapsuleStyle) minOf(stdColWidth, stdButtonHeight) / 2 else (16f * fontScale).dp.coerceAtLeast(8.dp)
                )

                fun sciCell(row: Int, col: Int, spanCols: Int = 1): KeyFrame {
                    val x = (sciColWidth + sciColSpacing) * col
                    val w = sciColWidth * spanCols + sciColSpacing * (spanCols - 1)
                    val y = if (row < 2) {
                        (sciUtilityHeight + sciRowSpacing) * row
                    } else {
                        (sciUtilityHeight + sciRowSpacing) * 2 + (sciMainButtonHeight + sciRowSpacing) * (row - 2)
                    }
                    val h = if (row < 2) sciUtilityHeight else sciMainButtonHeight
                    val baseCorner = (if (row < 2) 10f else 11f) * fontScale
                    val r = if (useCapsuleStyle) minOf(w, h) / 2 else baseCorner.dp.coerceAtLeast(6.dp)
                    return KeyFrame(x, y, w, h, r)
                }

                // 1. Scientific-only keys (always composed below Standard keys for 0-stutter first morph)
                // Row 0: [DEG | RAD (span 2)], [2nd], [ln / eˣ], [log / logᵧx]
                val angleFrame = sciCell(0, 0, spanCols = 2)
                AngleModeToggleSwitch(
                    isDegreeMode = isDegreeMode,
                    onToggle = { onAction(CalculatorAction.ToggleAngleMode) },
                    colors = colors,
                    useCapsuleStyle = useCapsuleStyle,
                    enabled = isScientificMode,
                    fontSizeSp = 13.5f * fontScale,
                    modifier = Modifier
                        .offset(x = angleFrame.x, y = angleFrame.y)
                        .size(width = angleFrame.width, height = angleFrame.height)
                        .graphicsLayer {
                            val p = morphProgressState.value.coerceIn(0f, 1f)
                            val sciScale = lerpFloat(0.76f, 1f, p)
                            scaleX = sciScale
                            scaleY = sciScale
                            alpha = p
                        }
                )
                ZoomingKeyButton(
                    frame = sciCell(0, 2),
                    appearProgressState = morphProgressState,
                    enabled = isScientificMode,
                    text = "2nd",
                    backgroundColor = if (isInvMode) colors.operatorKeyBg else colors.functionKeyBg,
                    contentColor = if (isInvMode) colors.operatorKeyText else colors.functionKeyText,
                    fontSizeSp = 14f * fontScale,
                    fontWeight = FontWeight.Bold,
                    onClick = { onAction(CalculatorAction.ToggleInvMode) }
                )
                ZoomingKeyButton(
                    frame = sciCell(0, 3),
                    appearProgressState = morphProgressState,
                    enabled = isScientificMode,
                    text = if (isInvMode) "eˣ" else "ln",
                    backgroundColor = colors.functionKeyBg,
                    contentColor = colors.functionKeyText,
                    fontSizeSp = (if (isInvMode) 14.5f else 15.5f) * fontScale,
                    onClick = { onAction(CalculatorAction.ScientificFunction(if (isInvMode) "e^(" else "ln(")) }
                )
                ZoomingKeyButton(
                    frame = sciCell(0, 4),
                    appearProgressState = morphProgressState,
                    enabled = isScientificMode,
                    text = if (isInvMode) "logₓy" else "log",
                    backgroundColor = colors.functionKeyBg,
                    contentColor = colors.functionKeyText,
                    fontSizeSp = (if (isInvMode) 13f else 15f) * fontScale,
                    onClick = { if (isInvMode) onAction(CalculatorAction.LogBaseY) else onAction(CalculatorAction.ScientificFunction("log(")) }
                )

                // Row 1: [Trigonometry ▾ (span 3)], [10ˣ / 2ˣ], [xʸ / ˣ√y]
                TrigonometryDropdownButton(
                    frame = sciCell(1, 0, spanCols = 3),
                    appearProgressState = morphProgressState,
                    enabled = isScientificMode,
                    isInvMode = isInvMode,
                    isHypMode = isHypMode,
                    compactLabel = fontScale < 0.85f,
                    useCapsuleStyle = useCapsuleStyle,
                    colors = colors,
                    onAction = onAction,
                    fontScale = fontScale,
                    externalExpanded = if (useInlineTrigMenu) isInlineTrigExpanded else null,
                    onExternalToggle = if (useInlineTrigMenu) { { isInlineTrigExpanded = !isInlineTrigExpanded } } else null
                )
                ZoomingKeyButton(
                    frame = sciCell(1, 3),
                    appearProgressState = morphProgressState,
                    enabled = isScientificMode,
                    text = if (isInvMode) "2ˣ" else "10ˣ",
                    backgroundColor = colors.functionKeyBg,
                    contentColor = colors.functionKeyText,
                    fontSizeSp = 14.5f * fontScale,
                    onClick = { onAction(CalculatorAction.ScientificFunction(if (isInvMode) "2^(" else "10^(")) }
                )
                ZoomingKeyButton(
                    frame = sciCell(1, 4),
                    appearProgressState = morphProgressState,
                    enabled = isScientificMode,
                    text = if (isInvMode) "ˣ√y" else "xʸ",
                    backgroundColor = colors.functionKeyBg,
                    contentColor = colors.functionKeyText,
                    fontSizeSp = (if (isInvMode) 14.5f else 15.5f) * fontScale,
                    onClick = { if (isInvMode) onAction(CalculatorAction.YthRoot) else onAction(CalculatorAction.Operator("^")) }
                )

                // Col 0 of Rows 2..6: e, √/³√, x²/x³, π, !/|x|
                ZoomingKeyButton(sciCell(2, 0), morphProgressState, isScientificMode, colors.functionKeyBg, colors.functionKeyText, { onAction(CalculatorAction.ConstantE) }, text = "e", fontSizeSp = 22f * fontScale)
                ZoomingKeyButton(sciCell(3, 0), morphProgressState, isScientificMode, colors.functionKeyBg, colors.functionKeyText, { if (isInvMode) onAction(CalculatorAction.CubeRoot) else onAction(CalculatorAction.SquareRoot) }, text = if (isInvMode) "³√" else "√", fontSizeSp = 21f * fontScale)
                ZoomingKeyButton(sciCell(4, 0), morphProgressState, isScientificMode, colors.functionKeyBg, colors.functionKeyText, { if (isInvMode) onAction(CalculatorAction.PowerCube) else onAction(CalculatorAction.Square) }, text = if (isInvMode) "x³" else "x²", fontSizeSp = 19f * fontScale)
                ZoomingKeyButton(sciCell(5, 0), morphProgressState, isScientificMode, colors.functionKeyBg, colors.functionKeyText, { onAction(CalculatorAction.ConstantPi) }, text = "π", fontSizeSp = 22f * fontScale)
                ZoomingKeyButton(sciCell(6, 0), morphProgressState, isScientificMode, colors.functionKeyBg, colors.functionKeyText, { if (isInvMode) onAction(CalculatorAction.ScientificFunction("abs(")) else onAction(CalculatorAction.Factorial) }, text = if (isInvMode) "|x|" else "!", fontSizeSp = (if (isInvMode) 16f else 23f) * fontScale)

                // 2. Shared 4x5 Standard buttons smoothly resize & glide into Scientific Cols 1..4, Rows 2..6
                MorphingKeyButton(stdCell(0, 0), sciCell(2, 1), morphProgressState, colors.clearKeyBg, colors.clearKeyText, { onAction(CalculatorAction.ClearAll) }, text = "AC", stdFontSp = 28f * fontScale, sciFontSp = 25f * fontScale, fontWeight = FontWeight.Bold)
                MorphingKeyButton(stdCell(0, 1), sciCell(2, 2), morphProgressState, colors.functionKeyBg, colors.functionKeyText, { onAction(CalculatorAction.ParenthesisOpen) }, text = "(", stdFontSp = 30f * fontScale, sciFontSp = 26f * fontScale)
                MorphingKeyButton(stdCell(0, 2), sciCell(2, 3), morphProgressState, colors.functionKeyBg, colors.functionKeyText, { onAction(CalculatorAction.ParenthesisClose) }, text = ")", stdFontSp = 30f * fontScale, sciFontSp = 26f * fontScale)

                ops.forEachIndexed { r, op ->
                    MorphingKeyButton(stdCell(r, 3), sciCell(r + 2, 4), morphProgressState, colors.operatorKeyBg, colors.operatorKeyText, { onAction(CalculatorAction.Operator(op)) }, text = op, stdFontSp = 34f * fontScale, sciFontSp = 30f * fontScale, fontWeight = FontWeight.Medium)
                }

                row789.forEachIndexed { idx, d ->
                    MorphingKeyButton(stdCell(1, idx), sciCell(3, 1 + idx), morphProgressState, colors.numberKeyBg, colors.numberKeyText, { onAction(CalculatorAction.Number(d)) }, text = d, stdFontSp = 32f * fontScale, sciFontSp = 29.5f * fontScale)
                }
                row456.forEachIndexed { idx, d ->
                    MorphingKeyButton(stdCell(2, idx), sciCell(4, 1 + idx), morphProgressState, colors.numberKeyBg, colors.numberKeyText, { onAction(CalculatorAction.Number(d)) }, text = d, stdFontSp = 32f * fontScale, sciFontSp = 29.5f * fontScale)
                }
                row123.forEachIndexed { idx, d ->
                    MorphingKeyButton(stdCell(3, idx), sciCell(5, 1 + idx), morphProgressState, colors.numberKeyBg, colors.numberKeyText, { onAction(CalculatorAction.Number(d)) }, text = d, stdFontSp = 32f * fontScale, sciFontSp = 29.5f * fontScale)
                }

                MorphingKeyButton(stdCell(4, 0), sciCell(6, 1), morphProgressState, colors.numberKeyBg, colors.numberKeyText, { onAction(CalculatorAction.Number("0")) }, text = "0", stdFontSp = 32f * fontScale, sciFontSp = 29.5f * fontScale)
                MorphingKeyButton(stdCell(4, 1), sciCell(6, 2), morphProgressState, colors.numberKeyBg, colors.numberKeyText, { onAction(CalculatorAction.Decimal) }, text = ".", stdFontSp = 34f * fontScale, sciFontSp = 32f * fontScale, fontWeight = FontWeight.Bold)
                MorphingKeyButton(stdCell(4, 2), sciCell(6, 3), morphProgressState, colors.functionKeyBg, colors.functionKeyText, { onAction(CalculatorAction.Percentage) }, text = "%", stdFontSp = 30f * fontScale, sciFontSp = 26f * fontScale)
                MorphingKeyButton(stdCell(4, 3), sciCell(6, 4), morphProgressState, colors.equalsKeyBg, colors.equalsKeyText, { onAction(CalculatorAction.Calculate) }, text = "=", stdFontSp = 35f * fontScale, sciFontSp = 33f * fontScale, fontWeight = FontWeight.Bold)

                if (useInlineTrigMenu && isInlineTrigExpanded && isScientificMode) {
                    val dropdownColors = colors.dropdownColors()
                    val menuShapeCorner = if (useCapsuleStyle) (20f * fontScale).dp else (14f * fontScale).dp
                    val menuBtnCorner = if (useCapsuleStyle) (18f * fontScale).dp else (9f * fontScale).dp
                    val trigMenuTopY = (sciUtilityHeight + sciRowSpacing) * 2 + 4.dp
                    val menuWidth = minOf(totalWidth, (272f * fontScale).dp)

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { isInlineTrigExpanded = false }
                    )

                    Surface(
                        shape = RoundedCornerShape(menuShapeCorner),
                        color = dropdownColors.containerBg,
                        tonalElevation = 0.dp,
                        shadowElevation = 14.dp,
                        border = BorderStroke(1.dp, dropdownColors.borderColor),
                        modifier = Modifier
                            .offset(x = 0.dp, y = trigMenuTopY)
                            .width(menuWidth)
                    ) {
                        TrigonometryGridContent(
                            isInvMode = isInvMode,
                            isHypMode = isHypMode,
                            menuBtnCorner = menuBtnCorner,
                            buttonHeight = sciUtilityHeight.coerceIn(28.dp, 42.dp),
                            fontScale = fontScale,
                            colors = colors,
                            onAction = onAction,
                            onCloseMenu = { isInlineTrigExpanded = false }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Animated toggle button for swapping between Standard and Scientific calculator modes.
 * Performs a 3D Y-axis flip and color morph swapping between Calculate and Science icons
 * whenever triggered by a user mode switch ([modeSwitchCount] > 0), without outer zoom/pop scaling.
 */
@Composable
fun ScienceModeToggleButton(
    isScientificMode: Boolean,
    modeSwitchCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 22.dp,
    shapeCornerRadius: Dp = 11.dp,
    showBackground: Boolean = true,
    colors: CalculatorColors = LocalCalculatorColors.current
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScaleState = animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = tween(durationMillis = 80, easing = FastOutSlowInEasing),
        label = "sciTogglePressScale"
    )

    // Animate 0f -> 1f only after a user-initiated switch (skip on initial launch)
    val swapProgress = remember { Animatable(if (modeSwitchCount > 0) 0f else 1f) }
    LaunchedEffect(modeSwitchCount) {
        if (modeSwitchCount > 0) {
            swapProgress.snapTo(0f)
            swapProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
            )
        }
    }

    val showTargetFace by remember { derivedStateOf { swapProgress.value >= 0.5f } }

    val fromBg = if (isScientificMode) colors.functionKeyBg else colors.operatorKeyBg
    val toBg = if (isScientificMode) colors.operatorKeyBg else colors.functionKeyBg
    val fromTint = if (showBackground) {
        if (isScientificMode) colors.functionKeyText else colors.operatorKeyText
    } else {
        if (isScientificMode) colors.textPrimary else colors.operatorKeyText
    }
    val toTint = if (showBackground) {
        if (isScientificMode) colors.operatorKeyText else colors.functionKeyText
    } else {
        if (isScientificMode) colors.operatorKeyText else colors.textPrimary
    }

    val activeTint = if (showTargetFace) toTint else fromTint
    val targetIcon = if (isScientificMode) Icons.Default.Calculate else Icons.Default.Science
    val fromIcon = if (isScientificMode) Icons.Default.Science else Icons.Default.Calculate
    val displayIcon = if (showTargetFace) targetIcon else fromIcon
    val clipShape = remember(showBackground, shapeCornerRadius) {
        if (showBackground) RoundedCornerShape(shapeCornerRadius) else CircleShape
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                val s = pressScaleState.value
                scaleX = s
                scaleY = s
                clip = true
                shape = clipShape
            }
            .then(
                if (showBackground) {
                    Modifier.drawBehind {
                        val p = swapProgress.value.coerceIn(0f, 1f)
                        drawRect(if (modeSwitchCount > 0) lerp(fromBg, toBg, p) else toBg)
                    }
                } else {
                    Modifier
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true)
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = displayIcon,
            contentDescription = if (isScientificMode) "Switch to Standard Mode" else "Switch to Scientific Mode",
            tint = activeTint,
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    val p = swapProgress.value.coerceIn(0f, 1f)
                    val passedHalf = p >= 0.5f
                    rotationY = if (modeSwitchCount > 0) {
                        if (!passedHalf) (p / 0.5f) * 90f else -((1f - p) / 0.5f) * 90f
                    } else 0f
                    cameraDistance = 12f * density
                }
        )
    }
}

/**
 * Segmented toggle switch for switching between Degrees (DEG) and Radians (RAD).
 * Features a sliding pill indicator, smooth tap-to-switch animations,
 * and continuous 1:1 finger dragging with lift feedback, velocity snapping, and haptics.
 */
@Composable
fun AngleModeToggleSwitch(
    isDegreeMode: Boolean,
    onToggle: () -> Unit,
    colors: CalculatorColors,
    modifier: Modifier = Modifier,
    useCapsuleStyle: Boolean = false,
    enabled: Boolean = true,
    fontSizeSp: Float = 13.5f
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val currentIsDegree by rememberUpdatedState(isDegreeMode)
    val currentOnToggle by rememberUpdatedState(onToggle)

    val options = remember { listOf("DEG", "RAD") }
    var isDragging by remember { mutableStateOf(false) }
    val pillPosition = remember { Animatable(if (isDegreeMode) 0f else 1f) }

    LaunchedEffect(isDegreeMode) {
        if (!isDragging) {
            val target = if (isDegreeMode) 0f else 1f
            if (pillPosition.value != target) {
                pillPosition.animateTo(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    val thumbScaleState = animateFloatAsState(
        targetValue = if (isDragging) 1.05f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "angleThumbScale"
    )

    val outerCorner = if (useCapsuleStyle) 50.dp else 10.dp
    val thumbCorner = if (useCapsuleStyle) 50.dp else 8.dp

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(outerCorner))
            .then(
                if (enabled) {
                    Modifier.pointerInput(Unit) {
                        var dragPos = 0f
                        var lastHapticIndex = -1
                        val velocityTracker = VelocityTracker()

                        fun finishDrag(targetIndex: Int) {
                            isDragging = false
                            val wantDegree = (targetIndex == 0)
                            if (wantDegree != currentIsDegree) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                currentOnToggle()
                            }
                            coroutineScope.launch {
                                pillPosition.animateTo(
                                    targetValue = targetIndex.toFloat(),
                                    animationSpec = spring(
                                        dampingRatio = 0.82f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        }

                        detectHorizontalDragGestures(
                            onDragStart = {
                                velocityTracker.resetTracking()
                                dragPos = pillPosition.value.coerceIn(0f, 1f)
                                lastHapticIndex = dragPos.roundToInt().coerceIn(0, 1)
                                isDragging = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDragEnd = {
                                val vx = velocityTracker.calculateVelocity().x
                                val targetIndex = when {
                                    vx > 250f -> 1
                                    vx < -250f -> 0
                                    else -> dragPos.roundToInt().coerceIn(0, 1)
                                }
                                finishDrag(targetIndex)
                            },
                            onDragCancel = {
                                finishDrag(dragPos.roundToInt().coerceIn(0, 1))
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                val slotWidth = (size.width / 2f).coerceAtLeast(1f)
                                dragPos = (dragPos + dragAmount / slotWidth).coerceIn(0f, 1f)
                                val nearestIndex = dragPos.roundToInt().coerceIn(0, 1)
                                if (nearestIndex != lastHapticIndex) {
                                    lastHapticIndex = nearestIndex
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                coroutineScope.launch {
                                    pillPosition.snapTo(dragPos)
                                }
                            }
                        )
                    }
                } else {
                    Modifier
                }
            ),
        color = colors.functionKeyBg,
        shape = RoundedCornerShape(outerCorner)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .padding(2.5.dp)
                .fillMaxSize()
        ) {
            val tabWidth = maxWidth / options.size
            val tabWidthPx = with(density) { tabWidth.toPx() }

            // Continuous sliding pill thumb synced with drag & tap animations on layout + GPU layers only
            Box(
                modifier = Modifier
                    .offset {
                        val clamped = pillPosition.value.coerceIn(0f, 1f)
                        IntOffset((clamped * tabWidthPx).roundToInt(), 0)
                    }
                    .width(tabWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        val s = thumbScaleState.value
                        scaleX = s
                        scaleY = s
                        clip = true
                        shape = RoundedCornerShape(thumbCorner)
                    }
                    .background(colors.operatorKeyBg)
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                options.forEachIndexed { index, label ->
                    val isSelected = (index == 0 && isDegreeMode) || (index == 1 && !isDegreeMode)

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(thumbCorner))
                            .then(
                                if (enabled) {
                                    Modifier.clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        if (!isDragging && !isSelected) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            currentOnToggle()
                                        }
                                    }
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        // Crossfading inactive/active labels in graphicsLayer avoids mid-slide font weight relayout & recomposition
                        Text(
                            text = label,
                            color = colors.textSecondary,
                            fontSize = fontSizeSp.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.graphicsLayer {
                                val active = (1f - abs(pillPosition.value.coerceIn(0f, 1f) - index)).coerceIn(0f, 1f)
                                val s = 1f + (0.05f * active)
                                alpha = 1f - active
                                scaleX = s
                                scaleY = s
                            }
                        )
                        Text(
                            text = label,
                            color = colors.operatorKeyText,
                            fontSize = fontSizeSp.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.graphicsLayer {
                                val active = (1f - abs(pillPosition.value.coerceIn(0f, 1f) - index)).coerceIn(0f, 1f)
                                val s = 1f + (0.05f * active)
                                alpha = active
                                scaleX = s
                                scaleY = s
                            }
                        )
                    }
                }
            }
        }
    }
}
