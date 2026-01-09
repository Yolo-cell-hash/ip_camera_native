package godrej.locks.retail.feature.profile

import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import godrej.locks.domain.enums.manageproperty.DeviceType
import godrej.locks.domain.enums.profile.ProfileMenuItem
import godrej.locks.retail.feature.home.HomeActivity
import godrej.locks.retail.feature.home.HomeViewModel
import godrej.locks.retail.helper.base.BaseComposeScreen
import godrej.locks.retail.helper.base.SystemUIModel
import godrej.locks.retail.manager.ColorManager
import godrej.locks.retail.manager.ConstantsManager
import godrej.locks.retail.manager.DataManager
import godrej.locks.retail.manager.ImageManager
import godrej.locks.retail.manager.StringManager
import godrej.locks.retail.manager.StyleManager
import godrej.locks.retail.ui.component.BottomSheetComponent
import godrej.locks.retail.ui.component.ButtonComponent
import godrej.locks.retail.ui.component.DialogComponent
import godrej.locks.retail.ui.component.TextFieldComponent
import godrej.locks.retail.ui.component_old.AppOutlinedButton
import godrej.locks.retail.ui.component_old.CoreBottomSheet
import godrej.locks.retail.ui.shimmer.ShimmerItem
import godrej.locks.retail.ui.shimmer.shimmerModifier
import godrej.locks.retail.ui.template.MenuItem
import godrej.locks.retail.ui.util.toDp
import godrej.locks.retail.ui.util.toSp
import godrej.locks.retail.util.ScreenUtils
import kotlin.math.roundToInt

class ProfileCompose : BaseComposeScreen() {
    @Composable
    override fun ScreenUI() {
        val viewModel: ProfileViewModel = hiltViewModel()
        val homeViewModel: HomeViewModel = hiltViewModel(LocalContext.current as HomeActivity)
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val homeUiState by homeViewModel.homeUiState.collectAsStateWithLifecycle()
        val context = LocalContext.current

        ProfileMenuScreenStatic(
            isProfileDataLoading = homeUiState.profileResource.isLoading(),
            name = homeUiState.profileResource.data?.name ?: "",
            email = homeUiState.profileResource.data?.email ?: "",
            phone = (homeUiState.profileResource.data?.mobileCode
                ?: "") + " " + (homeUiState.profileResource.data?.mobileNumber ?: ""),
            imageUrl = homeUiState.profileResource.data?.profileImage?.url,
            properties = homeUiState.assignedPropertiesResource.data?.size ?: 0,
            locks = homeUiState.profileResource.data?.lockCount ?: 0,
            gateways = homeUiState.profileResource.data?.gatewayCount ?: 0,
            ownedLocks = homeUiState.profileResource.data?.ownedLockCount ?: 0,
            ownedGateways = homeUiState.profileResource.data?.ownedGatewayCount ?: 0,
            profileMenu = DataManager.profileMenu,
            showLogout = uiState.showLogout,
            showAddNewCamera = homeUiState.showAddNewCamera,
            onShowLogout = { viewModel.showLogout(it) },
            onLogout = { homeViewModel.logout() },
            logoutLoading = homeUiState.logoutResponse.isLoading(),
            showDeleteAccount = uiState.showDeleteAccount,
            onShowDeleteAccount = { viewModel.showDeleteAccount(it) },
            onDeleteAccount = { homeViewModel.getNavigator()?.deleteAccount() },
            deleteAccountLoading = homeUiState.deleteAccountResponse.isLoading(),
            onAddNewGateway = { homeViewModel.getNavigator()?.chooseProperty(DeviceType.Gateway) },
            cameraId = uiState.cameraId,
            onUpdateCameraId = { viewModel.onUpdateCameraId(it) },
            cameraName = uiState.cameraName,
            onUpdateCameraName = { viewModel.onUpdateCameraName(it) },
            onAddNewLock = {
                homeViewModel.getNavigator()?.chooseProperty(DeviceType.Lock9In1)
            },
            onAddNewCamera = {
                viewModel.updateAddNewDeviceBottomSheetState(false)
                homeViewModel.changeAddCameraBottomSheetVisibility(isVisible = true)
            },
            onHideNewCamera = {
                homeViewModel.changeAddCameraBottomSheetVisibility(isVisible = false)
            },
            onSaveCamera = { id, name ->
                homeViewModel.changeAddCameraBottomSheetVisibility(isVisible = false)
                homeViewModel.onSaveCamera(id = id, name = name)
            },
            showAddNewDeviceBottomSheet = uiState.showAddNewDeviceBottomSheet,
            onUpdateNewDeviceBottomSheet = {
                viewModel.updateAddNewDeviceBottomSheetState(it)
            },
            onLongClick = {
                if (it == ProfileMenuItem.TermsAndPolicies) {
                    homeViewModel.getNavigator()?.toQuickAccessScreen()
                }
            }
        ) {
            when (it) {
                ProfileMenuItem.UpdateProfile -> {
                    homeViewModel.getNavigator()?.toUpdateProfileScreen()
                }

                ProfileMenuItem.ManageProperties -> {
                    homeViewModel.getNavigator()?.toManageProperties()
                }

                ProfileMenuItem.AddNewDevices -> {
                    viewModel.updateAddNewDeviceBottomSheetState(true)
//                    homeViewModel.setAddNewLock(true)
                }

                ProfileMenuItem.VoiceAssistants -> {
                    homeViewModel.getNavigator()?.toUserVoiceAssistants()
                }

                ProfileMenuItem.SystemIntegrators -> {
                    context.startActivity(
                        godrej.locks.retail.feature.systemintegrators.SystemIntegratorsActivity.intent(context)
                    )
                }

                ProfileMenuItem.Support -> {
                    homeViewModel.getNavigator()?.toSupport()
                }

                ProfileMenuItem.FAQs -> {
                    Toast.makeText(context, "Work in progress...", Toast.LENGTH_LONG).show()
                    // TODO()
                }

                ProfileMenuItem.DeleteAccount -> {
                    viewModel.showDeleteAccount(show = true)
                }

                ProfileMenuItem.TermsAndPolicies -> {
                    homeViewModel.getNavigator()?.toTermsAndPolicies()
                }

                ProfileMenuItem.SignOut -> {
                    viewModel.showLogout(true)
                }
            }
        }
    }

    override fun getSystemUIModel(): SystemUIModel {
        return StyleManager.dashboardTransparentSystemUiTheme
    }

    override fun enableSnackBar(): Boolean {
        return false
    }

    private val paddingTop = 40.dp

    @OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
    @Composable
    fun ProfileMenuScreenStatic(
        isProfileDataLoading: Boolean,
        name: String,
        email: String,
        phone: String,
        imageUrl: String?,
        properties: Int,
        locks: Int,
        gateways: Int,
        ownedLocks: Int,
        ownedGateways: Int,
        profileMenu: List<ProfileMenuItem>,
        showLogout: Boolean,
        showAddNewCamera: Boolean,
        cameraId: String,
        onUpdateCameraId: (String) -> Unit,
        cameraName: String,
        onUpdateCameraName: (String) -> Unit,
        onShowLogout: (Boolean) -> Unit,
        onLogout: () -> Unit,
        onAddNewLock: () -> Unit = {},
        onAddNewCamera: () -> Unit = {},
        onHideNewCamera: () -> Unit = {},
        onAddNewGateway: () -> Unit = {},
        onSaveCamera: (String, String) -> Unit = { _, _ ->},
        logoutLoading: Boolean,
        showDeleteAccount: Boolean,
        onShowDeleteAccount: (Boolean) -> Unit,
        onDeleteAccount: () -> Unit,
        deleteAccountLoading: Boolean,
        showAddNewDeviceBottomSheet: Boolean,
        onUpdateNewDeviceBottomSheet: (Boolean) -> Unit,
        onLongClick: (ProfileMenuItem) -> Unit,
        onClick: (ProfileMenuItem) -> Unit,
    ) {

        val bottomBarHeight by remember {
            mutableIntStateOf(0)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ColorManager.BlueLight),
        ) {
            val listState = rememberLazyListState()
            val scrollRatio by remember {
                derivedStateOf {
                    if (
                        listState.layoutInfo.totalItemsCount == 0 ||
                        listState.firstVisibleItemIndex != 0
                    ) {
                        return@derivedStateOf 0f
                    }
                    return@derivedStateOf 1 - (listState
                        .firstVisibleItemScrollOffset / listState.layoutInfo.visibleItemsInfo.first().size.toFloat())
                }
            }
            var viewPortHeight by remember { mutableFloatStateOf(0f) }
            var width by remember { mutableFloatStateOf(0f) }
            var nameWidth by remember { mutableFloatStateOf(0f) }
            var emailWidth by remember { mutableFloatStateOf(0f) }
            var numberWidth by remember { mutableFloatStateOf(0f) }
            LaunchedEffect(listState.isScrollInProgress) {
                snapshotFlow { scrollRatio }
                    .collect {
                        if (!listState.isScrollInProgress && it > 0f && it < 1f) {
                            listState.animateScrollToItem(if (it < 0.5f) 1 else 0)
                        }
                    }
            }

            val scrollRatioRounded by remember {
                derivedStateOf {
                    (scrollRatio * 10).roundToInt().toFloat() / 10f
                }
            }

            var statusBarHeight by remember { mutableStateOf<Dp?>(null) }
            if (statusBarHeight == null) {
                statusBarHeight = WindowInsets.statusBars.asPaddingValues()
                    .calculateTopPadding() + WindowInsets.statusBars.asPaddingValues()
                    .calculateBottomPadding()
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(
                        ((142 + (statusBarHeight ?: 0.dp).value.toInt()) + (271 * scrollRatio)).dp,
                    )
                    .onGloballyPositioned {
                        width = it.size.width.toFloat()
                    }
                    .background(ColorManager.Gradient)
                    .statusBarsPadding(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                ) {
                    if (isProfileDataLoading) {
                        ShimmerItem(color = ColorManager.Shimmer, cornerRadius = 0.dp,
                            modifier = Modifier
                                .size((60.dp * scrollRatio) + 60.dp)
                                .graphicsLayer {
                                    translationX =
                                        (((width / 2) - 80.dp.toPx()) * scrollRatio) + 20.dp.toPx()
                                    translationY = ((26.dp * scrollRatio) + paddingTop).toPx()
                                }
                                .clip(CircleShape)
                                .border(1.dp, ColorManager.White, CircleShape))
                        ShimmerItem(color = ColorManager.Shimmer, cornerRadius = 0.dp,
                            modifier = Modifier
                                .height(25.dp)
                                .width(110.dp)
                                .align(Alignment.TopCenter)
                                .onGloballyPositioned { emailWidth = it.size.width.toFloat() }
                                .graphicsLayer {
                                    translationX =
                                        ((-((width / 2) - (emailWidth / 2)) + 96.dp.toPx()) * (1 - scrollRatio))
                                    translationY =
                                        ((168.dp * scrollRatio) + paddingTop + 2.dp).toPx()
                                })
                        Column(modifier = Modifier
                            .wrapContentSize()
                            .align(Alignment.TopCenter)
                            .onGloballyPositioned { nameWidth = it.size.width.toFloat() }
                            .graphicsLayer {
                                translationX =
                                    (-((width / 2) - (nameWidth / 2)) + 96.dp.toPx()) * (1 - scrollRatio)
                                translationY =
                                    ((182.dp * scrollRatio) + paddingTop + 25.dp).toPx()
                            }) {
                            Spacer(modifier = Modifier.height(5.dp))
                            ShimmerItem(
                                color = ColorManager.Shimmer,
                                cornerRadius = 0.dp,
                                modifier = Modifier
                                    .height(20.dp)
                                    .width(175.dp)
                            )
                        }
                        Column(
                            modifier = Modifier
                                .wrapContentSize()
                                .align(Alignment.TopCenter)
                                .onGloballyPositioned { numberWidth = it.size.width.toFloat() }
                                .graphicsLayer {
                                    translationX =
                                        (-((width / 2) - (numberWidth / 2)) + 96.dp.toPx()) * (1 - scrollRatio)
                                    translationY =
                                        ((184.dp * scrollRatio) + paddingTop + 43.dp).toPx()
                                }) {
                            Spacer(modifier = Modifier.height(10.dp))
                            ShimmerItem(
                                color = ColorManager.Shimmer,
                                cornerRadius = 0.dp,
                                modifier = Modifier
                                    .height(20.dp)
                                    .width(120.dp)
                            )
                        }
                    } else {
                        SubcomposeAsyncImage(
                            contentScale = ContentScale.Crop,
                            model = imageUrl,
                            contentDescription = stringResource(StringManager.profile_image),
                            error = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(color = ColorManager.White),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = name.takeIf { it.isNotBlank() }?.first()?.toString()
                                            ?: "",
                                        fontSize = (27.dp + ((scrollRatioRounded * 27).dp)).toSp(),
                                        fontWeight = FontWeight.Normal,
                                        color = ColorManager.GodrejBlack,
                                    )
                                }
                            },
                            loading = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .shimmerModifier()
                                        .background(color = ColorManager.ShimmerBackground)
                                )
                            },
                            modifier = Modifier
                                .size((60.dp * scrollRatio) + 60.dp)
                                .graphicsLayer {
                                    translationX =
                                        (((width / 2) - 80.dp.toPx()) * scrollRatio) + 20.dp.toPx()
                                    translationY = ((26.dp * scrollRatio) + paddingTop).toPx()
                                }
                                .clip(CircleShape)
                                .border(1.dp, ColorManager.White, CircleShape),
                        )
                        Text(
                            text = name,
                            style = TextStyle(
                                fontFamily = StyleManager.H2.fontFamily,
                                fontWeight = if (scrollRatio < 0.5f)
                                    StyleManager.PageTitle.fontWeight
                                else
                                    StyleManager.H2.fontWeight,
                                fontSize = scaleSize(
                                    bigSize = StyleManager.H2.fontSize,
                                    smallSize = StyleManager.PageTitle.fontSize,
                                    ratio = scrollRatio,
                                ),
                                lineHeight = scaleSize(
                                    bigSize = StyleManager.H2.lineHeight,
                                    smallSize = StyleManager.PageTitle.lineHeight,
                                    ratio = scrollRatio,
                                ),
                            ),
                            color = ColorManager.White,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .onGloballyPositioned { emailWidth = it.size.width.toFloat() }
                                .graphicsLayer {
                                    translationX =
                                        ((-((width / 2) - (emailWidth / 2)) + 96.dp.toPx()) * (1 - scrollRatio))
                                    translationY =
                                        ((168.dp * scrollRatio) + paddingTop + 2.dp).toPx()
                                },
                        )
                        Text(
                            text = email,
                            style = TextStyle(
                                fontFamily = StyleManager.Titles.fontFamily,
                                fontWeight = if (scrollRatio < 0.5f)
                                    StyleManager.Button.fontWeight
                                else
                                    StyleManager.Titles.fontWeight,
                                fontSize = scaleSize(
                                    bigSize = StyleManager.Titles.fontSize,
                                    smallSize = StyleManager.Button.fontSize,
                                    ratio = scrollRatio,
                                ),
                                lineHeight = scaleSize(
                                    bigSize = StyleManager.Titles.lineHeight,
                                    smallSize = StyleManager.Button.lineHeight,
                                    ratio = scrollRatio,
                                ),
                            ),
                            color = ColorManager.White,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .onGloballyPositioned { nameWidth = it.size.width.toFloat() }
                                .graphicsLayer {
                                    translationX =
                                        (-((width / 2) - (nameWidth / 2)) + 96.dp.toPx()) * (1 - scrollRatio)
                                    translationY =
                                        ((182.dp * scrollRatio) + paddingTop + 25.dp).toPx()
                                }
                        )
                        Text(
                            text = phone,
                            style = TextStyle(
                                fontFamily = StyleManager.Titles.fontFamily,
                                fontWeight = if (scrollRatio < 0.5f)
                                    StyleManager.Button.fontWeight
                                else
                                    StyleManager.Titles.fontWeight,
                                fontSize = scaleSize(
                                    bigSize = StyleManager.Titles.fontSize,
                                    smallSize = StyleManager.Button.fontSize,
                                    ratio = scrollRatio,
                                ),
                                lineHeight = scaleSize(
                                    bigSize = StyleManager.Titles.lineHeight,
                                    smallSize = StyleManager.Button.lineHeight,
                                    ratio = scrollRatio,
                                ),
                            ),
                            color = ColorManager.White,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .onGloballyPositioned { numberWidth = it.size.width.toFloat() }
                                .graphicsLayer {
                                    translationX =
                                        (-((width / 2) - (numberWidth / 2)) + 96.dp.toPx()) * (1 - scrollRatio)
                                    translationY =
                                        ((184.dp * scrollRatio) + paddingTop + 43.dp).toPx()
                                }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                translationX = 0.dp.toPx()
                                translationY = ((153.dp * scrollRatio) + paddingTop + 112.dp).toPx()
                            }
                            .alpha(scrollRatio),
                    ) {
                        Stats(
                            stats = listOf(
                                properties to stringResource(id = StringManager.properties),
                                locks to stringResource(StringManager.locks).uppercase(),
                                gateways to stringResource(StringManager.gateways),
                            ), isProfileLoading = isProfileDataLoading
                        )
                    }
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = bottomBarHeight.toDp())
                    .onGloballyPositioned { viewPortHeight = it.size.height.toFloat() }
                    .padding(top = 124.dp + (statusBarHeight ?: 0.dp))
                    .drawBehind {
                        var y = 0
                        if (listState.firstVisibleItemIndex == 0) {
                            y = listState.layoutInfo.visibleItemsInfo
                                .first()
                                .let {
                                    it.size + it.offset
                                }
                        }
                        drawRoundRect(
                            color = ColorManager.White,
                            topLeft = Offset(0f, y.toFloat()),
                            cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                        )
                        drawRect(
                            color = ColorManager.White,
                            topLeft = Offset(0f, y + 18.dp.toPx()),
                        )
                    },
            ) {
                item {
                    Spacer(modifier = Modifier.height(265.dp))
                }
                stickyHeader {
                    Spacer(modifier = Modifier.height(24.dp))
                }
                items(profileMenu.size) {
                    val profileMenuItem = profileMenu[it]
                    val icon: Int
                    val title: String

                    var titleColor = ColorManager.GodrejBlack
                    var iconBackground = ColorManager.BlueLight
                    when (profileMenuItem) {
                        ProfileMenuItem.UpdateProfile -> {
                            icon = ImageManager.ic_update_profile
                            title = stringResource(StringManager.update_profile)
                        }

                        ProfileMenuItem.ManageProperties -> {
                            icon = ImageManager.ic_manage_properties
                            title = stringResource(StringManager.manage_properties)
                        }

                        ProfileMenuItem.AddNewDevices -> {
                            icon = ImageManager.ic_add_new_device
                            title = stringResource(StringManager.add_new_devices)
                        }

                        ProfileMenuItem.VoiceAssistants -> {
                            icon = ImageManager.ic_voice_assistant
                            title = stringResource(if (ConstantsManager.IS_GOOGLE_HOME_ENABLED) StringManager.voice_assistants else StringManager.voice_assistant)
                        }

                        ProfileMenuItem.SystemIntegrators -> {
                            icon = ImageManager.ic_system_integrators
                            title = stringResource(StringManager.system_integrators)
                        }

                        ProfileMenuItem.Support -> {
                            icon = ImageManager.ic_support
                            title = stringResource(StringManager.support)
                        }

                        ProfileMenuItem.FAQs -> {
                            icon = ImageManager.ic_faq
                            title = stringResource(StringManager.faqs)
                        }

                        ProfileMenuItem.TermsAndPolicies -> {
                            icon = ImageManager.ic_terms_policies
                            title = stringResource(StringManager.terms_policies)
                        }

                        ProfileMenuItem.DeleteAccount -> {
                            icon = ImageManager.ic_delete
                            title = stringResource(StringManager.delete_account)
                            titleColor = ColorManager.Red
                            iconBackground = ColorManager.RedLight
                        }

                        ProfileMenuItem.SignOut -> {
                            icon = 0
                            title = stringResource(StringManager.sign_out)
                        }
                    }
                    if (profileMenuItem !is ProfileMenuItem.SignOut) {
                        MenuItem(
                            title = title,
                            titleColor = titleColor,
                            icon = icon,
                            iconBackground = iconBackground,
                            onArrowIconLongPress = {
                                onLongClick(profileMenuItem)
                            },
                        ) {
                            onClick(profileMenuItem)
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(),
                                ) {
                                    onClick(profileMenuItem)
                                }
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = title,
                                style = StyleManager.TextButton,
                                color = ColorManager.Red,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                item {
                    /**
                     * Minimised Top height = 132
                     * Expanded Top Height = 391
                     * bottom UI height = 571
                     *
                     *
                     * total max Height = 962
                     * min Height = 703
                     */
                    val spaceLeftForUI = ScreenUtils.spaceLeftForUI() - 50.dp

                    if (spaceLeftForUI < 703.dp && false) { // WIP - Shankar
                        Spacer(modifier = Modifier.height(743.dp - spaceLeftForUI))
                    } else {
                        Spacer(
                            modifier = Modifier.height(
                                (viewPortHeight.toInt()
                                    .toDp() - (148.dp + (72.dp.coerceAtLeast(32.dp + StyleManager.Titles.lineHeight.toDp()) * profileMenu.size)) + 32.dp + StyleManager.Titles.lineHeight.toDp()).coerceAtLeast(
                                    0.dp
                                )
                            ),
                        )
                    }

                }
            }

            @Composable
            fun AddNewCameraBottomSheet() {
                val focusManager = LocalFocusManager.current
                Column(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .padding(top = 24.dp, bottom = 20.dp)
                        .fillMaxWidth()
                ) {
                    Text(
                        text = "Add a new camera",
                        style = StyleManager.PageTitle,
                        color = ColorManager.GodrejBlack,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Add camera id and name",
                        style = StyleManager.Caption,
                        color = ColorManager.GreyStrong,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    TextFieldComponent.AppTextField(
                        value = cameraId,
                        onValueChange = { onUpdateCameraId(it) },
                        label = "Camera ID",
                        allowedInput = TextFieldComponent.AllowedInput.Number(allowSpace = false),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                            capitalization = KeyboardCapitalization.Words,
                        ),
                        keyboardActions = KeyboardActions(onDone = {
                            focusManager.clearFocus()
                        }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    TextFieldComponent.AppTextField(
                        value = cameraName,
                        onValueChange = { onUpdateCameraName(it) },
                        label = "Camera Name",
                        allowedInput = TextFieldComponent.AllowedInput.AlphaNumeric(allowSpace = true),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Done,
                            capitalization = KeyboardCapitalization.Words,
                        ),
                        keyboardActions = KeyboardActions(onDone = {
                            focusManager.clearFocus()
                        }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    ButtonComponent.DefaultButton(
                        enabled = cameraName.trim().isNotEmpty() && cameraId.trim().isNotEmpty(),
                        text = stringResource(id = StringManager.update),
                    ) {
                        focusManager.clearFocus()
                        onSaveCamera(cameraId, cameraName)
                    }
                }
            }

            @Composable
            fun BottomSheetContent() {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .padding(top = 24.dp, bottom = 20.dp)
                        .fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(StringManager.add_a_new_device),
                        style = StyleManager.PageTitle,
                        color = ColorManager.GodrejBlack,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(StringManager._add_new_device_info),
                        style = StyleManager.Caption,
                        color = ColorManager.GreyStrong,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    AppOutlinedButton(
                        text = "Camera",
                        enabled = true,
                    ) {
                        onAddNewCamera.invoke()
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    AppOutlinedButton(
                        text = stringResource(id = StringManager.lock),
                        enabled = ownedLocks == 0,
                    ) {
                        onAddNewLock.invoke()
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    AppOutlinedButton(
                        text = stringResource(id = StringManager.gateway),
                        enabled = ownedGateways == 0,
                    ) {
                        onAddNewGateway.invoke()
                    }
                }
            }
            ///
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) { // select between official and custom bottom sheet
                BottomSheetComponent.BasicBottomSheet(
                    visible = showAddNewCamera,
                    onDismissRequest = {
                        onHideNewCamera.invoke()
                    },
                    containerColor = Color.White,
                    shape = RoundedCornerShape(
                        topStart = 10.dp,
                        topEnd = 10.dp,
                    )
                ) {
                    AddNewCameraBottomSheet()
                }
            } else {
                CoreBottomSheet(
                    visible = showAddNewDeviceBottomSheet,
                    horizontalPadding = false,
                    verticalPadding = false,
                    onClose = { onHideNewCamera.invoke() },
                ) {
                    AddNewCameraBottomSheet()
                }
            }
            ///

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) { // select between official and custom bottom sheet
                BottomSheetComponent.BasicBottomSheet(
                    visible = showAddNewDeviceBottomSheet,
                    onDismissRequest = {
                        onUpdateNewDeviceBottomSheet.invoke(false)
                    },
                    containerColor = Color.White,
                    shape = RoundedCornerShape(
                        topStart = 10.dp,
                        topEnd = 10.dp,
                    )
                ) {
                    BottomSheetContent()
                }
            } else {
                CoreBottomSheet(
                    visible = showAddNewDeviceBottomSheet,
                    horizontalPadding = false,
                    verticalPadding = false,
                    onClose = { onUpdateNewDeviceBottomSheet.invoke(false) },
                ) {
                    BottomSheetContent()
                }
            }


            DialogComponent.AppAlertDialog(
                title = stringResource(id = StringManager.sign_out),
                message = stringResource(StringManager._sign_out_info),
                isVisible = showLogout,
                secondaryCtaText = stringResource(id = StringManager.cancel),
                primaryCtaText = stringResource(id = StringManager.sign_out),
                primaryCtaBgColor = ColorManager.Red,
                primaryCtaLoading = logoutLoading,
                onPrimaryCtaClick = {
                    onLogout.invoke()
                },
                onSecondaryCtaClick = {
                    onShowLogout(false)
                },
                onDismissRequest = {
                    onShowLogout(false)
                }
            )

            LaunchedEffect(key1 = deleteAccountLoading) {
                if (!deleteAccountLoading) {
                    onShowDeleteAccount(false)
                }
            }

            DialogComponent.AppAlertDialog(
                title = stringResource(id = StringManager.delete_account),
                message = stringResource(StringManager._delete_account_info),
                isVisible = showDeleteAccount,
                secondaryCtaText = stringResource(id = StringManager.cancel),
                primaryCtaText = stringResource(id = StringManager.delete),
                primaryCtaBgColor = ColorManager.Red,
                primaryCtaLoading = deleteAccountLoading,
                onPrimaryCtaClick = {
                    onDeleteAccount.invoke()
                },
                onSecondaryCtaClick = {
                    onShowDeleteAccount(false)
                },
                onDismissRequest = {
                    onShowDeleteAccount(false)
                }
            )
        }


    }

    @Composable
    fun Stats(stats: List<Pair<Int, String>>, isProfileLoading: Boolean) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 20.dp)
                .background(ColorManager.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(stats.size) {
                val stat = stats[it]
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(1f),
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (isProfileLoading) {
                        ShimmerItem(
                            modifier = Modifier
                                .size(25.dp)
                                .align(alignment = Alignment.CenterHorizontally),
                            cornerRadius = 0.dp,
                            color = ColorManager.Shimmer
                        )
                    } else {
                        Text(
                            text = stat.first.toString(),
                            style = StyleManager.H2,
                            fontSize = StyleManager.H2.fontSize.value.dp.toSp(),
                            color = ColorManager.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stat.second,
                        style = StyleManager.Link,
                        fontSize = StyleManager.Link.fontSize.value.dp.toSp(),
                        color = ColorManager.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (it != stats.size - 1) {
                    Spacer(
                        modifier = Modifier
                            .height(46.dp)
                            .width(1.dp)
                            .background(ColorManager.White)
                    )
                }
            }
        }
    }

    @Composable
    private fun scaleSize(bigSize: TextUnit, smallSize: TextUnit, ratio: Float): TextUnit {
        return (((bigSize.value - smallSize.value) * ratio) + smallSize.value).dp.toSp()
    }


}
