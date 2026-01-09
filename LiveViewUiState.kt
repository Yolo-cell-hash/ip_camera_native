package godrej.locks.retail.feature.liveview

data class LiveViewUiState(
    val showErrorDialog: Boolean = false,
    val errorMessage: String = "",
    val showPTZBottomSheet: Boolean = false
)