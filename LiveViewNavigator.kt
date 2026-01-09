package godrej.locks.retail.feature.liveview

interface LiveViewNavigator {
    fun isLandscape(): Boolean
    fun changeToPortrait()
    fun changeToLandscape()
    fun getLockName(): String
    fun getPropertyName(): String
    fun onBack()
    fun startPlay()
    fun exit()
    fun tryAgain()
}