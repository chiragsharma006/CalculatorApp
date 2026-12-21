package com.calculator.app.domain

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.*

class MathEvaluator {

    companion object {
        const val PI_VALUE = Math.PI
        const val E_VALUE = Math.E
    }

    fun evaluate(expression: String, isDegreeMode: Boolean = true, ansValue: Double = 0.0): EvalResult {
        val cleanExpr = expression.replace(",", "").trim()
        if (cleanExpr.isEmpty()) {
            return EvalResult.Error("Empty expression")
        }

        // If expression ends with an arithmetic operator (+, -, ×, ÷, *, /)
        if (isArithmeticOperator(cleanExpr.last())) {
            val candidate = cleanExpr.dropLast(1).trimEnd()
            if (candidate.isNotEmpty() && !isArithmeticOperator(candidate.last())) {
                try {
                    val tokens = tokenize(candidate, ansValue)
                    if (hasBinaryOperation(tokens)) {
                        return evaluateDirect(candidate, isDegreeMode, ansValue)
                    }
                } catch (_: Exception) {
                    // Fall through to Incomplete expression
                }
            }
            return EvalResult.Error("Incomplete expression")
        }

        return evaluateDirect(cleanExpr, isDegreeMode, ansValue)
    }

    private fun isArithmeticOperator(c: Char): Boolean {
        return c == '+' || c == '-' || c == '−' || c == '*' || c == '×' || c == '/' || c == '÷'
    }

    private fun tokenCanEndOperand(token: Token): Boolean {
        return when (token.type) {
            TokenType.NUMBER,
            TokenType.RPAREN,
            TokenType.RBRACKET,
            TokenType.CONSTANT_PI,
            TokenType.CONSTANT_E,
            TokenType.CONSTANT_ANS,
            TokenType.FACTORIAL,
            TokenType.PERCENT -> true
            else -> false
        }
    }

    private fun hasBinaryOperation(tokens: List<Token>): Boolean {
        for (i in tokens.indices) {
            val token = tokens[i]
            when (token.type) {
                TokenType.MULTIPLY, TokenType.DIVIDE, TokenType.POWER, TokenType.LOG_Y, TokenType.YROOT, TokenType.YROOT_OPEN -> {
                    if (i > 0 && tokenCanEndOperand(tokens[i - 1])) {
                        return true
                    }
                }
                TokenType.LOG_BASE, TokenType.NTH_ROOT -> {
                    return true
                }
                TokenType.PLUS, TokenType.MINUS -> {
                    if (i > 0 && tokenCanEndOperand(tokens[i - 1])) {
                        return true
                    }
                }
                else -> {}
            }
        }
        return false
    }

    private fun evaluateDirect(cleanExpr: String, isDegreeMode: Boolean = true, ansValue: Double = 0.0): EvalResult {
        return try {
            val tokens = tokenize(cleanExpr, ansValue)
            if (tokens.isEmpty()) {
                return EvalResult.Error("Empty expression")
            }
            val parser = Parser(tokens, isDegreeMode)
            val result = parser.parseExpression()
            if (parser.hasNext()) {
                return EvalResult.Error("Unexpected character: ${parser.peek().text}")
            }
            if (result.isNaN() || result.isInfinite()) {
                return EvalResult.Error("Error")
            }
            EvalResult.Success(result, formatResult(result))
        } catch (e: ArithmeticException) {
            EvalResult.Error(e.message ?: "Math error")
        } catch (e: IllegalArgumentException) {
            EvalResult.Error(e.message ?: "Invalid format")
        } catch (e: Exception) {
            EvalResult.Error("Invalid syntax")
        }
    }

    enum class TokenType {
        NUMBER, PLUS, MINUS, MULTIPLY, DIVIDE, POWER, PERCENT, FACTORIAL, SQRT, CBRT,
        LPAREN, RPAREN, RBRACKET, CONSTANT_PI, CONSTANT_E, CONSTANT_ANS,
        SIN, COS, TAN, ASIN, ACOS, ATAN,
        CSC, SEC, COT, ACSC, ASEC, ACOT,
        SINH, COSH, TANH, ASINH, ACOSH, ATANH,
        CSCH, SECH, COTH, ACSCH, ASECH, ACOTH,
        LN, LOG, LOG_BASE, NTH_ROOT, LOG_Y, YROOT, YROOT_OPEN, ABS
    }

    data class Token(val type: TokenType, val text: String, val value: Double = 0.0)

    private fun tokenize(input: String, ansValue: Double = 0.0): List<Token> {
        val tokens = mutableListOf<Token>()
        var i = 0
        val s = input.replace("×", "*").replace("÷", "/").replace("−", "-")

        while (i < s.length) {
            val c = s[i]
            when {
                c.isWhitespace() -> {
                    i++
                }
                s.startsWith("sinh⁻¹", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ASINH, "sinh⁻¹"))
                    i += 6
                }
                s.startsWith("asinh", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ASINH, "asinh"))
                    i += 5
                }
                s.startsWith("cosh⁻¹", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ACOSH, "cosh⁻¹"))
                    i += 6
                }
                s.startsWith("acosh", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ACOSH, "acosh"))
                    i += 5
                }
                s.startsWith("tanh⁻¹", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ATANH, "tanh⁻¹"))
                    i += 6
                }
                s.startsWith("atanh", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ATANH, "atanh"))
                    i += 5
                }
                s.startsWith("sinh", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.SINH, "sinh"))
                    i += 4
                }
                s.startsWith("cosh", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.COSH, "cosh"))
                    i += 4
                }
                s.startsWith("tanh", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.TANH, "tanh"))
                    i += 4
                }
                s.startsWith("csch⁻¹", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ACSCH, "csch⁻¹"))
                    i += 6
                }
                s.startsWith("acsch", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ACSCH, "acsch"))
                    i += 5
                }
                s.startsWith("sech⁻¹", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ASECH, "sech⁻¹"))
                    i += 6
                }
                s.startsWith("asech", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ASECH, "asech"))
                    i += 5
                }
                s.startsWith("coth⁻¹", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ACOTH, "coth⁻¹"))
                    i += 6
                }
                s.startsWith("acoth", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ACOTH, "acoth"))
                    i += 5
                }
                s.startsWith("csch", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.CSCH, "csch"))
                    i += 4
                }
                s.startsWith("sech", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.SECH, "sech"))
                    i += 4
                }
                s.startsWith("coth", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.COTH, "coth"))
                    i += 4
                }
                s.startsWith("sin⁻¹", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ASIN, "sin⁻¹"))
                    i += 5
                }
                s.startsWith("asin", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ASIN, "asin"))
                    i += 4
                }
                s.startsWith("cos⁻¹", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ACOS, "cos⁻¹"))
                    i += 5
                }
                s.startsWith("acos", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ACOS, "acos"))
                    i += 4
                }
                s.startsWith("tan⁻¹", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ATAN, "tan⁻¹"))
                    i += 5
                }
                s.startsWith("atan", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ATAN, "atan"))
                    i += 4
                }
                s.startsWith("sin", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.SIN, "sin"))
                    i += 3
                }
                s.startsWith("cos", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.COS, "cos"))
                    i += 3
                }
                s.startsWith("tan", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.TAN, "tan"))
                    i += 3
                }
                s.startsWith("csc⁻¹", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ACSC, "csc⁻¹"))
                    i += 5
                }
                s.startsWith("acsc", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ACSC, "acsc"))
                    i += 4
                }
                s.startsWith("sec⁻¹", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ASEC, "sec⁻¹"))
                    i += 5
                }
                s.startsWith("asec", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ASEC, "asec"))
                    i += 4
                }
                s.startsWith("cot⁻¹", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ACOT, "cot⁻¹"))
                    i += 5
                }
                s.startsWith("acot", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ACOT, "acot"))
                    i += 4
                }
                s.startsWith("csc", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.CSC, "csc"))
                    i += 3
                }
                s.startsWith("sec", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.SEC, "sec"))
                    i += 3
                }
                s.startsWith("cot", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.COT, "cot"))
                    i += 3
                }
                s.startsWith("logᵧ", i) -> {
                    tokens.add(Token(TokenType.LOG_Y, "logᵧ"))
                    i += 4
                }
                s.startsWith("log base", i, ignoreCase = true) -> {
                    tokens.add(Token(TokenType.LOG_Y, "log base"))
                    i += 8
                }
                s.startsWith("logbase", i, ignoreCase = true) -> {
                    tokens.add(Token(TokenType.LOG_Y, "log base"))
                    i += 7
                }
                s.startsWith("log_y", i, ignoreCase = true) -> {
                    tokens.add(Token(TokenType.LOG_Y, "log_y"))
                    i += 5
                }
                s.startsWith("log", i) -> {
                    val subEnd = findSubscriptNumberEnd(s, i + 3)
                    if (subEnd > i + 3) {
                        val baseStr = decodeSubscriptNumber(s.substring(i + 3, subEnd))
                        val baseVal = baseStr.toDoubleOrNull()
                            ?: throw IllegalArgumentException("Error")
                        if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                        tokens.add(Token(TokenType.LOG_BASE, s.substring(i, subEnd), baseVal))
                        i = subEnd
                    } else {
                        if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                        tokens.add(Token(TokenType.LOG, "log"))
                        i += 3
                    }
                }
                s.startsWith("ln", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.LN, "ln"))
                    i += 2
                }
                s.startsWith("abs", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) tokens.add(Token(TokenType.MULTIPLY, "*"))
                    tokens.add(Token(TokenType.ABS, "abs"))
                    i += 3
                }
                c == '+' -> {
                    tokens.add(Token(TokenType.PLUS, "+"))
                    i++
                }
                c == '-' -> {
                    tokens.add(Token(TokenType.MINUS, "-"))
                    i++
                }
                c == '*' -> {
                    tokens.add(Token(TokenType.MULTIPLY, "*"))
                    i++
                }
                c == '/' -> {
                    tokens.add(Token(TokenType.DIVIDE, "/"))
                    i++
                }
                c == '^' -> {
                    tokens.add(Token(TokenType.POWER, "^"))
                    i++
                }
                c == '%' -> {
                    tokens.add(Token(TokenType.PERCENT, "%"))
                    i++
                }
                c == '!' -> {
                    tokens.add(Token(TokenType.FACTORIAL, "!"))
                    i++
                }
                s.startsWith("ʸ√", i) -> {
                    tokens.add(Token(TokenType.YROOT, "ʸ√"))
                    i += 2
                }
                s.startsWith("yroot", i, ignoreCase = true) -> {
                    tokens.add(Token(TokenType.YROOT, "yroot"))
                    i += 5
                }
                tryMatchSuperscriptRoot(s, i) != null -> {
                    val (rootEnd, rootIdxVal) = tryMatchSuperscriptRoot(s, i)!!
                    if (shouldInsertImplicitMultiply(tokens)) {
                        tokens.add(Token(TokenType.MULTIPLY, "*"))
                    }
                    tokens.add(Token(TokenType.NTH_ROOT, s.substring(i, rootEnd), rootIdxVal))
                    i = rootEnd
                }
                s.startsWith("∛", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) {
                        tokens.add(Token(TokenType.MULTIPLY, "*"))
                    }
                    tokens.add(Token(TokenType.CBRT, "∛"))
                    i += 1
                }
                s.startsWith("cbrt", i) -> {
                    if (shouldInsertImplicitMultiply(tokens)) {
                        tokens.add(Token(TokenType.MULTIPLY, "*"))
                    }
                    tokens.add(Token(TokenType.CBRT, "cbrt"))
                    i += 4
                }
                s.startsWith("√[", i) -> {
                    tokens.add(Token(TokenType.YROOT_OPEN, "√["))
                    i += 2
                }
                c == '√' -> {
                    if (shouldInsertImplicitMultiply(tokens)) {
                        tokens.add(Token(TokenType.MULTIPLY, "*"))
                    }
                    tokens.add(Token(TokenType.SQRT, "√"))
                    i++
                }
                c == '(' -> {
                    if (shouldInsertImplicitMultiply(tokens)) {
                        tokens.add(Token(TokenType.MULTIPLY, "*"))
                    }
                    tokens.add(Token(TokenType.LPAREN, "("))
                    i++
                }
                c == ')' -> {
                    tokens.add(Token(TokenType.RPAREN, ")"))
                    i++
                }
                c == ']' -> {
                    tokens.add(Token(TokenType.RBRACKET, "]"))
                    i++
                }
                s.startsWith("ans", i, ignoreCase = true) -> {
                    if (shouldInsertImplicitMultiply(tokens)) {
                        tokens.add(Token(TokenType.MULTIPLY, "*"))
                    }
                    tokens.add(Token(TokenType.CONSTANT_ANS, "Ans", ansValue))
                    i += 3
                }
                c == 'π' || (c == 'p' && i + 1 < s.length && s[i + 1] == 'i') -> {
                    if (shouldInsertImplicitMultiply(tokens)) {
                        tokens.add(Token(TokenType.MULTIPLY, "*"))
                    }
                    tokens.add(Token(TokenType.CONSTANT_PI, "π", PI_VALUE))
                    i += if (c == 'p') 2 else 1
                }
                c == 'e' -> {
                    if (shouldInsertImplicitMultiply(tokens)) {
                        tokens.add(Token(TokenType.MULTIPLY, "*"))
                    }
                    tokens.add(Token(TokenType.CONSTANT_E, "e", E_VALUE))
                    i++
                }
                c.isDigit() || c == '.' -> {
                    if (tokens.isNotEmpty()) {
                        val last = tokens.last()
                        if (last.type == TokenType.NUMBER) {
                            throw IllegalArgumentException("Invalid syntax: missing operator between numbers")
                        }
                    }
                    if (shouldInsertImplicitMultiply(tokens)) {
                        tokens.add(Token(TokenType.MULTIPLY, "*"))
                    }
                    val start = i
                    var hasDot = false
                    while (i < s.length && (s[i].isDigit() || s[i] == '.')) {
                        if (s[i] == '.') {
                            if (hasDot) throw IllegalArgumentException("Multiple decimal points in number")
                            hasDot = true
                        }
                        i++
                    }
                    val numStr = s.substring(start, i)
                    val value = numStr.toDoubleOrNull() ?: throw IllegalArgumentException("Invalid number: $numStr")
                    tokens.add(Token(TokenType.NUMBER, numStr, value))
                }
                else -> {
                    throw IllegalArgumentException("Unknown character: '$c'")
                }
            }
        }
        return tokens
    }

    private fun shouldInsertImplicitMultiply(tokens: List<Token>): Boolean {
        if (tokens.isEmpty()) return false
        val last = tokens.last()
        return when (last.type) {
            TokenType.NUMBER,
            TokenType.RPAREN,
            TokenType.RBRACKET,
            TokenType.CONSTANT_PI,
            TokenType.CONSTANT_E,
            TokenType.CONSTANT_ANS,
            TokenType.FACTORIAL,
            TokenType.PERCENT -> true
            else -> false
        }
    }

    private data class ParsedValue(val value: Double, val isPercentage: Boolean = false)

    private class Parser(private val tokens: List<Token>, private val isDegreeMode: Boolean = true) {
        private var pos = 0

        fun hasNext(): Boolean = pos < tokens.size

        fun peek(): Token = tokens[pos]

        private fun consume(): Token = tokens[pos++]

        private fun match(vararg types: TokenType): Token? {
            if (hasNext() && types.contains(peek().type)) {
                return consume()
            }
            return null
        }

        fun parseExpression(): Double {
            return parseAdditive().value
        }

        // Additive -> Multiplicative ( ('+' | '-') Multiplicative )*
        private fun parseAdditive(): ParsedValue {
            var left = parseMultiplicative()

            while (hasNext()) {
                val op = match(TokenType.PLUS, TokenType.MINUS) ?: break
                val right = parseMultiplicative()

                val newLeft = if (op.type == TokenType.PLUS) {
                    if (right.isPercentage) {
                        left.value + (left.value * right.value)
                    } else {
                        left.value + right.value
                    }
                } else {
                    if (right.isPercentage) {
                        left.value - (left.value * right.value)
                    } else {
                        left.value - right.value
                    }
                }
                left = ParsedValue(newLeft, false)
            }
            return left
        }

        // Multiplicative -> Unary ( ('*' | '/') Unary )*
        private fun parseMultiplicative(): ParsedValue {
            var left = parseUnary()

            while (hasNext()) {
                val op = match(TokenType.MULTIPLY, TokenType.DIVIDE) ?: break
                val right = parseUnary()
                val newVal = if (op.type == TokenType.MULTIPLY) {
                    left.value * right.value
                } else {
                    if (right.value == 0.0) {
                        throw ArithmeticException("Cannot divide by zero")
                    }
                    left.value / right.value
                }
                left = ParsedValue(newVal, false)
            }
            return left
        }

        // Unary -> ('+' | '-') Unary | Power
        private fun parseUnary(): ParsedValue {
            if (match(TokenType.PLUS) != null) {
                return parseUnary()
            }
            if (match(TokenType.MINUS) != null) {
                val operand = parseUnary()
                return ParsedValue(-operand.value, operand.isPercentage)
            }
            return parsePower()
        }

        // Power -> Postfix ( ('^' Unary) | ('log base' Postfix) | ('√[' Expression ']') | ('ʸ√' Postfix) )*
        private fun parsePower(): ParsedValue {
            var left = parsePostfix()

            while (hasNext()) {
                when {
                    match(TokenType.POWER) != null -> {
                        val exponent = parseUnary()
                        if (left.value < 0 && exponent.value != exponent.value.toLong().toDouble()) {
                            throw ArithmeticException("Negative base with non-integer power")
                        }
                        val res = left.value.pow(exponent.value)
                        if (res.isNaN()) {
                            throw ArithmeticException("Invalid power calculation")
                        }
                        left = ParsedValue(res, false)
                    }
                    match(TokenType.LOG_Y) != null -> {
                        val base = parsePostfix()
                        left = ParsedValue(computeLogBase(base.value, left.value), false)
                    }
                    match(TokenType.YROOT_OPEN) != null -> {
                        val rootIndex = parseExpression()
                        if (match(TokenType.RBRACKET) == null) {
                            throw IllegalArgumentException("Missing closing bracket ']'")
                        }
                        left = ParsedValue(computeNthRoot(rootIndex, left.value), false)
                    }
                    match(TokenType.YROOT) != null -> {
                        val isNeg = match(TokenType.MINUS) != null
                        val rawIndex = parsePostfix().value
                        val rootIndex = if (isNeg) -rawIndex else rawIndex
                        left = ParsedValue(computeNthRoot(rootIndex, left.value), false)
                    }
                    else -> break
                }
            }
            return left
        }

        private fun computeLogBase(base: Double, arg: Double): Double {
            if (!base.isFinite() || !arg.isFinite() || base <= 0.0 || base == 1.0 || arg <= 0.0) {
                throw ArithmeticException("Error")
            }
            val res = ln(arg) / ln(base)
            if (!res.isFinite()) {
                throw ArithmeticException("Error")
            }
            return res
        }

        private fun computeNthRoot(rootIndex: Double, radicand: Double): Double {
            if (rootIndex == 0.0 || !rootIndex.isFinite() || !radicand.isFinite()) {
                throw ArithmeticException("Error")
            }
            if (radicand == 0.0 && rootIndex < 0.0) {
                throw ArithmeticException("Error")
            }
            if (radicand == 0.0) {
                return 0.0
            }
            val res = if (radicand < 0.0) {
                val roundedIndex = rootIndex.roundToLong()
                val isOddInteger = abs(rootIndex - roundedIndex.toDouble()) < 1e-12 &&
                    abs(rootIndex) < 9e18 &&
                    (roundedIndex % 2L != 0L)
                if (isOddInteger) {
                    -((-radicand).pow(1.0 / rootIndex))
                } else {
                    throw ArithmeticException("Error")
                }
            } else {
                radicand.pow(1.0 / rootIndex)
            }
            if (!res.isFinite()) {
                throw ArithmeticException("Error")
            }
            return res
        }

        // Postfix -> Primary ( '!' | '%' )*
        private fun parsePostfix(): ParsedValue {
            var value = parsePrimary()
            var isPercent = false

            while (hasNext()) {
                when {
                    match(TokenType.FACTORIAL) != null -> {
                        value = computeFactorial(value)
                        isPercent = false
                    }
                    match(TokenType.PERCENT) != null -> {
                        value /= 100.0
                        isPercent = true
                    }
                    else -> break
                }
            }
            return ParsedValue(value, isPercent)
        }

        // Primary -> NUMBER | CONSTANT | '√' Unary | '(' Expression ')'
        private fun parsePrimary(): Double {
            if (!hasNext()) {
                throw IllegalArgumentException("Incomplete expression")
            }

            val token = peek()
            return when (token.type) {
                TokenType.NUMBER -> {
                    consume()
                    token.value
                }
                TokenType.CONSTANT_PI, TokenType.CONSTANT_E, TokenType.CONSTANT_ANS -> {
                    consume()
                    token.value
                }
                TokenType.SQRT -> {
                    consume()
                    val operand = parseUnary()
                    if (operand.value < 0) {
                        throw ArithmeticException("Square root of negative number")
                    }
                    sqrt(operand.value)
                }
                TokenType.CBRT -> {
                    consume()
                    val operand = parseUnary()
                    computeNthRoot(3.0, operand.value)
                }
                TokenType.NTH_ROOT -> {
                    val rootToken = consume()
                    val operand = parseUnary()
                    computeNthRoot(rootToken.value, operand.value)
                }
                TokenType.SIN -> {
                    consume()
                    val operand = parseUnary()
                    val angle = if (isDegreeMode) Math.toRadians(operand.value) else operand.value
                    val res = sin(angle)
                    if (isDegreeMode && abs(res) < 1e-15) 0.0 else res
                }
                TokenType.COS -> {
                    consume()
                    val operand = parseUnary()
                    val angle = if (isDegreeMode) Math.toRadians(operand.value) else operand.value
                    val res = cos(angle)
                    if (isDegreeMode && abs(res) < 1e-15) 0.0 else res
                }
                TokenType.TAN -> {
                    consume()
                    val operand = parseUnary()
                    if (isDegreeMode) {
                        val deg = ((operand.value % 360.0) + 360.0) % 360.0
                        if (abs(deg - 90.0) < 1e-9 || abs(deg - 270.0) < 1e-9) {
                            throw ArithmeticException("Tangent undefined")
                        }
                    }
                    val angle = if (isDegreeMode) Math.toRadians(operand.value) else operand.value
                    val res = tan(angle)
                    if (abs(res) < 1e-15) 0.0 else res
                }
                TokenType.ASIN -> {
                    consume()
                    val operand = parseUnary()
                    if (operand.value < -1.0 || operand.value > 1.0) {
                        throw ArithmeticException("Domain error: asin argument must be in [-1, 1]")
                    }
                    val rad = asin(operand.value)
                    if (isDegreeMode) Math.toDegrees(rad) else rad
                }
                TokenType.ACOS -> {
                    consume()
                    val operand = parseUnary()
                    if (operand.value < -1.0 || operand.value > 1.0) {
                        throw ArithmeticException("Domain error: acos argument must be in [-1, 1]")
                    }
                    val rad = acos(operand.value)
                    if (isDegreeMode) Math.toDegrees(rad) else rad
                }
                TokenType.ATAN -> {
                    consume()
                    val operand = parseUnary()
                    val rad = atan(operand.value)
                    if (isDegreeMode) Math.toDegrees(rad) else rad
                }
                TokenType.CSC -> {
                    consume()
                    val operand = parseUnary()
                    val angle = if (isDegreeMode) Math.toRadians(operand.value) else operand.value
                    val s = sin(angle)
                    if (abs(s) < 1e-12) {
                        throw ArithmeticException("Cosecant undefined")
                    }
                    1.0 / s
                }
                TokenType.SEC -> {
                    consume()
                    val operand = parseUnary()
                    val angle = if (isDegreeMode) Math.toRadians(operand.value) else operand.value
                    val c = cos(angle)
                    if (abs(c) < 1e-12) {
                        throw ArithmeticException("Secant undefined")
                    }
                    1.0 / c
                }
                TokenType.COT -> {
                    consume()
                    val operand = parseUnary()
                    val angle = if (isDegreeMode) Math.toRadians(operand.value) else operand.value
                    val s = sin(angle)
                    if (abs(s) < 1e-12) {
                        throw ArithmeticException("Cotangent undefined")
                    }
                    val res = cos(angle) / s
                    if (isDegreeMode && abs(res) < 1e-15) 0.0 else res
                }
                TokenType.ACSC -> {
                    consume()
                    val operand = parseUnary()
                    if (abs(operand.value) < 1.0) {
                        throw ArithmeticException("Domain error: csc⁻¹ argument must have |x| >= 1")
                    }
                    val rad = asin(1.0 / operand.value)
                    if (isDegreeMode) Math.toDegrees(rad) else rad
                }
                TokenType.ASEC -> {
                    consume()
                    val operand = parseUnary()
                    if (abs(operand.value) < 1.0) {
                        throw ArithmeticException("Domain error: sec⁻¹ argument must have |x| >= 1")
                    }
                    val rad = acos(1.0 / operand.value)
                    if (isDegreeMode) Math.toDegrees(rad) else rad
                }
                TokenType.ACOT -> {
                    consume()
                    val operand = parseUnary()
                    val rad = Math.PI / 2.0 - atan(operand.value)
                    if (isDegreeMode) Math.toDegrees(rad) else rad
                }
                TokenType.SINH -> {
                    consume()
                    val operand = parseUnary()
                    sinh(operand.value)
                }
                TokenType.COSH -> {
                    consume()
                    val operand = parseUnary()
                    cosh(operand.value)
                }
                TokenType.TANH -> {
                    consume()
                    val operand = parseUnary()
                    tanh(operand.value)
                }
                TokenType.CSCH -> {
                    consume()
                    val operand = parseUnary()
                    if (operand.value == 0.0) {
                        throw ArithmeticException("Hyperbolic cosecant undefined")
                    }
                    1.0 / sinh(operand.value)
                }
                TokenType.SECH -> {
                    consume()
                    val operand = parseUnary()
                    1.0 / cosh(operand.value)
                }
                TokenType.COTH -> {
                    consume()
                    val operand = parseUnary()
                    if (operand.value == 0.0) {
                        throw ArithmeticException("Hyperbolic cotangent undefined")
                    }
                    cosh(operand.value) / sinh(operand.value)
                }
                TokenType.ASINH -> {
                    consume()
                    val operand = parseUnary()
                    val x = operand.value
                    ln(x + sqrt(x * x + 1.0))
                }
                TokenType.ACOSH -> {
                    consume()
                    val operand = parseUnary()
                    val x = operand.value
                    if (x < 1.0) {
                        throw ArithmeticException("Domain error: acosh argument must be >= 1")
                    }
                    ln(x + sqrt(x * x - 1.0))
                }
                TokenType.ATANH -> {
                    consume()
                    val operand = parseUnary()
                    val x = operand.value
                    if (x <= -1.0 || x >= 1.0) {
                        throw ArithmeticException("Domain error: atanh argument must be in (-1, 1)")
                    }
                    0.5 * ln((1.0 + x) / (1.0 - x))
                }
                TokenType.ACSCH -> {
                    consume()
                    val operand = parseUnary()
                    val x = operand.value
                    if (x == 0.0) {
                        throw ArithmeticException("Domain error: csch⁻¹(0) is undefined")
                    }
                    val invX = 1.0 / x
                    ln(invX + sqrt(invX * invX + 1.0))
                }
                TokenType.ASECH -> {
                    consume()
                    val operand = parseUnary()
                    val x = operand.value
                    if (x <= 0.0 || x > 1.0) {
                        throw ArithmeticException("Domain error: sech⁻¹ argument must be in (0, 1]")
                    }
                    ln((1.0 + sqrt(1.0 - x * x)) / x)
                }
                TokenType.ACOTH -> {
                    consume()
                    val operand = parseUnary()
                    val x = operand.value
                    if (abs(x) <= 1.0) {
                        throw ArithmeticException("Domain error: coth⁻¹ argument must have |x| > 1")
                    }
                    0.5 * ln((x + 1.0) / (x - 1.0))
                }
                TokenType.LOG -> {
                    consume()
                    val operand = parseUnary()
                    if (operand.value <= 0) {
                        throw ArithmeticException("Domain error: log argument must be positive")
                    }
                    log10(operand.value)
                }
                TokenType.LOG_BASE -> {
                    val baseToken = consume()
                    val operand = parseUnary()
                    computeLogBase(baseToken.value, operand.value)
                }
                TokenType.LN -> {
                    consume()
                    val operand = parseUnary()
                    if (operand.value <= 0) {
                        throw ArithmeticException("Domain error: ln argument must be positive")
                    }
                    ln(operand.value)
                }
                TokenType.ABS -> {
                    consume()
                    val operand = parseUnary()
                    abs(operand.value)
                }
                TokenType.LPAREN -> {
                    consume()
                    val expr = parseExpression()
                    if (match(TokenType.RPAREN) == null) {
                        throw IllegalArgumentException("Missing closing parenthesis ')'")
                    }
                    expr
                }
                TokenType.LOG_Y, TokenType.YROOT, TokenType.YROOT_OPEN -> {
                    throw IllegalArgumentException("Enter value before ${token.text}")
                }
                else -> {
                    throw IllegalArgumentException("Unexpected token: ${token.text}")
                }
            }
        }

        private fun computeFactorial(n: Double): Double {
            if (n < 0) {
                throw ArithmeticException("Factorial of negative number")
            }
            val rounded = n.roundToLong()
            if (abs(n - rounded) < 1e-12) {
                if (rounded > 170) {
                    throw ArithmeticException("Factorial overflow (max 170!)")
                }
                var fact = 1.0
                for (i in 2..rounded) {
                    fact *= i
                }
                return fact
            } else {
                return gamma(n + 1.0)
            }
        }

        private fun gamma(z: Double): Double {
            if (z < 0.5) {
                return Math.PI / (sin(Math.PI * z) * gamma(1.0 - z))
            }
            val zAdj = z - 1.0
            val p = doubleArrayOf(
                676.5203681218851,
                -1259.1392167224028,
                771.32342877765313,
                -176.61502916214059,
                12.507343278686905,
                -0.138571095836524,
                9.9843695780195716e-6,
                1.5056327351493116e-7
            )
            var x = 0.99999999999980993
            for (i in p.indices) {
                x += p[i] / (zAdj + i + 1)
            }
            val t = zAdj + p.size - 0.5
            return sqrt(2 * Math.PI) * t.pow(zAdj + 0.5) * exp(-t) * x
        }
    }

    fun formatResult(value: Double): String {
        if (!value.isFinite()) return "Error"

        val normalized = if (value == 0.0) 0.0 else value
        if (normalized == 0.0) return "0"

        val rounded = BigDecimal.valueOf(normalized)
            .round(MathContext(12, RoundingMode.HALF_UP))
            .stripTrailingZeros()
        if (rounded.compareTo(BigDecimal.ZERO) == 0) return "0"

        val absVal = abs(normalized)
        if (absVal >= 1e12 || absVal < 1e-6) {
            return rounded.toString()
                .replace("E+", " × 10^")
                .replace("E", " × 10^")
        }

        return rounded.toPlainString()
    }

    private fun findSubscriptNumberEnd(s: String, start: Int): Int {
        var idx = start
        if (idx < s.length && s[idx] == '₋') idx++
        var hasDigit = false
        var hasDot = false
        while (idx < s.length) {
            val ch = s[idx]
            when {
                ch in '₀'..'₉' -> {
                    hasDigit = true
                    idx++
                }
                ch == '.' && !hasDot && idx + 1 < s.length && s[idx + 1] in '₀'..'₉' -> {
                    hasDot = true
                    idx++
                }
                else -> break
            }
        }
        return if (hasDigit) idx else start
    }

    private fun decodeSubscriptNumber(sub: String): String = buildString(sub.length) {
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

    private fun tryMatchSuperscriptRoot(s: String, start: Int): Pair<Int, Double>? {
        var idx = start
        if (idx < s.length && s[idx] == '⁻') idx++
        var hasDigit = false
        var hasDot = false
        while (idx < s.length) {
            val ch = s[idx]
            when {
                ch == '⁰' || ch == '¹' || ch == '²' || ch == '³' || ch in '⁴'..'⁹' -> {
                    hasDigit = true
                    idx++
                }
                (ch == '.' || ch == '·') && !hasDot && idx + 1 < s.length && isSuperscriptDigit(s[idx + 1]) -> {
                    hasDot = true
                    idx++
                }
                else -> break
            }
        }
        if (!hasDigit || idx >= s.length || s[idx] != '√') return null
        val decoded = decodeSuperscriptNumber(s.substring(start, idx))
        val value = decoded.toDoubleOrNull() ?: return null
        return (idx + 1) to value
    }

    private fun isSuperscriptDigit(ch: Char): Boolean =
        ch == '⁰' || ch == '¹' || ch == '²' || ch == '³' || ch in '⁴'..'⁹'

    private fun decodeSuperscriptNumber(sup: String): String = buildString(sup.length) {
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
