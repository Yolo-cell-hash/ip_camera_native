package godrej.locks.retail.feature.liveview


import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.text.TextUtils
import android.util.ArrayMap
import android.util.AttributeSet
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.View.OnTouchListener
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.core.view.ViewCompat
import com.eseeiot.basemodule.device.base.MonitorDevice
import com.eseeiot.basemodule.device.common.Parameter
import com.eseeiot.basemodule.device.ptz.PTZ
import com.eseeiot.basemodule.listener.CaptureCallback
import com.eseeiot.basemodule.listener.RecordCallback
import com.eseeiot.basemodule.player.DevicePlayer
import com.eseeiot.basemodule.player.listener.OnPlayErrorListener
import com.eseeiot.basemodule.player.listener.OnRenderChangedListener
import com.eseeiot.core.view.JAGLSurfaceView
import com.eseeiot.device.DeviceManager
import com.eseeiot.live.JAPTZController
import com.eseeiot.live.player.JALivePlayer
import dagger.hilt.android.AndroidEntryPoint
import godrej.locks.retail.helper.base.BaseComposeActivity
import godrej.locks.retail.util.CameraUtils
import timber.log.Timber

@AndroidEntryPoint
class LiveViewActivity :  BaseComposeActivity<LiveViewNavigator>()
    ,CaptureCallback, RecordCallback, OnPlayErrorListener, OnRenderChangedListener,
    PTZSensor.SensorActionListener, OnTouchListener {
    companion object {
        private const val LOCK_NAME = "lockName"
        private const val PROPERTY_NAME = "propertyName"
        const val MSG_OF_STOP_PTZ: Int = 110

        fun intent(
            context: Context,
            lockName: String,
            propertyName: String,
        ): Intent {
            return Intent(context, LiveViewActivity::class.java).apply {
                putExtra(LOCK_NAME, lockName)
                putExtra(PROPERTY_NAME, propertyName)
            }
        }
    }
    val viewModel by viewModels<LiveViewViewModel>()
    private var lastPointerUpTime: Long = 0L
    private val mHandler: Handler = object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            when (msg.what) {
                MSG_OF_STOP_PTZ -> if (mPTZ != null) {
                    mPTZ?.stop()
                }
            }
        }
    }
    private var mPTZ: PTZ? = null
    private val lockName: String? by lazy {
        intent?.getStringExtra(LOCK_NAME)
    }
    private val propertyName: String? by lazy {
        intent?.getStringExtra(PROPERTY_NAME)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        init()
        initViewTouchListener()
        if (viewModel.getNavigator()?.isLandscape() == true){
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.insetsController?.hide(WindowInsets.Type.statusBars())
                window.insetsController?.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                window.setFlags(
                    WindowManager.LayoutParams.FLAG_FULLSCREEN,
                    WindowManager.LayoutParams.FLAG_FULLSCREEN
                )
            }
        }
    }

    override fun navigationImpl(): LiveViewNavigator {
        return object : LiveViewNavigator {
            override fun exit() {
                viewModel.hideErrorDialog()
                finish()
            }

            override fun tryAgain() {
                viewModel.hideErrorDialog()
                viewModel.mRenderPipe = null
                viewModel.mDevice = null
                viewModel.mCamera = null
                if (viewModel.mPlayer != null) {
                    viewModel.mPlayer!!.stop()
                    viewModel.mPlayer!!.release()
                }
                init()
            }

            override fun startPlay() {
                this@LiveViewActivity.startPlay()
            }

            override fun getPropertyName(): String {
                return propertyName?:""
            }

            override fun getLockName(): String {
                return lockName?:""
            }

            override fun onBack() {
                finish()
            }
            override fun changeToPortrait() {
                this@LiveViewActivity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }

            @RequiresApi(Build.VERSION_CODES.R)
            override fun changeToLandscape() {
                this@LiveViewActivity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }

            override fun isLandscape(): Boolean {
                return when (this@LiveViewActivity.resources.configuration.orientation) {
                    Configuration.ORIENTATION_LANDSCAPE -> true
                    Configuration.ORIENTATION_PORTRAIT -> false
                    Configuration.ORIENTATION_UNDEFINED -> false
                    else -> false
                }
            }
        }
    }

    @Composable
    override fun SetComposeUI() {
        LiveViewCompose().InitCompose()
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        this.viewModel.setNavigator(this.navigationImpl())
    }

    private fun startPlay() {
        val map: MutableMap<Int, Boolean> = ArrayMap()
        for (i in 0 until viewModel.mDevice!!.channelCount) {
            map[i] = true
        }
        viewModel.mPlayer!!.property
            .put(DevicePlayer.PROP_STREAM_STATE, map)
            .commit()
        viewModel.mPlayer!!.start()
        for (i in 0 until viewModel.mDevice!!.channelCount) {
            if (!viewModel.mDevice!!.isConnected(i) && !viewModel.mDevice!!.isConnecting(i)) {
                viewModel.mDevice!!.connect(i)
            }
        }
    }

    private fun init() {
        viewModel.ptzSensorView = PTZSensor(context = this, isLandscape = viewModel.getNavigator()?.isLandscape() == true)
        viewModel.mTempView = View(this)
        viewModel.mDisplayView = JAGLSurfaceView(this).apply {
            ViewCompat.setTransitionName(this, "remote_video")
        }
        viewModel.mLoadingView = DemoCustomLoading(this)
        viewModel.mDisplayView!!.setViewAspect(1.0f)
        if(viewModel.mDevice == null){
            viewModel.mDevice = DeviceManager.getDefault().getDevice(CameraUtils.cameraId)
            viewModel.mCamera = viewModel.mDevice!!.getCamera(viewModel.mChannel)
        }

        // 自定义loading，需要自定义则打开注释，实现mLoadingView样式
        // mDisplayView.setLoadingMask(mLoadingView);

        //创建播放器
        if (viewModel.mPlayer == null) {
            viewModel.mPlayer = JALivePlayer(viewModel.mDevice)
        } else {
            viewModel.mPlayer!!.release()
            viewModel.mPlayer = JALivePlayer(viewModel.mDevice)
        }
        viewModel.mDevice!!.attachPlayer(viewModel.mDisplayView.hashCode(), viewModel.mPlayer)
        viewModel.mRenderPipe = viewModel.mPlayer!!.bindSurfaceView(viewModel.mDisplayView)
        //配置画布参数
        viewModel.mRenderPipe!!.setSurfaceCallback({ width: Int, height: Int ->
            viewModel.mLoadingView!!.updateWidthAndHeight(width, height)
            viewModel.mRenderPipe!!.setScreenCount(viewModel.mDevice!!.channelCount)
            viewModel.mRenderPipe!!.setBorderColor(0x00000000)
            if (viewModel.mDevice!!.channelCount > 1) {
                viewModel.mRenderPipe!!.setSplit(Parameter.SCRN_SPLIT_FOUR)
                viewModel.mRenderPipe!!.setBorderColor(-0x39e9) //选中屏幕颜色
                viewModel.mRenderPipe!!.setOnRenderChangedListener(this)
            }
            //添加截图回调
            viewModel.mPlayer!!.addCaptureCallback(this)
            //添加录像回调
            viewModel.mPlayer!!.setRecordCallback(this)
            //添加播放失败回调
            viewModel.mPlayer!!.setOnPlayErrorListener(this)
        })
//        initTalk()
        initPTZ()
        viewModel.getNavigator()?.startPlay()

    }

    private fun initViewTouchListener(){
        viewModel.mTempView?.setOnTouchListener(this)
        viewModel.ptzSensorView?.close?.setOnClickListener {
            viewModel.changeBottomSheetVisiblityState(isVisible = false)
        }
        viewModel.ptzSensorView?.topArrow?.setOnTouchListener{view, motionEvent ->
            view.performClick()
            when (motionEvent.action) {
                MotionEvent.ACTION_DOWN -> {
                    // Finger touched the view
                    Log.d("Touch", "ACTION_DOWN")
                    mPTZ?.moveUp()
                    if (viewModel.getNavigator()?.isLandscape() == true){
                        viewModel.showLayerView()
                    }
                    viewModel.ptzSensorView?.leftArrow?.isSelected = false
                    viewModel.ptzSensorView?.rightArrow?.isSelected = false
                    viewModel.ptzSensorView?.topArrow?.isSelected = true
                    viewModel.ptzSensorView?.bottomArrow?.isSelected = false
                }
                MotionEvent.ACTION_MOVE -> {
                    // Finger is moving on the view
                    Log.d("Touch", "ACTION_MOVE")
                }
                MotionEvent.ACTION_UP -> {
                    // Finger lifted
                    Log.d("Touch", "ACTION_UP")
                    viewModel.ptzSensorView?.topArrow?.isSelected = false
                    val message = Message.obtain()
                    message.what = MSG_OF_STOP_PTZ
                    mHandler.sendMessageDelayed(message, 100)
                }
            }
            true // Return true to indicate the event is handled
        }

        viewModel.ptzSensorView?.bottomArrow?.setOnTouchListener{view, motionEvent ->
            view.performClick()
            when (motionEvent.action) {
                MotionEvent.ACTION_DOWN -> {
                    // Finger touched the view
                    Log.d("Touch", "ACTION_DOWN")
                    mPTZ?.moveDown()
                    if (viewModel.getNavigator()?.isLandscape() == true){
                        viewModel.showLayerView()
                    }
                    viewModel.ptzSensorView?.leftArrow?.isSelected = false
                    viewModel.ptzSensorView?.rightArrow?.isSelected = false
                    viewModel.ptzSensorView?.topArrow?.isSelected = false
                    viewModel.ptzSensorView?.bottomArrow?.isSelected = true
                }
                MotionEvent.ACTION_MOVE -> {
                    // Finger is moving on the view
                    Log.d("Touch", "ACTION_MOVE")
                }
                MotionEvent.ACTION_UP -> {
                    // Finger lifted
                    Log.d("Touch", "ACTION_UP")
                    val message = Message.obtain()
                    message.what = MSG_OF_STOP_PTZ
                    viewModel.ptzSensorView?.bottomArrow?.isSelected = false
                    mHandler.sendMessageDelayed(message, 100)
                }
            }
            true // Return true to indicate the event is handled
        }

        viewModel.ptzSensorView?.leftArrow?.setOnTouchListener{view, motionEvent ->
            view.performClick()
            when (motionEvent.action) {
                MotionEvent.ACTION_DOWN -> {
                    // Finger touched the view
                    Log.d("Touch", "ACTION_DOWN")
                    mPTZ?.moveLeft()
                    if (viewModel.getNavigator()?.isLandscape() == true){
                        viewModel.showLayerView()
                    }
                    viewModel.ptzSensorView?.leftArrow?.isSelected = true
                    viewModel.ptzSensorView?.rightArrow?.isSelected = false
                    viewModel.ptzSensorView?.topArrow?.isSelected = false
                    viewModel.ptzSensorView?.bottomArrow?.isSelected = false
                }
                MotionEvent.ACTION_MOVE -> {
                    // Finger is moving on the view
                    Log.d("Touch", "ACTION_MOVE")
                }
                MotionEvent.ACTION_UP -> {
                    // Finger lifted
                    Log.d("Touch", "ACTION_UP")
                    val message = Message.obtain()
                    message.what = MSG_OF_STOP_PTZ
                    viewModel.ptzSensorView?.leftArrow?.isSelected = false
                    mHandler.sendMessageDelayed(message, 100)
                }
            }
            true // Return true to indicate the event is handled
        }

        viewModel.ptzSensorView?.rightArrow?.setOnTouchListener{view, motionEvent ->
            view.performClick()
            when (motionEvent.action) {
                MotionEvent.ACTION_DOWN -> {
                    // Finger touched the view
                    Log.d("Touch", "ACTION_DOWN")
                    mPTZ?.moveRight()
                    if (viewModel.getNavigator()?.isLandscape() == true){
                        viewModel.showLayerView()
                    }
                    viewModel.ptzSensorView?.leftArrow?.isSelected = false
                    viewModel.ptzSensorView?.rightArrow?.isSelected = true
                    viewModel.ptzSensorView?.topArrow?.isSelected = false
                    viewModel.ptzSensorView?.bottomArrow?.isSelected = false
                }
                MotionEvent.ACTION_MOVE -> {
                    // Finger is moving on the view
                    Log.d("Touch", "ACTION_MOVE")
                }
                MotionEvent.ACTION_UP -> {
                    // Finger lifted
                    Log.d("Touch", "ACTION_UP")
                    val message = Message.obtain()
                    message.what = MSG_OF_STOP_PTZ
                    viewModel.ptzSensorView?.rightArrow?.isSelected = false
                    mHandler.sendMessageDelayed(message, 100)
                }
            }
            true // Return true to indicate the event is handled
        }
    }

    private fun initPTZ() {
        //        if (mCamera.getOptions().isChannelSupportPtzV2(mChannel)) {
        //设备支持云台
        mPTZ = JAPTZController()
        mPTZ?.bindCamera(viewModel.mCamera)
        viewModel.ptzSensorView?.setListener(this)
    }

    override fun onSingleClicked(p0: Int, p1: Int, p2: Int, p3: Int) {

    }

    override fun onDoubleClicked(p0: Int, p1: Int, p2: Int, p3: Int) {

    }

    override fun onPageChanged(p0: Int, p1: Int, p2: Int, p3: Int) {

    }

    override fun onScroll(p0: Int) {

    }

    override fun onScaleZoomBack(p0: Float, p1: Float, p2: Float) {

    }

    override fun onScreenVisibilityChanged(p0: Int, p1: IntArray?, p2: IntArray?, p3: IntArray?) {

    }

    override fun onSelectScreenChanged(byUser: Boolean, oldScreenIndex: Int, newScreenIndex: Int) {
        if ((viewModel.mDevice?.channelCount ?: 0) <= newScreenIndex) {
            return  // 异常通道数
        }

        viewModel.mChannel = newScreenIndex
        viewModel.mCamera = viewModel.mDevice?.getCamera(newScreenIndex)
        viewModel.mDevice?.setPlayAudioIndex(newScreenIndex)
        mPTZ = viewModel.mDevice?.getCamera(newScreenIndex)?.ptz
    }

    override fun getScene4PanoramaDoubleTap(): Int {
       return 0
    }

    override fun onCruiseStop() {

    }

    override fun onFrameSizeChange(p0: Int) {

    }

    override fun onCapture(p0: Boolean, p1: Int, p2: Int) {

    }

    override fun onRecordStart() {

    }

    override fun onRecording(p0: Int, p1: Int) {

    }

    override fun onRecordStop(p0: String?, p1: Boolean) {

    }

    override fun onPlayError(p0: MonitorDevice?, p1: Int, p2: Int) {
        viewModel.setErrorMessage("Something went wrong. Do you want to try again?")
        viewModel.showErrorDialog()
    }

    override fun onActionChange(action: Int) {
        if (action != Parameter.PtzOrder.PTZ_STOP) {
            removeDelayRunnable()
        }
        when (action) {
            Parameter.PtzOrder.PTZ_STOP -> {
                //延时发送停止命令
                viewModel.ptzSensorView?.leftArrow?.isSelected = false
                viewModel.ptzSensorView?.rightArrow?.isSelected = false
                viewModel.ptzSensorView?.topArrow?.isSelected = false
                viewModel.ptzSensorView?.bottomArrow?.isSelected = false
//                val message = Message.obtain()
//                message.what = MSG_OF_STOP_PTZ
//                mHandler.sendMessageDelayed(message, 300)
            }

            Parameter.PtzOrder.PTZ_LEFT -> if (mPTZ != null) {

            }

            Parameter.PtzOrder.PTZ_RIGHT -> if (mPTZ != null) {

            }

            Parameter.PtzOrder.PTZ_UP -> if (mPTZ != null) {

            }

            Parameter.PtzOrder.PTZ_DOWN -> if (mPTZ != null) {

            }

            else -> {}
        }
    }

    private fun removeDelayRunnable() {
        if (mHandler != null) {
            mHandler.removeMessages(MSG_OF_STOP_PTZ)
        }
    }

    override fun onTouch(p0: View?, p1: MotionEvent?): Boolean {
        p0?.performClick()
        p1?.let { event ->
            Timber.tag("SHISHIR_TOUCH").d("Pointer count: ${event.pointerCount}")
            when (event.actionMasked) {
                MotionEvent.ACTION_POINTER_UP -> {
                    // Multi-finger lift (not the last finger)
                    lastPointerUpTime = System.currentTimeMillis()
                    Timber.tag("SHISHIR_TOUCH").d("Multi-finger lifted at $lastPointerUpTime")
                }

                MotionEvent.ACTION_UP -> {
                    val currentTime = System.currentTimeMillis()
                    val diff = currentTime - lastPointerUpTime

                    Timber.tag("SHISHIR_TOUCH").d("Single finger lifted. Time since pointer up: ${diff}ms")

                    // Check if single finger lift occurred within 500ms of last pointer up
                    if (diff in 1..500) {
                        Timber.tag("SHISHIR_TOUCH").d("Single lift detected within 500ms of multi-finger lift")
                        // Add your custom logic here
                    } else {
                        viewModel.changeLayerVisibilityWithTimeout()
                    }
                }
            }

            viewModel.mDisplayView?.onTouchEvent(event)
        }

        Timber.tag("SHISHIR_TOUCH").d("View is touched")
        return true
    }
}
