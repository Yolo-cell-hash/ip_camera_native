package godrej.locks.retail.feature.profile

data class ProfileUIState(
    val showLogout: Boolean = false,
    val showDeleteAccount: Boolean = false,
    val showAddNewDeviceBottomSheet: Boolean = false,
    val cameraId: String = "",
    val cameraName: String = ""
)
