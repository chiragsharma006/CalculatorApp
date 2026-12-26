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
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.calculator.app.data.local.CalculationRecord
import com.calculator.app.data.preferences.LocalNumberingSystem
import com.calculator.app.domain.format.NumberFormatter
import com.calculator.app.ui.CalculatorAction
import com.calculator.app.ui.CalculatorState
import com.calculator.app.ui.CalculatorViewModel
import com.calculator.app.ui.components.ClipboardHelper
import com.calculator.app.ui.components.KeypadSection
import com.calculator.app.ui.components.LazyListBoundaryHaptics
import com.calculator.app.ui.components.ScienceModeToggleButton
import com.calculator.app.ui.theme.CalculatorTheme
import com.calculator.app.ui.theme.LocalCalculatorColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Foreground overlay service providing a draggable, resizeable floating calculator
 * that mirrors the main calculator layout, buttons, and scientific functions.
 */
class FloatingCalculatorService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var overlayView: ComposeView
    private lateinit var overlayParams: WindowManager.LayoutParams
    private lateinit var lifecycleOwner: OverlayLifecycleOwner
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var viewModel: CalculatorViewModel
    private var isMinimized by mutableStateOf(false)
    private var expandedWidthPx = 0
    private var expandedHeightPx = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val repository = (application as CalculatorApplication).repository
        viewModel = CalculatorViewModel(repository, externalScope = serviceScope)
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
        val (minW, maxW, minH, maxH) = sizeBoundsPx()
        expandedWidthPx = (312f * density).roundToInt().coerceIn(minW, maxW)
        expandedHeightPx = (468f * density).roundToInt().coerceIn(minH, maxH)

        overlayParams = WindowManager.LayoutParams(
            expandedWidthPx,
            expandedHeightPx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = ((metrics.widthPixels - expandedWidthPx) / 2).coerceAtLeast(0)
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
                val state by viewModel.state.collectAsState()
                CalculatorTheme(themeMode = state.themeMode) {
                    CompositionLocalProvider(LocalNumberingSystem provides state.numberingSystem) {
                        FloatingCalculatorCard(
                            state = state,
                            isMinimized = isMinimized,
                            touchSlopPx = ViewConfiguration.get(this@FloatingCalculatorService).scaledTouchSlop.toFloat(),
                            currentWindowOrigin = { overlayParams.x to overlayParams.y },
                            currentWindowSize = { expandedWidthPx to expandedHeightPx },
                            onMoveTo = { targetX, targetY -> moveOverlayTo(targetX, targetY) },
                            onResizeTo = { targetW, targetH -> resizeOverlayTo(targetW, targetH) },
                            onToggleMinimize = {
                                isMinimized = !isMinimized
                                resizeWindowForMode(isMinimized)
                            },
                            onExpandToApp = { expandBackToApp() },
                            onClose = { stopSelf() },
                            onAction = viewModel::onAction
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
                        viewModel.onAction(CalculatorAction.ReplaceExpression(incomingExpr, incomingExpr.length))
                    }
                }
                if (intent.hasExtra(EXTRA_DEGREE_MODE)) {
                    val wantDeg = intent.getBooleanExtra(EXTRA_DEGREE_MODE, true)
                    if (viewModel.state.value.isDegreeMode != wantDeg) {
                        viewModel.onAction(CalculatorAction.ToggleAngleMode)
                    }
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

    private fun sizeBoundsPx(): List<Int> {
        val metrics = resources.displayMetrics
        val density = metrics.density
        val minW = (244f * density).roundToInt().coerceAtMost((metrics.widthPixels * 0.85f).roundToInt())
        val maxW = minOf((460f * density).roundToInt(), (metrics.widthPixels * 0.94f).roundToInt()).coerceAtLeast(minW)
        val minH = (348f * density).roundToInt().coerceAtMost((metrics.heightPixels * 0.82f).roundToInt())
        val maxH = minOf((640f * density).roundToInt(), (metrics.heightPixels * 0.86f).roundToInt()).coerceAtLeast(minH)
        return listOf(minW, maxW, minH, maxH)
    }

    private fun moveOverlayTo(targetX: Int, targetY: Int) {
        if (!::overlayView.isInitialized || !overlayView.isAttachedToWindow) return
        val metrics = resources.displayMetrics
        val viewWidth = overlayView.width.takeIf { it > 0 } ?: overlayParams.width
        val viewHeight = overlayView.height.takeIf { it > 0 } ?: overlayParams.height
        val maxX = (metrics.widthPixels - viewWidth).coerceAtLeast(0)
        val maxY = (metrics.heightPixels - viewHeight).coerceAtLeast(0)
        overlayParams.x = targetX.coerceIn(0, maxX)
        overlayParams.y = targetY.coerceIn(0, maxY)
        try {
            windowManager.updateViewLayout(overlayView, overlayParams)
        } catch (_: Exception) {
        }
    }

    private fun resizeOverlayTo(targetW: Int, targetH: Int) {
        if (!::overlayView.isInitialized || !overlayView.isAttachedToWindow || isMinimized) return
        val metrics = resources.displayMetrics
        val (minW, maxW, minH, maxH) = sizeBoundsPx()
        expandedWidthPx = targetW.coerceIn(minW, maxW)
        expandedHeightPx = targetH.coerceIn(minH, maxH)
        overlayParams.width = expandedWidthPx
        overlayParams.height = expandedHeightPx
        overlayParams.x = overlayParams.x.coerceIn(0, (metrics.widthPixels - expandedWidthPx).coerceAtLeast(0))
        overlayParams.y = overlayParams.y.coerceIn(0, (metrics.heightPixels - expandedHeightPx).coerceAtLeast(0))
        try {
            windowManager.updateViewLayout(overlayView, overlayParams)
        } catch (_: Exception) {
        }
    }

    private fun resizeWindowForMode(minimized: Boolean) {
        if (!::overlayView.isInitialized || !overlayView.isAttachedToWindow) return
        val metrics = resources.displayMetrics
        val density = metrics.density
        if (minimized) {
            overlayParams.width = WindowManager.LayoutParams.WRAP_CONTENT
            overlayParams.height = WindowManager.LayoutParams.WRAP_CONTENT
            val bubblePx = (52f * density).roundToInt()
            overlayParams.x = overlayParams.x.coerceIn(0, (metrics.widthPixels - bubblePx).coerceAtLeast(0))
            overlayParams.y = overlayParams.y.coerceIn(0, (metrics.heightPixels - bubblePx).coerceAtLeast(0))
        } else {
            val (minW, maxW, minH, maxH) = sizeBoundsPx()
            expandedWidthPx = expandedWidthPx.coerceIn(minW, maxW)
            expandedHeightPx = expandedHeightPx.coerceIn(minH, maxH)
            overlayParams.width = expandedWidthPx
            overlayParams.height = expandedHeightPx
            overlayParams.x = overlayParams.x.coerceIn(0, (metrics.widthPixels - expandedWidthPx).coerceAtLeast(0))
            overlayParams.y = overlayParams.y.coerceIn(0, (metrics.heightPixels - expandedHeightPx).coerceAtLeast(0))
        }
        try {
            windowManager.updateViewLayout(overlayView, overlayParams)
        } catch (_: Exception) {
        }
    }

    private fun expandBackToApp() {
        val currentState = viewModel.state.value
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_RESTORE_EXPRESSION, currentState.expression)
            putExtra(MainActivity.EXTRA_RESTORE_DEGREE_MODE, currentState.isDegreeMode)
        }
        startActivity(intent)
        stopSelf()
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

        fun createAppDetailsIntent(context: Context): Intent =
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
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

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun FloatingCalculatorCard(
    state: CalculatorState,
    isMinimized: Boolean,
    touchSlopPx: Float,
    currentWindowOrigin: () -> Pair<Int, Int>,
    currentWindowSize: () -> Pair<Int, Int>,
    onMoveTo: (Int, Int) -> Unit,
    onResizeTo: (Int, Int) -> Unit,
    onToggleMinimize: () -> Unit,
    onExpandToApp: () -> Unit,
    onClose: () -> Unit,
    onAction: (CalculatorAction) -> Unit
) {
    val colors = LocalCalculatorColors.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    if (isMinimized) {
        var downRawX = 0f
        var downRawY = 0f
        var startOriginX = 0
        var startOriginY = 0
        var isDragging = false

        Surface(
            color = colors.equalsKeyBg,
            shape = CircleShape,
            shadowElevation = 10.dp,
            border = BorderStroke(1.5.dp, colors.operatorKeyText.copy(alpha = 0.6f)),
            modifier = Modifier
                .size(52.dp)
                .pointerInteropFilter { event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            downRawX = event.rawX
                            downRawY = event.rawY
                            val origin = currentWindowOrigin()
                            startOriginX = origin.first
                            startOriginY = origin.second
                            isDragging = false
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = event.rawX - downRawX
                            val dy = event.rawY - downRawY
                            if (!isDragging && hypot(dx, dy) > touchSlopPx) {
                                isDragging = true
                            }
                            if (isDragging) {
                                onMoveTo(startOriginX + dx.roundToInt(), startOriginY + dy.roundToInt())
                            }
                            true
                        }
                        MotionEvent.ACTION_UP -> {
                            if (!isDragging) {
                                onToggleMinimize()
                            }
                            true
                        }
                        else -> false
                    }
                }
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

    var modeSwitchCount by remember { mutableIntStateOf(0) }
    var isHistoryOpen by remember { mutableStateOf(false) }

    val wrappedAction: (CalculatorAction) -> Unit = { action ->
        if (action is CalculatorAction.ToggleScientificMode) {
            modeSwitchCount++
        }
        onAction(action)
    }

    val formattedExpr = remember(state.expression, state.numberingSystem) {
        NumberFormatter.formatExpression(state.expression, state.numberingSystem).formattedText
    }
    val formattedFinal = remember(state.finalResult, state.numberingSystem) {
        NumberFormatter.formatNumber(state.finalResult, state.numberingSystem)
    }
    val formattedPreview = remember(state.previewResult, state.numberingSystem) {
        NumberFormatter.formatNumber(state.previewResult, state.numberingSystem)
    }

    val exprScrollState = rememberScrollState()
    LaunchedEffect(formattedExpr) {
        exprScrollState.scrollTo(exprScrollState.maxValue)
    }

    Surface(
        color = colors.background,
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 18.dp,
        border = BorderStroke(1.dp, colors.textSecondary.copy(alpha = 0.2f)),
        modifier = Modifier.fillMaxSize()
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val uiScale = minOf(maxWidth / 348.dp, maxHeight / 560.dp).coerceIn(0.62f, 1.05f)
            val displayHeight = (maxHeight * 0.19f).coerceIn(64.dp, 120.dp)
            val hPad = (8f * uiScale).dp

            var moveDownRawX = 0f
            var moveDownRawY = 0f
            var moveStartX = 0
            var moveStartY = 0

            var resizeDownRawX = 0f
            var resizeDownRawY = 0f
            var resizeStartW = 0
            var resizeStartH = 0

            Column(modifier = Modifier.fillMaxSize()) {
                // Minimalist Drag Header + Window Controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((28f * uiScale).coerceIn(24f, 32f).dp)
                        .padding(horizontal = hPad),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .pointerInteropFilter { event ->
                                when (event.actionMasked) {
                                    MotionEvent.ACTION_DOWN -> {
                                        moveDownRawX = event.rawX
                                        moveDownRawY = event.rawY
                                        val origin = currentWindowOrigin()
                                        moveStartX = origin.first
                                        moveStartY = origin.second
                                        true
                                    }
                                    MotionEvent.ACTION_MOVE -> {
                                        val dx = event.rawX - moveDownRawX
                                        val dy = event.rawY - moveDownRawY
                                        onMoveTo(moveStartX + dx.roundToInt(), moveStartY + dy.roundToInt())
                                        true
                                    }
                                    else -> false
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DragIndicator,
                            contentDescription = "Move Window",
                            tint = colors.textSecondary.copy(alpha = 0.7f),
                            modifier = Modifier.size((15f * uiScale).coerceAtLeast(12f).dp)
                        )
                        Text(
                            text = "Calculator",
                            fontSize = (11.5f * uiScale).coerceAtLeast(9.5f).sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textSecondary.copy(alpha = 0.8f),
                            maxLines = 1
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy((2f * uiScale).dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FloatingHeaderIcon(Icons.Default.OpenInFull, "Full Screen", colors.textPrimary, uiScale, onExpandToApp)
                        FloatingHeaderIcon(Icons.Default.Remove, "Minimize", colors.textPrimary, uiScale, onToggleMinimize)
                        FloatingHeaderIcon(Icons.Default.Close, "Close", colors.clearKeyText, uiScale, onClose)
                    }
                }

                if (isHistoryOpen) {
                    FloatingHistoryView(
                        historyList = state.historyList,
                        numberingSystem = state.numberingSystem,
                        uiScale = uiScale,
                        onSelectExpression = { record, reuseResult ->
                            onAction(CalculatorAction.HistoryItemClicked(record, reuseResult))
                            isHistoryOpen = false
                        },
                        onDeleteRecord = { record ->
                            onAction(CalculatorAction.DeleteHistoryItem(record))
                        },
                        onClearAll = {
                            onAction(CalculatorAction.ClearAllHistory)
                        },
                        onCloseHistory = { isHistoryOpen = false },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                } else {
                    // Clean Full-Bleed Display Area (matching DisplaySection)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(displayHeight)
                            .padding(horizontal = (14f * uiScale).dp, vertical = (4f * uiScale).dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                val textToCopy = if (state.isResultCalculated && state.finalResult.isNotEmpty()) {
                                    state.finalResult
                                } else {
                                    state.expression
                                }
                                if (textToCopy.isNotEmpty()) {
                                    ClipboardHelper.copy(context, textToCopy)
                                }
                            },
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        val exprFontSp = if (state.isResultCalculated) 26f * uiScale else 38f * uiScale
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(exprScrollState),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Text(
                                text = formattedExpr.ifEmpty { "0" },
                                fontSize = exprFontSp.coerceAtLeast(18f).sp,
                                fontWeight = FontWeight.Medium,
                                color = if (state.expression.isEmpty()) colors.textSecondary.copy(alpha = 0.5f)
                                else if (state.isResultCalculated) colors.textSecondary
                                else colors.textPrimary,
                                maxLines = 1,
                                textAlign = TextAlign.End
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((34f * uiScale).coerceIn(22f, 44f).dp),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            when {
                                state.errorMessage != null -> Text(
                                    text = state.errorMessage,
                                    fontSize = (18f * uiScale).coerceAtLeast(12f).sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                state.isResultCalculated && formattedFinal.isNotEmpty() -> Text(
                                    text = "= $formattedFinal",
                                    fontSize = (32f * uiScale).coerceAtLeast(19f).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                formattedPreview.isNotEmpty() -> Text(
                                    text = "= $formattedPreview",
                                    fontSize = (22f * uiScale).coerceAtLeast(14f).sp,
                                    fontWeight = FontWeight.Normal,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Minimalist Icon-Only Utility Bar (matching Main Calculator)
                    val barHeight = (34f * uiScale).coerceIn(26f, 38f).dp
                    val iconSize = (20f * uiScale).coerceIn(16f, 22f).dp
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = hPad, vertical = (2f * uiScale).dp)
                            .height(barHeight),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy((4f * uiScale).dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FloatingUtilityIcon(
                                icon = Icons.Default.History,
                                contentDescription = "History",
                                tint = colors.textPrimary,
                                iconSize = iconSize,
                                modifier = Modifier.size(barHeight)
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                isHistoryOpen = true
                            }

                            ScienceModeToggleButton(
                                isScientificMode = state.isScientificMode,
                                modeSwitchCount = modeSwitchCount,
                                onClick = { wrappedAction(CalculatorAction.ToggleScientificMode) },
                                iconSize = iconSize,
                                showBackground = false,
                                colors = colors,
                                modifier = Modifier.size(barHeight)
                            )
                        }

                        FloatingUtilityIcon(
                            icon = Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = "Backspace",
                            tint = colors.textPrimary,
                            iconSize = iconSize,
                            modifier = Modifier.size(width = (44f * uiScale).coerceAtLeast(34f).dp, height = barHeight)
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            wrappedAction(CalculatorAction.Backspace)
                        }
                    }

                    HorizontalDivider(
                        color = colors.textSecondary.copy(alpha = 0.35f),
                        thickness = 1.5.dp,
                        modifier = Modifier.padding(horizontal = hPad, vertical = (2f * uiScale).dp)
                    )

                    // Morphing Standard (4x5) <-> Scientific (5x7) Keypad identical to Main Calculator
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        KeypadSection(
                            onAction = wrappedAction,
                            isScientificMode = state.isScientificMode,
                            isDegreeMode = state.isDegreeMode,
                            isInvMode = state.isInvMode,
                            isHypMode = state.isHypMode,
                            modeSwitchCount = modeSwitchCount,
                            isLandscape = false,
                            availableKeypadHeight = maxHeight,
                            fontScale = uiScale,
                            horizontalPaddingOverride = hPad,
                            useInlineTrigMenu = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Bottom-right Corner Resize Grip
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(width = 34.dp, height = 22.dp)
                    .pointerInteropFilter { event ->
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                resizeDownRawX = event.rawX
                                resizeDownRawY = event.rawY
                                val size = currentWindowSize()
                                resizeStartW = size.first
                                resizeStartH = size.second
                                true
                            }
                            MotionEvent.ACTION_MOVE -> {
                                val dx = event.rawX - resizeDownRawX
                                val dy = event.rawY - resizeDownRawY
                                onResizeTo(resizeStartW + dx.roundToInt(), resizeStartH + dy.roundToInt())
                                true
                            }
                            else -> false
                        }
                    },
                contentAlignment = Alignment.BottomEnd
            ) {
                Canvas(
                    modifier = Modifier
                        .padding(end = 7.dp, bottom = 6.dp)
                        .size(11.dp)
                ) {
                    val cornerPath = Path().apply {
                        moveTo(size.width * 0.25f, size.height)
                        lineTo(size.width * 0.78f, size.height)
                        quadraticTo(size.width, size.height, size.width, size.height * 0.78f)
                        lineTo(size.width, size.height * 0.25f)
                    }
                    drawPath(
                        path = cornerPath,
                        color = colors.textSecondary.copy(alpha = 0.5f),
                        style = Stroke(
                            width = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                    drawLine(
                        color = colors.textSecondary.copy(alpha = 0.38f),
                        start = Offset(size.width * 0.45f, size.height * 0.72f),
                        end = Offset(size.width * 0.72f, size.height * 0.45f),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingHistoryView(
    historyList: List<CalculationRecord>,
    numberingSystem: com.calculator.app.data.preferences.NumberingSystem,
    uiScale: Float,
    onSelectExpression: (CalculationRecord, Boolean) -> Unit,
    onDeleteRecord: (CalculationRecord) -> Unit,
    onClearAll: () -> Unit,
    onCloseHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCalculatorColors.current
    val pad = (10f * uiScale).dp

    Column(modifier = modifier.padding(horizontal = pad, vertical = (4f * uiScale).dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size((18f * uiScale).coerceAtLeast(15f).dp)
                )
                Text(
                    text = "History",
                    fontSize = (16f * uiScale).coerceAtLeast(14f).sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (historyList.isNotEmpty()) {
                    FloatingUtilityIcon(
                        icon = Icons.Default.Delete,
                        contentDescription = "Clear history",
                        tint = MaterialTheme.colorScheme.error,
                        iconSize = (18f * uiScale).coerceAtLeast(15f).dp,
                        modifier = Modifier.size(28.dp),
                        onClick = onClearAll
                    )
                }
                FloatingUtilityIcon(
                    icon = Icons.Default.Close,
                    contentDescription = "Close history",
                    tint = colors.textSecondary,
                    iconSize = (19f * uiScale).coerceAtLeast(16f).dp,
                    modifier = Modifier.size(28.dp),
                    onClick = onCloseHistory
                )
            }
        }

        HorizontalDivider(
            color = colors.textSecondary.copy(alpha = 0.16f),
            modifier = Modifier.padding(vertical = 4.dp)
        )

        if (historyList.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No history yet",
                    fontSize = (14f * uiScale).coerceAtLeast(12f).sp,
                    color = colors.textSecondary
                )
            }
        } else {
            val listState = rememberLazyListState()
            LazyListBoundaryHaptics(listState)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 10.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(historyList, key = { it.id }) { record ->
                    val expr = remember(record.expression, numberingSystem) {
                        NumberFormatter.formatExpression(record.expression, numberingSystem).formattedText
                    }
                    val res = remember(record.result, numberingSystem) {
                        NumberFormatter.formatNumber(record.result, numberingSystem)
                    }
                    Surface(
                        color = colors.functionKeyBg.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSelectExpression(record, false) }
                            ) {
                                Text(
                                    text = expr,
                                    fontSize = (14f * uiScale).coerceAtLeast(12f).sp,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "= $res",
                                    fontSize = (17f * uiScale).coerceAtLeast(14f).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.operatorKeyText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable { onSelectExpression(record, true) }
                                )
                            }
                            FloatingUtilityIcon(
                                icon = Icons.Default.Close,
                                contentDescription = "Delete",
                                tint = colors.textSecondary.copy(alpha = 0.6f),
                                iconSize = 15.dp,
                                modifier = Modifier.size(24.dp)
                            ) {
                                onDeleteRecord(record)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingHeaderIcon(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    uiScale: Float,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size((24f * uiScale).coerceIn(20f, 28f).dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size((15f * uiScale).coerceIn(13f, 17f).dp)
        )
    }
}

@Composable
private fun FloatingUtilityIcon(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    iconSize: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}
