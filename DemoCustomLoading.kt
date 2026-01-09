package godrej.locks.retail.feature.liveview

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.ViewGroup
import godrej.locks.retail.R
import com.eseeiot.core.view.CustomLoadingView

class DemoCustomLoading : CustomLoadingView {

    constructor(context: Context) : super(context)

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

    override fun generalSubView(): ViewGroup {
        return LayoutInflater.from(context).inflate(R .layout.incluse_loading_view_2, null, false) as ViewGroup
    }
}