package com.calculator.app.floating

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.calculator.app.CalculatorApplication
import com.calculator.app.MainActivity
import com.calculator.app.R
import com.calculator.app.data.preferences.AppThemeMode
import com.calculator.app.data.preferences.LocalNumberingSystem
import com.calculator.app.data.preferences.NumberingSystem
import com.calculator.app.data.repository.CalculatorRepository
import com.calculator.app.domain.EvalResult
import com.calculator.app.domain.MathEvaluator
import com.calculator.app.domain.format.NumberFormatter
import com.calculator.app.ui.CalculatorViewModel
import com.calculator.app.ui.components.rememberAreAppIconsRound
import com.calculator.app.ui.theme.CalculatorColors
import com.calculator.app.ui.theme.CalculatorTheme
import com.calculator.app.ui.theme.LocalCalculatorColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Foreground overlay service providing a draggable, theme-aware floating calculator
 * that works on top of any other app.
 */
class FloatingCalculatorService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var overlayView: ComposeView
    private lateinit var overlayParams: WindowManager.LayoutParams
    private lateinit var lifecycleOwner: OverlayLifecycleOwner
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val evaluator = MathEvaluator()
    private lateinit var repository: CalculatorRepository

    private var expression by mutableStateOf("")
    private var previewResult by mutableStateOf("")
    private var finalResult by mutableStateOf("")
    private var errorMessage by mutableStateOf<String?>(null)
    private var isResultCalculated by mutableStateOf(false)
    private var isMinimized by mutableStateOf(false)
    private var isScientific by mutableStateOf(false)
    private var isDegreeMode by mutableStateOf(true)
    private var lastAnswer by mutableStateOf(0.0)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        repository = (application as CalculatorApplication).repository
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        createNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val metrics = resources.displayMetrics
        val density = metrics.density
        val initialWidthPx = (284f * density).roundToInt().coerceAtMost((metrics.widthPixels * 0.88f).roundToInt())

        overlayParams = WindowManager.LayoutParams(
            initialWidthPx,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = ((metrics.widthPixels - initialWidthPx) / 2).coerceAtLeast(0)
            y = (metrics.heightPixels * 0.14f).roundToInt().coerceAtLeast(0)
        }

        lifecycleOwner = OverlayLifecycleOwner()
        lifecycleOwner.performRestore(null)
        lifecycleOwner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleOwner.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleOwner.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        overlayView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setContent {
                val themeMode by repository.themeMode.collectAsState(initial = AppThemeMode.DARK)
                val numberingSystem by repository.numberingSystem.collectAsState(initial = NumberingSystem.INTERNATIONAL)

                CalculatorTheme(themeMode = themeMode) {
                    CompositionLocalProvider(LocalNumberingSystem provides numberingSystem) {
                        FloatingCalculatorCard(
                            expression = expression,
                            previewResult = previewResult,
                            finalResult = finalResult,
                            errorMessage = errorMessage,
                            isResultCalculated = isResultCalculated,
                            isMinimized = isMinimized,
                            isScientific = isScientific,
                            isDegreeMode = isDegreeMode,
                            onDrag = { dx, dy -> moveOverlayBy(dx, dy) },
                            onToggleMinimize = {
                                isMinimized = !isMinimized
                                resizeWindowForMode(isMinimized)
                            },
                            onToggleScientific = { isScientific = !isScientific },
                            onToggleAngleMode = {
                                isDegreeMode = !isDegreeMode
                                refreshPreview()
                            },
                            onExpandToApp = { expandBackToApp() },
                            onClose = { stopSelf() },
                            onKey = ::handleFloatingKey
                        )
                    }
                }
            }
        }

        try {
            windowManager.addView(overlayView, overlayParams)
        } catch (_: Exception) {
            Toast.makeText(this, "Overlay permission required for Floating Calculator", Toast.LENGTH_SHORT).show()
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                intent.getStringExtra(EXTRA_EXPRESSION)?.let { incomingExpr ->
                    if (incomingExpr.isNotBlank()) {
                        expression = incomingExpr
                        finalResult = ""
                        errorMessage = null
                        isResultCalculated = false
                        refreshPreview()
                    }
                }
                if (intent.hasExtra(EXTRA_DEGREE_MODE)) {
                    isDegreeMode = intent.getBooleanExtra(EXTRA_DEGREE_MODE, true)
                }
                if (intent.hasExtra(EXTRA_ANS_VALUE)) {
                    lastAnswer = intent.getDoubleExtra(EXTRA_ANS_VALUE, 0.0)
                }
                if (isMinimized) {
                    isMinimized = false
                    resizeWindowForMode(false)
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        if (::lifecycleOwner.isInitialized) {
            lifecycleOwner.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleOwner.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            lifecycleOwner.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            lifecycleOwner.viewModelStore.clear()
        }
        if (::overlayView.isInitialized && overlayView.isAttachedToWindow) {
            try {
                windowManager.removeViewImmediate(overlayView)
            } catch (_: Exception) {
            }
        }
    }

    private fun moveOverlayBy(dx: Float, dy: Float) {
        if (!::overlayView.isInitialized || !overlayView.isAttachedToWindow) return
        val metrics = resources.displayMetrics
        val viewWidth = overlayView.width.takeIf { it > 0 } ?: overlayParams.width
        val viewHeight = overlayView.height.takeIf { it > 0 } ?: 100
        val maxX = (metrics.widthPixels - viewWidth).coerceAtLeast(0)
        val maxY = (metrics.heightPixels - viewHeight).coerceAtLeast(0)
        overlayParams.x = (overlayParams.x + dx.roundToInt()).coerceIn(0, maxX)
        overlayParams.y = (overlayParams.y + dy.roundToInt()).coerceIn(0, maxY)
        try {
            windowManager.updateViewLayout(overlayView, overlayParams)
        } catch (_: Exception) {
        }
    }

    private fun resizeWindowForMode(minimized: Boolean) {
        if (!::overlayView.isInitialized || !overlayView.isAttachedToWindow) return
        val metrics = resources.displayMetrics
        val density = metrics.density
        overlayParams.width = if (minimized) {
            WindowManager.LayoutParams.WRAP_CONTENT
        } else {
            (284f * density).roundToInt().coerceAtMost((metrics.widthPixels * 0.88f).roundToInt())
        }
        val viewW = if (minimized) (54f * density).roundToInt() else overlayParams.width
        overlayParams.x = overlayParams.x.coerceIn(0, (metrics.widthPixels - viewW).coerceAtLeast(0))
        try {
            windowManager.updateViewLayout(overlayView, overlayParams)
        } catch (_: Exception) {
        }
    }

    private fun expandBackToApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_RESTORE_EXPRESSION, expression)
            putExtra(MainActivity.EXTRA_RESTORE_DEGREE_MODE, isDegreeMode)
        }
        startActivity(intent)
        stopSelf()
    }

    private fun handleFloatingKey(key: String) {
        when (key) {
            "AC" -> {
                expression = ""
                previewResult = ""
                finalResult = ""
                errorMessage = null
                isResultCalculated = false
            }
            "DEL" -> {
                if (expression.isEmpty()) return
                val tokens = listOf("log(", "ln(", "sin(", "cos(", "tan(", "√(", " + ", " − ", " × ", " ÷ ", " ^ ", " % ", "(-")
                val match = tokens.firstOrNull { expression.endsWith(it) }
                expression = if (match != null) expression.dropLast(match.length) else expression.dropLast(1)
                finalResult = ""
                errorMessage = null
                isResultCalculated = false
                refreshPreview()
            }
            "=" -> {
                val trimmed = expression.trim()
                if (trimmed.isEmpty()) return
                val balanced = CalculatorViewModel.autoBalanceParentheses(trimmed)
                when (val res = evaluator.evaluate(balanced, isDegreeMode = isDegreeMode, ansValue = lastAnswer)) {
                    is EvalResult.Success -> {
                        expression = balanced
                        finalResult = res.formatted
                        lastAnswer = res.value
                        previewResult = ""
                        errorMessage = null
                        isResultCalculated = true
                        serviceScope.launch {
                            repository.saveCalculation(balanced, res.formatted)
                        }
                    }
                    is EvalResult.Error -> {
                        errorMessage = res.message
                        finalResult = ""
                        isResultCalculated = false
                    }
                }
            }
            "+", "−", "×", "÷", "^" -> {
                if (isResultCalculated && finalResult.isNotEmpty() && finalResult != "Error") {
                    expression = "$finalResult $key "
                    finalResult = ""
                    errorMessage = null
                    isResultCalculated = false
                    return
                }
                val trimmed = expression.trimEnd()
                if (trimmed.isEmpty()) {
                    if (key == "−") {
                        expression = "-"
                        errorMessage = null
                    }
                    return
                }
                if (key == "−" && (trimmed.endsWith("×") || trimmed.endsWith("÷") || trimmed.endsWith("^") || trimmed.endsWith("("))) {
                    expression = "$trimmed -"
                    errorMessage = null
                    return
                }
                val last = trimmed.last()
                if (CalculatorViewModel.isOperatorChar(last)) {
                    val dropped = trimmed.dropLast(1).trimEnd()
                    if (dropped.isNotEmpty()) {
                        expression = "$dropped $key "
                    }
                } else if (last != '(') {
                    expression = "$trimmed $key "
                }
                errorMessage = null
                isResultCalculated = false
            }
            "%" -> {
                if (isResultCalculated && finalResult.isNotEmpty() && finalResult != "Error") {
                    expression = "$finalResult%"
                    finalResult = ""
                    errorMessage = null
                    isResultCalculated = false
                    refreshPreview()
                    return
                }
                val last = expression.lastOrNull() ?: return
                if (last.isDigit() || last == ')') {
                    expression += "%"
                    refreshPreview()
                }
            }
            "." -> {
                if (isResultCalculated) {
                    expression = "0."
                    finalResult = ""
                    previewResult = ""
                    errorMessage = null
                    isResultCalculated = false
                    return
                }
                val segment = expression.takeLastWhile { it.isDigit() || it == '.' }
                if (!segment.contains('.')) {
                    expression += if (segment.isNotEmpty()) "." else "0."
                    errorMessage = null
                    refreshPreview()
                }
            }
            "()" -> {
                if (isResultCalculated) {
                    expression = "("
                    finalResult = ""
                    previewResult = ""
                    errorMessage = null
                    isResultCalculated = false
                    return
                }
                val open = expression.count { it == '(' }
                val close = expression.count { it == ')' }
                val last = expression.trimEnd().lastOrNull()
                if (open > close && last != null && (last.isDigit() || last == ')' || last == 'π' || last == 'e' || last == '%')) {
                    expression += ")"
                } else {
                    expression += "("
                }
                errorMessage = null
                refreshPreview()
            }
            else -> {
                if (isResultCalculated) {
                    expression = key
                    finalResult = ""
                    previewResult = ""
                    errorMessage = null
                    isResultCalculated = false
                } else if (expression == "0" && key.length == 1 && key[0].isDigit()) {
                    expression = key
                } else {
                    expression += key
                }
                errorMessage = null
                refreshPreview()
            }
        }
    }

    private fun refreshPreview() {
        val clean = expression.trim()
        if (clean.isEmpty() || clean.toDoubleOrNull() != null) {
            previewResult = ""
            return
        }
        val balanced = CalculatorViewModel.autoBalanceParentheses(clean)
        previewResult = when (val res = evaluator.evaluate(balanced, isDegreeMode = isDegreeMode, ansValue = lastAnswer)) {
            is EvalResult.Success -> res.formatted
            is EvalResult.Error -> ""
        }
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Floating Calculator",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Active while the floating calculator window is open"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val closeIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingCalculatorService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Floating Calculator active")
            .setContentText("Tap to return to full screen")
            .setContentIntent(openAppIntent)
            .addAction(0, "Close", closeIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "floating_calculator_channel"
        private const val NOTIFICATION_ID = 4102
        const val ACTION_START = "com.calculator.app.floating.ACTION_START"
        const val ACTION_STOP = "com.calculator.app.floating.ACTION_STOP"
        const val EXTRA_EXPRESSION = "extra_expression"
        const val EXTRA_DEGREE_MODE = "extra_degree_mode"
        const val EXTRA_ANS_VALUE = "extra_ans_value"

        fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

        fun createOverlayPermissionIntent(context: Context): Intent =
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )

        fun start(
            context: Context,
            expression: String = "",
            isDegreeMode: Boolean = true,
            ansValue: Double = 0.0
        ) {
            val intent = Intent(context, FloatingCalculatorService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_EXPRESSION, expression)
                putExtra(EXTRA_DEGREE_MODE, isDegreeMode)
                putExtra(EXTRA_ANS_VALUE, ansValue)
            }
            context.startForegroundService(intent)
        }
    }
}

private class OverlayLifecycleOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    fun handleLifecycleEvent(event: Lifecycle.Event) {
        lifecycleRegistry.handleLifecycleEvent(event)
    }

    fun performRestore(savedState: Bundle?) {
        savedStateController.performRestore(savedState)
    }
}

@Composable
private fun FloatingCalculatorCard(
    expression: String,
    previewResult: String,
    finalResult: String,
    errorMessage: String?,
    isResultCalculated: Boolean,
    isMinimized: Boolean,
    isScientific: Boolean,
    isDegreeMode: Boolean,
    onDrag: (Float, Float) -> Unit,
    onToggleMinimize: () -> Unit,
    onToggleScientific: () -> Unit,
    onToggleAngleMode: () -> Unit,
    onExpandToApp: () -> Unit,
    onClose: () -> Unit,
    onKey: (String) -> Unit
) {
    val colors = LocalCalculatorColors.current
    val numberingSystem = LocalNumberingSystem.current
    val useCapsuleStyle = rememberAreAppIconsRound()
    val keyCorner = if (useCapsuleStyle) 50.dp else 10.dp

    if (isMinimized) {
        Surface(
            color = colors.equalsKeyBg,
            shape = CircleShape,
            shadowElevation = 10.dp,
            border = BorderStroke(1.5.dp, colors.operatorKeyText.copy(alpha = 0.6f)),
            modifier = Modifier
                .size(52.dp)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onDrag(dragAmount.x, dragAmount.y)
                    }
                }
                .clickable { onToggleMinimize() }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Calculate,
                    contentDescription = "Expand Floating Calculator",
                    tint = colors.equalsKeyText,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        return
    }

    val formattedExpr = remember(expression, numberingSystem) {
        NumberFormatter.formatExpression(expression, numberingSystem).formattedText
    }
    val formattedFinal = remember(finalResult, numberingSystem) {
        NumberFormatter.formatNumber(finalResult, numberingSystem)
    }
    val formattedPreview = remember(previewResult, numberingSystem) {
        NumberFormatter.formatNumber(previewResult, numberingSystem)
    }

    Surface(
        color = colors.background.copy(alpha = 0.96f),
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 14.dp,
        border = BorderStroke(1.dp, colors.operatorKeyText.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Draggable Title Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onDrag(dragAmount.x, dragAmount.y)
                        }
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DragIndicator,
                        contentDescription = "Drag",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Calc",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary
                    )
                    Surface(
                        color = if (isScientific) colors.operatorKeyBg else colors.functionKeyBg,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onToggleScientific() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Science,
                                contentDescription = "Toggle Scientific",
                                tint = if (isScientific) colors.operatorKeyText else colors.functionKeyText,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (isScientific) "Sci" else "Std",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isScientific) colors.operatorKeyText else colors.functionKeyText
                            )
                        }
                    }
                    if (isScientific) {
                        Surface(
                            color = colors.functionKeyBg,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onToggleAngleMode() }
                        ) {
                            Text(
                                text = if (isDegreeMode) "DEG" else "RAD",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.operatorKeyText,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    FloatingHeaderIcon(Icons.Default.OpenInFull, "Full Screen", colors.textPrimary, onExpandToApp)
                    FloatingHeaderIcon(Icons.Default.Remove, "Minimize", colors.textPrimary, onToggleMinimize)
                    FloatingHeaderIcon(Icons.Default.Close, "Close", colors.clearKeyText, onClose)
                }
            }

            // Compact Display Card
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = formattedExpr.ifEmpty { "0" },
                        fontSize = if (isResultCalculated) 15.sp else 24.sp,
                        fontWeight = if (isResultCalculated) FontWeight.Normal else FontWeight.SemiBold,
                        color = if (isResultCalculated) colors.textSecondary else colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        modifier = Modifier.height(24.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        when {
                            errorMessage != null -> Text(
                                text = errorMessage,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            isResultCalculated && formattedFinal.isNotEmpty() -> Text(
                                text = "= $formattedFinal",
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            formattedPreview.isNotEmpty() -> Text(
                                text = "= $formattedPreview",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Normal,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Optional Compact Scientific Row
            AnimatedVisibility(
                visible = isScientific,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        FloatingKey("sin", colors.functionKeyBg, colors.functionKeyText, keyCorner, Modifier.weight(1f), 11.5f) { onKey("sin(") }
                        FloatingKey("cos", colors.functionKeyBg, colors.functionKeyText, keyCorner, Modifier.weight(1f), 11.5f) { onKey("cos(") }
                        FloatingKey("tan", colors.functionKeyBg, colors.functionKeyText, keyCorner, Modifier.weight(1f), 11.5f) { onKey("tan(") }
                        FloatingKey("log", colors.functionKeyBg, colors.functionKeyText, keyCorner, Modifier.weight(1f), 11.5f) { onKey("log(") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        FloatingKey("√", colors.functionKeyBg, colors.functionKeyText, keyCorner, Modifier.weight(1f), 13f) { onKey("√(") }
                        FloatingKey("xʸ", colors.functionKeyBg, colors.functionKeyText, keyCorner, Modifier.weight(1f), 12f) { onKey("^") }
                        FloatingKey("π", colors.functionKeyBg, colors.functionKeyText, keyCorner, Modifier.weight(1f), 13f) { onKey("π") }
                        FloatingKey("ln", colors.functionKeyBg, colors.functionKeyText, keyCorner, Modifier.weight(1f), 11.5f) { onKey("ln(") }
                    }
                }
            }

            HorizontalDivider(color = colors.textSecondary.copy(alpha = 0.16f), thickness = 1.dp)

            // Compact 4x5 Standard Keypad
            val rows = listOf(
                listOf("AC", "()", "%", "÷"),
                listOf("7", "8", "9", "×"),
                listOf("4", "5", "6", "−"),
                listOf("1", "2", "3", "+"),
                listOf("0", ".", "DEL", "=")
            )

            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    row.forEach { key ->
                        val (bg, fg) = floatingKeyColors(key, colors)
                        FloatingKey(
                            label = if (key == "DEL") "" else key,
                            icon = if (key == "DEL") Icons.AutoMirrored.Filled.Backspace else null,
                            bg = bg,
                            fg = fg,
                            corner = keyCorner,
                            modifier = Modifier.weight(1f),
                            fontSizeSp = if (key in listOf("AC", "()", "%")) 14f else 17f,
                            onClick = { onKey(key) }
                        )
                    }
                }
            }
        }
    }
}

private fun floatingKeyColors(key: String, colors: CalculatorColors): Pair<Color, Color> = when (key) {
    "AC" -> colors.clearKeyBg to colors.clearKeyText
    "=" -> colors.equalsKeyBg to colors.equalsKeyText
    "÷", "×", "−", "+" -> colors.operatorKeyBg to colors.operatorKeyText
    "()", "%", "DEL" -> colors.functionKeyBg to colors.functionKeyText
    else -> colors.numberKeyBg to colors.numberKeyText
}

@Composable
private fun FloatingHeaderIcon(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun FloatingKey(
    label: String,
    bg: Color,
    fg: Color,
    corner: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    fontSizeSp: Float = 16f,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(shape)
            .background(bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = "Backspace",
                tint = fg,
                modifier = Modifier.size(17.dp)
            )
        } else {
            Text(
                text = label,
                fontSize = fontSizeSp.sp,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1
            )
        }
    }
}
