package com.calculator.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import com.calculator.app.domain.tools.NumberBase

object ClipboardHelper {

    /**
     * Copies the given [text] to the system clipboard.
     * Shows a toast on API < 33 (Android 13+ automatically displays its own clipboard preview).
     */
    fun copy(context: Context, text: String, label: String = "Calculator", showToast: Boolean = true) {
        if (text.isEmpty()) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = ClipData.newPlainText(label, text)
        clipboard.setPrimaryClip(clip)

        if (showToast && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Copies the given [text] to the system clipboard as a cut operation.
     */
    fun cut(context: Context, text: String, label: String = "Calculator", showToast: Boolean = true) {
        if (text.isEmpty()) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = ClipData.newPlainText(label, text)
        clipboard.setPrimaryClip(clip)

        if (showToast && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, "Cut to clipboard", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Retrieves the text currently stored in the system clipboard, or null if none.
     */
    fun getClipboardText(context: Context): String? {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
        val clip = clipboard.primaryClip ?: return null
        if (clip.itemCount > 0) {
            val text = clip.getItemAt(0)?.coerceToText(context)?.toString()
            return if (!text.isNullOrBlank()) text else null
        }
        return null
    }

    /**
     * Checks whether the system clipboard currently contains non-empty text.
     */
    fun hasClipboardText(context: Context): Boolean {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
        val clip = clipboard.primaryClip ?: return false
        if (clip.itemCount > 0) {
            val text = clip.getItemAt(0)?.coerceToText(context)?.toString()
            return !text.isNullOrBlank()
        }
        return false
    }

    /**
     * Sanitizes raw clipboard text for pasting into the main calculator:
     * - Rejects URLs, web domains, and non-mathematical text.
     * - Strips currency symbols ($ € £ ₹ ¥ ₽ ₩).
     * - Normalizes `*` to `×`, `/` to `÷`, typographic dashes to `-`, `sqrt` to `√`, `pi` to `π`.
     * - Strips thousands separator commas (e.g. `1,000` -> `1000`).
     * - Validates that all alphabetical words are recognized math functions/constants.
     * - Requires at least one digit or constant (`π`, `e`).
     * - Retains only valid mathematical characters, operators, and functions.
     * Returns empty string `""` if the input is not a valid mathematical number or expression.
     */
    fun sanitizeCalculatorPaste(input: String): String {
        if (input.isBlank()) return ""
        var s = input.trim()

        // Reject URLs and web domains immediately
        val urlPattern = Regex("(?i)(://|www\\.|https?://|^[a-zA-Z0-9-]+\\.(com|org|net|io|co|in|edu|gov))")
        if (urlPattern.containsMatchIn(s)) {
            return ""
        }

        // Strip common currency symbols
        s = s.replace(Regex("[$€£₹¥₽₩]"), "")

        // Strip newlines and tabs
        s = s.replace(Regex("[\\r\\n\\t]"), " ")

        // Normalize arithmetic operators and symbols
        s = s.replace('*', '×')
        s = s.replace('/', '÷')
        s = s.replace('−', '-') // Unicode minus
        s = s.replace('–', '-') // En-dash
        s = s.replace('—', '-') // Em-dash
        s = s.replace("sqrt", "√", ignoreCase = true)
        s = s.replace("pi", "π", ignoreCase = true)
        s = s.replace(Regex("(?i)(?<![a-zA-Z])ans(?![a-zA-Z])"), "Ans")

        // Remove thousands separator commas between digits (e.g. "1,234,567.89" -> "1234567.89")
        s = s.replace(Regex("(?<=\\d),(?=\\d)"), "")

        // Check for recognized words/functions
        val allowedWords = listOf(
            "asinh", "acosh", "atanh", "acsch", "asech", "acoth",
            "arcsin", "arccos", "arctan",
            "sinh", "cosh", "tanh", "csch", "sech", "coth",
            "asin", "acos", "atan", "acsc", "asec", "acot",
            "yroot", "sqrt", "sin", "cos", "tan", "csc", "sec", "cot",
            "log", "base", "abs", "deg", "rad", "ans", "ln", "pi", "e"
        )

        val words = Regex("[a-zA-Z]+").findAll(s).map { it.value.lowercase() }.toList()
        val allowedSet = allowedWords.toSet()
        for (w in words) {
            if (!allowedSet.contains(w)) {
                return ""
            }
        }

        // Must contain at least one digit, constant (π or e), or Ans token
        if (!Regex("(?i)([\\dπe]|(?<![a-zA-Z])ans(?![a-zA-Z]))").containsMatchIn(s)) {
            return ""
        }

        // Allowed characters check (digits, operators, valid function letters, powers, logᵧ, ʸ√)
        var testStr = s
        for (w in allowedWords) {
            testStr = testStr.replace(Regex("(?i)$w"), "")
        }
        val allowedOtherChars = Regex("^[\\d+\\-×÷%^!().\\[\\]πe√\\s⁻¹²³⁰¹⁴⁵⁶⁷⁸⁹⁻₀₁₂₃₄₅₆₇₈₉₋ᵧʸ]+$")
        if (!allowedOtherChars.matches(testStr)) {
            return ""
        }

        // Collapse stray whitespace between adjacent digits (e.g. "5 9" -> "59")
        s = s.replace(Regex("(?<=\\d)\\s+(?=\\d)"), "")

        return s.trim()
    }

    /**
     * Sanitizes raw clipboard text for decimal numeric fields (e.g. Unit Converter, Finance, Health):
     * - Strips currency symbols, formatting commas, letters
     * - Retains digits and at most one decimal point.
     */
    fun sanitizeDecimalPaste(input: String): String {
        val s = input.trim().replace(",", "")
        val sb = StringBuilder()
        var hasDot = false
        for (ch in s) {
            if (ch.isDigit()) {
                sb.append(ch)
            } else if (ch == '.' && !hasDot) {
                sb.append(ch)
                hasDot = true
            }
        }
        return sb.toString()
    }

    /**
     * Sanitizes raw clipboard text for number system conversions based on [base]:
     * - Binary: only `0` and `1`
     * - Octal: `0` through `7`
     * - Decimal: digits `0` through `9`
     * - Hexadecimal: `0-9`, `A-F` (converted to uppercase)
     */
    fun sanitizeBasePaste(input: String, base: NumberBase): String {
        val s = input.trim().replace(" ", "").replace("_", "")
        return when (base) {
            NumberBase.BINARY -> s.filter { it == '0' || it == '1' }
            NumberBase.OCTAL -> s.filter { it in '0'..'7' }
            NumberBase.DECIMAL -> s.filter { it.isDigit() }
            NumberBase.HEXADECIMAL -> s.filter { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }.uppercase()
        }
    }
}
