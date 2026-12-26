package com.calculator.app.ui.screens.tools

import com.calculator.app.ui.components.LazyListBoundaryHaptics
import com.calculator.app.ui.components.blockSheetNestedDismiss
import com.calculator.app.ui.components.verticalScrollWithBoundaryHaptics

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.Configuration
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calculator.app.data.preferences.LocalNumberingSystem
import com.calculator.app.ui.components.ToolTopBar
import com.calculator.app.data.repository.CurrencyLocationHelper
import com.calculator.app.data.repository.CurrencyRateRepository
import com.calculator.app.data.repository.CurrencyRateState
import com.calculator.app.domain.format.NumberFormatter
import com.calculator.app.domain.tools.UnitCategory
import com.calculator.app.domain.tools.UnitConverterEngine
import com.calculator.app.domain.tools.UnitItem
import com.calculator.app.ui.components.ClipboardHelper
import com.calculator.app.ui.components.CompactSheetDragHandle
import com.calculator.app.ui.components.ExpressionVisualTransformation
import com.calculator.app.ui.components.NoSoftKeyboard
import com.calculator.app.ui.theme.LocalCalculatorColors
import com.calculator.app.ui.theme.dropdownColors
import kotlinx.coroutines.launch

enum class ActiveUnitField {
    FROM,
    TO
}

private sealed interface UnitPickerEntry {
    data class Header(val title: String) : UnitPickerEntry
    data class Item(val unit: UnitItem) : UnitPickerEntry
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnitConverterScreen(
    initialCategory: UnitCategory = UnitCategory.CURRENCY,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCalculatorColors.current
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val coroutineScope = rememberCoroutineScope()

    val currencyRepo = remember { CurrencyRateRepository(context) }
    var currencyState by remember { mutableStateOf(currencyRepo.getCachedState()) }

    var selectedCategory by remember { mutableStateOf(initialCategory) }

    val units = remember(selectedCategory, currencyState.rates) {
        UnitConverterEngine.getUnitsForCategory(
            category = selectedCategory,
            customCurrencyRates = if (selectedCategory == UnitCategory.CURRENCY) currencyState.rates else null
        )
    }

    var fromUnit by remember(selectedCategory) {
        val (defaultFromId, _) = UnitConverterEngine.defaultUnitIds(selectedCategory)
        mutableStateOf(
            units.find { it.id == defaultFromId }
                ?: units.firstOrNull()
                ?: UnitItem("", "", "")
        )
    }
    var toUnit by remember(selectedCategory) {
        val (_, defaultToId) = UnitConverterEngine.defaultUnitIds(selectedCategory)
        mutableStateOf(
            units.find { it.id == defaultToId }
                ?: units.getOrNull(1)
                ?: units.firstOrNull()
                ?: UnitItem("", "", "")
        )
    }

    var localCurrencyCode by remember { mutableStateOf<String?>(null) }
    var isDetectingLocation by remember { mutableStateOf(false) }
    var hasAutoAppliedLocation by remember { mutableStateOf(false) }

    suspend fun applyDetectedCurrency(showFeedback: Boolean) {
        isDetectingLocation = true
        val code = CurrencyLocationHelper.detectApproxCurrencyCode(context)
        isDetectingLocation = false
        if (code != null) {
            localCurrencyCode = code
            val currentCurrencyUnits = UnitConverterEngine.getUnitsForCategory(
                category = UnitCategory.CURRENCY,
                customCurrencyRates = currencyState.rates
            )
            val matched = currentCurrencyUnits.find { it.id == code }
            if (matched != null && matched.id != fromUnit.id) {
                toUnit = matched
                if (showFeedback) {
                    Toast.makeText(
                        context,
                        "To set to ${matched.name} (${matched.id}) via approx. location",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } else if (showFeedback && matched != null) {
                Toast.makeText(
                    context,
                    "Detected local currency: ${matched.name} (${matched.id})",
                    Toast.LENGTH_SHORT
                ).show()
            }
        } else if (showFeedback) {
            Toast.makeText(context, "Unable to detect approximate currency", Toast.LENGTH_SHORT).show()
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            coroutineScope.launch {
                applyDetectedCurrency(showFeedback = true)
            }
        }
    }

    val onDetectToLocation: () -> Unit = {
        if (CurrencyLocationHelper.hasCoarseLocationPermission(context)) {
            coroutineScope.launch {
                applyDetectedCurrency(showFeedback = true)
            }
        } else {
            CurrencyLocationHelper.markLocationPrompted(context)
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    // Fetch live exchange rates & approximate local currency when Currency category is open
    LaunchedEffect(selectedCategory) {
        if (selectedCategory == UnitCategory.CURRENCY) {
            if (CurrencyLocationHelper.hasCoarseLocationPermission(context)) {
                val code = CurrencyLocationHelper.detectApproxCurrencyCode(context)
                if (code != null) {
                    localCurrencyCode = code
                    if (!hasAutoAppliedLocation) {
                        val matched = units.find { it.id == code }
                        if (matched != null && matched.id != fromUnit.id) {
                            toUnit = matched
                        }
                        hasAutoAppliedLocation = true
                    }
                }
            } else if (CurrencyLocationHelper.shouldPromptLocationOnce(context)) {
                CurrencyLocationHelper.markLocationPrompted(context)
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            }

            currencyState = currencyState.copy(isLoading = true)
            currencyState = currencyRepo.getRates(forceRefresh = false)
        }
    }

    // Sync fromUnit and toUnit ratios when live currency rates arrive
    LaunchedEffect(units) {
        val (defaultFromId, defaultToId) = UnitConverterEngine.defaultUnitIds(selectedCategory)
        fromUnit = units.find { it.id == fromUnit.id }
            ?: units.find { it.id == defaultFromId }
            ?: units.firstOrNull()
            ?: UnitItem("", "", "")
        toUnit = units.find { it.id == toUnit.id }
            ?: units.find { it.id == defaultToId }
            ?: units.getOrNull(1)
            ?: units.firstOrNull()
            ?: UnitItem("", "", "")
    }

    // Default active field with cursor is the FROM section as requested
    var activeTarget by remember(selectedCategory) { mutableStateOf(ActiveUnitField.FROM) }
    var pickerTarget by remember(selectedCategory) { mutableStateOf<ActiveUnitField?>(null) }

    BackHandler(enabled = isLandscape && pickerTarget != null) {
        pickerTarget = null
    }

    // Swap animation trigger counter
    var swapAnimationCount by remember { mutableIntStateOf(0) }

    var inputValue by remember(selectedCategory) { mutableStateOf("1") }
    var isExampleValue by remember(selectedCategory) { mutableStateOf(true) }
    var inputCursorIndex by remember(selectedCategory) { mutableIntStateOf(1) }
    val numericInput = inputValue.toDoubleOrNull() ?: 0.0

    fun handleDigit(digit: String) {
        if (isExampleValue || inputValue == "0") {
            inputValue = digit
            inputCursorIndex = digit.length
            isExampleValue = false
        } else if (inputValue == "-") {
            inputValue = "-$digit"
            inputCursorIndex = 2
            isExampleValue = false
        } else if (inputValue.length < 15) {
            val clamped = inputCursorIndex.coerceIn(0, inputValue.length)
            inputValue = inputValue.substring(0, clamped) + digit + inputValue.substring(clamped)
            inputCursorIndex = clamped + digit.length
        }
    }

    fun handleDecimal() {
        if (isExampleValue) {
            inputValue = "0."
            inputCursorIndex = 2
            isExampleValue = false
        } else if (inputValue == "-") {
            inputValue = "-0."
            inputCursorIndex = 3
            isExampleValue = false
        } else if (!inputValue.contains('.')) {
            val clamped = inputCursorIndex.coerceIn(0, inputValue.length)
            inputValue = inputValue.substring(0, clamped) + "." + inputValue.substring(clamped)
            inputCursorIndex = clamped + 1
        }
    }

    fun handleDoubleZero() {
        if (isExampleValue) {
            inputValue = "0"
            inputCursorIndex = 1
            isExampleValue = false
        } else if (inputValue != "0" && inputValue != "-" && inputValue.length < 14) {
            val clamped = inputCursorIndex.coerceIn(0, inputValue.length)
            inputValue = inputValue.substring(0, clamped) + "00" + inputValue.substring(clamped)
            inputCursorIndex = clamped + 2
        }
    }

    fun handleToggleSign() {
        isExampleValue = false
        if (inputValue.startsWith("-")) {
            inputValue = inputValue.removePrefix("-")
            inputCursorIndex = (inputCursorIndex - 1).coerceAtLeast(0)
            if (inputValue.isEmpty()) {
                inputValue = "0"
                inputCursorIndex = 1
            }
        } else if (inputValue == "0") {
            inputValue = "-"
            inputCursorIndex = 1
        } else if (inputValue.isNotEmpty()) {
            inputValue = "-$inputValue"
            inputCursorIndex = inputCursorIndex + 1
        }
    }

    fun handleClear() {
        inputValue = "0"
        inputCursorIndex = 1
        isExampleValue = false
    }

    fun handleCut() {
        if (inputValue.isNotEmpty()) {
            ClipboardHelper.cut(context, inputValue)
            inputValue = "0"
            inputCursorIndex = 1
            isExampleValue = false
        }
    }

    fun handlePaste(rawText: String) {
        val sanitized = ClipboardHelper.sanitizeDecimalPaste(rawText)
        if (sanitized.isNotEmpty()) {
            val clamped = inputCursorIndex.coerceIn(0, inputValue.length)
            if (isExampleValue || inputValue == "0") {
                inputValue = sanitized
                inputCursorIndex = sanitized.length
            } else {
                inputValue = inputValue.substring(0, clamped) + sanitized + inputValue.substring(clamped)
                inputCursorIndex = clamped + sanitized.length
            }
            isExampleValue = false
            Toast.makeText(context, "Pasted", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "No valid number in clipboard", Toast.LENGTH_SHORT).show()
        }
    }

    fun handleBackspace() {
        isExampleValue = false
        val clamped = inputCursorIndex.coerceIn(0, inputValue.length)
        if (clamped > 0) {
            inputValue = inputValue.removeRange(clamped - 1, clamped)
            inputCursorIndex = clamped - 1
            if (inputValue.isEmpty() || inputValue == "-") {
                inputValue = "0"
                inputCursorIndex = 1
            }
        }
    }

    // Bidirectional conversion: whichever field is active receives the input, the other is calculated
    val fromDisplayValue: String
    val toDisplayValue: String

    if (activeTarget == ActiveUnitField.TO) {
        toDisplayValue = inputValue
        fromDisplayValue = remember(numericInput, fromUnit, toUnit, selectedCategory) {
            val res = UnitConverterEngine.convert(numericInput, from = toUnit, to = fromUnit, category = selectedCategory)
            UnitConverterEngine.formatResult(res)
        }
    } else {
        fromDisplayValue = inputValue
        toDisplayValue = remember(numericInput, fromUnit, toUnit, selectedCategory) {
            val res = UnitConverterEngine.convert(numericInput, from = fromUnit, to = toUnit, category = selectedCategory)
            UnitConverterEngine.formatResult(res)
        }
    }

    val handleSelectActive: (ActiveUnitField) -> Unit = { newTarget ->
        if (activeTarget != newTarget) {
            val currentDisplay = if (newTarget == ActiveUnitField.TO) toDisplayValue else fromDisplayValue
            inputValue = currentDisplay
            inputCursorIndex = currentDisplay.length
            activeTarget = newTarget
            isExampleValue = true
        }
    }

    val handleSwap: () -> Unit = {
        swapAnimationCount++
        val prevFromDisplay = fromDisplayValue
        val prevToDisplay = toDisplayValue
        val temp = fromUnit
        fromUnit = toUnit
        toUnit = temp
        if (activeTarget == ActiveUnitField.FROM) {
            inputValue = prevToDisplay
            inputCursorIndex = prevToDisplay.length
        } else {
            inputValue = prevFromDisplay
            inputCursorIndex = prevFromDisplay.length
            activeTarget = ActiveUnitField.FROM
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            ToolTopBar(
                title = selectedCategory.displayName + " Converter",
                onBack = onBack,
                isLandscape = isLandscape
            )
        }
    ) { innerPadding ->
        if (isLandscape) {
            // LANDSCAPE: Side-by-Side (Cards on Left, On-Screen Numpad on Right)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(colors.background)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Left Column: Category chips + Merged From/To card + Backgroundless Live Banner below
                Column(
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxHeight()
                        .verticalScrollWithBoundaryHaptics(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CategoryChipsRow(
                        selectedCategory = selectedCategory,
                        onSelectCategory = { selectedCategory = it },
                        isLandscape = true
                    )

                    // Unified sleek merged From & To card with swap animation
                    MergedConversionCard(
                        units = units,
                        fromUnit = fromUnit,
                        onSelectFrom = { fromUnit = it },
                        toUnit = toUnit,
                        onSelectTo = { toUnit = it },
                        activeTarget = activeTarget,
                        onSelectActive = handleSelectActive,
                        fromDisplayValue = fromDisplayValue,
                        toDisplayValue = toDisplayValue,
                        context = context,
                        swapTrigger = swapAnimationCount,
                        cursorIndex = inputCursorIndex,
                        onCursorChange = { inputCursorIndex = it },
                        onCut = ::handleCut,
                        onPaste = ::handlePaste,
                        openPickerTarget = pickerTarget,
                        onTogglePicker = { field ->
                            pickerTarget = if (pickerTarget == field) null else field
                        },
                        showToLocationAction = selectedCategory == UnitCategory.CURRENCY,
                        localCurrencyCode = localCurrencyCode,
                        isDetectingLocation = isDetectingLocation,
                        onDetectToLocation = onDetectToLocation,
                        isLandscape = true
                    )

                    // Sleek single-line live currency banner directly below "To" section, with NO background
                    if (selectedCategory == UnitCategory.CURRENCY) {
                        CurrencyLiveStatusBanner(
                            currencyState = currencyState,
                            onRefresh = {
                                coroutineScope.launch {
                                    currencyState = currencyState.copy(isLoading = true)
                                    currencyState = currencyRepo.getRates(forceRefresh = true)
                                }
                            }
                        )
                    }
                }

                // Vertical Divider
                VerticalDivider(
                    color = colors.textSecondary.copy(alpha = 0.15f),
                    thickness = 1.dp,
                    modifier = Modifier.fillMaxHeight()
                )

                // Right Column: Dedicated On-Screen Numpad with landscape unit dropdown overlay
                Box(
                    modifier = Modifier
                        .weight(0.52f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    ConverterNumpad(
                        onDigit = ::handleDigit,
                        onDecimal = ::handleDecimal,
                        onDoubleZero = ::handleDoubleZero,
                        onToggleSign = ::handleToggleSign,
                        onClear = ::handleClear,
                        onBackspace = ::handleBackspace,
                        onSwap = handleSwap,
                        swapTrigger = swapAnimationCount,
                        isLandscape = true,
                        modifier = Modifier.fillMaxSize()
                    )

                    if (pickerTarget != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.background.copy(alpha = 0.58f))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { pickerTarget = null }
                        )
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = pickerTarget != null,
                        enter = slideInVertically(
                            initialOffsetY = { it },
                            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                        ) + fadeIn(tween(durationMillis = 180)),
                        exit = slideOutVertically(
                            targetOffsetY = { it },
                            animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing)
                        ) + fadeOut(tween(durationMillis = 140)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .fillMaxHeight(0.98f)
                    ) {
                        val targetField = pickerTarget ?: ActiveUnitField.FROM
                        val selectedForTarget = if (targetField == ActiveUnitField.FROM) fromUnit else toUnit
                        LandscapeUnitPickerOverlay(
                            title = if (targetField == ActiveUnitField.FROM) "From Unit" else "To Unit",
                            units = units,
                            selectedUnit = selectedForTarget,
                            highlightedLocationId = if (selectedCategory == UnitCategory.CURRENCY) localCurrencyCode else null,
                            onSelect = { chosen ->
                                if (targetField == ActiveUnitField.FROM) fromUnit = chosen else toUnit = chosen
                                pickerTarget = null
                            },
                            onDismiss = { pickerTarget = null },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        } else {
            // PORTRAIT: Top Section (Category chips + Merged Card + Backgroundless Live Banner) + Bottom Numpad
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(colors.background)
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                // Top Scrollable Section
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScrollWithBoundaryHaptics(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CategoryChipsRow(
                        selectedCategory = selectedCategory,
                        onSelectCategory = { selectedCategory = it },
                        isLandscape = false
                    )

                    // Unified sleek merged From & To card with swap animation
                    MergedConversionCard(
                        units = units,
                        fromUnit = fromUnit,
                        onSelectFrom = { fromUnit = it },
                        toUnit = toUnit,
                        onSelectTo = { toUnit = it },
                        activeTarget = activeTarget,
                        onSelectActive = handleSelectActive,
                        fromDisplayValue = fromDisplayValue,
                        toDisplayValue = toDisplayValue,
                        context = context,
                        swapTrigger = swapAnimationCount,
                        cursorIndex = inputCursorIndex,
                        onCursorChange = { inputCursorIndex = it },
                        onCut = ::handleCut,
                        onPaste = ::handlePaste,
                        openPickerTarget = pickerTarget,
                        onTogglePicker = { field ->
                            pickerTarget = if (pickerTarget == field) null else field
                        },
                        showToLocationAction = selectedCategory == UnitCategory.CURRENCY,
                        localCurrencyCode = localCurrencyCode,
                        isDetectingLocation = isDetectingLocation,
                        onDetectToLocation = onDetectToLocation,
                        isLandscape = false
                    )

                    // Sleek single-line live currency banner directly below "To" section, with NO background
                    if (selectedCategory == UnitCategory.CURRENCY) {
                        CurrencyLiveStatusBanner(
                            currencyState = currencyState,
                            onRefresh = {
                                coroutineScope.launch {
                                    currencyState = currencyState.copy(isLoading = true)
                                    currencyState = currencyRepo.getRates(forceRefresh = true)
                                }
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Bottom: Dedicated On-Screen Numpad with Swap Toggle in Row 4
                ConverterNumpad(
                    onDigit = ::handleDigit,
                    onDecimal = ::handleDecimal,
                    onDoubleZero = ::handleDoubleZero,
                    onToggleSign = ::handleToggleSign,
                    onClear = ::handleClear,
                    onBackspace = ::handleBackspace,
                    onSwap = handleSwap,
                    swapTrigger = swapAnimationCount,
                    isLandscape = false,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                )
            }

            // Portrait History-style Bottom Sheet unit selector with search bar
            val activePickerTarget = pickerTarget
            if (activePickerTarget != null) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                val selectedForTarget = if (activePickerTarget == ActiveUnitField.FROM) fromUnit else toUnit
                ModalBottomSheet(
                    onDismissRequest = { pickerTarget = null },
                    sheetState = sheetState,
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    containerColor = colors.surface,
                    dragHandle = { CompactSheetDragHandle(isLandscape = false) }
                ) {
                    UnitPickerSheetBody(
                        title = if (activePickerTarget == ActiveUnitField.FROM) "From Unit" else "To Unit",
                        units = units,
                        selectedUnit = selectedForTarget,
                        isLandscape = false,
                        highlightedLocationId = if (selectedCategory == UnitCategory.CURRENCY) localCurrencyCode else null,
                        onSelect = { chosen ->
                            if (activePickerTarget == ActiveUnitField.FROM) fromUnit = chosen else toUnit = chosen
                            pickerTarget = null
                        },
                        onDismiss = { pickerTarget = null },
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.82f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryChipsRow(
    selectedCategory: UnitCategory,
    onSelectCategory: (UnitCategory) -> Unit,
    isLandscape: Boolean = false
) {
    val colors = LocalCalculatorColors.current

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(UnitCategory.entries) { category ->
            val isSelected = category == selectedCategory
            FilterChip(
                selected = isSelected,
                onClick = { onSelectCategory(category) },
                label = {
                    Text(
                        text = category.displayName,
                        fontSize = if (isLandscape) 12.sp else 13.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                modifier = if (isLandscape) Modifier.height(32.dp) else Modifier,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = colors.operatorKeyBg,
                    selectedLabelColor = colors.operatorKeyText,
                    containerColor = colors.functionKeyBg,
                    labelColor = colors.functionKeyText
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = colors.textSecondary.copy(alpha = 0.18f),
                    selectedBorderColor = colors.operatorKeyText.copy(alpha = 0.45f)
                ),
                shape = RoundedCornerShape(20.dp)
            )
        }
    }
}

@Composable
private fun MergedConversionCard(
    units: List<UnitItem>,
    fromUnit: UnitItem,
    onSelectFrom: (UnitItem) -> Unit,
    toUnit: UnitItem,
    onSelectTo: (UnitItem) -> Unit,
    activeTarget: ActiveUnitField,
    onSelectActive: (ActiveUnitField) -> Unit,
    fromDisplayValue: String,
    toDisplayValue: String,
    context: Context,
    swapTrigger: Int = 0,
    cursorIndex: Int = 0,
    onCursorChange: ((Int) -> Unit)? = null,
    onCut: (() -> Unit)? = null,
    onPaste: ((String) -> Unit)? = null,
    openPickerTarget: ActiveUnitField? = null,
    onTogglePicker: ((ActiveUnitField) -> Unit)? = null,
    showToLocationAction: Boolean = false,
    localCurrencyCode: String? = null,
    isDetectingLocation: Boolean = false,
    onDetectToLocation: (() -> Unit)? = null,
    isLandscape: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = LocalCalculatorColors.current
    val density = LocalDensity.current
    val system = LocalNumberingSystem.current

    val swapAnim = remember { Animatable(0f) }
    LaunchedEffect(swapTrigger) {
        if (swapTrigger > 0) {
            swapAnim.snapTo(1f)
            swapAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = 320f
                )
            )
        }
    }

    var rowHeightPx by remember { mutableFloatStateOf(0f) }
    val defaultDistancePx = with(density) { 60.dp.toPx() }
    val travelDistancePx = if (rowHeightPx > 0f) {
        rowHeightPx + with(density) { 9.dp.toPx() }
    } else {
        defaultDistancePx
    }

    val progress = swapAnim.value.coerceIn(0f, 1f)
    // Sinusoidal arc gives smooth horizontal clearance peaking at the midpoint
    val arcProgress = kotlin.math.sin(progress * Math.PI.toFloat())
    val arcOffsetPx = arcProgress * with(density) { 14.dp.toPx() }

    val fromTranslationY = progress * travelDistancePx
    val toTranslationY = -progress * travelDistancePx

    val fromTranslationX = arcOffsetPx
    val toTranslationX = -arcOffsetPx

    val fromScale = 1f + (arcProgress * 0.02f)
    val toScale = 1f - (arcProgress * 0.02f)
    val animAlpha = 1f - (arcProgress * 0.12f)

    Surface(
        color = colors.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.textSecondary.copy(alpha = 0.12f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = if (isLandscape) 10.dp else 14.dp, vertical = if (isLandscape) 4.dp else 8.dp)) {
            // FROM ROW with Swap Motion
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { size ->
                        if (size.height > 0) {
                            rowHeightPx = size.height.toFloat()
                        }
                    }
                    .zIndex(if (progress > 0.01f) 1f else 0f)
                    .graphicsLayer {
                        translationY = fromTranslationY
                        translationX = fromTranslationX
                        scaleX = fromScale
                        scaleY = fromScale
                        alpha = animAlpha
                    }
            ) {
                ConversionUnitRow(
                    label = "From",
                    unit = fromUnit,
                    units = units,
                    onSelectUnit = onSelectFrom,
                    displayValue = fromDisplayValue,
                    isActive = activeTarget == ActiveUnitField.FROM,
                    onClick = { onSelectActive(ActiveUnitField.FROM) },
                    onCopy = {
                        val formatted = NumberFormatter.formatNumber(fromDisplayValue, system)
                        copyText(context, formatted, "${fromUnit.name} (${fromUnit.symbol})")
                    },
                    onCut = if (activeTarget == ActiveUnitField.FROM) onCut else null,
                    onPaste = if (activeTarget == ActiveUnitField.FROM) onPaste else null,
                    cursorIndex = if (activeTarget == ActiveUnitField.FROM) cursorIndex else 0,
                    onCursorChange = if (activeTarget == ActiveUnitField.FROM) onCursorChange else null,
                    isPickerOpen = openPickerTarget == ActiveUnitField.FROM,
                    onTogglePicker = onTogglePicker?.let { toggle -> { toggle(ActiveUnitField.FROM) } },
                    isLandscape = isLandscape
                )
            }

            // SLEEK INNER DIVIDER
            HorizontalDivider(
                color = colors.textSecondary.copy(alpha = 0.12f),
                thickness = 1.dp,
                modifier = Modifier.padding(vertical = if (isLandscape) 2.dp else 4.dp)
            )

            // TO ROW with Swap Motion
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(0f)
                    .graphicsLayer {
                        translationY = toTranslationY
                        translationX = toTranslationX
                        scaleX = toScale
                        scaleY = toScale
                        alpha = animAlpha
                    }
            ) {
                ConversionUnitRow(
                    label = "To",
                    unit = toUnit,
                    units = units,
                    onSelectUnit = onSelectTo,
                    displayValue = toDisplayValue,
                    isActive = activeTarget == ActiveUnitField.TO,
                    onClick = { onSelectActive(ActiveUnitField.TO) },
                    onCopy = {
                        val formatted = NumberFormatter.formatNumber(toDisplayValue, system)
                        copyText(context, formatted, "${toUnit.name} (${toUnit.symbol})")
                    },
                    onCut = if (activeTarget == ActiveUnitField.TO) onCut else null,
                    onPaste = if (activeTarget == ActiveUnitField.TO) onPaste else null,
                    cursorIndex = if (activeTarget == ActiveUnitField.TO) cursorIndex else 0,
                    onCursorChange = if (activeTarget == ActiveUnitField.TO) onCursorChange else null,
                    isPickerOpen = openPickerTarget == ActiveUnitField.TO,
                    onTogglePicker = onTogglePicker?.let { toggle -> { toggle(ActiveUnitField.TO) } },
                    showLocationAction = showToLocationAction,
                    isLocationMatched = localCurrencyCode != null && toUnit.id == localCurrencyCode,
                    isDetectingLocation = isDetectingLocation,
                    onDetectLocation = onDetectToLocation,
                    isLandscape = isLandscape
                )
            }
        }
    }
}

@Composable
private fun ConversionUnitRow(
    label: String,
    unit: UnitItem,
    units: List<UnitItem>,
    onSelectUnit: (UnitItem) -> Unit,
    displayValue: String,
    isActive: Boolean,
    onClick: () -> Unit,
    onCopy: () -> Unit,
    onCut: (() -> Unit)? = null,
    onPaste: ((String) -> Unit)? = null,
    cursorIndex: Int = 0,
    onCursorChange: ((Int) -> Unit)? = null,
    isPickerOpen: Boolean = false,
    onTogglePicker: (() -> Unit)? = null,
    showLocationAction: Boolean = false,
    isLocationMatched: Boolean = false,
    isDetectingLocation: Boolean = false,
    onDetectLocation: (() -> Unit)? = null,
    isLandscape: Boolean = false
) {
    val context = LocalContext.current
    val colors = LocalCalculatorColors.current
    val system = LocalNumberingSystem.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(isActive) {
        if (isActive) {
            keyboardController?.hide()
            try {
                focusRequester.requestFocus()
            } catch (_: Throwable) {}
        }
    }

    var textFieldValue by remember(displayValue, cursorIndex) {
        val clamped = cursorIndex.coerceIn(0, displayValue.length)
        mutableStateOf(
            TextFieldValue(
                text = displayValue,
                selection = TextRange(clamped)
            )
        )
    }

    val formattedDisplay = remember(displayValue, system) {
        val res = NumberFormatter.formatExpression(displayValue, system).formattedText
        if (res.isEmpty()) "0" else res
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = {
                keyboardController?.hide()
                onClick()
                try {
                    focusRequester.requestFocus()
                } catch (_: Throwable) {}
            })
            .padding(vertical = if (isLandscape) 1.dp else 3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = label,
                    fontSize = if (isLandscape) 12.sp else 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isActive) colors.operatorKeyText else colors.textSecondary
                )
                if (showLocationAction && onDetectLocation != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !isDetectingLocation, onClick = onDetectLocation)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = "Use approx. location currency",
                            tint = if (isLocationMatched || isDetectingLocation) {
                                colors.operatorKeyText
                            } else {
                                colors.textSecondary
                            },
                            modifier = Modifier.size(if (isLandscape) 13.dp else 14.5.dp)
                        )
                        if (!isLandscape) {
                            Text(
                                text = if (isDetectingLocation) "Locating..." else "Location",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isLocationMatched || isDetectingLocation) {
                                    colors.operatorKeyText
                                } else {
                                    colors.textSecondary
                                }
                            )
                        }
                    }
                }
            }
            UnitDropdownPicker(
                units = units,
                selectedUnit = unit,
                onSelect = onSelectUnit,
                isExternalOpen = isPickerOpen,
                onExternalToggle = onTogglePicker,
                isLandscape = isLandscape
            )
        }

        Spacer(modifier = Modifier.height(if (isLandscape) 2.dp else 4.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (isActive) colors.operatorKeyBg.copy(alpha = 0.25f)
                    else colors.background.copy(alpha = 0.6f)
                )
                .padding(horizontal = if (isLandscape) 10.dp else 12.dp, vertical = if (isLandscape) 4.dp else 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (isActive) {
                    NoSoftKeyboard {
                        BasicTextField(
                            value = textFieldValue,
                            onValueChange = { newValue ->
                                if (newValue.text != displayValue) {
                                    if (newValue.text.isEmpty()) {
                                        onCut?.invoke()
                                    } else {
                                        val clip = ClipboardHelper.getClipboardText(context)
                                        val textToPaste = if (!clip.isNullOrBlank()) clip else newValue.text
                                        onPaste?.invoke(textToPaste)
                                    }
                                    textFieldValue = TextFieldValue(
                                        text = displayValue,
                                        selection = TextRange(cursorIndex.coerceIn(0, displayValue.length))
                                    )
                                    return@BasicTextField
                                } else if (newValue.selection.start != cursorIndex) {
                                    onCursorChange?.invoke(newValue.selection.start)
                                }
                                textFieldValue = newValue
                            },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontSize = if (isLandscape) 19.sp else 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            ),
                            cursorBrush = SolidColor(colors.operatorKeyText),
                            visualTransformation = remember(system) {
                                ExpressionVisualTransformation(system)
                            },
                            decorationBox = { innerTextField ->
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (displayValue.isEmpty()) {
                                        Text(
                                            text = "0",
                                            fontSize = if (isLandscape) 19.sp else 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textSecondary.copy(alpha = 0.5f)
                                        )
                                    }
                                    innerTextField()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                        )
                    }
                } else {
                    Text(
                        text = formattedDisplay,
                        fontSize = if (isLandscape) 19.sp else 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.operatorKeyText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(
                    text = "${unit.name} (${unit.symbol})",
                    fontSize = if (isLandscape) 11.sp else 12.5.sp,
                    color = colors.textSecondary
                )
            }

            IconButton(
                onClick = onCopy,
                modifier = Modifier.size(if (isLandscape) 24.dp else 28.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(if (isLandscape) 14.dp else 16.dp)
                )
            }
        }
    }
}

@Composable
private fun CurrencyLiveStatusBanner(
    currencyState: CurrencyRateState,
    onRefresh: () -> Unit
) {
    val colors = LocalCalculatorColors.current

    // Sleek single-line status banner with NO background container, placed below "To" section
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f)
        ) {
            // Status dot indicator
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (currencyState.isLive) Color(0xFF10B981) else Color(0xFFF59E0B))
            )

            // Single line of text without "(Internet)"
            Text(
                text = when {
                    currencyState.isLoading -> "Updating exchange rates..."
                    currencyState.isLive -> "Live Exchange Rates"
                    else -> "Saved Offline Rates"
                },
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (currencyState.lastUpdatedText.isNotEmpty() && !currencyState.isLoading) {
                Text(
                    text = "• ${currencyState.lastUpdatedText}",
                    fontSize = 11.sp,
                    color = colors.textSecondary.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (currencyState.isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 1.5.dp,
                color = colors.operatorKeyText
            )
        } else {
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.size(22.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Refresh rates",
                    tint = colors.operatorKeyText,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

private fun copyText(context: Context, text: String, label: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Converted Value", text))
    Toast.makeText(context, "Copied $text $label", Toast.LENGTH_SHORT).show()
}

@Composable
fun UnitDropdownPicker(
    units: List<UnitItem>,
    selectedUnit: UnitItem,
    onSelect: (UnitItem) -> Unit,
    isExternalOpen: Boolean = false,
    onExternalToggle: (() -> Unit)? = null,
    isLandscape: Boolean = false
) {
    val colors = LocalCalculatorColors.current

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (isExternalOpen) colors.operatorKeyBg.copy(alpha = 0.25f) else Color.Transparent)
            .clickable { onExternalToggle?.invoke() }
            .padding(
                horizontal = if (isLandscape) 4.dp else 6.dp,
                vertical = if (isLandscape) 2.dp else 4.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 4.dp else 6.dp)
    ) {
        Text(
            text = selectedUnit.name,
            fontSize = if (isLandscape) 12.sp else 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = selectedUnit.symbol,
            fontSize = if (isLandscape) 11.sp else 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = colors.operatorKeyText
        )
        Icon(
            imageVector = Icons.Default.ArrowDropDown,
            contentDescription = "Select unit",
            tint = colors.operatorKeyText,
            modifier = Modifier.size(if (isLandscape) 16.dp else 18.dp)
        )
    }
}

@Composable
private fun LandscapeUnitPickerOverlay(
    title: String,
    units: List<UnitItem>,
    selectedUnit: UnitItem,
    highlightedLocationId: String? = null,
    onSelect: (UnitItem) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCalculatorColors.current

    Surface(
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 12.dp, bottomEnd = 12.dp),
        color = colors.surface,
        tonalElevation = 0.dp,
        shadowElevation = 16.dp,
        border = BorderStroke(1.dp, colors.textSecondary.copy(alpha = 0.16f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            CompactSheetDragHandle(isLandscape = true)

            UnitPickerSheetBody(
                title = title,
                units = units,
                selectedUnit = selectedUnit,
                isLandscape = true,
                highlightedLocationId = highlightedLocationId,
                onSelect = onSelect,
                onDismiss = onDismiss,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun UnitPickerSheetBody(
    title: String,
    units: List<UnitItem>,
    selectedUnit: UnitItem,
    isLandscape: Boolean,
    highlightedLocationId: String? = null,
    onSelect: (UnitItem) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCalculatorColors.current
    val focusManager = LocalFocusManager.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var searchQuery by remember(title, units) { mutableStateOf("") }
    var isSearchFocused by remember { mutableStateOf(false) }

    val filteredUnits = remember(units, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) units
        else units.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.symbol.contains(q, ignoreCase = true) ||
                it.id.contains(q, ignoreCase = true)
        }
    }

    val hasGroups = remember(filteredUnits) { filteredUnits.any { it.group != null } }

    val pickerEntries = remember(filteredUnits) {
        buildList {
            var lastGroup: String? = null
            filteredUnits.forEach { unit ->
                val group = unit.group
                if (group != null && group != lastGroup) {
                    add(UnitPickerEntry.Header(group))
                    lastGroup = group
                }
                add(UnitPickerEntry.Item(unit))
            }
        }
    }

    val letterEntries = remember(pickerEntries, hasGroups) {
        if (hasGroups) {
            emptyList()
        } else {
            val map = linkedMapOf<Char, Int>()
            pickerEntries.forEachIndexed { idx, row ->
                if (row is UnitPickerEntry.Item) {
                    val ch = row.unit.name.firstOrNull()?.uppercaseChar()
                    if (ch != null && ch.isLetter() && !map.containsKey(ch)) {
                        map[ch] = idx
                    }
                }
            }
            map.entries.toList()
        }
    }

    val canScroll by remember {
        derivedStateOf { listState.canScrollForward || listState.canScrollBackward }
    }
    val showAlphabetRail = !hasGroups && canScroll && filteredUnits.size >= 8 && letterEntries.size >= 4
    var activeDragChar by remember { mutableStateOf<Char?>(null) }

    val currentTopChar by remember(pickerEntries) {
        derivedStateOf {
            when (val top = pickerEntries.getOrNull(listState.firstVisibleItemIndex)) {
                is UnitPickerEntry.Item -> top.unit.name.firstOrNull()?.uppercaseChar()
                is UnitPickerEntry.Header -> {
                    (pickerEntries.getOrNull(listState.firstVisibleItemIndex + 1) as? UnitPickerEntry.Item)
                        ?.unit?.name?.firstOrNull()?.uppercaseChar()
                }
                null -> null
            }
        }
    }
    val highlightedChar = activeDragChar ?: currentTopChar

    LaunchedEffect(title, selectedUnit.id) {
        if (searchQuery.isEmpty()) {
            val idx = pickerEntries.indexOfFirst { it is UnitPickerEntry.Item && it.unit.id == selectedUnit.id }
            if (idx > 0) {
                listState.scrollToItem((idx - 1).coerceAtLeast(0))
            }
        }
    }

    Column(modifier = modifier) {
        // Compact single-line Header: Heading + Search Bar + Close button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (isLandscape) 12.dp else 16.dp,
                    end = if (isLandscape) 6.dp else 10.dp,
                    top = 0.dp,
                    bottom = if (isLandscape) 6.dp else 8.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 8.dp else 10.dp)
        ) {
            Text(
                text = title,
                fontSize = if (isLandscape) 14.sp else 15.5.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                maxLines = 1,
                softWrap = false
            )

            Surface(
                color = colors.background.copy(alpha = 0.65f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    1.dp,
                    if (isSearchFocused) colors.operatorKeyText else colors.textSecondary.copy(alpha = 0.22f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(if (isLandscape) 32.dp else 34.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = if (isLandscape) 8.dp else 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search units",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(if (isLandscape) 14.dp else 16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search...",
                                color = colors.textSecondary.copy(alpha = 0.7f),
                                fontSize = if (isLandscape) 12.5.sp else 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontSize = if (isLandscape) 12.5.sp else 13.sp,
                                color = colors.textPrimary
                            ),
                            cursorBrush = SolidColor(colors.operatorKeyText),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { isSearchFocused = it.isFocused }
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.size(if (isLandscape) 20.dp else 22.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(if (isLandscape) 13.dp else 14.dp)
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = {
                    focusManager.clearFocus()
                    onDismiss()
                },
                modifier = Modifier.size(if (isLandscape) 28.dp else 30.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(if (isLandscape) 17.dp else 19.dp)
                )
            }
        }

        HorizontalDivider(
            color = colors.textSecondary.copy(alpha = 0.15f),
            thickness = 1.dp,
            modifier = if (isLandscape) Modifier else Modifier.padding(horizontal = 20.dp)
        )

        if (filteredUnits.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No matching units",
                    fontSize = if (isLandscape) 13.5.sp else 15.sp,
                    color = colors.textSecondary
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val textMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
                val density = androidx.compose.ui.platform.LocalDensity.current
                val symbolFontSize = if (isLandscape) 12.5.sp else 13.5.sp
                val minSymbolWidth = if (isLandscape) 34.dp else 40.dp
                val symbolColWidth = remember(units, symbolFontSize, density) {
                    val style = androidx.compose.ui.text.TextStyle(
                        fontSize = symbolFontSize,
                        fontWeight = FontWeight.Bold
                    )
                    val maxPx = units.maxOfOrNull { unit ->
                        textMeasurer.measure(
                            text = unit.symbol,
                            style = style,
                            maxLines = 1,
                            softWrap = false
                        ).size.width
                    } ?: 0
                    val measuredDp = with(density) { maxPx.toDp() }
                    maxOf(minSymbolWidth, measuredDp + 2.dp)
                }
                LazyListBoundaryHaptics(listState)
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .blockSheetNestedDismiss(),
                    contentPadding = PaddingValues(
                        start = if (isLandscape) 12.dp else 20.dp,
                        end = if (showAlphabetRail) {
                            if (isLandscape) 30.dp else 34.dp
                        } else {
                            if (isLandscape) 12.dp else 20.dp
                        },
                        top = if (isLandscape) 8.dp else 12.dp,
                        bottom = if (isLandscape) 8.dp else 12.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 8.dp)
                ) {
                    items(
                        items = pickerEntries,
                        key = { entry ->
                            when (entry) {
                                is UnitPickerEntry.Header -> "hdr_${entry.title}"
                                is UnitPickerEntry.Item -> entry.unit.id
                            }
                        }
                    ) { entry ->
                        when (entry) {
                            is UnitPickerEntry.Header -> {
                                Text(
                                    text = entry.title,
                                    fontSize = if (isLandscape) 11.5.sp else 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textSecondary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = 4.dp,
                                            top = if (entry.title == UnitConverterEngine.GROUP_IMPERIAL) {
                                                if (isLandscape) 6.dp else 8.dp
                                            } else {
                                                2.dp
                                            },
                                            bottom = 2.dp
                                        )
                                )
                            }
                            is UnitPickerEntry.Item -> {
                                val unit = entry.unit
                                val isSelected = unit.id == selectedUnit.id
                                Surface(
                                    color = if (isSelected) colors.operatorKeyBg.copy(alpha = 0.85f) else colors.functionKeyBg.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(if (isLandscape) 12.dp else 14.dp),
                                    border = if (isSelected) BorderStroke(1.dp, colors.operatorKeyText.copy(alpha = 0.45f)) else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(if (isLandscape) 12.dp else 14.dp))
                                        .clickable {
                                            focusManager.clearFocus()
                                            onSelect(unit)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(
                                                horizontal = if (isLandscape) 12.dp else 14.dp,
                                                vertical = if (isLandscape) 9.dp else 12.dp
                                            ),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 10.dp else 12.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = unit.symbol,
                                                fontSize = symbolFontSize,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) colors.operatorKeyText else colors.textSecondary,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.width(symbolColWidth)
                                            )
                                            Text(
                                                text = unit.name,
                                                fontSize = if (isLandscape) 13.5.sp else 15.sp,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                                color = if (isSelected) colors.operatorKeyText else colors.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (highlightedLocationId != null && unit.id == highlightedLocationId) {
                                                Icon(
                                                    imageVector = Icons.Default.LocationOn,
                                                    contentDescription = "Detected approx. location",
                                                    tint = if (isSelected) colors.operatorKeyText else colors.textSecondary,
                                                    modifier = Modifier.size(if (isLandscape) 13.dp else 15.dp)
                                                )
                                            }
                                        }

                                        if (isSelected) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected",
                                                tint = colors.operatorKeyText,
                                                modifier = Modifier.size(if (isLandscape) 16.dp else 18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showAlphabetRail) {
                    var railHeightPx by remember { mutableIntStateOf(1) }
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .padding(
                                end = if (isLandscape) 4.dp else 6.dp,
                                top = if (isLandscape) 6.dp else 10.dp,
                                bottom = if (isLandscape) 6.dp else 10.dp
                            )
                            .width(if (isLandscape) 20.dp else 24.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.functionKeyBg.copy(alpha = 0.45f))
                            .padding(vertical = 3.dp)
                            .onSizeChanged { size ->
                                railHeightPx = size.height.coerceAtLeast(1)
                            }
                            .pointerInput(letterEntries) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    fun selectAtY(y: Float) {
                                        if (letterEntries.isEmpty()) return
                                        val frac = (y / railHeightPx.toFloat()).coerceIn(0f, 0.9999f)
                                        val idx = (frac * letterEntries.size).toInt()
                                            .coerceIn(0, letterEntries.lastIndex)
                                        val entry = letterEntries[idx]
                                        if (activeDragChar != entry.key) {
                                            activeDragChar = entry.key
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            coroutineScope.launch {
                                                listState.scrollToItem(entry.value)
                                            }
                                        }
                                    }

                                    selectAtY(down.position.y)
                                    down.consume()

                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull() ?: break
                                        if (!change.pressed) {
                                            change.consume()
                                            break
                                        }
                                        selectAtY(change.position.y)
                                        change.consume()
                                    }
                                    activeDragChar = null
                                }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        val letterSize = when {
                            isLandscape && letterEntries.size > 16 -> 8.sp
                            isLandscape -> 9.5.sp
                            letterEntries.size > 18 -> 10.sp
                            else -> 11.sp
                        }
                        letterEntries.forEach { entry ->
                            val isActiveLetter = highlightedChar == entry.key
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = entry.key.toString(),
                                    fontSize = letterSize,
                                    lineHeight = letterSize,
                                    fontWeight = if (isActiveLetter) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isActiveLetter) colors.operatorKeyText else colors.textSecondary
                                )
                            }
                        }
                    }

                    val dragChar = activeDragChar
                    if (dragChar != null) {
                        Surface(
                            shape = CircleShape,
                            color = colors.operatorKeyBg,
                            border = BorderStroke(1.dp, colors.operatorKeyText.copy(alpha = 0.6f)),
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = if (isLandscape) 34.dp else 40.dp)
                                .size(if (isLandscape) 40.dp else 48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = dragChar.toString(),
                                    fontSize = if (isLandscape) 18.sp else 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.operatorKeyText
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConverterNumpad(
    onDigit: (String) -> Unit,
    onDecimal: () -> Unit,
    onDoubleZero: () -> Unit,
    onToggleSign: () -> Unit,
    onClear: () -> Unit,
    onBackspace: () -> Unit,
    onSwap: () -> Unit,
    swapTrigger: Int = 0,
    modifier: Modifier = Modifier,
    isLandscape: Boolean = false
) {
    val colors = LocalCalculatorColors.current
    val rowSpacing = if (isLandscape) 4.dp else 6.dp
    val colSpacing = if (isLandscape) 6.dp else 8.dp

    // Smooth 180-degree rotation animation on swap button press
    val swapRotation by animateFloatAsState(
        targetValue = swapTrigger * 180f,
        animationSpec = spring(
            dampingRatio = 0.65f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "swapNumpadRotation"
    )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(rowSpacing)
    ) {
        // Row 1: 7, 8, 9, AC
        Row(
            modifier = Modifier.fillMaxWidth().then(if (isLandscape) Modifier.weight(1f) else Modifier),
            horizontalArrangement = Arrangement.spacedBy(colSpacing)
        ) {
            NumpadButton(text = "7", onClick = { onDigit("7") }, modifier = Modifier.weight(1f), isLandscape = isLandscape)
            NumpadButton(text = "8", onClick = { onDigit("8") }, modifier = Modifier.weight(1f), isLandscape = isLandscape)
            NumpadButton(text = "9", onClick = { onDigit("9") }, modifier = Modifier.weight(1f), isLandscape = isLandscape)
            NumpadButton(
                text = "AC",
                onClick = onClear,
                bgColor = colors.clearKeyBg,
                textColor = colors.clearKeyText,
                modifier = Modifier.weight(1f),
                isLandscape = isLandscape
            )
        }

        // Row 2: 4, 5, 6, ⌫
        Row(
            modifier = Modifier.fillMaxWidth().then(if (isLandscape) Modifier.weight(1f) else Modifier),
            horizontalArrangement = Arrangement.spacedBy(colSpacing)
        ) {
            NumpadButton(text = "4", onClick = { onDigit("4") }, modifier = Modifier.weight(1f), isLandscape = isLandscape)
            NumpadButton(text = "5", onClick = { onDigit("5") }, modifier = Modifier.weight(1f), isLandscape = isLandscape)
            NumpadButton(text = "6", onClick = { onDigit("6") }, modifier = Modifier.weight(1f), isLandscape = isLandscape)
            NumpadButton(
                icon = Icons.AutoMirrored.Filled.Backspace,
                onClick = onBackspace,
                bgColor = colors.functionKeyBg,
                textColor = colors.functionKeyText,
                modifier = Modifier.weight(1f),
                isLandscape = isLandscape
            )
        }

        // Row 3: 1, 2, 3, ±
        Row(
            modifier = Modifier.fillMaxWidth().then(if (isLandscape) Modifier.weight(1f) else Modifier),
            horizontalArrangement = Arrangement.spacedBy(colSpacing)
        ) {
            NumpadButton(text = "1", onClick = { onDigit("1") }, modifier = Modifier.weight(1f), isLandscape = isLandscape)
            NumpadButton(text = "2", onClick = { onDigit("2") }, modifier = Modifier.weight(1f), isLandscape = isLandscape)
            NumpadButton(text = "3", onClick = { onDigit("3") }, modifier = Modifier.weight(1f), isLandscape = isLandscape)
            NumpadButton(
                text = "±",
                onClick = onToggleSign,
                bgColor = colors.functionKeyBg,
                textColor = colors.functionKeyText,
                modifier = Modifier.weight(1f),
                isLandscape = isLandscape
            )
        }

        // Row 4: 00, 0, ., ⇌ (Restored single Swap button in the numpad with animated rotation)
        Row(
            modifier = Modifier.fillMaxWidth().then(if (isLandscape) Modifier.weight(1f) else Modifier),
            horizontalArrangement = Arrangement.spacedBy(colSpacing)
        ) {
            NumpadButton(text = "00", onClick = onDoubleZero, modifier = Modifier.weight(1f), isLandscape = isLandscape)
            NumpadButton(text = "0", onClick = { onDigit("0") }, modifier = Modifier.weight(1f), isLandscape = isLandscape)
            NumpadButton(text = ".", onClick = onDecimal, modifier = Modifier.weight(1f), isLandscape = isLandscape)
            NumpadButton(
                icon = Icons.Default.SwapVert,
                iconModifier = Modifier.graphicsLayer { rotationZ = swapRotation },
                onClick = onSwap,
                bgColor = colors.operatorKeyBg,
                textColor = colors.operatorKeyText,
                modifier = Modifier.weight(1f),
                isLandscape = isLandscape
            )
        }
    }
}

@Composable
private fun NumpadButton(
    text: String = "",
    icon: ImageVector? = null,
    iconModifier: Modifier = Modifier,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    bgColor: Color? = null,
    textColor: Color? = null,
    isLandscape: Boolean = false
) {
    val colors = LocalCalculatorColors.current
    val background = bgColor ?: colors.numberKeyBg
    val contentColor = textColor ?: colors.numberKeyText
    val height = if (isLandscape) Modifier.fillMaxHeight() else Modifier.height(56.dp)

    Surface(
        onClick = onClick,
        color = background,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.then(height)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(24.dp).then(iconModifier)
                )
            } else {
                Text(
                    text = text,
                    fontSize = if (text.length > 2) 18.sp else 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor
                )
            }
        }
    }
}
