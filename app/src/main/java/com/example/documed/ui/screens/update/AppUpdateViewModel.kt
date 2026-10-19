package com.example.documed.ui.screens.update

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.documed.BuildConfig
import com.example.documed.domain.model.AppReleaseConfig
import com.example.documed.domain.model.UpdateState
import com.example.documed.domain.usecase.CheckAppUpdateUseCase
import com.example.documed.util.AppInstaller
import com.example.documed.util.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AppUpdateUiState(
    val updateState: UpdateState = UpdateState.OK,
    val releaseConfig: AppReleaseConfig = AppReleaseConfig(),
    val isDownloading: Boolean = false,
    val userDismissedOptional: Boolean = false,
    val errorMessage: String? = null
) {
    val shouldShowDialog: Boolean
        get() = when (updateState) {
            UpdateState.FORCE_UPDATE -> true
            UpdateState.OPTIONAL_UPDATE -> !userDismissedOptional
            UpdateState.OK -> false
        }
}

@HiltViewModel
class AppUpdateViewModel @Inject constructor(
    private val checkAppUpdateUseCase: CheckAppUpdateUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(AppUpdateUiState())
    val uiState: StateFlow<AppUpdateUiState> = _uiState.asStateFlow()

    init {
        observeAppUpdate()
    }

    fun observeAppUpdate() {
        viewModelScope.launch {
            val installedVersion = BuildConfig.VERSION_NAME
            checkAppUpdateUseCase.checkUpdate(installedVersion).collect { (state, config) ->
                AppLogger.i("AppUpdateVM", "Installed version: $installedVersion | Evaluated state: $state | Remote config: $config")
                _uiState.update { current ->
                    current.copy(
                        updateState = state,
                        releaseConfig = config
                    )
                }
            }
        }
    }

    fun startDownload(context: Context) {
        val config = _uiState.value.releaseConfig
        if (config.apkUrl.isBlank()) {
            _uiState.update { it.copy(errorMessage = "URL de descarga no disponible") }
            return
        }

        _uiState.update { it.copy(isDownloading = true, errorMessage = null) }

        val success = AppInstaller.downloadAndInstall(
            context = context,
            url = config.apkUrl,
            version = config.versionName.ifBlank { BuildConfig.VERSION_NAME }
        )

        if (!success) {
            _uiState.update {
                it.copy(
                    isDownloading = false,
                    errorMessage = "No se pudo iniciar la descarga. Verifica tu conexión."
                )
            }
        }
    }

    fun dismissDialog() {
        if (_uiState.value.updateState == UpdateState.OPTIONAL_UPDATE) {
            _uiState.update { it.copy(userDismissedOptional = true) }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
