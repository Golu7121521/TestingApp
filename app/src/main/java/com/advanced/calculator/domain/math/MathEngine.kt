package com.advanced.calculator.domain.math

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.PI
import kotlin.math.E
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.math.tanh
import kotlin.random.Random

sealed class EvalResult {
    data class Success(val value: Double, val formatted: String) : EvalResult()
    data class Error(val message: String) : EvalResult()
}

enum class AngleMode {
    DEG, RAD
}

object MathEngine {

    private sealed class Token {
        data class Number(val value: Double) : Token()
        data class Operator(val symbol: String, val precedence: Int, val rightAssociative: Boolean = false) : Token()
        data class Function(val name: String) : Token()
        data object LeftParen : Token()
        data object RightParen : Token()
        data object Comma : Token()
        data class Postfix(val symbol: String) : Token()
    }

    fun evaluate(
        rawExpression: String,
        angleMode: AngleMode = AngleMode.DEG,
        precision: Int = 8,
        useThousandsSeparator: Boolean = true,
        scientificNotation: Boolean = false
    ): EvalResult {
        val cleaned = rawExpression.trim()
        if (cleaned.isEmpty()) {
            return EvalResult.Success(0.0, "0")
        }

        return try {
            val tokens = tokenize(cleaned)
            if (tokens.isEmpty()) return EvalResult.Success(0.0, "0")
            val rpn = shuntingYard(tokens)
            val result = evaluateRpn(rpn, angleMode)

            if (result.isNaN()) {
                EvalResult.Error("Math Error (Undefined)")
            } else if (result.isInfinite()) {
                EvalResult.Error("Infinity / Division by Zero")
            } else {
                val formatted = formatNumber(result, precision, useThousandsSeparator, scientificNotation)
                EvalResult.Success(result, formatted)
            }
        } catch (e: ArithmeticException) {
            EvalResult.Error(e.message ?: "Division by Zero")
        } catch (e: IllegalArgumentException) {
            EvalResult.Error(e.message ?: "Syntax Error")
        } catch (e: Exception) {
            EvalResult.Error("Invalid Expression")
        }
    }

    private fun tokenize(input: String): List<Token> {
        val normalized = input
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("–", "-")
            .replace("π", "pi")
            .replace("√", "sqrt")
            .replace("∛", "cbrt")
            .replace(" ", "")

        val rawTokens = mutableListOf<Token>()
        var i = 0
        while (i < normalized.length) {
            val c = normalized[i]
            when {
                c.isDigit() || c == '.' -> {
                    val start = i
                    var dotCount = 0
                    while (i < normalized.length && (normalized[i].isDigit() || normalized[i] == '.')) {
                        if (normalized[i] == '.') dotCount++
                        if (dotCount > 1) throw IllegalArgumentException("Invalid decimal number")
                        i++
                    }
                    // Handle scientific notation like 1.5E-4 or 2E+5
                    if (i < normalized.length && (normalized[i] == 'E' || normalized[i] == 'e') &&
                        (i + 1 < normalized.length && (normalized[i + 1].isDigit() || normalized[i + 1] == '+' || normalized[i + 1] == '-'))
                    ) {
                        i++
                        if (normalized[i] == '+' || normalized[i] == '-') i++
                        if (i >= normalized.length || !normalized[i].isDigit()) {
                            throw IllegalArgumentException("Invalid exponent")
                        }
                        while (i < normalized.length && normalized[i].isDigit()) {
                            i++
                        }
                    }
                    val numStr = normalized.substring(start, i)
                    val value = numStr.toDoubleOrNull() ?: throw IllegalArgumentException("Invalid number: $numStr")
                    rawTokens.add(Token.Number(value))
                }

                c.isLetter() -> {
                    val start = i
                    while (i < normalized.length && (normalized[i].isLetter() || normalized[i].isDigit())) {
                        i++
                    }
                    val ident = normalized.substring(start, i)
                    when (ident.lowercase(Locale.US)) {
                        "pi" -> rawTokens.add(Token.Number(PI))
                        "e" -> rawTokens.add(Token.Number(E))
                        "phi" -> rawTokens.add(Token.Number(1.618033988749895))
                        "tau" -> rawTokens.add(Token.Number(2.0 * PI))
                        "rand" -> rawTokens.add(Token.Number(Random.nextDouble()))
                        "mod" -> rawTokens.add(Token.Operator("mod", 3))
                        "ncr" -> rawTokens.add(Token.Operator("nCr", 4))
                        "npr" -> rawTokens.add(Token.Operator("nPr", 4))
                        "sin", "cos", "tan",
                        "asin", "acos", "atan",
                        "sinh", "cosh", "tanh",
                        "log", "ln", "sqrt", "cbrt",
                        "abs", "exp", "gcd", "lcm", "inv" -> {
                            rawTokens.add(Token.Function(ident.lowercase(Locale.US)))
                        }
                        else -> throw IllegalArgumentException("Unknown symbol: $ident")
                    }
                }

                c == '(' -> {
                    rawTokens.add(Token.LeftParen)
                    i++
                }

                c == ')' -> {
                    rawTokens.add(Token.RightParen)
                    i++
                }

                c == ',' -> {
                    rawTokens.add(Token.Comma)
                    i++
                }

                c == '!' -> {
                    rawTokens.add(Token.Postfix("!"))
                    i++
                }

                c == '%' -> {
                    rawTokens.add(Token.Postfix("%"))
                    i++
                }

                c == '+' || c == '-' || c == '*' || c == '/' || c == '^' -> {
                    val isUnary = rawTokens.isEmpty() ||
                        rawTokens.last() is Token.Operator ||
                        rawTokens.last() is Token.LeftParen ||
                        rawTokens.last() is Token.Comma

                    if (isUnary && (c == '-' || c == '+')) {
                        if (c == '-') {
                            rawTokens.add(Token.Function("neg"))
                        }
                    } else {
                        val (prec, rightAssoc) = when (c) {
                            '+' , '-' -> 2 to false
                            '*' , '/' -> 3 to false
                            '^' -> 5 to true
                            else -> 2 to false
                        }
                        rawTokens.add(Token.Operator(c.toString(), prec, rightAssoc))
                    }
                    i++
                }

                else -> throw IllegalArgumentException("Unexpected character: $c")
            }
        }

        // Insert implicit multiplication where appropriate: e.g., 2pi, 2(3+4), (2)(3), 2sin(30), 5!2
        val finalTokens = mutableListOf<Token>()
        for (idx in rawTokens.indices) {
            val current = rawTokens[idx]
            if (idx > 0) {
                val prev = rawTokens[idx - 1]
                val prevIsValue = prev is Token.Number || prev is Token.RightParen || prev is Token.Postfix
                val currStartsValue = current is Token.Number || current is Token.LeftParen || current is Token.Function
                if (prevIsValue && currStartsValue) {
                    finalTokens.add(Token.Operator("*", 3, false))
                }
            }
            finalTokens.add(current)
        }
        return finalTokens
    }

    private fun shuntingYard(tokens: List<Token>): List<Token> {
        val output = mutableListOf<Token>()
        val stack = ArrayDeque<Token>()

        for (token in tokens) {
            when (token) {
                is Token.Number -> output.add(token)
                is Token.Postfix -> output.add(token)
                is Token.Function -> stack.addLast(token)
                is Token.Comma -> {
                    while (stack.isNotEmpty() && stack.last() !is Token.LeftParen) {
                        output.add(stack.removeLast())
                    }
                    if (stack.isEmpty()) throw IllegalArgumentException("Misplaced comma or mismatched parentheses")
                }
                is Token.Operator -> {
                    while (stack.isNotEmpty()) {
                        val top = stack.last()
                        if (top is Token.Function) {
                            output.add(stack.removeLast())
                        } else if (top is Token.Operator &&
                            ((!token.rightAssociative && token.precedence <= top.precedence) ||
                                (token.rightAssociative && token.precedence < top.precedence))
                        ) {
                            output.add(stack.removeLast())
                        } else {
                            break
                        }
                    }
                    stack.addLast(token)
                }
                is Token.LeftParen -> stack.addLast(token)
                is Token.RightParen -> {
                    while (stack.isNotEmpty() && stack.last() !is Token.LeftParen) {
                        output.add(stack.removeLast())
                    }
                    if (stack.isEmpty()) {
                        throw IllegalArgumentException("Mismatched parentheses")
                    }
                    stack.removeLast() // Pop LeftParen
                    if (stack.isNotEmpty() && stack.last() is Token.Function) {
                        output.add(stack.removeLast())
                    }
                }
            }
        }

        // Auto-close unclosed left parentheses for real-time evaluation convenience
        while (stack.isNotEmpty()) {
            val top = stack.removeLast()
            if (top is Token.LeftParen) {
                if (stack.isNotEmpty() && stack.last() is Token.Function) {
                    output.add(stack.removeLast())
                }
            } else {
                output.add(top)
            }
        }

        return output
    }

    private fun evaluateRpn(rpn: List<Token>, angleMode: AngleMode): Double {
        val stack = ArrayDeque<Double>()

        for (token in rpn) {
            when (token) {
                is Token.Number -> stack.addLast(token.value)

                is Token.Postfix -> {
                    if (stack.isEmpty()) throw IllegalArgumentException("Syntax Error")
                    val a = stack.removeLast()
                    when (token.symbol) {
                        "!" -> stack.addLast(factorial(a))
                        "%" -> stack.addLast(a / 100.0)
                    }
                }

                is Token.Operator -> {
                    if (stack.size < 2) throw IllegalArgumentException("Incomplete Expression")
                    val b = stack.removeLast()
                    val a = stack.removeLast()
                    val res = when (token.symbol) {
                        "+" -> a + b
                        "-" -> a - b
                        "*" -> a * b
                        "/" -> {
                            if (abs(b) == 0.0) throw ArithmeticException("Cannot divide by zero")
                            a / b
                        }
                        "^" -> a.pow(b)
                        "mod" -> {
                            if (abs(b) == 0.0) throw ArithmeticException("Modulo by zero")
                            a % b
                        }
                        "nCr" -> combinations(a, b)
                        "nPr" -> permutations(a, b)
                        else -> throw IllegalArgumentException("Unknown operator: ${token.symbol}")
                    }
                    stack.addLast(res)
                }

                is Token.Function -> {
                    when (token.name) {
                        "gcd" -> {
                            if (stack.size < 2) throw IllegalArgumentException("gcd(a, b) requires 2 arguments")
                            val b = stack.removeLast()
                            val a = stack.removeLast()
                            stack.addLast(gcd(a.roundToLong(), b.roundToLong()).toDouble())
                        }
                        "lcm" -> {
                            if (stack.size < 2) throw IllegalArgumentException("lcm(a, b) requires 2 arguments")
                            val b = stack.removeLast()
                            val a = stack.removeLast()
                            stack.addLast(lcm(a.roundToLong(), b.roundToLong()).toDouble())
                        }
                        else -> {
                            if (stack.isEmpty()) throw IllegalArgumentException("Missing argument for ${token.name}")
                            val a = stack.removeLast()
                            val res = when (token.name) {
                                "neg" -> -a
                                "sin" -> {
                                    if (angleMode == AngleMode.DEG && a % 180.0 == 0.0) 0.0
                                    else sin(toRadiansIfNeeded(a, angleMode))
                                }
                                "cos" -> {
                                    if (angleMode == AngleMode.DEG && abs(a % 180.0) == 90.0) 0.0
                                    else cos(toRadiansIfNeeded(a, angleMode))
                                }
                                "tan" -> {
                                    if (angleMode == AngleMode.DEG && abs(a % 180.0) == 90.0) {
                                        throw ArithmeticException("Undefined (tan 90°)")
                                    }
                                    if (angleMode == AngleMode.DEG && a % 180.0 == 0.0) 0.0
                                    else tan(toRadiansIfNeeded(a, angleMode))
                                }
                                "asin" -> {
                                    if (a < -1.0 || a > 1.0) throw ArithmeticException("Domain error for asin")
                                    fromRadiansIfNeeded(asin(a), angleMode)
                                }
                                "acos" -> {
                                    if (a < -1.0 || a > 1.0) throw ArithmeticException("Domain error for acos")
                                    fromRadiansIfNeeded(acos(a), angleMode)
                                }
                                "atan" -> fromRadiansIfNeeded(atan(a), angleMode)
                                "sinh" -> sinh(a)
                                "cosh" -> cosh(a)
                                "tanh" -> tanh(a)
                                "log" -> {
                                    if (a <= 0.0) throw ArithmeticException("Logarithm domain error")
                                    log10(a)
                                }
                                "ln" -> {
                                    if (a <= 0.0) throw ArithmeticException("Natural log domain error")
                                    ln(a)
                                }
                                "sqrt" -> {
                                    if (a < 0.0) throw ArithmeticException("Square root of negative number")
                                    sqrt(a)
                                }
                                "cbrt" -> cbrt(a)
                                "abs" -> abs(a)
                                "exp" -> exp(a)
                                "inv" -> {
                                    if (abs(a) == 0.0) throw ArithmeticException("Cannot divide by zero")
                                    1.0 / a
                                }
                                else -> throw IllegalArgumentException("Unknown function: ${token.name}")
                            }
                            stack.addLast(res)
                        }
                    }
                }
                else -> {}
            }
        }

        if (stack.size != 1) throw IllegalArgumentException("Syntax Error")
        return stack.last()
    }

    private fun toRadiansIfNeeded(value: Double, mode: AngleMode): Double {
        return if (mode == AngleMode.DEG) Math.toRadians(value) else value
    }

    private fun fromRadiansIfNeeded(rad: Double, mode: AngleMode): Double {
        return if (mode == AngleMode.DEG) Math.toDegrees(rad) else rad
    }

    private fun factorial(n: Double): Double {
        if (n < 0 || n != kotlin.math.floor(n)) {
            throw ArithmeticException("Factorial requires non-negative integer")
        }
        if (n > 170) throw ArithmeticException("Overflow (max 170!)")
        var acc = 1.0
        for (i in 2..n.toInt()) {
            acc *= i
        }
        return acc
    }

    private fun permutations(n: Double, r: Double): Double {
        if (n < 0 || r < 0 || n != kotlin.math.floor(n) || r != kotlin.math.floor(r) || r > n) {
            throw ArithmeticException("Invalid nPr parameters")
        }
        if (n > 170) throw ArithmeticException("Overflow")
        var acc = 1.0
        val start = (n - r + 1).toInt()
        val end = n.toInt()
        for (i in start..end) {
            acc *= i
        }
        return acc
    }

    private fun combinations(n: Double, r: Double): Double {
        if (n < 0 || r < 0 || n != kotlin.math.floor(n) || r != kotlin.math.floor(r) || r > n) {
            throw ArithmeticException("Invalid nCr parameters")
        }
        val k = minOf(r, n - r).toInt()
        var res = 1.0
        for (i in 1..k) {
            res = res * (n - i + 1) / i
        }
        return res
    }

    fun gcd(a: Long, b: Long): Long {
        var x = abs(a)
        var y = abs(b)
        while (y != 0L) {
            val t = y
            y = x % y
            x = t
        }
        return x
    }

    fun lcm(a: Long, b: Long): Long {
        if (a == 0L || b == 0L) return 0L
        return abs(a / gcd(a, b) * b)
    }

    fun toFractionString(value: Double, maxDenominator: Int = 10000): String {
        if (value.isNaN() || value.isInfinite()) return "Undefined"
        if (abs(value - value.roundToLong()) < 1e-9) return "${value.roundToLong()}/1"
        val sign = if (value < 0) "-" else ""
        val x = abs(value)
        var h1 = 1L; var h2 = 0L
        var k1 = 0L; var k2 = 1L
        var b = x
        do {
            val a = kotlin.math.floor(b).toLong()
            var aux = h1; h1 = a * h1 + h2; h2 = aux
            aux = k1; k1 = a * k1 + k2; k2 = aux
            val diff = b - a
            if (diff < 1e-9) break
            b = 1.0 / diff
        } while (abs(x - h1.toDouble() / k1.toDouble()) > 1e-7 && k1 <= maxDenominator)

        return if (k1 > maxDenominator) {
            "$sign$h2/$k2"
        } else {
            "$sign$h1/$k1"
        }
    }

    fun formatNumber(
        value: Double,
        precision: Int = 8,
        useThousandsSeparator: Boolean = true,
        scientificNotation: Boolean = false
    ): String {
        if (value.isNaN()) return "Error"
        if (value.isInfinite()) return if (value > 0) "∞" else "-∞"
        if (abs(value) < 1e-14) return "0"

        val symbols = DecimalFormatSymbols(Locale.US)
        if (scientificNotation || abs(value) >= 1e12 || (abs(value) > 0 && abs(value) < 1e-7)) {
            val pattern = "0." + "#".repeat(precision.coerceIn(1, 12)) + "E0"
            val df = DecimalFormat(pattern, symbols)
            return df.format(value)
        }

        val bd = BigDecimal.valueOf(value)
            .setScale(precision.coerceIn(0, 12), RoundingMode.HALF_UP)
            .stripTrailingZeros()

        val cleanDouble = bd.toDouble()
        if (cleanDouble == 0.0) return "0"

        val basePattern = if (useThousandsSeparator) "#,##0" else "0"
        val decPattern = if (precision > 0) "." + "#".repeat(precision.coerceIn(1, 12)) else ""
        val df = DecimalFormat(basePattern + decPattern, symbols)
        return df.format(bd)
    }
}
