package com.nova.superapp.ui.navigation

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.google.firebase.auth.FirebaseAuth
import com.nova.superapp.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.webrtc.*
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

private val novaCallHttp by lazy {
    OkHttpClient.Builder().connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS).build()
}

internal suspend fun novaCallApi(path: String, method: String = "GET", body: JSONObject? = null): JSONObject {
    val user = FirebaseAuth.getInstance().currentUser ?: error("Please sign in again.")
    val token = user.getIdToken(false).await().token?.takeIf { it.isNotBlank() }
        ?: user.getIdToken(true).await().token?.takeIf { it.isNotBlank() }
        ?: error("Could not refresh your NOVA sign-in.")
    val builder = Request.Builder().url(BuildConfig.NOVA_API_BASE_URL.trimEnd('/') + path)
        .header("Accept", "application/json").header("Authorization", "Bearer $token")
        .header("X-Firebase-ID-Token", token)
    val media = "application/json; charset=utf-8".toMediaType()
    when (method) {
        "POST" -> builder.post((body ?: JSONObject()).toString().toRequestBody(media))
        else -> builder.get()
    }
    return withContext(Dispatchers.IO) {
        novaCallHttp.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
            if (!response.isSuccessful) error(json.optString("error").ifBlank { "Call service error (${response.code})." })
            json
        }
    }
}

internal class NovaWebRtcCallController(
    private val context: Context,
    private val callId: String,
    private val videoEnabled: Boolean,
    private val onState: (String) -> Unit,
    private val onRemoteVideo: (VideoTrack?) -> Unit
) {
    private var factory: PeerConnectionFactory? = null
    private var peer: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var videoSource: VideoSource? = null
    private var audioTrack: AudioTrack? = null
    private var videoTrack: VideoTrack? = null
    private var capturer: CameraVideoCapturer? = null
    private var textureHelper: SurfaceTextureHelper? = null
    private var egl: EglBase? = null
    private val closed = AtomicBoolean(false)
    @Volatile private var remoteDescriptionSet = false
    private val pendingIce = mutableListOf<IceCandidate>()
    private val main = Handler(Looper.getMainLooper())

    private fun state(value: String) = main.post { onState(value) }

    private fun sdpObserver(onSuccess: () -> Unit) = object : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription) {
            val pc = peer ?: return
            pc.setLocalDescription(object : SdpObserver {
                override fun onSetSuccess() {
                    val payload = JSONObject().put("type", desc.type.canonicalForm()).put("sdp", desc.description)
                    val kind = if (desc.type == SessionDescription.Type.OFFER) "offer" else "answer"
                    kotlinx.coroutines.GlobalScope.launchSafe { novaCallApi("/api/social/calls/$callId/signals", "POST",
                        JSONObject().put("kind", kind).put("payload", payload)) }
                    onSuccess()
                }
                override fun onSetFailure(error: String) { state("Could not prepare call: $error") }
                override fun onCreateSuccess(desc: SessionDescription) {}
                override fun onCreateFailure(error: String) { state("Could not prepare call: $error") }
            }, desc)
        }
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String) { state("Call setup failed: $error") }
        override fun onSetFailure(error: String) { state("Call setup failed: $error") }
    }

    suspend fun initialize() {
        if (peer != null) return
        state("Preparing secure connection…")
        val config = novaCallApi("/api/social/calls/config")
        val iceArray = config.optJSONArray("iceServers")
        val iceServers = mutableListOf<PeerConnection.IceServer>()
        if (iceArray != null) for (i in 0 until iceArray.length()) {
            val item = iceArray.optJSONObject(i) ?: continue
            val urls = item.optJSONArray("urls") ?: continue
            for (j in 0 until urls.length()) {
                val url = urls.optString(j)
                if (url.isBlank()) continue
                val builder = PeerConnection.IceServer.builder(url)
                if (item.has("username")) builder.setUsername(item.optString("username"))
                if (item.has("credential")) builder.setPassword(item.optString("credential"))
                iceServers.add(builder.createIceServer())
            }
        }
        if (iceServers.isEmpty()) iceServers.add(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer())

        synchronized(NovaWebRtcCallController::class.java) {
            if (!webrtcInitialized) {
                PeerConnectionFactory.initialize(
                    PeerConnectionFactory.InitializationOptions.builder(context.applicationContext).createInitializationOptions()
                )
                webrtcInitialized = true
            }
        }
        egl = EglBase.create()
        val builder = PeerConnectionFactory.builder()
        if (videoEnabled) {
            builder.setVideoEncoderFactory(DefaultVideoEncoderFactory(egl!!.eglBaseContext, true, true))
                .setVideoDecoderFactory(DefaultVideoDecoderFactory(egl!!.eglBaseContext))
        }
        factory = builder.createPeerConnectionFactory()
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }
        peer = factory!!.createPeerConnection(rtcConfig, observer()) ?: error("WebRTC could not create a peer connection.")
        audioSource = factory!!.createAudioSource(MediaConstraints())
        audioTrack = factory!!.createAudioTrack("nova-audio", audioSource!!)
        peer!!.addTrack(audioTrack!!, listOf("nova-stream"))
        if (videoEnabled) prepareCamera()
        state(if (config.optBoolean("turnConfigured")) "Connected to call service · TURN ready" else "Connected to call service · STUN fallback")
    }

    private fun prepareCamera() {
        val enumerator = Camera2Enumerator(context)
        val cameraName = enumerator.deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
            ?: enumerator.deviceNames.firstOrNull()
            ?: error("No camera is available on this device.")
        val camera = enumerator.createCapturer(cameraName, null) as? CameraVideoCapturer
            ?: error("Could not open the camera.")
        capturer = camera
        videoSource = factory!!.createVideoSource(false)
        textureHelper = SurfaceTextureHelper.create("NOVA-Camera", egl!!.eglBaseContext)
        camera.initialize(textureHelper, context, videoSource!!.capturerObserver)
        camera.startCapture(640, 480, 24)
        videoTrack = factory!!.createVideoTrack("nova-video", videoSource!!)
        peer!!.addTrack(videoTrack!!, listOf("nova-stream"))
    }

    private fun observer() = object : PeerConnection.Observer {
        override fun onSignalingChange(state: PeerConnection.SignalingState) {}
        override fun onIceConnectionChange(stateValue: PeerConnection.IceConnectionState) {
            when (stateValue) {
                PeerConnection.IceConnectionState.CONNECTED, PeerConnection.IceConnectionState.COMPLETED -> state("Call connected")
                PeerConnection.IceConnectionState.DISCONNECTED -> state("Connection interrupted…")
                PeerConnection.IceConnectionState.FAILED -> state("Connection failed. Check network or TURN settings.")
                PeerConnection.IceConnectionState.CLOSED -> state("Call ended")
                else -> Unit
            }
        }
        override fun onIceConnectionReceivingChange(receiving: Boolean) {}
        override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) {}
        override fun onIceCandidate(candidate: IceCandidate) {
            val payload = JSONObject().put("sdpMid", candidate.sdpMid)
                .put("sdpMLineIndex", candidate.sdpMLineIndex).put("candidate", candidate.sdp)
            kotlinx.coroutines.GlobalScope.launchSafe {
                novaCallApi("/api/social/calls/$callId/signals", "POST",
                    JSONObject().put("kind", "ice").put("payload", payload))
            }
        }
        override fun onIceCandidatesRemoved(candidates: Array<IceCandidate>) {}
        override fun onAddStream(stream: MediaStream) { stream.videoTracks.firstOrNull()?.let { main.post { onRemoteVideo(it) } } }
        override fun onRemoveStream(stream: MediaStream) { main.post { onRemoteVideo(null) } }
        override fun onDataChannel(channel: DataChannel) {}
        override fun onRenegotiationNeeded() {}
        override fun onAddTrack(receiver: RtpReceiver, mediaStreams: Array<MediaStream>) {
            (receiver.track() as? VideoTrack)?.let { track -> main.post { onRemoteVideo(track) } }
        }
    }

    suspend fun startOffer() {
        initialize()
        state("Calling…")
        peer?.createOffer(sdpObserver {}, MediaConstraints())
    }

    suspend fun acceptIncoming() {
        initialize()
        state("Joining call…")
        novaCallApi("/api/social/calls/$callId/answer", "POST")
    }

    suspend fun pollSignals(): Boolean {
        if (closed.get()) return false
        val response = novaCallApi("/api/social/calls/$callId")
        val call = response.optJSONObject("call")
        val status = call?.optString("status").orEmpty()
        if (status == "ended" || status == "rejected" || status == "missed") {
            state(if (status == "rejected") "Call declined" else "Call ended")
            return false
        }
        val signals = response.optJSONArray("signals") ?: return true
        for (i in 0 until signals.length()) {
            val item = signals.optJSONObject(i) ?: continue
            val payload = item.optJSONObject("payload") ?: continue
            when (item.optString("kind")) {
                "offer" -> {
                    if (peer == null) initialize()
                    val description = SessionDescription(SessionDescription.Type.OFFER, payload.optString("sdp"))
                    peer?.setRemoteDescription(object : SdpObserver {
                        override fun onSetSuccess() {
                            remoteDescriptionSet = true
                            synchronized(pendingIce) { pendingIce.forEach { peer?.addIceCandidate(it) }; pendingIce.clear() }
                            peer?.createAnswer(sdpObserver {}, MediaConstraints())
                        }
                        override fun onSetFailure(error: String) { state("Could not receive call: $error") }
                        override fun onCreateSuccess(desc: SessionDescription) {}
                        override fun onCreateFailure(error: String) {}
                    }, description)
                }
                "answer" -> {
                    val description = SessionDescription(SessionDescription.Type.ANSWER, payload.optString("sdp"))
                    peer?.setRemoteDescription(object : SdpObserver {
                        override fun onSetSuccess() {
                            remoteDescriptionSet = true
                            synchronized(pendingIce) { pendingIce.forEach { peer?.addIceCandidate(it) }; pendingIce.clear() }
                            state("Connecting…")
                        }
                        override fun onSetFailure(error: String) { state("Could not connect: $error") }
                        override fun onCreateSuccess(desc: SessionDescription) {}
                        override fun onCreateFailure(error: String) {}
                    }, description)
                }
                "ice" -> {
                    val candidate = IceCandidate(payload.optString("sdpMid"),
                        payload.optInt("sdpMLineIndex"), payload.optString("candidate"))
                    if (remoteDescriptionSet) peer?.addIceCandidate(candidate)
                    else synchronized(pendingIce) { pendingIce.add(candidate) }
                }
            }
        }
        return true
    }

    fun setMuted(muted: Boolean) { audioTrack?.setEnabled(!muted) }
    fun setCameraEnabled(enabled: Boolean) { videoTrack?.setEnabled(enabled) }

    suspend fun end() {
        if (closed.compareAndSet(false, true)) {
            runCatching { novaCallApi("/api/social/calls/$callId/end", "POST") }
            release()
        }
    }

    fun release() {
        if (!closed.compareAndSet(false, true) && peer == null) return
        runCatching { capturer?.stopCapture() }
        runCatching { capturer?.dispose() }
        runCatching { textureHelper?.dispose() }
        runCatching { peer?.close(); peer?.dispose() }
        runCatching { audioTrack?.dispose(); audioSource?.dispose() }
        runCatching { videoTrack?.dispose(); videoSource?.dispose() }
        runCatching { factory?.dispose(); egl?.release() }
        peer = null
        main.post { onRemoteVideo(null) }
    }

    companion object { @Volatile private var webrtcInitialized = false }
}

private fun kotlinx.coroutines.CoroutineScope.launchSafe(block: suspend () -> Unit) {
    this.launch { runCatching { block() } }
}

@Composable
internal fun NovaRemoteVideoView(track: VideoTrack, modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier) {
    val eglBase = androidx.compose.runtime.remember(track) { EglBase.create() }
    var renderer by androidx.compose.runtime.remember(track) { androidx.compose.runtime.mutableStateOf<SurfaceViewRenderer?>(null) }
    AndroidView(
        modifier = modifier,
        factory = { context ->
            SurfaceViewRenderer(context).also { view ->
                view.init(eglBase.eglBaseContext, null)
                view.setEnableHardwareScaler(true)
                renderer = view
                track.addSink(view)
            }
        },
        update = { view ->
            if (renderer !== view) {
                renderer?.let { track.removeSink(it) }
                renderer = view
                track.addSink(view)
            }
        }
    )
    DisposableEffect(track, eglBase) {
        onDispose {
            renderer?.let { view ->
                track.removeSink(view)
                view.release()
            }
            renderer = null
            eglBase.release()
        }
    }
}
