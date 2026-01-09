package godrej.locks.retail.feature.liveview

import android.annotation.TargetApi
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import android.util.AttributeSet
import android.view.View

class LoadingIndicatorView : View {

    var defaultSize = DEFAULT_SIZE_NORMAL

    private var mIndicatorColor: Int = Color.WHITE
    private var mPaint: Paint = Paint()
    private lateinit var mIndicatorController: BallBeatIndicator
    private var mHasAnimation: Boolean = false

    constructor(context: Context) : super(context) {
        init(null, 0)
    }

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {
        init(attrs, 0)
    }

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr) {
        init(attrs, defStyleAttr)
    }

    @TargetApi(Build.VERSION_CODES.LOLLIPOP)
    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int, defStyleRes: Int)
            : super(context, attrs, defStyleAttr, defStyleRes) {
        init(attrs, defStyleAttr)
    }

    private fun init(attrs: AttributeSet?, defStyle: Int) {
        mIndicatorColor = Color.WHITE
        mPaint = Paint().apply {
            color = mIndicatorColor
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        applyIndicator()
    }

    private fun applyIndicator() {
        mIndicatorController = BallBeatIndicator()
        mIndicatorController.setTarget(this)
    }

    fun setSmallSize() {
        defaultSize = DEFAULT_SIZE_SMALL
        requestLayout()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = measureDimension(dp2px(defaultSize), widthMeasureSpec)
        val height = measureDimension(dp2px(defaultSize), heightMeasureSpec)
        setMeasuredDimension(width, height)
    }

    private fun measureDimension(defaultSize: Int, measureSpec: Int): Int {
        val specMode = MeasureSpec.getMode(measureSpec)
        val specSize = MeasureSpec.getSize(measureSpec)
        return when (specMode) {
            MeasureSpec.EXACTLY -> specSize
            MeasureSpec.AT_MOST -> defaultSize.coerceAtMost(specSize)
            else -> defaultSize
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawIndicator(canvas)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (!mHasAnimation) {
            mHasAnimation = true
            applyAnimation()
        }
    }

    override fun setVisibility(visibility: Int) {
        if (this.visibility != visibility) {
            super.setVisibility(visibility)
            if (visibility == GONE || visibility == INVISIBLE) {
                mIndicatorController.setAnimationStatus(BallBeatIndicator.AnimStatus.END)
            } else {
                mIndicatorController.setAnimationStatus(BallBeatIndicator.AnimStatus.START)
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (mHasAnimation) {
            mIndicatorController.setAnimationStatus(BallBeatIndicator.AnimStatus.START)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        mIndicatorController.setAnimationStatus(BallBeatIndicator.AnimStatus.CANCEL)
    }

    private fun drawIndicator(canvas: Canvas) {
        mIndicatorController.draw(canvas, mPaint)
    }

    private fun applyAnimation() {
        mIndicatorController.initAnimation()
    }

    private fun dp2px(dpValue: Int): Int {
        val density = context.resources.displayMetrics.density
        return (dpValue * density).toInt()
    }

    companion object {
        const val DEFAULT_SIZE_NORMAL = 45
        const val DEFAULT_SIZE_SMALL = 30
    }
}