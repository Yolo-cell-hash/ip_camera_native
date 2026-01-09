package godrej.locks.retail.feature.liveview

import android.widget.ImageButton
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.rememberAsyncImagePainter
import com.eseeiot.core.view.JAGLSurfaceView
import com.google.accompanist.systemuicontroller.SystemUiController
import godrej.locks.retail.R
import godrej.locks.retail.helper.base.BaseComposeScreen
import godrej.locks.retail.helper.base.SystemUIModel
import godrej.locks.retail.manager.ColorManager
import godrej.locks.retail.manager.StringManager
import godrej.locks.retail.manager.StyleManager
import godrej.locks.retail.ui.component.AppBarComponent
import godrej.locks.retail.ui.component.DialogComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import timber.log.Timber

class LiveViewCompose : BaseComposeScreen() {
    @Composable
    override fun ScreenUI() {
        val viewModel: LiveViewViewModel = viewModel()
        RemoteVideoViewer(viewModel)
    }

    override fun getSystemUIModel(): SystemUIModel {
        return StyleManager.transparentSystemUITheme
    }

    @Composable
    fun ControlPanelBtnItem(icon: Int, text: String, onClick: () -> Unit){
        val context = LocalContext.current
        Box(modifier = Modifier
            .size(80.dp)
            .clickable {
                onClick()
            }) {
            Image(
                rememberAsyncImagePainter(
                model = ContextCompat.getDrawable(context, R.drawable.all_controller_button_switch_on),
            ) , contentDescription = "", modifier = Modifier.fillMaxSize())
            Column(modifier = Modifier
                .wrapContentSize()
                .align(Alignment.Center),horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painter = painterResource(id = icon),
                    contentDescription = "",
                    modifier = Modifier.size(25.dp)
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(text = text, fontSize = 11.sp, color = Color(0xFF999999), maxLines = 2, textAlign = TextAlign.Center)
            }
        }
    }

    @Composable
    fun RemoteVideoViewer(viewModel: LiveViewViewModel) {
        val uiState by viewModel.liveViewUiState.collectAsStateWithLifecycle()
        val isViewVisible = viewModel.isLayerVisible.collectAsStateWithLifecycle()
        BackHandler {
            if (viewModel.getNavigator()?.isLandscape() == true){
                viewModel.getNavigator()?.changeToPortrait()
            } else {
                viewModel.getNavigator()?.onBack()
            }
        }
        DialogComponent.AppAlertDialog(
            title = "Camera Error",
            message = uiState.errorMessage,
            isVisible = uiState.showErrorDialog,
            secondaryCtaText = "Try Again",
            primaryCtaText = stringResource(id = StringManager.exit),
            primaryCtaBgColor = ColorManager.Red,
            onPrimaryCtaClick = {
                viewModel.getNavigator()?.exit()
            },
            onSecondaryCtaClick = {
                viewModel.getNavigator()?.tryAgain()
            },
            onDismissRequest = {

            }
        )
        if (viewModel.getNavigator()?.isLandscape() == true){ // this creates view for landscape
            Box(modifier = Modifier
                .fillMaxSize()
                .background(color = Color.Black)
                ) {
                AndroidView(
                    factory = {
                        viewModel.mDisplayView!!
                    },
                    modifier = Modifier
                        .matchParentSize()
                        .align(Alignment.Center)
                )
                AndroidView(
                    factory = {
                        viewModel.mTempView!!
                    },
                    modifier = Modifier.matchParentSize()
                        .clickable {
                            viewModel.changeLayerVisibilityWithTimeout()
                        }
                )
                if (isViewVisible.value){
                    Box(modifier = Modifier
                        .matchParentSize()
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0f),
                                        Color.Black,
                                    ),
                                ),
                            )
                        })
                    Column(modifier = Modifier.wrapContentHeight().fillMaxWidth().align(Alignment.BottomCenter)){
                        AndroidView(
                            factory = {
                                viewModel.ptzSensorView!!
                            },
                            modifier = Modifier
                                .wrapContentSize()
                                .align(Alignment.Start)
                        )
                        Box(modifier = Modifier.fillMaxWidth().wrapContentHeight()){
                            Image(painter = painterResource(R.drawable.ic_pause_icon), contentDescription = "", modifier = Modifier
                                .size(40.dp)
                                .padding(start = 10.dp, bottom = 20.dp)
                                .align(Alignment.BottomStart))
                            Row(modifier = Modifier
                                .wrapContentSize()
                                .padding(end = 20.dp, bottom = 15.dp)
                                .align(Alignment.BottomEnd)) {
                                Image(painter = painterResource(R.drawable.ic_unmute), contentDescription = "", modifier = Modifier.size(25.dp).align(Alignment.CenterVertically))
                                Spacer(modifier = Modifier.width(20.dp))
                                IconButton(modifier = Modifier.size(40.dp), onClick = {
                                    viewModel
                                        .getNavigator()
                                        ?.changeToPortrait()
                                }) {
                                    Icon(
                                        modifier = Modifier.size(16.dp),
                                        painter = painterResource(id = R.drawable.ic_toggle_full_screen_icon),
                                        contentDescription = "Image Button",
                                        tint = Color.White // Keep original image colors
                                    )
                                }
                            }
                        }
                    }

                }
            }
        } else { // this creates view for portrait
            Column(modifier = Modifier
                .fillMaxSize()
                .background(color = Color.White)) {
                Row (
                    verticalAlignment = Alignment.Bottom, modifier = Modifier
                        .fillMaxWidth()
                        .height(90.dp)
                        .background(Color.White)){
                    IconButton(
                        modifier = Modifier
                            .size(40.dp)
                            .padding(start = 16.dp, bottom = 10.dp),
                        onClick = {
                            viewModel.getNavigator()?.onBack()
                        }) {
                        Icon(
                            modifier = Modifier
                                .width(40.dp)
                                .height(30.dp),
                            painter = painterResource(R.drawable.all_backicon),
                            tint = Color.Black,
                            contentDescription = ""
                        )
                    }
                    Spacer(modifier = Modifier.width(15.dp))
                    Text(
                        text = viewModel.getNavigator()?.getPropertyName() ?: "",
                        fontSize = 15.sp,
                        fontFamily = StyleManager.H3.fontFamily,
                        fontWeight = FontWeight.Medium,
                        color = Color.Black,
                        modifier = Modifier
                            .wrapContentSize()
                            .padding(bottom = 16.dp)
                    )
                    IconButton(
                        modifier = Modifier
                            .size(40.dp)
                            .padding(start = 8.dp, bottom = 10.dp),
                        onClick = {
                        }) {
                        Icon(
                            modifier = Modifier.size(15.dp),
                            painter = painterResource(R.drawable.all_black_arrow_icon),
                            tint = Color.Black,
                            contentDescription = ""
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = viewModel.getNavigator()?.getLockName() ?: "",
                    fontSize = 14.sp,
                    fontFamily = StyleManager.H3.fontFamily,
                    fontWeight = FontWeight.Normal,
                    color = Color.Black,
                    modifier = Modifier
                        .wrapContentSize()
                        .padding(start = 18.dp, bottom = 6.dp)
                )
                Spacer(
                    modifier = Modifier
                        .height(4.dp)
                        .width(50.dp)
                        .padding(start = 18.dp)
                        .background(color = Color(0xFF4a90e2), shape = RoundedCornerShape(10.dp))
                )

                Spacer(modifier = Modifier.height(10.dp))
                Box(modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.8f)
                    .background(color = Color.Black)
                    .clipToBounds()
                    ){
                    AndroidView(
                        factory = {
                            viewModel.mDisplayView!!
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    AndroidView(
                        factory = {
                            viewModel.mTempView!!
                        },
                        modifier = Modifier.matchParentSize()
                            .clickable {
                                viewModel.changeLayerVisibilityWithTimeout()
                            }
                    )
                    if (isViewVisible.value){
                        Box(modifier = Modifier
                            .matchParentSize()
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0f),
                                            Color.Black,
                                        ),
                                    ),
                                )
                            }
                        )
                        Image(
                            painter = painterResource(R.drawable.ic_pause_icon),
                            contentDescription = "",
                            modifier = Modifier
                                .size(40.dp)
                                .padding(start = 10.dp, bottom = 10.dp)
                                .align(Alignment.BottomStart)
                        )
                        Row(modifier = Modifier
                            .wrapContentSize()
                            .padding(end = 10.dp, bottom = 5.dp)
                            .align(Alignment.BottomEnd)) {
                            Image(painter = painterResource(R.drawable.ic_unmute), contentDescription = "", modifier = Modifier.size(25.dp).align(Alignment.CenterVertically))
                            Spacer(modifier = Modifier.width(20.dp))
                            IconButton(modifier = Modifier.size(40.dp), onClick = {
                                viewModel
                                    .getNavigator()
                                    ?.changeToLandscape()
                            }) {
                                Icon(
                                    modifier = Modifier.size(16.dp),
                                    painter = painterResource(id = R.drawable.ic_toggle_full_screen_icon),
                                    contentDescription = "Image Button",
                                    tint = Color.White // Keep original image colors
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                if(uiState.showPTZBottomSheet){
                    // This is PTZ view
                    AndroidView(
                        factory = {
                            viewModel.ptzSensorView!!
                        },
                        modifier = Modifier
                            .wrapContentSize()
                            .align(Alignment.CenterHorizontally)
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
                LazyVerticalGrid(
                    columns = GridCells.FixedSize(85.dp),
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
                        .align(alignment = Alignment.CenterHorizontally)
                ) {
                    var icon = 0
                    var text = ""
                    var onClick: () -> Unit = {}
                    items(9) {
                        when (it){
                            0 -> {
                                icon = R.drawable.ic_pan_tilt_icon
                                text = "Pan and\nTilt"
                                onClick = {
                                    viewModel.changeBottomSheetVisiblityState(isVisible = true)
                                }
                            }
                            1 -> {
                                icon = R.drawable.ic_snapshot_icon
                                text = "Snapshot"
                                onClick = {}
                            }
                            2 -> {
                                icon = R.drawable.ic_two_way_audio_disabled_icon
                                text = "Talkback"
                                onClick = {}
                            }
                            3 -> {
                                icon = R.drawable.ic_start_recording_disabled_icon
                                text = "Start\nRecording"
                                onClick = {}
                            }
                            4 -> {
                                icon = R.drawable.ic_manage_recording_icon
                                text = "Continuous Recording"
                                onClick = {}
                            }
                            5 -> {
                                icon = R.drawable.ic_motion_detection_disabled_icon
                                text = "Motion\nDetection"
                                onClick = {}
                            }
                            6 -> {
                                icon = R.drawable.ic_manage_recording_icon
                                text = "Playback"
                                onClick = {}
                            }
                            7 -> {
                                icon = R.drawable.ic_share_icon
                                text = "Share\nCamera"
                                onClick = {}
                            }
                            8 -> {
                                icon = R.drawable.ic_cam_settings_icon
                                text = "Camera\nSettings"
                                onClick = {}
                            }
                        }
                        ControlPanelBtnItem(icon = icon, text = text, onClick = onClick)
                    }

                }
            }
        }
    }

    @Preview
    @Composable
    fun Test(){

        Row (
            verticalAlignment = Alignment.Bottom, modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
                .background(Color.White)){
            Box(modifier = Modifier
                .height(20.dp)
                .width(50.dp)
                .background(color = Color(0xFFe5f4ea), shape = RoundedCornerShape(4.dp))){
                Text(
                    text = "Online",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF9fc576),
                    fontFamily = StyleManager.H3.fontFamily,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            Spacer(modifier = Modifier
                .height(8.dp)
                .width(80.dp)
                .padding(start = 18.dp)
                .background(color = Color(0xFF4a90e2), shape = RoundedCornerShape(10.dp)))
            IconButton(
                modifier = Modifier
                    .size(40.dp)
                    .padding(start = 16.dp, bottom = 10.dp),
                onClick = {

                }) {
                Icon(
                    modifier = Modifier
                        .width(40.dp)
                        .height(30.dp),
                    painter = painterResource(R.drawable.all_backicon),
                    tint = Color.Black,
                    contentDescription = ""
                )
            }
            Spacer(modifier = Modifier.width(15.dp))
            Text(
                text = "Test Property",
                fontSize = 15.sp,
                color = Color.Black,
                modifier = Modifier
                    .wrapContentSize()
                    .padding(bottom = 16.dp)
            )
            IconButton(
                modifier = Modifier
                    .size(40.dp)
                    .padding(start = 8.dp, bottom = 10.dp),
                onClick = {

                }) {
                Icon(
                    modifier = Modifier.size(15.dp),
                    painter = painterResource(R.drawable.all_black_arrow_icon),
                    tint = Color.Black,
                    contentDescription = ""
                )
            }
        }
    }

    @Composable
    fun OverlayView(modifier: Modifier = Modifier, onZoom: (Float) -> Unit, onClick: () -> Unit) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ ->
                        onZoom(zoom)
                    }
                }
                .clickable { onClick() }
        )
    }
}