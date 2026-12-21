package com.calculator.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.calculator.app.data.local.CalculationRecord
import com.calculator.app.data.preferences.AppThemeMode
import com.calculator.app.data.repository.CalculatorRepository
import com.calculator.app.data.repository.ICalculatorRepository
import com.calculator.app.domain.EvalResult
import com.calculator.app.domain.MathEvaluator
import com.calculator.app.ui.components.ClipboardHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CalculatorViewModel(
    private val repository: ICalculatorRepository,
    private val externalScope: CoroutineScope? = null
) : ViewModel() {

    private val evaluator = MathEvaluator()

    private val scope: CoroutineScope
        get() = externalScope ?: viewModelScope

    private val _state = MutableStateFlow(CalculatorState())
    val state: StateFlow<CalculatorState> = _state.asStateFlow()

    init {
        // Collect history from database
        scope.launch {
            repository.history.collect { historyList ->
                _state.update { it.copy(historyList = historyList) }
            }
        }

        // Collect theme preference
        scope.launch {
            repository.themeMode.collect { themeMode ->
                _state.update { it.copy(themeMode = themeMode) }
            }
        }

        // Collect numbering system preference
        scope.launch {
            repository.numberingSystem.collect { system ->
                _state.update { it.copy(numberingSystem = system) }
            }
        }
    }

    fun onAction(action: CalculatorAction) {
        when (action) {
            is CalculatorAction.Number -> appendNumber(action.digit)
            is CalculatorAction.Decimal -> appendDecimal()
            is CalculatorAction.Operator -> appendOperator(action.symbol)
            is CalculatorAction.SquareRoot -> appendSquareRoot()
            is CalculatorAction.CubeRoot -> appendCubeRoot()
            is CalculatorAction.Factorial -> appendFactorial()
            is CalculatorAction.Percentage -> appendPercentage()
            is CalculatorAction.ParenthesisOpen -> appendParenthesisOpen()
            is CalculatorAction.ParenthesisClose -> appendParenthesisClose()
            is CalculatorAction.ConstantPi -> appendConstant("π")
            is CalculatorAction.ConstantE -> appendConstant("e")
            is CalculatorAction.Answer -> appendConstant("Ans")
            is CalculatorAction.Backspace -> handleBackspace()
            is CalculatorAction.MoveCursor -> {
                val current = _state.value.expression
                val sanitized = sanitizeCursorIndex(current, action.newIndex)
                _state.update {
                    it.copy(
                        cursorIndex = sanitized,
                        isResultCalculated = false
                    )
                }
            }
            is CalculatorAction.ClearAll -> handleClearAll()
            is CalculatorAction.Calculate -> handleCalculate()
            is CalculatorAction.Paste -> handlePaste(action.text)
            is CalculatorAction.Cut -> handleCut()
            is CalculatorAction.ReplaceExpression -> handleReplaceExpression(action.text, action.cursorIndex)
            is CalculatorAction.ToggleScientificMode -> {
                _state.update {
                    it.copy(isScientificMode = !it.isScientificMode)
                }
            }
            is CalculatorAction.SelectTab -> {
                _state.update {
                    it.copy(activeTab = action.tab)
                }
            }
            is CalculatorAction.ToggleAngleMode -> {
                val newAngleMode = !_state.value.isDegreeMode
                _state.update { it.copy(isDegreeMode = newAngleMode) }
                updatePreview(_state.value.expression)
            }
            is CalculatorAction.ToggleInvMode -> {
                _state.update { it.copy(isInvMode = !it.isInvMode) }
            }
            is CalculatorAction.ToggleHypMode -> {
                _state.update { it.copy(isHypMode = !it.isHypMode) }
            }
            is CalculatorAction.ScientificFunction -> {
                appendScientificFunction(action.function)
            }
            is CalculatorAction.Square -> {
                appendSquare()
            }
            is CalculatorAction.PowerCube -> {
                appendPowerCube()
            }
            is CalculatorAction.Reciprocal -> {
                appendReciprocal()
            }
            is CalculatorAction.LogBaseY -> {
                applyTwoOperandPrefixOp(isLogBase = true)
            }
            is CalculatorAction.YthRoot -> {
                applyTwoOperandPrefixOp(isLogBase = false)
            }
            is CalculatorAction.ToggleHistorySheet -> {
                _state.update { it.copy(isHistoryVisible = action.show) }
            }
            is CalculatorAction.ToggleThemeDialog -> {
                _state.update { it.copy(isThemeDialogVisible = action.show) }
            }
            is CalculatorAction.ToggleAppInfoDialog -> {
                _state.update { it.copy(isAppInfoDialogVisible = action.show) }
            }
            is CalculatorAction.ToggleNumberFormatDialog -> {
                _state.update { it.copy(isNumberFormatDialogVisible = action.show) }
            }
            is CalculatorAction.ToggleTheme -> {
                val nextMode = when (_state.value.themeMode) {
                    AppThemeMode.LIGHT -> AppThemeMode.DARK
                    AppThemeMode.DARK -> AppThemeMode.LIGHT
                    AppThemeMode.SYSTEM -> AppThemeMode.LIGHT
                }
                repository.setThemeMode(nextMode)
            }
            is CalculatorAction.SelectTheme -> {
                repository.setThemeMode(action.mode)
                _state.update { it.copy(isThemeDialogVisible = false) }
            }
            is CalculatorAction.SelectNumberingSystem -> {
                repository.setNumberingSystem(action.system)
                _state.update { it.copy(isNumberFormatDialogVisible = false) }
            }
            is CalculatorAction.HistoryItemClicked -> {
                handleHistoryItemClicked(action.record, action.reuseResult)
            }
            is CalculatorAction.DeleteHistoryItem -> {
                scope.launch {
                    repository.deleteCalculation(action.record)
                }
            }
            is CalculatorAction.ClearAllHistory -> {
                scope.launch {
                    repository.clearHistory()
                }
            }
        }
    }

    private fun insertAtCursor(textToInsert: String, updatePreviewAfter: Boolean = true) {
        if (_state.value.isResultCalculated) {
            _state.update {
                it.copy(
                    expression = textToInsert,
                    cursorIndex = textToInsert.length,
                    finalResult = "",
                    previewResult = "",
                    errorMessage = null,
                    isResultCalculated = false
                )
            }
            if (updatePreviewAfter) updatePreview(textToInsert)
            return
        }

        val current = _state.value.expression
        val cursor = sanitizeCursorIndex(current, _state.value.cursorIndex)
        val before = current.substring(0, cursor)
        val after = current.substring(cursor)

        val trimmedBefore = before.trimEnd()
        val trimmedAfter = after.trimStart()

        val updated: String
        val newCursor: Int

        // Inserting before an operator: attach cleanly to left operand, preserve " op " after
        if (leadingBinaryOpLength(trimmedAfter) > 0) {
            updated = "$trimmedBefore$textToInsert $trimmedAfter"
            newCursor = trimmedBefore.length + textToInsert.length
        }
        // Inserting after an operator: attach cleanly to right operand, preserve " op " before
        else if (trailingBinaryOpLength(trimmedBefore) > 0) {
            updated = "$trimmedBefore $textToInsert$trimmedAfter"
            newCursor = trimmedBefore.length + 1 + textToInsert.length
        } else {
            updated = before + textToInsert + after
            newCursor = cursor + textToInsert.length
        }

        _state.update {
            it.copy(
                expression = updated,
                cursorIndex = newCursor,
                errorMessage = null,
                isResultCalculated = false
            )
        }
        if (updatePreviewAfter) updatePreview(updated)
    }

    private fun appendNumber(digit: String) {
        if (_state.value.isResultCalculated) {
            _state.update {
                it.copy(
                    expression = digit,
                    cursorIndex = digit.length,
                    finalResult = "",
                    previewResult = "",
                    errorMessage = null,
                    isResultCalculated = false
                )
            }
            updatePreview(digit)
            return
        }

        val current = _state.value.expression
        val cursor = sanitizeCursorIndex(current, _state.value.cursorIndex)

        // If expression is "0" and cursor is at end, replace "0" with digit
        if (current == "0" && cursor == 1) {
            _state.update {
                it.copy(
                    expression = digit,
                    cursorIndex = digit.length,
                    errorMessage = null,
                    isResultCalculated = false
                )
            }
            updatePreview(digit)
            return
        }

        val before = current.substring(0, cursor)
        val after = current.substring(cursor)

        val trimmedBefore = before.trimEnd()
        val trimmedAfter = after.trimStart()

        val updated: String
        val newCursor: Int

        // Case 1: Inserting before an operator (e.g. cursor anywhere in "12 |+ 34" or "8| logᵧ 2")
        if (leadingBinaryOpLength(trimmedAfter) > 0) {
            updated = "$trimmedBefore$digit $trimmedAfter"
            newCursor = trimmedBefore.length + digit.length
        }
        // Case 2: Inserting after an operator (e.g. cursor anywhere in "12 +| 34" or "8 logᵧ| 2")
        else if (trailingBinaryOpLength(trimmedBefore) > 0) {
            updated = "$trimmedBefore $digit$trimmedAfter"
            newCursor = trimmedBefore.length + 1 + digit.length
        }
        // Case 3: Inserting between digits where stray whitespace exists (e.g. "12 " and "34")
        else if (trimmedBefore.isNotEmpty() && trimmedBefore.last().isDigit() &&
            trimmedAfter.isNotEmpty() && trimmedAfter.first().isDigit()
        ) {
            updated = "$trimmedBefore$digit$trimmedAfter"
            newCursor = trimmedBefore.length + digit.length
        } else {
            updated = before + digit + after
            newCursor = cursor + digit.length
        }

        _state.update {
            it.copy(
                expression = updated,
                cursorIndex = newCursor,
                errorMessage = null,
                isResultCalculated = false
            )
        }
        updatePreview(updated)
    }

    private fun appendDecimal() {
        if (_state.value.isResultCalculated) {
            _state.update {
                it.copy(
                    expression = "0.",
                    cursorIndex = 2,
                    finalResult = "",
                    previewResult = "",
                    errorMessage = null,
                    isResultCalculated = false
                )
            }
            return
        }

        val current = _state.value.expression
        if (current.isEmpty()) {
            val updated = "0."
            _state.update {
                it.copy(
                    expression = updated,
                    cursorIndex = 2,
                    errorMessage = null,
                    isResultCalculated = false
                )
            }
            return
        }

        val cursor = sanitizeCursorIndex(current, _state.value.cursorIndex)
        val before = current.substring(0, cursor)
        val after = current.substring(cursor)

        val trimmedBefore = before.trimEnd()
        val trimmedAfter = after.trimStart()

        // If inserting before an operator: decimal belongs to left operand
        if (leadingBinaryOpLength(trimmedAfter) > 0) {
            val numBefore = trimmedBefore.takeLastWhile { it.isDigit() || it == '.' }
            if (!numBefore.contains('.')) {
                val insertion = if (trimmedBefore.isNotEmpty() && trimmedBefore.last().isDigit()) "." else "0."
                val updated = "$trimmedBefore$insertion $trimmedAfter"
                val newCursor = trimmedBefore.length + insertion.length
                _state.update {
                    it.copy(
                        expression = updated,
                        cursorIndex = newCursor,
                        errorMessage = null,
                        isResultCalculated = false
                    )
                }
                updatePreview(updated)
            }
            return
        }

        // Check if last number segment already contains a dot
        val numBefore = before.takeLastWhile { it.isDigit() || it == '.' }
        val numAfter = after.takeWhile { it.isDigit() || it == '.' }
        val fullNum = numBefore + numAfter

        if (!fullNum.contains('.')) {
            val insertion = if (before.isNotEmpty() && before.last().isDigit()) "." else "0."
            val updated = before + insertion + after
            val newCursor = cursor + insertion.length
            _state.update {
                it.copy(
                    expression = updated,
                    cursorIndex = newCursor,
                    errorMessage = null,
                    isResultCalculated = false
                )
            }
            updatePreview(updated)
        }
    }

    private fun appendOperator(op: String) {
        val current = _state.value.expression
        val opSuffix = if (op == "√[") "" else " "

        if (_state.value.isResultCalculated && _state.value.finalResult.isNotEmpty()) {
            // Chain from previous calculation result
            val chained = _state.value.finalResult + " " + op + opSuffix
            _state.update {
                it.copy(
                    expression = chained,
                    cursorIndex = chained.length,
                    finalResult = "",
                    errorMessage = null,
                    isResultCalculated = false
                )
            }
            return
        }

        val isMinus = op == "−" || op == "-"

        if (current.isEmpty()) {
            if (isMinus) {
                _state.update { it.copy(expression = "-", cursorIndex = 1, errorMessage = null) }
            }
            return
        }

        val cursor = sanitizeCursorIndex(current, _state.value.cursorIndex)
        val before = current.substring(0, cursor)
        val after = current.substring(cursor)

        if (after.isEmpty()) {
            val trimmed = current.trimEnd()

            // Check if trimmed ends with operator + negative sign e.g. "6 × -" or "8 log base -" or "5 √[-"
            val hasTrailingNegativeAfterOp = trimmed.endsWith("× -") || trimmed.endsWith("* -") ||
                    trimmed.endsWith("÷ -") || trimmed.endsWith("/ -") ||
                    trimmed.endsWith("^ -") || trimmed.endsWith("log base -") ||
                    trimmed.endsWith("logᵧ -") || trimmed.endsWith("ʸ√ -") ||
                    trimmed.endsWith("√[ -") || trimmed.endsWith("√[-") ||
                    trimmed.endsWith("(-") || trimmed.endsWith("√-")

            if (hasTrailingNegativeAfterOp) {
                if (isMinus) {
                    // Ignore extra minus
                    return
                } else {
                    // User pressed another binary operator: replace the operator combo cleanly
                    val withoutSign = trimmed.dropLast(1).trimEnd()
                    if (withoutSign.endsWith("(") || withoutSign.endsWith("√")) return
                    val trailingLen = trailingOpForReplacementLength(withoutSign)
                    val withoutOp = withoutSign.dropLast(trailingLen).trimEnd()
                    val updated = if (withoutOp.isEmpty()) "" else "$withoutOp $op$opSuffix"
                    _state.update { it.copy(expression = updated, cursorIndex = updated.length, errorMessage = null, isResultCalculated = false) }
                    return
                }
            }

            val endsWithMultiply = trimmed.endsWith("×") || trimmed.endsWith("*")
            val endsWithDivide = trimmed.endsWith("÷") || trimmed.endsWith("/")
            val endsWithPower = trimmed.endsWith("^")
            val endsWithPlus = trimmed.endsWith("+")
            val endsWithMinus = trimmed.endsWith("−") || trimmed.endsWith("-")
            val endsWithInfixToken = trimmed.endsWith("log base") || trimmed.endsWith("logᵧ") || trimmed.endsWith("ʸ√")
            val endsWithRootBracket = trimmed.endsWith("√[")
            val endsWithPrefixRoot = trimmed.endsWith("√")
            val endsWithOpenParen = trimmed.endsWith("(")

            if (isMinus) {
                // Attach unary minus directly after √[, √ prefixes (e.g. ³√-), or function open parens (e.g. log₂(-4))
                if (endsWithRootBracket || endsWithPrefixRoot || LOG_BASE_OPEN_REGEX.containsMatchIn(trimmed)) {
                    val updated = "$trimmed-"
                    _state.update { it.copy(expression = updated, cursorIndex = updated.length, errorMessage = null, isResultCalculated = false) }
                    return
                }
                // When user types minus after multiply, divide, power, log base, ʸ√, or open paren, append negative sign!
                if (endsWithMultiply || endsWithDivide || endsWithPower || endsWithInfixToken || endsWithOpenParen) {
                    val updated = "$trimmed -"
                    _state.update { it.copy(expression = updated, cursorIndex = updated.length, errorMessage = null, isResultCalculated = false) }
                    return
                }
                // If previous is plus: 6 + and user taps -, replace with -
                if (endsWithPlus) {
                    val withoutLast = trimmed.dropLast(1).trimEnd()
                    val updated = "$withoutLast $op$opSuffix"
                    _state.update { it.copy(expression = updated, cursorIndex = updated.length, errorMessage = null, isResultCalculated = false) }
                    return
                }
                // If previous is minus: already minus, do nothing
                if (endsWithMinus) {
                    return
                }
            } else {
                // Non-minus binary operator (+, ×, ÷, ^, log base, √[)
                if (endsWithPrefixRoot || endsWithOpenParen) {
                    return
                }
                val trailingLen = trailingOpForReplacementLength(trimmed)
                if (trailingLen > 0) {
                    val withoutLast = trimmed.dropLast(trailingLen).trimEnd()
                    val updated = if (withoutLast.isEmpty()) "" else "$withoutLast $op$opSuffix"
                    _state.update { it.copy(expression = updated, cursorIndex = updated.length, errorMessage = null, isResultCalculated = false) }
                    return
                }
            }

            val updated = "$trimmed $op$opSuffix"
            _state.update { it.copy(expression = updated, cursorIndex = updated.length, errorMessage = null, isResultCalculated = false) }
        } else {
            // Cursor is in the middle of expression
            val trimmedBefore = before.trimEnd()
            val trailingLen = trailingOpForReplacementLength(trimmedBefore)

            val newBefore = if (trailingLen > 0) {
                val withoutLast = trimmedBefore.dropLast(trailingLen).trimEnd()
                if (withoutLast.isEmpty()) "" else "$withoutLast $op$opSuffix"
            } else {
                "$trimmedBefore $op$opSuffix"
            }
            var cleanAfter = after.trimStart()
            // If after starts with an operator, replace it cleanly instead of producing double operators
            val leadingLen = leadingBinaryOpLength(cleanAfter)
            if (leadingLen > 0) {
                cleanAfter = cleanAfter.drop(leadingLen).trimStart()
            }
            val updated = newBefore + cleanAfter
            val newCursor = newBefore.length
            _state.update { it.copy(expression = updated, cursorIndex = newCursor, errorMessage = null, isResultCalculated = false) }
        }
        updatePreview(_state.value.expression)
    }

    private fun applyTwoOperandPrefixOp(isLogBase: Boolean) {
        if (_state.value.isResultCalculated && _state.value.finalResult.isNotEmpty()) {
            val baseOrIndex = formatResultAsExponentOperand(_state.value.finalResult) ?: return
            val opToken = if (isLogBase) {
                "log${toSubscriptNumber(baseOrIndex)}("
            } else {
                "${toSuperscriptNumber(baseOrIndex)}√"
            }
            _state.update {
                it.copy(
                    expression = opToken,
                    cursorIndex = opToken.length,
                    finalResult = "",
                    previewResult = "",
                    errorMessage = null,
                    isResultCalculated = false
                )
            }
            updatePreview(opToken)
            return
        }

        val current = _state.value.expression
        if (current.isEmpty()) return

        val cursor = sanitizeCursorIndex(current, _state.value.cursorIndex)
        val before = current.substring(0, cursor)
        val after = current.substring(cursor)

        val logMatch = LOG_BASE_OPEN_REGEX.find(before)
        if (logMatch != null) {
            if (isLogBase) return
            val xPlain = fromSubscriptNumber(logMatch.groupValues[1])
            val replacement = "${toSuperscriptNumber(xPlain)}√"
            val newBefore = before.dropLast(logMatch.value.length) + replacement
            val updated = newBefore + after
            _state.update {
                it.copy(
                    expression = updated,
                    cursorIndex = newBefore.length,
                    errorMessage = null,
                    isResultCalculated = false
                )
            }
            updatePreview(updated)
            return
        }

        val rootMatch = NTH_ROOT_PREFIX_REGEX.find(before)
        if (rootMatch != null) {
            if (!isLogBase) return
            val xPlain = fromSuperscriptNumber(rootMatch.groupValues[1])
            val replacement = "log${toSubscriptNumber(xPlain)}("
            val newBefore = before.dropLast(rootMatch.value.length) + replacement
            val updated = newBefore + after
            _state.update {
                it.copy(
                    expression = updated,
                    cursorIndex = newBefore.length,
                    errorMessage = null,
                    isResultCalculated = false
                )
            }
            updatePreview(updated)
            return
        }

        val extracted = extractTrailingOperand(before) ?: return
        val (prefix, rawOperand) = extracted
        val opToken = if (isLogBase) {
            "log${toSubscriptNumber(rawOperand)}("
        } else {
            "${toSuperscriptNumber(rawOperand)}√"
        }
        val newBefore = prefix + opToken
        val updated = newBefore + after

        _state.update {
            it.copy(
                expression = updated,
                cursorIndex = newBefore.length,
                errorMessage = null,
                isResultCalculated = false
            )
        }
        updatePreview(updated)
    }

    private fun extractTrailingOperand(before: String): Pair<String, String>? {
        val trimmed = before.trimEnd()
        if (trimmed.isEmpty()) return null

        if (trimmed.endsWith("Ans")) {
            val ansPlain = formatPlainNumber(resolveAnsValue()) ?: return null
            return trimmed.dropLast(3) to ansPlain
        }

        if (trimmed.endsWith(")")) {
            var depth = 0
            var openIdx = -1
            for (i in trimmed.lastIndex downTo 0) {
                when (trimmed[i]) {
                    ')' -> depth++
                    '(' -> {
                        depth--
                        if (depth == 0) {
                            openIdx = i
                            break
                        }
                    }
                }
            }
            if (openIdx >= 0) {
                var startIdx = openIdx
                while (startIdx > 0 && isFunctionPrefixChar(trimmed[startIdx - 1])) {
                    startIdx--
                }
                val subExpr = trimmed.substring(startIdx)
                val res = evaluator.evaluate(subExpr, isDegreeMode = _state.value.isDegreeMode, ansValue = resolveAnsValue())
                if (res is EvalResult.Success) {
                    val plain = formatPlainNumber(res.value) ?: return null
                    return trimmed.substring(0, startIdx) to plain
                }
            }
            return null
        }

        var idx = trimmed.length
        var hasDot = false
        while (idx > 0) {
            val ch = trimmed[idx - 1]
            if (ch.isDigit()) {
                idx--
            } else if (ch == '.' && !hasDot) {
                hasDot = true
                idx--
            } else {
                break
            }
        }
        val numPart = trimmed.substring(idx)
        if (numPart.isEmpty() || numPart == ".") return null
        val normalizedNum = numPart.trimEnd('.').let { if (it.startsWith(".")) "0$it" else it }
        if (normalizedNum.isEmpty()) return null

        if (idx > 0 && (trimmed[idx - 1] == '-' || trimmed[idx - 1] == '−')) {
            val beforeMinus = trimmed.substring(0, idx - 1).trimEnd().lastOrNull()
            val isUnaryMinus = beforeMinus == null ||
                beforeMinus == '(' ||
                beforeMinus == '[' ||
                beforeMinus == '√' ||
                isOperatorChar(beforeMinus)
            if (isUnaryMinus) {
                val prefix = trimmed.substring(0, idx - 1)
                return prefix to "-$normalizedNum"
            }
        }

        return trimmed.substring(0, idx) to normalizedNum
    }

    private fun isFunctionPrefixChar(ch: Char): Boolean =
        ch.isLetter() || ch == '⁻' || ch == '¹' || ch == '²' || ch == '³' ||
            ch in '⁴'..'⁹' || ch == '⁰' || ch in '₀'..'₉' || ch == '₋' || ch == '√' || ch == '∛' || ch == '.'

    private fun formatResultAsExponentOperand(resultStr: String): String? {
        val cleaned = resultStr.replace(",", "").trim()
        if (cleaned.isEmpty() || cleaned == "Error" || cleaned.contains("Infinity") || cleaned.contains("NaN")) {
            return null
        }
        cleaned.toDoubleOrNull()?.takeIf { it.isFinite() }?.let { return cleaned }
        val parsed = parseFormattedResult(cleaned) ?: return null
        return formatPlainNumber(parsed)
    }

    private fun formatPlainNumber(value: Double): String? {
        if (!value.isFinite()) return null
        val absVal = kotlin.math.abs(value)
        if (absVal != 0.0 && (absVal >= 1e12 || absVal < 1e-6)) return null
        return evaluator.formatResult(value).takeIf { !it.contains("×") && it != "Error" }
    }

    private fun appendSquareRoot() {
        insertAtCursor("√")
    }

    private fun appendCubeRoot() {
        insertAtCursor("³√")
    }

    private fun appendFactorial() {
        val current = _state.value.expression
        if (current.isEmpty()) return
        val cursor = sanitizeCursorIndex(current, _state.value.cursorIndex)
        if (cursor == 0) return
        val before = current.substring(0, cursor)
        val prevChar = current[cursor - 1]
        if (prevChar.isDigit() || prevChar == ')' || prevChar == 'π' || prevChar == 'e' || before.endsWith("Ans")) {
            insertAtCursor("!")
        }
    }

    private fun appendPercentage() {
        if (_state.value.isResultCalculated && _state.value.finalResult.isNotEmpty()) {
            val chained = _state.value.finalResult + "%"
            _state.update {
                it.copy(
                    expression = chained,
                    cursorIndex = chained.length,
                    finalResult = "",
                    errorMessage = null,
                    isResultCalculated = false
                )
            }
            updatePreview(chained)
            return
        }
        val current = _state.value.expression
        if (current.isEmpty()) return
        val cursor = sanitizeCursorIndex(current, _state.value.cursorIndex)
        if (cursor == 0) return
        val before = current.substring(0, cursor)
        val prevChar = current[cursor - 1]
        if (prevChar.isDigit() || prevChar == ')' || prevChar == '!' || before.endsWith("Ans")) {
            insertAtCursor("%")
        }
    }

    private fun appendConstant(symbol: String) {
        insertAtCursor(symbol)
    }

    private fun appendSymbol(symbol: String) {
        insertAtCursor(symbol)
    }

    private fun appendParenthesisOpen() {
        if (_state.value.isResultCalculated) {
            handleClearAll()
        }
        insertAtCursor("(")
    }

    private fun appendParenthesisClose() {
        if (_state.value.isResultCalculated) return

        val current = _state.value.expression
        if (current.isEmpty()) return

        val cursor = sanitizeCursorIndex(current, _state.value.cursorIndex)
        if (cursor == 0) return

        val before = current.substring(0, cursor)

        val openStack = mutableListOf<Char>()
        for (ch in before) {
            when (ch) {
                '(', '[' -> openStack.add(ch)
                ')' -> openStack.lastIndexOf('(').takeIf { it >= 0 }?.let { openStack.removeAt(it) }
                ']' -> openStack.lastIndexOf('[').takeIf { it >= 0 }?.let { openStack.removeAt(it) }
            }
        }
        val expectedOpen = openStack.lastOrNull() ?: return
        val closingBracket = if (expectedOpen == '[') "]" else ")"

        // Close bracket can only be given as input if total open brackets exceed total close brackets
        val totalOpen = current.count { it == expectedOpen }
        val totalClose = current.count { it == closingBracket.first() }
        if (totalOpen <= totalClose) return

        // Must follow a valid operand (not '(', not '[', not an operator, and not '.')
        val trimmedBefore = before.trimEnd()
        val lastChar = trimmedBefore.lastOrNull() ?: return
        if (lastChar == '(' || lastChar == '[' || isOperatorChar(lastChar) || lastChar == '.' ||
            trailingBinaryOpLength(trimmedBefore) > 0
        ) return

        insertAtCursor(closingBracket)
    }

    private fun handleBackspace() {
        val current = _state.value.expression
        if (current.isEmpty()) return

        val cursor = sanitizeCursorIndex(current, _state.value.cursorIndex)
        if (cursor == 0) return

        val before = current.substring(0, cursor)
        val after = current.substring(cursor)

        val multiCharTokens = listOf(
            "tanh⁻¹(", "cosh⁻¹(", "sinh⁻¹(",
            "csch⁻¹(", "sech⁻¹(", "coth⁻¹(",
            "tan⁻¹(", "cos⁻¹(", "sin⁻¹(",
            "csc⁻¹(", "sec⁻¹(", "cot⁻¹(",
            "^(-1)",
            "sinh(", "cosh(", "tanh(",
            "csch(", "sech(", "coth(",
            "10^(", "sin(", "cos(", "tan(", "csc(", "sec(", "cot(", "log(", "abs(",
            " + ", " − ", " - ", " × ", " * ", " ÷ ", " / ", " ^ ", " % ", " log base ", " logᵧ ", " ʸ√ ", " √[",
            "log base", "ln(", "e^(", "2^(", "1/(", "logᵧ(", "logᵧ", "Ans",
            "^2", "^3", "(-", "³√(", "³√", "ʸ√(", "ʸ√", "√[", "√("
        )

        var deleteCount = 1
        val dynamicOpMatch = DYNAMIC_TWO_OP_SUFFIX_REGEX.find(before)
        val matchedToken = multiCharTokens.firstOrNull { before.endsWith(it) }
        if (dynamicOpMatch != null) {
            deleteCount = dynamicOpMatch.value.length
        } else if (matchedToken != null) {
            deleteCount = matchedToken.length
        } else if (before.endsWith(" ")) {
            val trimmed = before.trimEnd()
            val spacesCount = before.length - trimmed.length
            val trailingOpLen = trailingBinaryOpLength(trimmed)
            if (trailingOpLen > 0) {
                val withoutOp = trimmed.dropLast(trailingOpLen).trimEnd()
                deleteCount = before.length - withoutOp.length
            } else {
                deleteCount = spacesCount.coerceAtLeast(1)
            }
        }

        val newBefore = before.dropLast(deleteCount)
        val updated = newBefore + after
        val newCursor = (cursor - deleteCount).coerceAtLeast(0)

        _state.update {
            it.copy(
                expression = updated,
                cursorIndex = newCursor,
                finalResult = "",
                errorMessage = null,
                isResultCalculated = false
            )
        }
        updatePreview(updated)
    }

    private fun handleClearAll() {
        _state.update {
            it.copy(
                expression = "",
                cursorIndex = 0,
                previewResult = "",
                finalResult = "",
                errorMessage = null,
                isResultCalculated = false
            )
        }
    }

    private fun handlePaste(rawText: String) {
        val sanitized = ClipboardHelper.sanitizeCalculatorPaste(rawText)
        if (sanitized.isEmpty()) return

        if (_state.value.isResultCalculated) {
            _state.update {
                it.copy(
                    expression = sanitized,
                    cursorIndex = sanitized.length,
                    finalResult = "",
                    previewResult = "",
                    errorMessage = null,
                    isResultCalculated = false
                )
            }
            updatePreview(sanitized)
            return
        }

        val current = _state.value.expression
        // If current expression is "0", replace "0" with pasted content
        if (current == "0") {
            _state.update {
                it.copy(
                    expression = sanitized,
                    cursorIndex = sanitized.length,
                    errorMessage = null,
                    isResultCalculated = false
                )
            }
            updatePreview(sanitized)
            return
        }

        insertAtCursor(sanitized, updatePreviewAfter = true)
    }

    private fun handleCut() {
        handleClearAll()
    }

    private fun handleReplaceExpression(newText: String, newCursorIndex: Int) {
        if (newText.isEmpty()) {
            handleClearAll()
            return
        }
        val current = _state.value.expression
        val updated = if (newText.length < current.length) {
            newText
        } else {
            val sanitized = ClipboardHelper.sanitizeCalculatorPaste(newText)
            if (sanitized.isEmpty()) return
            sanitized
        }
        val clampedCursor = newCursorIndex.coerceIn(0, updated.length)
        _state.update {
            it.copy(
                expression = updated,
                cursorIndex = clampedCursor,
                finalResult = "",
                errorMessage = null,
                isResultCalculated = false
            )
        }
        updatePreview(updated)
    }

    private fun appendScientificFunction(func: String) {
        insertAtCursor(func)
    }

    private fun appendSquare() {
        val current = _state.value.expression
        if (_state.value.isResultCalculated && _state.value.finalResult.isNotEmpty()) {
            val updated = _state.value.finalResult + "^2"
            _state.update {
                it.copy(
                    expression = updated,
                    cursorIndex = updated.length,
                    finalResult = "",
                    errorMessage = null,
                    isResultCalculated = false
                )
            }
            updatePreview(updated)
            return
        }
        if (current.isEmpty()) return
        insertAtCursor("^2")
    }

    private fun appendPowerCube() {
        val current = _state.value.expression
        if (_state.value.isResultCalculated && _state.value.finalResult.isNotEmpty()) {
            val updated = _state.value.finalResult + "^3"
            _state.update {
                it.copy(
                    expression = updated,
                    cursorIndex = updated.length,
                    finalResult = "",
                    errorMessage = null,
                    isResultCalculated = false
                )
            }
            updatePreview(updated)
            return
        }
        if (current.isEmpty()) return
        insertAtCursor("^3")
    }

    private fun appendReciprocal() {
        val current = _state.value.expression
        if (_state.value.isResultCalculated && _state.value.finalResult.isNotEmpty()) {
            val updated = _state.value.finalResult + "^(-1)"
            _state.update {
                it.copy(
                    expression = updated,
                    cursorIndex = updated.length,
                    finalResult = "",
                    errorMessage = null,
                    isResultCalculated = false
                )
            }
            updatePreview(updated)
            return
        }
        if (current.isEmpty()) {
            insertAtCursor("1/(")
            return
        }
        insertAtCursor("^(-1)")
    }

    private fun resolveAnsValue(): Double {
        _state.value.lastAnswer?.let { if (it.isFinite()) return it }
        val historyResult = _state.value.historyList.firstOrNull()?.result
        if (!historyResult.isNullOrBlank()) {
            parseFormattedResult(historyResult)?.let { return it }
        }
        return 0.0
    }

    private fun parseFormattedResult(resultStr: String): Double? {
        val cleaned = resultStr.replace(",", "").trim()
        if (cleaned.isEmpty() || cleaned == "Error" || cleaned.contains("Infinity") || cleaned.contains("NaN")) {
            return null
        }
        val normalized = cleaned.replace(" × 10^", "E").replace("× 10^", "E")
        return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    private fun handleCalculate() {
        val current = _state.value.expression.trim()
        if (current.isEmpty()) return

        // Auto-balance open and close brackets so they are equal and produce no expression error
        val balancedExpression = autoBalanceParentheses(current)
        val ansValue = resolveAnsValue()

        when (val res = evaluator.evaluate(balancedExpression, isDegreeMode = _state.value.isDegreeMode, ansValue = ansValue)) {
            is EvalResult.Success -> {
                val formattedResult = res.formatted
                _state.update {
                    it.copy(
                        expression = balancedExpression,
                        finalResult = formattedResult,
                        lastAnswer = res.value,
                        previewResult = "",
                        errorMessage = null,
                        isResultCalculated = true,
                        cursorIndex = balancedExpression.length
                    )
                }
                // Save to history database
                scope.launch {
                    repository.saveCalculation(balancedExpression, formattedResult)
                }
            }
            is EvalResult.Error -> {
                _state.update {
                    it.copy(
                        errorMessage = res.message,
                        finalResult = "",
                        isResultCalculated = false
                    )
                }
            }
        }
    }

    private fun updatePreview(expr: String) {
        val clean = expr.trim()
        if (clean.isEmpty() || clean.toDoubleOrNull() != null) {
            _state.update { it.copy(previewResult = "") }
            return
        }

        val balanced = autoBalanceParentheses(clean)
        val ansValue = resolveAnsValue()

        when (val res = evaluator.evaluate(balanced, isDegreeMode = _state.value.isDegreeMode, ansValue = ansValue)) {
            is EvalResult.Success -> {
                _state.update { it.copy(previewResult = res.formatted) }
            }
            is EvalResult.Error -> {
                _state.update { it.copy(previewResult = "") }
            }
        }
    }

    private fun handleHistoryItemClicked(record: CalculationRecord, reuseResult: Boolean) {
        val targetTab = if (_state.value.activeTab == CalculatorTab.TOOLS) CalculatorTab.CALCULATOR else _state.value.activeTab
        if (reuseResult) {
            // Append result to current expression
            val current = _state.value.expression
            val updated = if (current.isEmpty()) record.result else "$current ${record.result}"
            _state.update {
                it.copy(
                    expression = updated,
                    cursorIndex = updated.length,
                    activeTab = targetTab,
                    isHistoryVisible = false,
                    isResultCalculated = false,
                    errorMessage = null
                )
            }
            updatePreview(updated)
        } else {
            // Load expression
            _state.update {
                it.copy(
                    expression = record.expression,
                    cursorIndex = record.expression.length,
                    finalResult = record.result,
                    previewResult = "",
                    activeTab = targetTab,
                    isHistoryVisible = false,
                    isResultCalculated = true,
                    errorMessage = null
                )
            }
        }
    }

    class Factory(private val repository: ICalculatorRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(CalculatorViewModel::class.java)) {
                return CalculatorViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }

    companion object {
        /**
         * Ensures that unclosed open parentheses '(' and root brackets '[' are automatically closed
         * in proper LIFO nesting order so evaluated and preview expressions parse cleanly.
         */
        fun autoBalanceParentheses(expression: String): String {
            val openStack = mutableListOf<Char>()
            for (ch in expression) {
                when (ch) {
                    '(', '[' -> openStack.add(ch)
                    ')' -> openStack.lastIndexOf('(').takeIf { it >= 0 }?.let { openStack.removeAt(it) }
                    ']' -> openStack.lastIndexOf('[').takeIf { it >= 0 }?.let { openStack.removeAt(it) }
                }
            }
            if (openStack.isEmpty()) return expression
            val closing = buildString(openStack.size) {
                for (i in openStack.indices.reversed()) {
                    append(if (openStack[i] == '[') ']' else ')')
                }
            }
            return expression + closing
        }

        /**
         * Determines whether a character is an operator symbol.
         */
        fun isOperatorChar(c: Char): Boolean =
            c == '+' || c == '−' || c == '-' || c == '×' || c == '*' || c == '÷' || c == '/' || c == '^' || c == '%'

        fun leadingBinaryOpLength(trimmedAfter: String): Int = when {
            trimmedAfter.startsWith("log base") -> 8
            trimmedAfter.startsWith("logᵧ") -> 4
            trimmedAfter.startsWith("ʸ√") || trimmedAfter.startsWith("√[") -> 2
            trimmedAfter.isNotEmpty() && isOperatorChar(trimmedAfter.first()) -> 1
            else -> 0
        }

        fun trailingBinaryOpLength(trimmedBefore: String): Int = when {
            trimmedBefore.endsWith("log base") -> 8
            trimmedBefore.endsWith("logᵧ") -> 4
            trimmedBefore.endsWith("ʸ√") -> 2
            trimmedBefore.isNotEmpty() && isOperatorChar(trimmedBefore.last()) -> 1
            else -> 0
        }

        private fun trailingOpForReplacementLength(trimmedBefore: String): Int = when {
            trimmedBefore.endsWith("√[") -> 2
            else -> trailingBinaryOpLength(trimmedBefore)
        }

        /**
         * Ensures that the cursor cannot be positioned inside the visual padding spaces
         * surrounding operators (e.g. in "5 × ", cursor cannot sit between ' ' and '×' or between '×' and ' ')
         * or inside multi-character atomic tokens ("log base", "√[", "logᵧ", "ʸ√", "Ans").
         */
        fun sanitizeCursorIndex(expression: String, index: Int): Int {
            if (expression.isEmpty()) return 0
            val clamped = index.coerceIn(0, expression.length)
            if (clamped <= 0 || clamped >= expression.length) return clamped

            // Snap cursor out of padded multi-char infix operators (" log base ", " logᵧ ", " ʸ√ ")
            for (op in listOf("log base", "logᵧ", "ʸ√")) {
                var searchStart = 0
                while (searchStart < expression.length) {
                    val opStart = expression.indexOf(op, searchStart)
                    if (opStart < 0) break
                    val opEnd = opStart + op.length
                    var spanStart = opStart
                    while (spanStart > 0 && expression[spanStart - 1] == ' ') spanStart--
                    var spanEnd = opEnd
                    while (spanEnd < expression.length && expression[spanEnd] == ' ') spanEnd++
                    if (clamped in spanStart until spanEnd && (spanStart < opStart || spanEnd > opEnd || clamped in (opStart + 1) until opEnd)) {
                        return if (clamped - spanStart <= spanEnd - clamped) spanStart else spanEnd
                    }
                    searchStart = opEnd
                }
            }

            // Snap cursor out of " √[" without consuming characters after '['
            var rootSearch = 0
            while (rootSearch < expression.length) {
                val opStart = expression.indexOf("√[", rootSearch)
                if (opStart < 0) break
                val opEnd = opStart + 2
                var spanStart = opStart
                while (spanStart > 0 && expression[spanStart - 1] == ' ') spanStart--
                if (clamped in spanStart until opEnd) {
                    return if (clamped - spanStart <= opEnd - clamped) spanStart else opEnd
                }
                rootSearch = opEnd
            }

            // Check if cursor is right before a single-char operator preceded by whitespace (e.g. at '×' in "5 |× ")
            if (isOperatorChar(expression[clamped])) {
                if (expression[clamped - 1] == ' ') {
                    var target = clamped - 1
                    while (target > 0 && expression[target - 1] == ' ') {
                        target--
                    }
                    return target
                }
            }

            // Check if cursor is on whitespace (e.g. "5 | × " or "5 × | ")
            if (expression[clamped] == ' ') {
                var f = clamped
                while (f < expression.length && expression[f] == ' ') f++
                if (leadingBinaryOpLength(expression.substring(f)) > 0) {
                    var b = clamped
                    while (b > 0 && expression[b - 1] == ' ') b--
                    return b
                }

                var b = clamped
                while (b > 0 && expression[b - 1] == ' ') b--
                if (trailingBinaryOpLength(expression.substring(0, b)) > 0) {
                    var target = clamped
                    while (target < expression.length && expression[target] == ' ') target++
                    return target
                }
            }

            // Keep cursor outside multi-char atomic tokens ("log₂(", "³√", "logᵧ(", "Ans")
            for (m in DYNAMIC_TWO_OP_REGEX.findAll(expression)) {
                val start = m.range.first
                val end = m.range.last + 1
                if (clamped in (start + 1) until end) {
                    return if (clamped - start <= end - clamped) start else end
                }
            }

            val atomicTokens = listOf("logᵧ(", "Ans")
            for (token in atomicTokens) {
                var searchStart = 0
                while (searchStart < expression.length) {
                    val tokenStart = expression.indexOf(token, searchStart)
                    if (tokenStart < 0) break
                    val tokenEnd = tokenStart + token.length
                    if (clamped in (tokenStart + 1) until tokenEnd) {
                        return if (clamped - tokenStart <= tokenEnd - clamped) tokenStart else tokenEnd
                    }
                    searchStart = tokenEnd
                }
            }

            return clamped
        }

        private val LOG_BASE_OPEN_REGEX = Regex("log(₋?[₀-₉]+(?:\\.[₀-₉]+)?)\\($")
        private val NTH_ROOT_PREFIX_REGEX = Regex("(⁻?[⁰¹²³⁴⁵⁶⁷⁸⁹]+(?:\\.[⁰¹²³⁴⁵⁶⁷⁸⁹]+)?)√$")
        private val DYNAMIC_TWO_OP_SUFFIX_REGEX = Regex("(log₋?[₀-₉]+(?:\\.[₀-₉]+)?\\(|⁻?[⁰¹²³⁴⁵⁶⁷⁸⁹]+(?:\\.[⁰¹²³⁴⁵⁶⁷⁸⁹]+)?√)$")
        private val DYNAMIC_TWO_OP_REGEX = Regex("log₋?[₀-₉]+(?:\\.[₀-₉]+)?\\(|⁻?[⁰¹²³⁴⁵⁶⁷⁸⁹]+(?:\\.[⁰¹²³⁴⁵⁶⁷⁸⁹]+)?√")

        fun toSubscriptNumber(numStr: String): String = buildString(numStr.length) {
            for (ch in numStr) {
                append(
                    when (ch) {
                        in '0'..'9' -> ('₀'.code + (ch.code - '0'.code)).toChar()
                        '-', '−' -> '₋'
                        else -> ch
                    }
                )
            }
        }

        fun fromSubscriptNumber(sub: String): String = buildString(sub.length) {
            for (ch in sub) {
                append(
                    when (ch) {
                        in '₀'..'₉' -> ('0'.code + (ch.code - '₀'.code)).toChar()
                        '₋' -> '-'
                        else -> ch
                    }
                )
            }
        }

        fun toSuperscriptNumber(numStr: String): String = buildString(numStr.length) {
            for (ch in numStr) {
                append(
                    when (ch) {
                        '0' -> '⁰'
                        '1' -> '¹'
                        '2' -> '²'
                        '3' -> '³'
                        in '4'..'9' -> ('⁴'.code + (ch.code - '4'.code)).toChar()
                        '-', '−' -> '⁻'
                        else -> ch
                    }
                )
            }
        }

        fun fromSuperscriptNumber(sup: String): String = buildString(sup.length) {
            for (ch in sup) {
                append(
                    when (ch) {
                        '⁰' -> '0'
                        '¹' -> '1'
                        '²' -> '2'
                        '³' -> '3'
                        in '⁴'..'⁹' -> ('4'.code + (ch.code - '⁴'.code)).toChar()
                        '⁻' -> '-'
                        '·' -> '.'
                        else -> ch
                    }
                )
            }
        }
    }
}
