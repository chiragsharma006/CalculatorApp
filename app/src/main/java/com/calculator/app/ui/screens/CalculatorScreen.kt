package com.calculator.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calculator.app.data.repository.AppUpdateInfo
import com.calculator.app.data.repository.AppUpdateRepository
import com.calculator.app.data.repository.UpdateCheckResult
import com.calculator.app.floating.FloatingCalculatorService
import com.calculator.app.ui.CalculatorAction
import com.calculator.app.ui.CalculatorState
import com.calculator.app.ui.CalculatorTab
import com.calculator.app.ui.components.AngleModeToggleSwitch
import com.calculator.app.ui.components.AppInfoDialog
import com.calculator.app.ui.components.AppUpdateDialog
import com.calculator.app.ui.components.CalculatorButton
import com.calculator.app.ui.components.ClipboardHelper
import com.calculator.app.ui.components.DisplaySection
import com.calculator.app.ui.components.HistoryBottomSheet
import com.calculator.app.ui.components.KeypadSection
import com.calculator.app.ui.components.NumberFormatDialog
import com.calculator.app.ui.components.ScienceModeToggleButton
import com.calculator.app.ui.components.ThemeSelectionDialog
import com.calculator.app.ui.navigation.AppScreen
import com.calculator.app.ui.screens.tools.ToolsHubContent
import com.calculator.app.ui.theme.CalculatorColors
import com.calculator.app.ui.theme.LocalCalculatorColors
import com.calculator.app.ui.theme.dropdownColors
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScreen(
    state: CalculatorState,
    onAction: (CalculatorAction) -> Unit,
    onOpenToolsHub: () -> Unit = {},
    onOpenToolScreen: (AppScreen) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalCalculatorColors.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    var isMenuExpanded by remember { mutableStateOf(false) }

    val updateRepo = remember { AppUpdateRepository(context) }
    val installedVersion = remember { updateRepo.getInstalledVersionName() }
    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var isCheckingUpdate by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(1500)
        when (val result = updateRepo.checkForUpdate(force = false)) {
            is UpdateCheckResult.UpdateAvailable -> {
                availableUpdate = result.info
                showUpdateDialog = true
            }
            else -> Unit
        }
    }

    val openUpdateDownload: (AppUpdateInfo) -> Unit = { info ->
        val targetUrl = info.apkDownloadUrl ?: info.releasePageUrl
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to open browser", Toast.LENGTH_SHORT).show()
        }
    }

    val checkForUpdatesManually: () -> Unit = {
        if (!isCheckingUpdate) {
            isCheckingUpdate = true
            coroutineScope.launch {
                try {
                    when (val result = updateRepo.checkForUpdate(force = true)) {
                        is UpdateCheckResult.UpdateAvailable -> {
                            availableUpdate = result.info
                            showUpdateDialog = true
                        }
                        is UpdateCheckResult.UpToDate -> {
                            availableUpdate = null
                            Toast.makeText(
                                context,
                                "You're on the latest version (v${result.currentVersion})",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        is UpdateCheckResult.Error -> {
                            Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                        }
                    }
                } finally {
                    isCheckingUpdate = false
                }
            }
        }
    }

    val startFloatingWindow: () -> Unit = {
        val exprToPass = if (state.isResultCalculated && state.finalResult.isNotEmpty() && state.finalResult != "Error") {
            state.finalResult
        } else {
            state.expression
        }
        FloatingCalculatorService.start(
            context = context,
            expression = exprToPass,
            isDegreeMode = state.isDegreeMode,
            ansValue = state.lastAnswer ?: 0.0
        )
        (context as? Activity)?.moveTaskToBack(true)
    }

    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (FloatingCalculatorService.canDrawOverlays(context)) {
            startFloatingWindow()
        }
    }

    val onOpenFloatingWindow: () -> Unit = {
        if (FloatingCalculatorService.canDrawOverlays(context)) {
            startFloatingWindow()
        } else {
            Toast.makeText(
                context,
                "Allow 'Display over other apps' for Floating Calculator",
                Toast.LENGTH_LONG
            ).show()
            try {
                overlayPermissionLauncher.launch(FloatingCalculatorService.createOverlayPermissionIntent(context))
            } catch (_: Exception) {
                Toast.makeText(context, "Unable to open overlay permission settings", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Tracks user-initiated Standard <-> Scientific switches so mode toggle button animates only after taps
    var modeSwitchCount by remember { mutableIntStateOf(0) }
    val keypadAction: (CalculatorAction) -> Unit = { action ->
        if (action is CalculatorAction.ToggleScientificMode) {
            modeSwitchCount++
        }
        onAction(action)
    }

    val pagerState = rememberPagerState(
        initialPage = state.activeTab.ordinal,
        pageCount = { CalculatorTab.entries.size }
    )

    val openToolsTab: () -> Unit = {
        onAction(CalculatorAction.SelectTab(CalculatorTab.TOOLS))
        if (state.activeTab == CalculatorTab.TOOLS && pagerState.currentPage != CalculatorTab.TOOLS.ordinal) {
            coroutineScope.launch {
                pagerState.animateScrollToPage(
                    page = CalculatorTab.TOOLS.ordinal,
                    animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    val backToCalculator: () -> Unit = {
        onAction(CalculatorAction.SelectTab(CalculatorTab.CALCULATOR))
        if (state.activeTab == CalculatorTab.CALCULATOR && pagerState.currentPage != CalculatorTab.CALCULATOR.ordinal) {
            coroutineScope.launch {
                pagerState.animateScrollToPage(
                    page = CalculatorTab.CALCULATOR.ordinal,
                    animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    // Keep ViewModel synced when user finishes swiping between Calculator <-> Tools
    LaunchedEffect(pagerState.settledPage) {
        val settledTab = CalculatorTab.entries[pagerState.settledPage]
        if (state.activeTab != settledTab) {
            onAction(CalculatorAction.SelectTab(settledTab))
        }
    }

    // Clear focus when entering/leaving Tools so soft keyboard & text cursors don't collide
    LaunchedEffect(pagerState.currentPage) {
        focusManager.clearFocus()
    }

    // Sync state.activeTab changes with smooth single-owner pager animation
    LaunchedEffect(state.activeTab) {
        if (pagerState.targetPage != state.activeTab.ordinal) {
            pagerState.animateScrollToPage(
                page = state.activeTab.ordinal,
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
            )
        }
    }

    // Auto-enable scientific mode when rotating to landscape (unless user is on Tools tab)
    LaunchedEffect(isLandscape) {
        if (isLandscape && !state.isScientificMode && state.activeTab == CalculatorTab.CALCULATOR) {
            onAction(CalculatorAction.ToggleScientificMode)
        }
    }

    // Pressing Back from Tools tab swipes back cleanly to Calculator
    BackHandler(enabled = pagerState.currentPage == CalculatorTab.TOOLS.ordinal) {
        backToCalculator()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        // Swipeable 2-Page Pager: 0 = Calculator (Standard / Scientific), 1 = Tools
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(colors.background)
        ) { page ->
            if (page == 0) {
                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left 40%: Display Area + Row 1 Utility Controls
                        Column(
                            modifier = Modifier
                                .weight(0.40f)
                                .fillMaxHeight()
                                .padding(start = 12.dp, end = 6.dp, bottom = 6.dp),
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                DisplaySection(
                                    expression = state.expression,
                                    previewResult = state.previewResult,
                                    finalResult = state.finalResult,
                                    errorMessage = state.errorMessage,
                                    isResultCalculated = state.isResultCalculated,
                                    cursorIndex = state.cursorIndex,
                                    onCursorChange = { onAction(CalculatorAction.MoveCursor(it)) },
                                    numberingSystem = state.numberingSystem,
                                    isLandscape = true,
                                    onCut = { onAction(CalculatorAction.Cut) },
                                    onCopy = {
                                        val text = if (state.isResultCalculated && state.finalResult.isNotEmpty()) state.finalResult else state.expression
                                        ClipboardHelper.copy(context, text)
                                    },
                                    onPaste = { text ->
                                        val sanitized = ClipboardHelper.sanitizeCalculatorPaste(text)
                                        if (sanitized.isEmpty()) {
                                            Toast.makeText(context, "No valid number or expression in clipboard", Toast.LENGTH_SHORT).show()
                                        } else {
                                            onAction(CalculatorAction.Paste(sanitized))
                                        }
                                    },
                                    onReplaceExpression = { text, idx ->
                                        onAction(CalculatorAction.ReplaceExpression(text, idx))
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            CalculatorUtilityRow(
                                isScientificMode = state.isScientificMode,
                                modeSwitchCount = modeSwitchCount,
                                isMenuExpanded = isMenuExpanded,
                                onToggleMenu = { isMenuExpanded = it },
                                hasUpdateBadge = availableUpdate != null,
                                onOpenFloatingWindow = onOpenFloatingWindow,
                                onOpenHistory = { onAction(CalculatorAction.ToggleHistorySheet(true)) },
                                onToggleScientific = { keypadAction(CalculatorAction.ToggleScientificMode) },
                                onOpenTools = openToolsTab,
                                onBackspace = { onAction(CalculatorAction.Backspace) },
                                isLandscape = true,
                                colors = colors,
                                menuContent = {
                                    CalculatorOptionsMenu(
                                        expanded = isMenuExpanded,
                                        onDismiss = { isMenuExpanded = false },
                                        state = state,
                                        onAction = onAction,
                                        installedVersion = installedVersion,
                                        availableUpdate = availableUpdate,
                                        isCheckingUpdate = isCheckingUpdate,
                                        onCheckForUpdates = checkForUpdatesManually,
                                        colors = colors
                                    )
                                }
                            )
                        }

                        VerticalDivider(
                            color = colors.textSecondary.copy(alpha = 0.35f),
                            thickness = 2.dp,
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(vertical = 8.dp)
                        )

                        // Right 60%: Keypad Area
                        Box(
                            modifier = Modifier
                                .weight(0.60f)
                                .fillMaxHeight()
                                .padding(start = 6.dp, end = 12.dp, bottom = 4.dp)
                        ) {
                            KeypadSection(
                                onAction = keypadAction,
                                isScientificMode = state.isScientificMode,
                                isDegreeMode = state.isDegreeMode,
                                isInvMode = state.isInvMode,
                                isHypMode = state.isHypMode,
                                modeSwitchCount = modeSwitchCount,
                                isLandscape = true,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                } else {
                    // Portrait: Full-bleed Display + Row 1 Utility Bar ([⋮, History, Sci/Std, Tools] | [⌫]) + Divider + Keypad
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.BottomEnd
                        ) {
                            DisplaySection(
                                expression = state.expression,
                                previewResult = state.previewResult,
                                finalResult = state.finalResult,
                                errorMessage = state.errorMessage,
                                isResultCalculated = state.isResultCalculated,
                                cursorIndex = state.cursorIndex,
                                onCursorChange = { onAction(CalculatorAction.MoveCursor(it)) },
                                numberingSystem = state.numberingSystem,
                                isLandscape = false,
                                onCut = { onAction(CalculatorAction.Cut) },
                                onCopy = {
                                    val text = if (state.isResultCalculated && state.finalResult.isNotEmpty()) state.finalResult else state.expression
                                    ClipboardHelper.copy(context, text)
                                },
                                onPaste = { text ->
                                    val sanitized = ClipboardHelper.sanitizeCalculatorPaste(text)
                                    if (sanitized.isEmpty()) {
                                        Toast.makeText(context, "No valid number or expression in clipboard", Toast.LENGTH_SHORT).show()
                                    } else {
                                        onAction(CalculatorAction.Paste(sanitized))
                                    }
                                },
                                onReplaceExpression = { text, idx ->
                                    onAction(CalculatorAction.ReplaceExpression(text, idx))
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        CalculatorUtilityRow(
                            isScientificMode = state.isScientificMode,
                            modeSwitchCount = modeSwitchCount,
                            isMenuExpanded = isMenuExpanded,
                            onToggleMenu = { isMenuExpanded = it },
                            hasUpdateBadge = availableUpdate != null,
                            onOpenFloatingWindow = onOpenFloatingWindow,
                            onOpenHistory = { onAction(CalculatorAction.ToggleHistorySheet(true)) },
                            onToggleScientific = { keypadAction(CalculatorAction.ToggleScientificMode) },
                            onOpenTools = openToolsTab,
                            onBackspace = { onAction(CalculatorAction.Backspace) },
                            isLandscape = false,
                            colors = colors,
                            menuContent = {
                                CalculatorOptionsMenu(
                                    expanded = isMenuExpanded,
                                    onDismiss = { isMenuExpanded = false },
                                    state = state,
                                    onAction = onAction,
                                    installedVersion = installedVersion,
                                    availableUpdate = availableUpdate,
                                    isCheckingUpdate = isCheckingUpdate,
                                    onCheckForUpdates = checkForUpdatesManually,
                                    colors = colors
                                )
                            }
                        )

                        HorizontalDivider(
                            color = colors.textSecondary.copy(alpha = 0.35f),
                            thickness = 2.5.dp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                        )

                        KeypadSection(
                            onAction = keypadAction,
                            isScientificMode = state.isScientificMode,
                            isDegreeMode = state.isDegreeMode,
                            isInvMode = state.isInvMode,
                            isHypMode = state.isHypMode,
                            modeSwitchCount = modeSwitchCount,
                            isLandscape = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else {
                // Page 1: Converters & Tools Hub with inline back arrow before the search bar
                ToolsHubContent(
                    onNavigate = onOpenToolScreen,
                    onBack = backToCalculator,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    // Calculation History Bottom Sheet
    if (state.isHistoryVisible) {
        HistoryBottomSheet(
            historyList = state.historyList,
            onAction = onAction,
            onDismiss = { onAction(CalculatorAction.ToggleHistorySheet(false)) },
            numberingSystem = state.numberingSystem
        )
    }

    // Theme Selection Dialog (System Default, Light Mode, Dark Mode)
    if (state.isThemeDialogVisible) {
        ThemeSelectionDialog(
            selectedTheme = state.themeMode,
            onSelectTheme = { onAction(CalculatorAction.SelectTheme(it)) },
            onDismiss = { onAction(CalculatorAction.ToggleThemeDialog(false)) }
        )
    }

    // Numbering System Dialog (International, Indian / Lakhs)
    if (state.isNumberFormatDialogVisible) {
        NumberFormatDialog(
            selectedSystem = state.numberingSystem,
            onSelectSystem = { onAction(CalculatorAction.SelectNumberingSystem(it)) },
            onDismiss = { onAction(CalculatorAction.ToggleNumberFormatDialog(false)) }
        )
    }

    // App Info Dialog
    if (state.isAppInfoDialogVisible) {
        AppInfoDialog(
            versionName = installedVersion,
            onCheckForUpdates = checkForUpdatesManually,
            onDismiss = { onAction(CalculatorAction.ToggleAppInfoDialog(false)) }
        )
    }

    // GitHub Release Update Dialog
    val pendingUpdate = availableUpdate
    if (showUpdateDialog && pendingUpdate != null) {
        AppUpdateDialog(
            updateInfo = pendingUpdate,
            onDownload = {
                showUpdateDialog = false
                openUpdateDownload(pendingUpdate)
            },
            onSkipVersion = {
                updateRepo.skipVersion(pendingUpdate.latestVersion)
                availableUpdate = null
                showUpdateDialog = false
            },
            onDismiss = { showUpdateDialog = false }
        )
    }
}

/**
 * Row 1 Utility Bar above the keypad divider (Portrait) and bottom of Left pane (Landscape):
 * Left -> [ ⋮ ] [ History ] [ Standard / Scientific ] [ Tools ]
 * Right -> [ ⌫ ]
 */
@Composable
private fun CalculatorUtilityRow(
    isScientificMode: Boolean,
    modeSwitchCount: Int,
    isMenuExpanded: Boolean,
    onToggleMenu: (Boolean) -> Unit,
    hasUpdateBadge: Boolean,
    onOpenFloatingWindow: () -> Unit,
    onOpenHistory: () -> Unit,
    onToggleScientific: () -> Unit,
    onOpenTools: () -> Unit,
    onBackspace: () -> Unit,
    isLandscape: Boolean,
    colors: CalculatorColors,
    menuContent: @Composable () -> Unit
) {
    val barHeight = if (isLandscape) 34.dp else 38.dp
    val btnWidth = if (isLandscape) 34.dp else 38.dp
    val backWidth = if (isLandscape) 42.dp else 52.dp
    val iconSz = if (isLandscape) 20.dp else 22.dp
    val gap = if (isLandscape) 4.dp else 6.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (isLandscape) 4.dp else 10.dp, vertical = 3.dp)
            .height(barHeight),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                UtilityBarIcon(
                    icon = Icons.Default.MoreVert,
                    contentDescription = "More Options",
                    tint = colors.textPrimary,
                    iconSize = iconSz,
                    modifier = Modifier.size(width = btnWidth, height = barHeight),
                    onClick = { onToggleMenu(true) }
                )
                if (hasUpdateBadge) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 5.dp, end = 6.dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(colors.operatorKeyText)
                    )
                }
                menuContent()
            }

            UtilityBarIcon(
                icon = Icons.Default.PictureInPictureAlt,
                contentDescription = "Floating Window",
                tint = colors.textPrimary,
                iconSize = iconSz,
                modifier = Modifier.size(width = btnWidth, height = barHeight),
                onClick = onOpenFloatingWindow
            )

            UtilityBarIcon(
                icon = Icons.Default.History,
                contentDescription = "History",
                tint = colors.textPrimary,
                iconSize = iconSz,
                modifier = Modifier.size(width = btnWidth, height = barHeight),
                onClick = onOpenHistory
            )

            ScienceModeToggleButton(
                isScientificMode = isScientificMode,
                modeSwitchCount = modeSwitchCount,
                onClick = onToggleScientific,
                iconSize = iconSz,
                showBackground = false,
                colors = colors,
                modifier = Modifier.size(width = btnWidth, height = barHeight)
            )

            UtilityBarIcon(
                icon = Icons.Default.Widgets,
                contentDescription = "Tools",
                tint = colors.textPrimary,
                iconSize = iconSz,
                modifier = Modifier.size(width = btnWidth, height = barHeight),
                onClick = onOpenTools
            )
        }

        UtilityBarIcon(
            icon = Icons.AutoMirrored.Filled.Backspace,
            contentDescription = "Backspace",
            tint = colors.textPrimary,
            iconSize = if (isLandscape) 20.dp else 23.dp,
            modifier = Modifier.size(width = backWidth, height = barHeight),
            onClick = onBackspace
        )
    }
}

@Composable
private fun UtilityBarIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    iconSize: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .clip(CircleShape)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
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

@Composable
private fun CalculatorOptionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    state: CalculatorState,
    onAction: (CalculatorAction) -> Unit,
    installedVersion: String,
    availableUpdate: AppUpdateInfo?,
    isCheckingUpdate: Boolean,
    onCheckForUpdates: () -> Unit,
    colors: CalculatorColors
) {
    val context = LocalContext.current
    val dropdownColors = colors.dropdownColors()
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        offset = DpOffset(0.dp, 8.dp),
        shape = RoundedCornerShape(20.dp),
        containerColor = dropdownColors.containerBg,
        tonalElevation = 0.dp,
        shadowElevation = 16.dp,
        border = BorderStroke(1.dp, dropdownColors.borderColor),
        modifier = Modifier.width(235.dp)
    ) {
        // 1. Theme
        DropdownMenuItem(
            text = {
                Column {
                    Text(
                        text = "Theme",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Light & Dark Mode",
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                }
            },
            leadingIcon = {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF8B5CF6).copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = null,
                        tint = Color(0xFF8B5CF6),
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            onClick = {
                onDismiss()
                onAction(CalculatorAction.ToggleThemeDialog(true))
            }
        )

        // 2. Numbering System
        DropdownMenuItem(
            text = {
                Column {
                    Text(
                        text = "Number Format",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = state.numberingSystem.title,
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                }
            },
            leadingIcon = {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF3B82F6).copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = null,
                        tint = Color(0xFF3B82F6),
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            onClick = {
                onDismiss()
                onAction(CalculatorAction.ToggleNumberFormatDialog(true))
            }
        )

        // 3. Copy Quick Action
        val canCopy = state.expression.isNotEmpty() || (state.isResultCalculated && state.finalResult.isNotEmpty())
        if (canCopy) {
            DropdownMenuItem(
                text = {
                    Column {
                        Text(
                            text = "Copy",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "Copy equation or result",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                },
                leadingIcon = {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF06B6D4).copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = null,
                            tint = Color(0xFF06B6D4),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                onClick = {
                    onDismiss()
                    val text = if (state.isResultCalculated && state.finalResult.isNotEmpty()) state.finalResult else state.expression
                    ClipboardHelper.copy(context, text)
                }
            )
        }

        HorizontalDivider(
            color = dropdownColors.borderColor.copy(alpha = 0.35f),
            thickness = 1.dp,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
        )

        // 4. Check for Updates
        DropdownMenuItem(
            text = {
                Column {
                    Text(
                        text = "Check for Updates",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = when {
                            isCheckingUpdate -> "Checking GitHub releases..."
                            availableUpdate != null -> "New v${availableUpdate.latestVersion} available"
                            else -> "GitHub Releases"
                        },
                        color = if (availableUpdate != null) colors.operatorKeyText else colors.textSecondary,
                        fontSize = 12.sp
                    )
                }
            },
            leadingIcon = {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0EA5E9).copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.SystemUpdate,
                        contentDescription = null,
                        tint = Color(0xFF0EA5E9),
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            onClick = {
                onDismiss()
                onCheckForUpdates()
            }
        )

        // 5. App Info
        DropdownMenuItem(
            text = {
                Column {
                    Text(
                        text = "App Info",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Version $installedVersion & tools suite",
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                }
            },
            leadingIcon = {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF10B981).copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = Color(0xFF10B981),
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            onClick = {
                onDismiss()
                onAction(CalculatorAction.ToggleAppInfoDialog(true))
            }
        )
    }
}



