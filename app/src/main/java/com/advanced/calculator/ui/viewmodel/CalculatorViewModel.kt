package com.advanced.calculator.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.advanced.calculator.data.local.AppDatabase
import com.advanced.calculator.data.local.CalculationHistoryEntity
import com.advanced.calculator.data.preferences.AppThemeMode
import com.advanced.calculator.data.preferences.UserPreferencesRepository
import com.advanced.calculator.data.preferences.UserSettings
import com.advanced.calculator.data.repository.CalculatorRepository
import com.advanced.calculator.domain.math.AngleMode
import com.advanced.calculator.domain.math.EvalResult
import com.advanced.calculator.domain.math.MathEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

data class CalculatorUiState(
    val expression: String = "",
    val previewResult: String = "0",
    val errorMessage: String? = null,
    val lastEvaluatedValue: Double? = null,
    val isScientificExpanded: Boolean = false,
    val isInverseTrig: Boolean = false,
    val showAsFraction: Boolean = false
)

class CalculatorViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    private val repository = CalculatorRepository(database.calculationHistoryDao())
    val preferencesRepository = UserPreferencesRepository(application)

    val settings: StateFlow<UserSettings> = preferencesRepository.userSettingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserSettings()
        )

    val historyList: StateFlow<List<CalculationHistoryEntity>> = repository.historyFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _uiState = MutableStateFlow(CalculatorUiState())
    val uiState: StateFlow<CalculatorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settings.collectLatest { currentSettings ->
                recalculatePreview(_uiState.value.expression, currentSettings)
            }
        }
    }

    fun toggleScientificExpanded(expanded: Boolean? = null) {
        _uiState.update {
            it.copy(isScientificExpanded = expanded ?: !it.isScientificExpanded)
        }
    }

    fun toggleInverseTrig() {
        _uiState.update { it.copy(isInverseTrig = !it.isInverseTrig) }
    }

    fun toggleFractionDisplay() {
        _uiState.update { current ->
            val nextFraction = !current.showAsFraction
            val value = current.lastEvaluatedValue
            val formatted = if (value != null) {
                if (nextFraction) {
                    MathEngine.toFractionString(value)
                } else {
                    val s = settings.value
                    MathEngine.formatNumber(value, s.decimalPrecision, s.thousandsSeparator, s.scientificNotation)
                }
            } else {
                current.previewResult
            }
            current.copy(showAsFraction = nextFraction, previewResult = formatted)
        }
    }

    fun appendToken(token: String) {
        val currentExpr = _uiState.value.expression
        val operators = setOf("+", "-", "×", "÷", "^", " mod ", " nCr ", " nPr ")

        // Prevent duplicate consecutive binary operators
        val updatedExpr = if (token in operators && currentExpr.isNotEmpty()) {
            val trimmed = currentExpr.trimEnd()
            if (trimmed.endsWith("+") || trimmed.endsWith("-") || trimmed.endsWith("×") ||
                trimmed.endsWith("÷") || trimmed.endsWith("^")
            ) {
                trimmed.dropLast(1) + token
            } else {
                currentExpr + token
            }
        } else {
            currentExpr + token
        }

        _uiState.update { it.copy(expression = updatedExpr, showAsFraction = false) }
        recalculatePreview(updatedExpr, settings.value)
    }

    fun insertSmartParenthesis() {
        val expr = _uiState.value.expression
        val openCount = expr.count { it == '(' }
        val closeCount = expr.count { it == ')' }
        val lastChar = expr.trimEnd().lastOrNull()

        val toAppend = if (openCount > closeCount && lastChar != null &&
            (lastChar.isDigit() || lastChar == ')' || lastChar == '!' || lastChar == '%' || lastChar == 'π' || lastChar == 'e')
        ) {
            ")"
        } else {
            "("
        }
        appendToken(toAppend)
    }

    fun toggleSign() {
        val expr = _uiState.value.expression
        if (expr.isEmpty()) {
            appendToken("-")
            return
        }
        val updated = if (expr.startsWith("-(") && expr.endsWith(")")) {
            expr.removePrefix("-(").removeSuffix(")")
        } else if (expr.startsWith("-")) {
            expr.removePrefix("-")
        } else {
            "-($expr)"
        }
        _uiState.update { it.copy(expression = updated, showAsFraction = false) }
        recalculatePreview(updated, settings.value)
    }

    fun applyReciprocal() {
        val expr = _uiState.value.expression
        val updated = if (expr.isEmpty()) "1÷" else "1÷($expr)"
        _uiState.update { it.copy(expression = updated, showAsFraction = false) }
        recalculatePreview(updated, settings.value)
    }

    fun insertRandomNumber() {
        val randVal = String.format(java.util.Locale.US, "%.4f", Random.nextDouble())
        appendToken(randVal)
    }

    fun backspace() {
        val expr = _uiState.value.expression
        if (expr.isEmpty()) return

        val multiCharTokens = listOf(
            "asin(", "acos(", "atan(",
            "sinh(", "cosh(", "tanh(",
            "sin(", "cos(", "tan(",
            "sqrt(", "cbrt(", "log(", "ln(",
            "abs(", "exp(", "gcd(", "lcm(",
            " mod ", " nCr ", " nPr "
        )
        val matched = multiCharTokens.firstOrNull { expr.endsWith(it) }
        val updated = if (matched != null) {
            expr.dropLast(matched.length)
        } else {
            expr.dropLast(1)
        }

        _uiState.update { it.copy(expression = updated, showAsFraction = false) }
        recalculatePreview(updated, settings.value)
    }

    fun clearAll() {
        _uiState.update {
            it.copy(
                expression = "",
                previewResult = "0",
                errorMessage = null,
                lastEvaluatedValue = null,
                showAsFraction = false
            )
        }
    }

    fun evaluateEquals() {
        val expr = _uiState.value.expression.trim()
        if (expr.isEmpty()) return

        val currentSettings = settings.value
        val eval = MathEngine.evaluate(
            rawExpression = expr,
            angleMode = currentSettings.angleMode,
            precision = currentSettings.decimalPrecision,
            useThousandsSeparator = currentSettings.thousandsSeparator,
            scientificNotation = currentSettings.scientificNotation
        )

        when (eval) {
            is EvalResult.Success -> {
                val plainResultForExpr = MathEngine.formatNumber(
                    value = eval.value,
                    precision = currentSettings.decimalPrecision,
                    useThousandsSeparator = false,
                    scientificNotation = currentSettings.scientificNotation
                )
                viewModelScope.launch {
                    repository.addHistory(
                        expression = expr,
                        result = eval.formatted,
                        rawResult = eval.value,
                        angleMode = currentSettings.angleMode.name
                    )
                }
                _uiState.update {
                    it.copy(
                        expression = plainResultForExpr,
                        previewResult = eval.formatted,
                        errorMessage = null,
                        lastEvaluatedValue = eval.value,
                        showAsFraction = false
                    )
                }
            }
            is EvalResult.Error -> {
                _uiState.update {
                    it.copy(
                        errorMessage = eval.message,
                        previewResult = "Error"
                    )
                }
            }
        }
    }

    private fun recalculatePreview(expr: String, currentSettings: UserSettings) {
        if (expr.isBlank()) {
            _uiState.update {
                it.copy(previewResult = "0", errorMessage = null, lastEvaluatedValue = null)
            }
            return
        }
        val eval = MathEngine.evaluate(
            rawExpression = expr,
            angleMode = currentSettings.angleMode,
            precision = currentSettings.decimalPrecision,
            useThousandsSeparator = currentSettings.thousandsSeparator,
            scientificNotation = currentSettings.scientificNotation
        )
        when (eval) {
            is EvalResult.Success -> {
                val display = if (_uiState.value.showAsFraction) {
                    MathEngine.toFractionString(eval.value)
                } else {
                    eval.formatted
                }
                _uiState.update {
                    it.copy(
                        previewResult = display,
                        errorMessage = null,
                        lastEvaluatedValue = eval.value
                    )
                }
            }
            is EvalResult.Error -> {
                // While typing incomplete expressions like "5+", keep previous preview quietly
                _uiState.update {
                    it.copy(errorMessage = null)
                }
            }
        }
    }

    // Memory Operations (MC, MR, M+, M-)
    fun memoryClear() {
        viewModelScope.launch {
            preferencesRepository.setMemoryValue(0.0)
        }
    }

    fun memoryRecall() {
        val mem = settings.value.memoryValue
        val formatted = MathEngine.formatNumber(
            value = mem,
            precision = settings.value.decimalPrecision,
            useThousandsSeparator = false,
            scientificNotation = false
        )
        appendToken(formatted)
    }

    fun memoryAdd() {
        val currentVal = _uiState.value.lastEvaluatedValue ?: return
        viewModelScope.launch {
            preferencesRepository.setMemoryValue(settings.value.memoryValue + currentVal)
        }
    }

    fun memorySubtract() {
        val currentVal = _uiState.value.lastEvaluatedValue ?: return
        viewModelScope.launch {
            preferencesRepository.setMemoryValue(settings.value.memoryValue - currentVal)
        }
    }

    // History Operations
    fun reuseHistoryExpression(expression: String) {
        _uiState.update { it.copy(expression = expression, showAsFraction = false) }
        recalculatePreview(expression, settings.value)
    }

    fun deleteHistoryEntry(id: Long) {
        viewModelScope.launch {
            repository.deleteHistoryItem(id)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAllHistory()
        }
    }

    // Settings Actions
    fun updateThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun toggleThemeQuick() {
        val next = when (settings.value.themeMode) {
            AppThemeMode.SYSTEM -> AppThemeMode.DARK
            AppThemeMode.DARK -> AppThemeMode.LIGHT
            AppThemeMode.LIGHT -> AppThemeMode.SYSTEM
        }
        updateThemeMode(next)
    }

    fun updateHapticFeedback(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setHapticFeedback(enabled) }
    }

    fun updateButtonSound(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setButtonSound(enabled) }
    }

    fun updateDecimalPrecision(precision: Int) {
        viewModelScope.launch { preferencesRepository.setDecimalPrecision(precision) }
    }

    fun updateAngleMode(mode: AngleMode) {
        viewModelScope.launch { preferencesRepository.setAngleMode(mode) }
    }

    fun toggleAngleMode() {
        val next = if (settings.value.angleMode == AngleMode.DEG) AngleMode.RAD else AngleMode.DEG
        updateAngleMode(next)
    }

    fun updateThousandsSeparator(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setThousandsSeparator(enabled) }
    }

    fun updateKeepScreenAwake(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setKeepScreenAwake(enabled) }
    }

    fun updateScientificNotation(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setScientificNotation(enabled) }
    }
}
