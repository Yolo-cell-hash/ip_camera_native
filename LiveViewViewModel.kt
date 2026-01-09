package godrej.locks.retail.feature.liveview

import android.content.Context
import android.util.Base64
import android.util.Log
import android.view.View
import android.widget.Toast
import com.amazonaws.auth.AWSCredentials
import com.amazonaws.kinesisvideo.internal.service.exception.ResourceNotFoundException
import com.amazonaws.mobile.auth.core.internal.util.ThreadUtils
import com.amazonaws.regions.Region
import com.amazonaws.services.kinesisvideo.AWSKinesisVideoClient
import com.amazonaws.services.kinesisvideo.model.ChannelRole
import com.amazonaws.services.kinesisvideo.model.CreateSignalingChannelRequest
import com.amazonaws.services.kinesisvideo.model.DescribeSignalingChannelRequest
import com.amazonaws.services.kinesisvideo.model.GetSignalingChannelEndpointRequest
import com.amazonaws.services.kinesisvideo.model.ResourceEndpointListItem
import com.amazonaws.services.kinesisvideo.model.SingleMasterChannelEndpointConfiguration
import com.amazonaws.services.kinesisvideosignaling.AWSKinesisVideoSignalingClient
import com.amazonaws.services.kinesisvideosignaling.model.GetIceServerConfigRequest
import com.amazonaws.services.kinesisvideosignaling.model.IceServer
import com.eseeiot.basemodule.device.base.MonitorCamera
import com.eseeiot.basemodule.device.base.MonitorDevice
import com.eseeiot.basemodule.device.ptz.PTZ
import com.eseeiot.basemodule.player.DevicePlayer
import com.eseeiot.basemodule.player.RenderPipe
import com.eseeiot.core.view.JAGLSurfaceView
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import godrej.locks.retail.feature.listfingerprints.ListFingerprintsUiState
import godrej.locks.retail.helper.base.BaseViewModel
import godrej.locks.retail.webrtc.AwsV4Signer
import godrej.locks.retail.webrtc.KinesisVideoPeerConnection
import godrej.locks.retail.webrtc.KinesisVideoSdpObserver
import godrej.locks.retail.webrtc.signaling.SignalingListener
import godrej.locks.retail.webrtc.signaling.model.Event
import godrej.locks.retail.webrtc.signaling.model.Message
import godrej.locks.retail.webrtc.signaling.tyrus.SignalingServiceWebSocketClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RTCStatsCollectorCallback
import org.webrtc.RendererCommon
import org.webrtc.SessionDescription
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack
import java.net.URI
import java.util.LinkedList
import java.util.Queue
import java.util.UUID
import java.util.concurrent.Executors
import javax.inject.Inject

@HiltViewModel
class LiveViewViewModel @Inject constructor(@ApplicationContext val context: Context) : BaseViewModel<LiveViewNavigator>() {
    private val AWS_ACCESS_KEY = "AKIAXPVWEUK3M56OZAXO"
    private val AWS_SECRET_KEY = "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"
    private val TAG = "KinesisVideoViewer"
    private val mEndpointList = java.util.ArrayList<ResourceEndpointListItem>()
    private val mIceServerList = java.util.ArrayList<IceServer>()
    private var mChannelArn: String? = null
    private var localPeer: PeerConnection? = null
    private var recipientClientId: String? = null

    private lateinit var peerConnectionFactory: PeerConnectionFactory
    private var mWssEndpoint: String? = null
    private var rootEglBase: EglBase = EglBase.create()
    private val peerIceServers = java.util.ArrayList<PeerConnection.IceServer>()
    private lateinit var mCreds: AWSCredentials
    private lateinit var mClientId: String
    private var mChannelName: String = "godrejdemolive"
//    var remoteView: SurfaceViewRenderer? = null
    var mDisplayView: JAGLSurfaceView? = null
    var mTempView: View? = null
    var mLoadingView: DemoCustomLoading? = null
    var ptzSensorView: PTZSensor? = null
    var mDevice: MonitorDevice? = null
    var mCamera: MonitorCamera? = null
    var mPlayer: DevicePlayer? = null
    var mRenderPipe: RenderPipe? = null
    var mChannel = 0
    var mPTZ: PTZ? = null
    var isRemoteViewAlreadyAdded = false
    /*    private lateinit var adm: JavaAudioDeviceModule*/
    private val peerConnectionFoundMap = HashMap<String, PeerConnection>()
    private val pendingIceCandidatesMap = HashMap<String, Queue<IceCandidate>>()
    private var mRegion = "ap-south-1"
    private var sdpOfferForLog = ""
    private var sdpAnswerForLog = ""
    @Volatile
    private var client: SignalingServiceWebSocketClient? = null
    private var remoteVideoTrack: VideoTrack? = null
    private val _liveViewUiState = MutableStateFlow(LiveViewUiState())
    val liveViewUiState = _liveViewUiState.asStateFlow()

    private var visibilityJob: Job? = null
    private val viewModelScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _isLayerVisible = MutableStateFlow(false)
    val isLayerVisible: StateFlow<Boolean> = _isLayerVisible

    init {
        /*mClientId = UUID.randomUUID().toString()
        updateSignalingChannelInfo()*/
        changeLayerVisibilityWithTimeout()
    }

    private fun updateSignalingChannelInfo() {
        val region = mRegion
        val channelName = mChannelName
        val role = ChannelRole.VIEWER
        mEndpointList.clear()
        mIceServerList.clear()
        mChannelArn = null
        localPeer = null
        Log.d("SHISHIT","updateSignalingChannelInfo  called")
        CoroutineScope(IO).launch {
            getChannelARN(region = region, channelName = channelName, role = role)
        }
    }

    private fun getChannelARN(
        region: String,
        channelName: String,
        role: ChannelRole,
    ) {
        var awsKinesisVideoClient: AWSKinesisVideoClient? = null
        Log.d("SHISHIT","getChannelARN() method called")
        try {
            awsKinesisVideoClient = getAwsKinesisVideoClient(region)
        } catch (e: Exception) {
            Log.d("SHISHIT","Ex1")
            e.printStackTrace()
        }

        try {
            val describeSignalingChannelResult =
                awsKinesisVideoClient!!.describeSignalingChannel(
                    DescribeSignalingChannelRequest()
                        .withChannelName(channelName)
                )

            Log.i(
                "TestingLog",
                "Channel ARN is " + describeSignalingChannelResult.channelInfo
                    .channelARN
            )
            mChannelArn =
                describeSignalingChannelResult.channelInfo.channelARN
        } catch (e: ResourceNotFoundException) {
            e.printStackTrace()
            Log.d("SHISHIT","Ex2")
            if (role == ChannelRole.MASTER) {
                try {
                    val createSignalingChannelResult =
                        awsKinesisVideoClient!!.createSignalingChannel(
                            CreateSignalingChannelRequest()
                                .withChannelName(channelName)
                        )

                    mChannelArn = createSignalingChannelResult.channelARN
                } catch (ex: Exception) {
                    ex.printStackTrace()
                }

            } else {

            }
        } catch (ex: Exception) {
            Log.d("SHISHIT","Ex3")
            ex.printStackTrace()
//                emitter.onError(Exception("Describe Signaling Channel failed with Exception " + ex.localizedMessage))
//                shishirRXIssue
        }

        try {
            val getSignalingChannelEndpointResult =
                awsKinesisVideoClient?.getSignalingChannelEndpoint(
                    GetSignalingChannelEndpointRequest()
                        .withChannelARN(mChannelArn)
                        .withSingleMasterChannelEndpointConfiguration(
                            SingleMasterChannelEndpointConfiguration()
                                .withProtocols("WSS", "HTTPS")
                                .withRole(role)
                        )
                )

            Log.i("TestLog", "Endpoints " + getSignalingChannelEndpointResult.toString())
            if (getSignalingChannelEndpointResult != null) {
                mEndpointList.addAll(getSignalingChannelEndpointResult.resourceEndpointList)
            }
        } catch (e: Exception) {
//                emitter.onError(Exception("Get Signaling Endpoint failed with Exception " + e.localizedMessage))
//                shishirRXIssue
            Log.d("SHISHIT","Ex4")
            e.printStackTrace()
        }

        var dataEndpoint: String? = null
        for (endpoint in mEndpointList) {
            if (endpoint.protocol.equals("HTTPS")) {
                dataEndpoint = endpoint.resourceEndpoint
            }
        }

        try {
            val awsKinesisVideoSignalingClient =
                getAwsKinesisVideoSignalingClient(region, dataEndpoint)
            val getIceServerConfigResult = awsKinesisVideoSignalingClient.getIceServerConfig(
                GetIceServerConfigRequest().withChannelARN(mChannelArn).withClientId(
                    role.name
                )
            )
            mIceServerList.addAll(getIceServerConfigResult.getIceServerList())
        } catch (e: Exception) {
//                emitter.onError(Exception("Get Ice Server Config failed with Exception " + e.localizedMessage))
//                shishirRXIssue
            Log.d("SHISHIT","Ex5")
            e.printStackTrace()
        }
        try {
            if (mChannelArn != null) {
                setExtras()
                Log.d("TestLog", "Got the Channel ARN")
            }
        } catch (e: Exception) {
            Log.d("SHISHIT","Ex6")
            e.printStackTrace()
//                emitter.onError(Exception("Got Error in setExtra " + e.localizedMessage))
        }
    }

    private fun getAwsKinesisVideoSignalingClient(
        region: String,
        endpoint: String?,
    ): AWSKinesisVideoSignalingClient {
        val client = AWSKinesisVideoSignalingClient(object : AWSCredentials {

            override fun getAWSAccessKeyId(): String {
                return AWS_ACCESS_KEY
            }

            override fun getAWSSecretKey(): String {
                return AWS_SECRET_KEY
            }
        })
        client.setRegion(Region.getRegion(region))
        client.signerRegionOverride = region
        client.setServiceNameIntern("kinesisvideo")
        client.endpoint = endpoint!!
        return client
    }

    private fun getAwsKinesisVideoClient(region: String): AWSKinesisVideoClient {
        val awsKinesisVideoClient = AWSKinesisVideoClient(object : AWSCredentials {


            override fun getAWSAccessKeyId(): String {
                return AWS_ACCESS_KEY
            }

            override fun getAWSSecretKey(): String {
                return AWS_SECRET_KEY
            }

        })
        awsKinesisVideoClient.setRegion(Region.getRegion(region))
        awsKinesisVideoClient.signerRegionOverride = region
        awsKinesisVideoClient.setServiceNameIntern("kinesisvideo")
        return awsKinesisVideoClient
    }

    private fun setExtras() {
        var mUrisList: java.util.ArrayList<List<String>>? = null
        var mUserNames: ArrayList<String>? = null
        var mPasswords: ArrayList<String>? = null
        if (mIceServerList.size > 0) {
            mUserNames = ArrayList(mIceServerList.size)
            mPasswords = ArrayList(mIceServerList.size)
            val ttls = ArrayList<Int>(mIceServerList.size)
            mUrisList = java.util.ArrayList()
            for (iceServer in mIceServerList) {
                mUserNames.add(iceServer.username)
                mPasswords.add(iceServer.password)
                ttls.add(iceServer.ttl)
                mUrisList.add(iceServer.uris)
            }
        }

        for (endpoint in mEndpointList) {
            if (endpoint.protocol == "WSS") {
                mWssEndpoint = endpoint.resourceEndpoint
            }
        }


        /* rootEglBase = EglBase.create()*/

        val stun = PeerConnection
            .IceServer
            .builder(String.format("stun:stun.kinesisvideo.%s.amazonaws.com:443", mRegion))
            .createIceServer()

        peerIceServers.add(stun)

        if (mUrisList != null) {
            for (i in mUrisList.indices) {
                val turnServer = mUrisList[i].toString()
                if (turnServer != null) {
                    val iceServer = PeerConnection.IceServer.builder(
                        turnServer!!.replace("[", "").replace(
                            "]",
                            ""
                        )
                    )
                        .setUsername(mUserNames?.get(i))
                        .setPassword(mPasswords?.get(i))
                        .createIceServer()
                    Log.d("TestLog", "IceServer details (TURN) = $iceServer")
                    peerIceServers.add(iceServer)
                }
            }
        }


        PeerConnectionFactory.initialize(
            PeerConnectionFactory
                .InitializationOptions
                .builder(context!!)
                .createInitializationOptions()
        )
        /*adm = JavaAudioDeviceModule.builder(applicationContext)
            .setUseHardwareAcousticEchoCanceler(true)
            .setUseHardwareNoiseSuppressor(true)
            .setSamplesReadyCallback(inputSamplesInterceptor)
            .createAudioDeviceModule()*/

        peerConnectionFactory = PeerConnectionFactory.builder()
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(rootEglBase.eglBaseContext))
            .setVideoEncoderFactory(
                DefaultVideoEncoderFactory(
                    rootEglBase.eglBaseContext,
                    true,
                    true
                )
            )
            .createPeerConnectionFactory()

        /*adm.release()*/

        /*ThreadUtils.runOnUiThread {
            try {
                remoteView!!.init(rootEglBase.eglBaseContext, object : RendererCommon.RendererEvents{
                    override fun onFirstFrameRendered() {
                        Log.d(TAG,"onFirstFrameRendered()")
                    }

                    override fun onFrameResolutionChanged(p0: Int, p1: Int, p2: Int) {
                        Log.d(TAG, "onFrameResolutionChanged()")
                    }
                })
            }catch (e: Exception){
                e.printStackTrace()
            }
        }*/

        /*val audioSource = peerConnectionFactory.createAudioSource(MediaConstraints())
        localAudioTrack = peerConnectionFactory.createAudioTrack("KvsAudioTrack", audioSource)
        localAudioTrack?.setEnabled(false)*/
        initWsConnection()
    }


    private fun initWsConnection() {
        val viewerEndpoint = "$mWssEndpoint?X-Amz-ChannelARN=$mChannelArn&X-Amz-ClientId=$mClientId"
        val signedUri: URI
        mCreds = object : AWSCredentials {

            override fun getAWSAccessKeyId(): String {
                return AWS_ACCESS_KEY
            }

            override fun getAWSSecretKey(): String {
                return AWS_SECRET_KEY
            }
        }

        signedUri = getSignedUri(viewerEndpoint)

        val wsHost = signedUri.toString()

        val signalingListener = object : SignalingListener() {

            override fun onSdpOffer(offerEvent: Event) {
                Log.d(TAG, "Received SDP Offer: Setting Remote Description ")

                val sdp = Event.parseOfferEvent(offerEvent)

                localPeer!!.setRemoteDescription(
                    KinesisVideoSdpObserver(),
                    SessionDescription(SessionDescription.Type.OFFER, sdp)
                )

                recipientClientId = offerEvent.getSenderClientId()

                Log.d(TAG, "Received SDP offer for client ID: " +  recipientClientId + ".Creating answer")
//                createSdpAnswer() this method is used when local is set to be master
            }

            override fun onSdpAnswer(answerEvent: Event) {

                Log.d(TAG, "SDP answer received from signaling")

                val sdp = Event.parseSdpEvent(answerEvent)

                val sdpAnswer = SessionDescription(SessionDescription.Type.ANSWER, sdp)
                sdpAnswerForLog = sdp

                localPeer!!.setRemoteDescription(KinesisVideoSdpObserver(), sdpAnswer)
                Log.d(TAG, "Answer Client ID: " + answerEvent.getSenderClientId())
                peerConnectionFoundMap.put(answerEvent.getSenderClientId(), localPeer!!)
                handlePendingIceCandidates(answerEvent.getSenderClientId())
            }

            override fun onIceCandidate(message: Event) {

                Log.d(TAG, "Received IceCandidate from remote ")

                val iceCandidate = Event.parseIceCandidate(message)

                if (iceCandidate != null) {
                    // Remote sent us ICE candidates, add to local peer connection
//                    val addIce = localPeer!!.addIceCandidate(iceCandidate!!)

//                    Log.d(
//                        TAG,
//                        "Added ice candidate " + iceCandidate + " " + if (addIce) "Successfully" else "Failed"
//                    )

                    /////
//                    if (!peerConnectionFound) {
//                        Log.d(
//                            TAG,
//                            "Answer not received yet. Ice candidate added to pending queue"
//                        )
//                        // Add ICE candidate to a queue
//                        pendingIceCandidatesQueue.add(iceCandidate)
//                    } else {
//                        // Remote sent us ICE candidates, add to local peer connection
//                        val addIce = localPeer!!.addIceCandidate(iceCandidate)
//                        Log.d(
//                            TAG,
//                            "Added ice candidate " + iceCandidate + " " + if (addIce) "Successfully" else "Failed"
//                        )
//                    }
                    checkAndAddIceCandidate(message, iceCandidate)
                } else {
                    Log.e(TAG, "Invalid Ice candidate")
                }
            }

            override fun onError(errorMessage: Event) {

                Log.e(TAG, "Received error message$errorMessage")

            }

            override fun onException(e: Exception) {
                Log.e(TAG, "Signaling client returned exception " + e.message)
            }
        }


        if (wsHost != null) {
            try {
                client = SignalingServiceWebSocketClient(
                    Executors.newFixedThreadPool(10),
                    wsHost,
                    signalingListener
                )

                Log.d(
                    TAG,
                    "Client connection " + if (client?.isOpen() ?: false) "Successful" else "Failed"
                )
            } catch (e: Exception) {

            }

            if (isValidClient()) {

                Log.d(TAG, "Client connected to Signaling service " + client?.isOpen())

                Log.d(
                    TAG,
                    "Signaling service is connected: " + "Sending offer as viewer to remote peer"
                ) // Viewer

                createSdpOffer()
            } else {
                Log.e(TAG, "Error in connecting to signaling service")
//                runOnUiThread(object : Runnable {
//                    override fun run() {
//                        object :
//                            AlertDialog.Builder(requireContext()) {}.setTitle("Error During Connection")
//                            .setMessage("Error in connecting to signaling service. Please restart the camera and try again")
//                            .setPositiveButton("OK", object : DialogInterface.OnClickListener {
//                                override fun onClick(p0: DialogInterface?, p1: Int) {
//                                    activity?.finish()
//                                }
//                            }).show()
//                    }
//                })
            }
        }
    }

    private fun isValidClient(): Boolean {
        return client?.isOpen() ?: false
    }

    private fun handlePendingIceCandidates(clientId: String) {
        // Add any pending ICE candidates from the queue for the client ID
        Log.d(
            TAG,
            "Pending ice candidates found? " + pendingIceCandidatesMap[clientId]
        )
        val pendingIceCandidatesQueueByClientId =
            pendingIceCandidatesMap[clientId]
        while (pendingIceCandidatesQueueByClientId != null && !pendingIceCandidatesQueueByClientId.isEmpty()) {
            val iceCandidate = pendingIceCandidatesQueueByClientId.peek()
            val peer = peerConnectionFoundMap[clientId]
            val addIce = peer!!.addIceCandidate(iceCandidate)
            Log.d(
                TAG,
                "Added ice candidate after SDP exchange " + iceCandidate + " " + if (addIce) "Successfully" else "Failed"
            )
            pendingIceCandidatesQueueByClientId.remove()
        }
        // After sending pending ICE candidates, the client ID's peer connection need not be tracked
        pendingIceCandidatesMap.remove(clientId)
    }

    private fun checkAndAddIceCandidate(message: Event, iceCandidate: IceCandidate) {
        // if answer/offer is not received, it means peer connection is not found. Hold the received ICE candidates in the map.
        if (!peerConnectionFoundMap.containsKey(message.getSenderClientId())) {
            Log.d(
                TAG,
                "SDP exchange is not complete. Ice candidate $iceCandidate + added to pending queue"
            )

            // If the entry for the client ID already exists (in case of subsequent ICE candidates), update the queue
            if (pendingIceCandidatesMap.containsKey(message.getSenderClientId())) {
                val pendingIceCandidatesQueueByClientId =
                    pendingIceCandidatesMap[message.getSenderClientId()]
                pendingIceCandidatesQueueByClientId!!.add(iceCandidate)
                pendingIceCandidatesMap[message.getSenderClientId()] =
                    pendingIceCandidatesQueueByClientId
            } else {
                val pendingIceCandidatesQueueByClientId: Queue<IceCandidate> = LinkedList()
                pendingIceCandidatesQueueByClientId.add(iceCandidate)
                pendingIceCandidatesMap[message.getSenderClientId()] =
                    pendingIceCandidatesQueueByClientId
            }
        } else {
            Log.d(TAG, "Peer connection found already")
            // Remote sent us ICE candidates, add to local peer connection
            val peer = peerConnectionFoundMap[message.getSenderClientId()]
            val addIce = peer!!.addIceCandidate(iceCandidate)
            Log.d(
                TAG,
                "Added ice candidate " + iceCandidate + " " + if (addIce) "Successfully" else "Failed"
            )
        }
    }

    private fun getSignedUri(viewerEndpoint: String): URI {
        val signedUri: URI

        signedUri = AwsV4Signer.sign(
            URI.create(viewerEndpoint)!!,
            mCreds.awsAccessKeyId!!,
            mCreds.awsSecretKey,
            URI.create(mWssEndpoint),
            mRegion
        )
        return signedUri
    }

    private fun createSdpOffer() {

        val sdpMediaConstraints = MediaConstraints()

        sdpMediaConstraints.mandatory.add(
            MediaConstraints.KeyValuePair(
                "OfferToReceiveVideo",
                "true"
            )
        )
        sdpMediaConstraints.mandatory.add(
            MediaConstraints.KeyValuePair(
                "OfferToReceiveAudio",
                "true"
            )
        )
        if (localPeer == null) {
            createLocalPeerConnection()
        }
        localPeer!!.createOffer(object : KinesisVideoSdpObserver() {

            override fun onCreateSuccess(sessionDescription: SessionDescription?) {
                super.onCreateSuccess(sessionDescription)

                localPeer!!.setLocalDescription(KinesisVideoSdpObserver(), sessionDescription)

                val sdpOfferMessage = Message.createOfferMessage(sessionDescription!!, mClientId!!)

                if (isValidClient()) {
                    client?.sendSdpOffer(sdpOfferMessage)
                    sdpOfferForLog = sessionDescription.description
                } else {
//                    notifySignalingConnectionFailed()
//                    activity?.finish()
                }
            }
        }, sdpMediaConstraints)
    }

    private fun createLocalPeerConnection() {

        val rtcConfig = PeerConnection.RTCConfiguration(peerIceServers)

        rtcConfig.bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
        rtcConfig.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        rtcConfig.continualGatheringPolicy =
            PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        rtcConfig.keyType = PeerConnection.KeyType.ECDSA
        rtcConfig.rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE
        rtcConfig.tcpCandidatePolicy = PeerConnection.TcpCandidatePolicy.ENABLED
        rtcConfig.disableIPv6OnWifi = false

        localPeer = peerConnectionFactory.createPeerConnection(
            rtcConfig,
            object : KinesisVideoPeerConnection() {

                override fun onConnectionChange(newState: PeerConnection.PeerConnectionState?) {
                    super.onConnectionChange(newState)
                    Log.d("PEERCONNECTION_LOG",newState?.name?:"")
                    if (newState == PeerConnection.PeerConnectionState.DISCONNECTED){
                        Log.d("PEERCONNECTION_LOG","DISCONNECTED")
                    }else if (newState == PeerConnection.PeerConnectionState.CONNECTED){
                        Log.d("PEERCONNECTION_LOG","CONNECTED")
                    }
                }

                override fun onIceCandidate(iceCandidate: IceCandidate?) {
                    super.onIceCandidate(iceCandidate)

                    val message = createIceCandidateMessage(iceCandidate!!)
                    Log.d(TAG, "Sending IceCandidate to remote peer $iceCandidate")
                    client?.sendIceCandidate(message)  /* Send to Peer */
                }

                override fun onAddStream(mediaStream: MediaStream?) {
                    super.onAddStream(mediaStream)
                    Log.d(TAG, "Adding remote video stream (and audio) to the view")
                    addRemoteStreamToVideoView(mediaStream!!)
                    /*if (isUserSelectedTwoWayOn){
                        sendAudio()
                    }
                    if (!isUserSelectedMute){
                        unMuteAudio()
                    }*/

                }

                override fun onDataChannel(dataChannel: DataChannel?) {
                    super.onDataChannel(dataChannel)

                    dataChannel?.registerObserver(object : DataChannel.Observer {
                        override fun onBufferedAmountChange(l: Long) {
                            // no op on receiver side
                        }

                        override fun onStateChange() {
                            Log.d(
                                TAG,
                                "Remote Data Channel onStateChange: state: " + dataChannel?.state().toString()
                            )
                        }

                        override fun onMessage(buffer: DataChannel.Buffer) {
                            ThreadUtils.runOnUiThread {
                                val bytes: ByteArray
                                if (buffer.data.hasArray()) {
                                    bytes = buffer.data.array()
                                } else {
                                    bytes = ByteArray(buffer.data.remaining())
                                    buffer.data.get(bytes)
                                }

//                                val builder =
//                                    NotificationCompat.Builder(context!!, CHANNEL_ID)
//                                        .setSmallIcon(R.mipmap.ic_launcher)
//                                        .setLargeIcon(
//                                            BitmapFactory.decodeResource(
//                                                context!!.getResources(),
//                                                R.mipmap.ic_launcher
//                                            )
//                                        )
//                                        .setContentTitle("Message from Peer!")
//                                        .setContentText(String(bytes, Charset.defaultCharset()))
//                                        .setPriority(NotificationCompat.PRIORITY_MAX)
//                                        .setAutoCancel(true)
//                                val notificationManager =
//                                    NotificationManagerCompat.from(context!!)

                                // notificationId is a unique int for each notification that you must define
//                                notificationManager.notify(mNotificationId++, builder.build())

                                Toast.makeText(
                                    context,
                                    "New message from peer, check notification.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    })
                }
            })!!

        if (localPeer != null) {

            localPeer!!.getStats(RTCStatsCollectorCallback { rtcStatsReport ->
                val statsMap = rtcStatsReport.statsMap

                val entries = statsMap.entries

                for ((key, value) in entries) {

                    Log.d(TAG, "Stats: $key ,$value")

                }
            })
        }

        addDataChannelToLocalPeer()
        addStreamToLocalPeer()
    }

    private fun addDataChannelToLocalPeer(){
        val localDataChannel = localPeer?.createDataChannel("data-channel-of-$mClientId", DataChannel.Init())

        localDataChannel?.registerObserver(object: DataChannel.Observer{
            override fun onMessage(p0: DataChannel.Buffer?) {

            }

            override fun onBufferedAmountChange(l: Long) {
                Log.d(TAG, "Local Data Channel onBufferedAmountChange called with amount $l")
            }

            override fun onStateChange() {

            }
        })
    }

    private fun addStreamToLocalPeer(){
        val stream = peerConnectionFactory.createLocalMediaStream("KvsLocalMediaStream")
        /*if (!stream.addTrack(localAudioTrack)) {

            Log.d(TAG, "Add audio track failed")
        }*/

        /*if (stream.audioTracks.size > 0) {
            localAudioSender = localPeer?.addTrack(stream.audioTracks[0], Collections.singletonList(stream.id))
            localAudioSender?.setTrack(null, false)
            Log.d(TAG, "Sending audio track ")
        }*/
    }

    private fun createIceCandidateMessage(iceCandidate: IceCandidate): Message {
        val sdpMid = iceCandidate.sdpMid
        val sdpMLineIndex = iceCandidate.sdpMLineIndex
        val sdp = iceCandidate.sdp

        val messagePayload = ("{\"candidate\":\""
                + sdp
                + "\",\"sdpMid\":\""
                + sdpMid
                + "\",\"sdpMLineIndex\":"
                + sdpMLineIndex
                + "}")

        val senderClientId = mClientId

        return Message(
            "ICE_CANDIDATE", recipientClientId ?: "", senderClientId,
            String(
                Base64.encode(
                    messagePayload.toByteArray(),
                    Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
                )
            )
        )
    }

    private fun addRemoteStreamToVideoView(stream: MediaStream) {

        remoteVideoTrack = if (stream.videoTracks != null && stream.videoTracks.size > 0) stream.videoTracks[0] else null

        /*remoteAudioTrack =
            if (stream.audioTracks != null && stream.audioTracks.size > 0) stream.audioTracks[0] else null

        if (remoteAudioTrack != null) {
            remoteAudioTrack?.setEnabled(false)
//            remoteAudioTrack?.setVolume(200.toDouble())
            Log.d(TAG, "remoteAudioTrack received: State=" + remoteAudioTrack?.state()?.name)
            setAudioManagerMode()
        }*/

        if (remoteVideoTrack != null) {
            /*ThreadUtils.runOnUiThread {
                try {
                    Log.d(
                        TAG,
                        "remoteVideoTrackId=" + remoteVideoTrack!!.id() + " videoTrackState=" + remoteVideoTrack!!.state()
                    )
                    if (remoteView != null){
                        remoteVideoTrack!!.removeSink(remoteView)
                    }
                    remoteView = getSurfaceRenderer()
                    remoteVideoTrack!!.addSink(remoteView)
                    isRemoteViewAlreadyAdded = true
                } catch (e: Exception) {
                    Log.e(TAG, "Error in setting remote video view$e")
                }
            }*/
        } else {
            Log.e(TAG, "Error in setting remote track")
        }
    }

    /*private fun getSurfaceRenderer(): SurfaceViewRenderer {
        return remoteView!!
    }*/

    /*fun removeExistingRemoteView(){
        remoteVideoTrack?.removeSink(remoteView)
    }*/

    fun addNewRemoteView(){
        /*ThreadUtils.runOnUiThread {
            try {
                remoteView!!.init(rootEglBase.eglBaseContext, object : RendererCommon.RendererEvents{
                    override fun onFirstFrameRendered() {
                        Log.d(TAG,"onFirstFrameRendered()")
                    }

                    override fun onFrameResolutionChanged(p0: Int, p1: Int, p2: Int) {
                        Log.d(TAG, "onFrameResolutionChanged()")
                    }
                })
            }catch (e: Exception){
                e.printStackTrace()
            }
        }
        remoteVideoTrack!!.addSink(remoteView)*/
    }

    override fun onCleared() {
        super.onCleared()
        rootEglBase.release()
//        remoteView?.release()
        localPeer?.dispose()
        localPeer = null
        client?.disconnect()
        client = null
//        remoteView = null
        peerConnectionFoundMap.clear()
        pendingIceCandidatesMap.clear()

        mRenderPipe = null
        mDevice = null
        mCamera = null
        if (mPlayer != null) {
            mPlayer!!.stop()
            mPlayer!!.release()
        }
    }

    fun showErrorDialog(){
        _liveViewUiState.update {
            it.copy(showErrorDialog = true)
        }
    }

    fun hideErrorDialog(){
        _liveViewUiState.update {
            it.copy(showErrorDialog = false)
        }
    }

    fun setErrorMessage(msg: String){
        _liveViewUiState.update {
            it.copy(errorMessage = msg)
        }
    }

    fun changeBottomSheetVisiblityState(isVisible: Boolean){
        _liveViewUiState.update {
            it.copy(showPTZBottomSheet = isVisible)
        }
    }


    fun changeLayerVisibilityWithTimeout() {
        // Set visible only if not already
        if (!_isLayerVisible.value) {
            _isLayerVisible.value = true
        } else {
            _isLayerVisible.value = false
        }

        // Cancel existing job
        visibilityJob?.cancel()

        // Start a new 2-second countdown
        visibilityJob = viewModelScope.launch {
            delay(4000)
            _isLayerVisible.value = false
        }
    }

    fun showLayerView(){
        visibilityJob?.cancel()
        _isLayerVisible.value = true
    }
}