package com.premiumott.app.presentation.addons

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.premiumott.app.core.AppResult
import com.premiumott.app.domain.model.InstalledAddon
import com.premiumott.app.domain.repository.AddonRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AddonsUiState(
    val addons: List<InstalledAddon> = emptyList(),
    val isInstalling: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

class AddonsViewModel(
    private val addonRepository: AddonRepository
) : ViewModel() {

    private val localState = MutableStateFlow(AddonsUiState())

    val uiState: StateFlow<AddonsUiState> = combine(
        localState,
        addonRepository.observeAddons()
    ) { state, addons ->
        state.copy(addons = addons)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AddonsUiState()
    )

    init {
        viewModelScope.launch {
            addonRepository.ensureDefaultAddonsInstalled()
        }
    }

    fun installAddon(url: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            localState.update { it.copy(isInstalling = true, errorMessage = null, statusMessage = null) }
            when (val res = addonRepository.installAddon(url)) {
                is AppResult.Success -> {
                    localState.update {
                        it.copy(
                            isInstalling = false,
                            errorMessage = null,
                            statusMessage = "Installed ${res.data.name}"
                        )
                    }
                    onSuccess()
                }
                is AppResult.Error -> {
                    localState.update {
                        it.copy(
                            isInstalling = false,
                            errorMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun toggleEnabled(manifestUrl: String, enabled: Boolean) {
        viewModelScope.launch { addonRepository.setAddonEnabled(manifestUrl, enabled) }
    }

    fun removeAddon(manifestUrl: String) {
        viewModelScope.launch { addonRepository.removeAddon(manifestUrl) }
    }

    fun refreshAddon(manifestUrl: String) {
        viewModelScope.launch {
            localState.update { it.copy(isInstalling = true, errorMessage = null) }
            when (val res = addonRepository.refreshAddon(manifestUrl)) {
                is AppResult.Success -> {
                    localState.update {
                        it.copy(isInstalling = false, statusMessage = "Refreshed ${res.data.name}")
                    }
                }
                is AppResult.Error -> {
                    localState.update {
                        it.copy(isInstalling = false, errorMessage = res.message)
                    }
                }
            }
        }
    }

    fun clearMessages() {
        localState.update { it.copy(errorMessage = null, statusMessage = null) }
    }
}
