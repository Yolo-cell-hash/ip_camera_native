package godrej.locks.retail.feature.profile

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor() : ViewModel() {
    private val _uiState = MutableStateFlow(ProfileUIState())
    val uiState = _uiState.asStateFlow()

    fun showLogout(show: Boolean) {
        _uiState.update { it.copy(showLogout = show) }
    }

    fun showDeleteAccount(show: Boolean) {
        _uiState.update { it.copy(showDeleteAccount = show) }
    }

    fun updateAddNewDeviceBottomSheetState(value: Boolean) {
        _uiState.update {
            it.copy(showAddNewDeviceBottomSheet = value)
        }
    }

    fun onUpdateCameraId(value: String) {
        _uiState.update {
            it.copy(cameraId = value)
        }
    }

    fun onUpdateCameraName(value: String) {
        _uiState.update {
            it.copy(cameraName = value)
        }
    }
}
