package godrej.locks.retail.feature.liveview

import android.content.Context
import android.util.AttributeSet
import android.util.Log
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.widget.ImageView
import android.widget.RelativeLayout
import com.eseeiot.basemodule.device.common.Parameter
import kotlin.math.*
import godrej.locks.retail.R
import timber.log.Timber

class PTZSensor @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
    val isLandscape: Boolean
) : RelativeLayout(context, attrs, defStyleAttr), View.OnTouchListener {

    private lateinit var mRockerIv: ImageView
    private lateinit var mBgIv: View
    private lateinit var mArrowView: View
    lateinit var rightArrow: View
    lateinit var leftArrow: View
    lateinit var topArrow: View
    lateinit var bottomArrow: View
    lateinit var close: View
    private var mContext: Context = context

    private val mAction = intArrayOf(
        Parameter.PtzOrder.PTZ_UP,
        Parameter.PtzOrder.PTZ_RIGHT,
        Parameter.PtzOrder.PTZ_DOWN,
        Parameter.PtzOrder.PTZ_LEFT,
        Parameter.PtzOrder.PTZ_STOP,
    )

    private var mCurrentIndex = -1
    private var mOnTouchListener: OnTouchListener? = null
    private var mListener: SensorActionListener? = null

    init {
        init(context)
    }

    private fun init(context: Context) {
        if (isLandscape){
            mArrowView = LayoutInflater.from(context).inflate(R.layout.landscape_ptz_sensor, this)
        } else {
            mArrowView = LayoutInflater.from(context).inflate(R.layout.view_ptz_sensor, this)
        }
        mBgIv = mArrowView.findViewById(R.id.display_ptz_bg_iv)
        mRockerIv = mArrowView.findViewById(R.id.display_ptz_rocker_iv)
        rightArrow = mArrowView.findViewById(R.id.rightCenter)
        leftArrow = mArrowView.findViewById(R.id.leftCenter)
        topArrow = mArrowView.findViewById(R.id.topCenter)
        bottomArrow = mArrowView.findViewById(R.id.bottomCenter)
        close = mArrowView.findViewById(R.id.close)
        update(-1)
    }

    override fun setOnTouchListener(l: OnTouchListener?) {
        mOnTouchListener = l
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)

        mRockerIv.post {
            mRockerIv.translationX = mBgIv.x + mBgIv.measuredWidth / 2f - mRockerIv.measuredWidth / 2f
            mRockerIv.translationY = mBgIv.y + mBgIv.measuredHeight / 2f - mRockerIv.measuredHeight / 2f
            mRockerIv.post {
                mRockerIv.visibility = INVISIBLE
            }
        }
    }

    override fun onTouch(v: View, event: MotionEvent): Boolean {
        if (mOnTouchListener != null && mOnTouchListener!!.onTouch(v, event)) {
            return true
        }

        if (event.action == MotionEvent.ACTION_UP || event.action == MotionEvent.ACTION_CANCEL) {
            mRockerIv.translationX = mBgIv.x + mBgIv.measuredWidth / 2f - mRockerIv.measuredWidth / 2f
            mRockerIv.translationY = mBgIv.y + mBgIv.measuredHeight / 2f - mRockerIv.measuredHeight / 2f
            update(-1)
        } else {
            onTouchMove(event.x, event.y)
        }
        return true
    }

    private fun onTouchMove(x: Float, y: Float) {
        var targetX = x
        var targetY = y

        val centerX = mBgIv.x + mBgIv.measuredWidth / 2f
        val centerY = mBgIv.y + mBgIv.measuredHeight / 2f
        val distance = sqrt((targetX - centerX).pow(2) + (targetY - centerY).pow(2))

        val cos = (targetX - centerX) / distance
        val sin = (targetY - centerY) / distance

        val scale = (mBgIv.measuredWidth / 2f - mRockerIv.measuredWidth / 2f) / (mBgIv.measuredWidth / 2f)
        val distanceX = centerX * cos
        val distanceY = centerY * sin

        if (distance >= mBgIv.measuredWidth / 2f - mRockerIv.measuredWidth) {
            targetX = width / 2f + distanceX * scale - mRockerIv.measuredWidth / 2f
            targetY = height / 2f + distanceY * scale - mRockerIv.measuredHeight / 2f
        } else {
            targetX -= mRockerIv.measuredWidth / 2f
            targetY -= mRockerIv.measuredHeight / 2f
        }

        mRockerIv.translationX = targetX
        mRockerIv.translationY = targetY

        if (mRockerIv.measuredWidth > 0 && distance >= (mRockerIv.measuredWidth / 2)) {
            val angle = calcAngle(targetX + mRockerIv.measuredWidth / 2f, targetY + mRockerIv.measuredHeight / 2f)
            dispatchAction(angle)
        }
    }

    private fun dispatchAction(angle: Float) {
        Timber.tag("SHISHIR_ANGLE").d("$angle")
        val tempIndex = when {
            angle > 225f && angle <= 325f -> 0 // up
            angle > 325f || angle <= 45f -> 1   // right
            angle > 45f && angle <= 135f -> 2   // down
            angle > 135f && angle <= 225f -> 3  // left
            else -> -1
        }
        update(tempIndex)
    }

    private fun update(index: Int) {
        if (index != mCurrentIndex) {
            mCurrentIndex = index
            mListener?.onActionChange(mAction[if (mCurrentIndex >= 0) mCurrentIndex else 4])
        }
    }

    private fun calcAngle(targetX: Float, targetY: Float): Float {
        val x = (targetX - mBgIv.measuredWidth / 2f).toDouble()
        val y = (targetY - mBgIv.measuredHeight / 2f).toDouble()

        val radian: Double = when {
            x != 0.0 -> {
                val tan = abs(y / x)
                when {
                    x > 0 && y >= 0 -> atan(tan)
                    x > 0 -> 2 * PI - atan(tan)
                    y >= 0 -> PI - atan(tan)
                    else -> PI + atan(tan)
                }
            }
            y > 0 -> PI / 2
            else -> -PI / 2
        }

        return (radian * 180 / PI).toFloat()
    }

    fun setListener(listener: SensorActionListener) {
        this.mListener = listener
    }

    interface SensorActionListener {
        fun onActionChange(action: Int)
    }
}