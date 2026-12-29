package com.example.service

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ai.AiGateway
import com.example.data.AiProviderMode
import com.example.data.ChatMessageEntity
import com.example.data.StudioRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * True system-level Floating AI Overlay Service that stays visible & interactive
 * on top of OTHER Android apps (Chrome, LINE, YouTube, editors, etc.).
 *
 * Features:
 * - Magnetic snap-to-edge physics (LEFT / RIGHT) with overshoot spring animation
 * - Custom Canvas harmonic 36-bar Waveform Pulse Ring & Lighting Aura Effect Gradient
 * - Focusable dark sapphire glass chat window with live Gemini AI streaming
 * - Persistent Foreground Service notification with OPEN & STOP actions
 * - Zero crash safeguards if overlay permission is revoked at runtime
 */
class FloatingAiOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val aiGateway = AiGateway()
    private var repository: StudioRepository? = null
    private var streamJob: Job? = null

    private lateinit var windowManager: WindowManager
    private var bubbleView: AuraWaveformBubbleView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var chatPanelView: View? = null
    private var chatParams: WindowManager.LayoutParams? = null
    private var messagesContainer: LinearLayout? = null
    private var messagesScroll: ScrollView? = null
    private var statusBadge: TextView? = null
    private var sendBtn: TextView? = null
    private var inputField: EditText? = null

    private var isChatOpen = false
    private var isStreaming = false
    private var activeAuraColors = intArrayOf(0xFF47CFFF.toInt(), 0xFFA78BFA.toInt(), 0xFFD2FF3A.toInt())
    private var activePersonaLabel = "ARCHITECT"
    private val overlayHistory = mutableListOf<Pair<String, String>>()

    private var snapAnimator: ValueAnimator? = null
    private val animHandler = Handler(Looper.getMainLooper())
    private val animTick = object : Runnable {
        override fun run() {
            bubbleView?.stepAnimation(isStreaming)
            animHandler.postDelayed(this, 33L) // ~30fps silky smooth & battery-friendly
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        repository = runCatching { StudioRepository(applicationContext) }.getOrNull()
        loadPrefs()
        createNotificationChannel()
        startForegroundSafely()

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        _isRunning.value = true
        serviceScope.launch {
            runCatching { repository?.initializeOrRecover() }
        }
        setupBubbleOverlay()
        animHandler.post(animTick)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_REFRESH_THEME -> {
                loadPrefs()
                bubbleView?.setAuraColors(activeAuraColors)
                bubbleView?.invalidate()
            }
            ACTION_OPEN_CHAT -> {
                if (Settings.canDrawOverlays(this) && !isChatOpen) {
                    toggleChatPanel(true)
                }
            }
        }
        return START_STICKY
    }

    private fun loadPrefs() {
        val prefs = getSharedPreferences("artyverse_fallback_v4", Context.MODE_PRIVATE)
        val auraName = prefs.getString("ai_svc_aura", "AURORA") ?: "AURORA"
        activeAuraColors = when (auraName) {
            "CYBER_NEON" -> intArrayOf(0xFFFF5CA8.toInt(), 0xFF47CFFF.toInt(), 0xFFD2FF3A.toInt())
            "SOLAR_PULSE" -> intArrayOf(0xFFFBBF24.toInt(), 0xFFFF6B4A.toInt(), 0xFFFF5CA8.toInt())
            "STELLAR_ICE" -> intArrayOf(0xFF7CE8FF.toInt(), 0xFF47CFFF.toInt(), 0xFFA78BFA.toInt())
            else -> intArrayOf(0xFF47CFFF.toInt(), 0xFFA78BFA.toInt(), 0xFFD2FF3A.toInt())
        }
        activePersonaLabel = prefs.getString("ai_svc_persona", "ARCHITECT") ?: "ARCHITECT"
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "ASTRA Floating AI",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps the floating AI chat bubble available over other apps"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openBubbleIntent = PendingIntent.getService(
            this, 1,
            Intent(this, FloatingAiOverlayService::class.java).setAction(ACTION_OPEN_CHAT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 2,
            Intent(this, FloatingAiOverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("ASTRA AI Floating Active")
            .setContentText("Tap to chat over any app · Snap-to-edge enabled")
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "CHAT", openBubbleIntent)
            .addAction(0, "STOP", stopIntent)
            .build()
    }

    private fun startForegroundSafely() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()

    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupBubbleOverlay() {
        val sizePx = dp(88)
        val dm = resources.displayMetrics
        val prefs = getSharedPreferences("artyverse_fallback_v4", Context.MODE_PRIVATE)
        val edge = prefs.getString("ai_svc_edge", "RIGHT") ?: "RIGHT"
        val yFrac = prefs.getFloat("ai_svc_y_frac", 0.58f).coerceIn(0.12f, 0.82f)

        val initialX = if (edge == "LEFT") dp(2) else (dm.widthPixels - sizePx - dp(2)).coerceAtLeast(0)
        val initialY = (dm.heightPixels * yFrac).toInt().coerceIn(dp(64), (dm.heightPixels - sizePx - dp(64)).coerceAtLeast(dp(64)))

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = initialX
            y = initialY
        }

        val view = AuraWaveformBubbleView(this, activeAuraColors)
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        var startX = 0
        var startY = 0
        var downRawX = 0f
        var downRawY = 0f
        var moved = false

        view.setOnTouchListener { _, ev ->
            val p = bubbleParams ?: return@setOnTouchListener false
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    snapAnimator?.cancel()
                    startX = p.x
                    startY = p.y
                    downRawX = ev.rawX
                    downRawY = ev.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (ev.rawX - downRawX).toInt()
                    val dy = (ev.rawY - downRawY).toInt()
                    if (abs(dx) > touchSlop || abs(dy) > touchSlop) moved = true
                    p.x = (startX + dx).coerceIn(-dp(10), dm.widthPixels - sizePx + dp(10))
                    p.y = (startY + dy).coerceIn(dp(36), (dm.heightPixels - sizePx - dp(40)).coerceAtLeast(dp(36)))
                    runCatching { windowManager.updateViewLayout(view, p) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        toggleChatPanel(!isChatOpen)
                    } else {
                        val center = p.x + sizePx / 2
                        val snapLeft = center < dm.widthPixels / 2
                        val targetX = if (snapLeft) dp(2) else (dm.widthPixels - sizePx - dp(2)).coerceAtLeast(0)
                        prefs.edit()
                            .putString("ai_svc_edge", if (snapLeft) "LEFT" else "RIGHT")
                            .putFloat("ai_svc_y_frac", (p.y.toFloat() / dm.heightPixels.coerceAtLeast(1)).coerceIn(0.12f, 0.82f))
                            .apply()
                        snapAnimator?.cancel()
                        snapAnimator = ValueAnimator.ofInt(p.x, targetX).apply {
                            duration = 260L
                            interpolator = OvershootInterpolator(0.9f)
                            addUpdateListener { anim ->
                                p.x = anim.animatedValue as Int
                                runCatching { windowManager.updateViewLayout(view, p) }
                            }
                            start()
                        }
                    }
                    true
                }
                else -> false
            }
        }

        bubbleParams = params
        bubbleView = view
        runCatching { windowManager.addView(view, params) }
    }

    private fun toggleChatPanel(open: Boolean) {
        if (open == isChatOpen) return
        if (open) {
            loadPrefs()
            showChatPanel()
        } else {
            hideChatPanel()
        }
        isChatOpen = open
    }

    private fun showChatPanel() {
        if (chatPanelView != null) return
        val dm = resources.displayMetrics
        val panelW = (dm.widthPixels - dp(24)).coerceAtMost(dp(368))
        val panelH = (dm.heightPixels * 0.50f).toInt().coerceIn(dp(300), dp(420))

        val params = WindowManager.LayoutParams(
            panelW,
            panelH,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER_HORIZONTAL or Gravity.TOP
            y = dp(96)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xF20F1930.toInt(), 0xF2070B18.toInt())
            ).apply {
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), activeAuraColors[0])
            }
            elevation = dp(18).toFloat()
        }

        // Header
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val title = TextView(this).apply {
            text = "ASTRA // FLOATING AI"
            setTextColor(0xFFF6F9FF.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val badge = TextView(this).apply {
            text = "$activePersonaLabel · OVER APPS"
            setTextColor(activeAuraColors[0])
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
            typeface = Typeface.MONOSPACE
        }
        statusBadge = badge
        titleCol.addView(title)
        titleCol.addView(badge)

        val appBtn = makeHeaderButton("APP", activeAuraColors[0]) {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
            toggleChatPanel(false)
        }
        val minBtn = makeHeaderButton("—", 0xFF93A5C2.toInt()) {
            toggleChatPanel(false)
        }
        val closeBtn = makeHeaderButton("✕", 0xFFFF4B5C.toInt()) {
            stopSelf()
        }

        header.addView(titleCol)
        header.addView(appBtn)
        header.addView(minBtn)
        header.addView(closeBtn)
        root.addView(header)

        // Messages Feed
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                bottomMargin = dp(8)
            }
            background = GradientDrawable().apply {
                setColor(0xC805070D.toInt())
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), 0xFF20304C.toInt())
            }
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        val msgList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(msgList)
        messagesScroll = scroll
        messagesContainer = msgList
        root.addView(scroll)

        if (overlayHistory.isEmpty()) {
            appendBubbleView("assistant", "พร้อมคุยบนทุกแอปแล้วครับ พิมพ์ถามได้เลย (รองรับไทย & อังกฤษ) ✨")
        } else {
            overlayHistory.forEach { (role, text) -> appendBubbleView(role, text) }
        }

        // Composer Row
        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val input = EditText(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
            hint = "พิมพ์ข้อความถาม ASTRA..."
            setHintTextColor(0xFF93A5C2.toInt())
            setTextColor(0xFFF6F9FF.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            maxLines = 3
            imeOptions = EditorInfo.IME_ACTION_SEND
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                setColor(0xE60B1326.toInt())
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), activeAuraColors[0])
            }
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEND) {
                    handleSendPrompt()
                    true
                } else false
            }
        }
        inputField = input

        val send = TextView(this).apply {
            text = "SEND"
            setTextColor(0xFF05070D.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            gravity = Gravity.CENTER
            minWidth = dp(56)
            minHeight = dp(48)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                setColor(activeAuraColors[0])
                cornerRadius = dp(14).toFloat()
            }
            setOnClickListener {
                if (isStreaming) {
                    streamJob?.cancel()
                    setStreamingState(false)
                } else {
                    handleSendPrompt()
                }
            }
        }
        sendBtn = send

        composer.addView(input)
        composer.addView(send)
        root.addView(composer)

        chatParams = params
        chatPanelView = root
        runCatching { windowManager.addView(root, params) }
    }

    private fun makeHeaderButton(label: String, tint: Int, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            setTextColor(tint)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            gravity = Gravity.CENTER
            minWidth = dp(40)
            minHeight = dp(40)
            setPadding(dp(6), dp(4), dp(6), dp(4))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(4)
            }
            background = GradientDrawable().apply {
                setColor(0x22FFFFFF)
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), (tint and 0x00FFFFFF) or 0x66000000)
            }
            setOnClickListener { onClick() }
        }

    private fun appendBubbleView(role: String, initialText: String): TextView {
        val isUser = role == "user"
        val tv = TextView(this).apply {
            text = initialText
            setTextColor(if (isUser) 0xFF05070D.toInt() else 0xFFF6F9FF.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setTextIsSelectable(true)
            background = GradientDrawable().apply {
                setColor(if (isUser) activeAuraColors[0] else 0xFF141E36.toInt())
                cornerRadius = dp(12).toFloat()
                if (!isUser) setStroke(dp(1), 0xFF283A5E.toInt())
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = if (isUser) Gravity.END else Gravity.START
                bottomMargin = dp(6)
                if (isUser) marginStart = dp(42) else marginEnd = dp(32)
            }
        }
        messagesContainer?.addView(tv)
        messagesScroll?.post { messagesScroll?.fullScroll(View.FOCUS_DOWN) }
        return tv
    }

    private fun setStreamingState(streaming: Boolean) {
        isStreaming = streaming
        statusBadge?.text = if (streaming) "$activePersonaLabel · STREAMING..." else "$activePersonaLabel · OVER APPS"
        statusBadge?.setTextColor(if (streaming) activeAuraColors[2] else activeAuraColors[0])
        sendBtn?.text = if (streaming) "STOP" else "SEND"
        sendBtn?.background = GradientDrawable().apply {
            setColor(if (streaming) 0xFFFF4B5C.toInt() else activeAuraColors[0])
            cornerRadius = dp(14).toFloat()
        }
    }

    private fun handleSendPrompt() {
        val prompt = inputField?.text?.toString()?.trim().orEmpty()
        if (prompt.isBlank() || isStreaming) return
        inputField?.setText("")

        overlayHistory.add("user" to prompt)
        appendBubbleView("user", prompt)
        val replyView = appendBubbleView("assistant", "กำลังคิด...")
        setStreamingState(true)

        val userEntity = ChatMessageEntity(
            id = "ov_u_${UUID.randomUUID().toString().take(8)}",
            role = "user",
            content = prompt
        )

        streamJob?.cancel()
        streamJob = serviceScope.launch {
            runCatching { repository?.upsertMessage(userEntity) }
            try {
                val secrets = withContext(Dispatchers.IO) {
                    repository?.loadSecretConfig() ?: com.example.data.SecretConfig()
                }
                val provider = if (secrets.openaiApiKey.isNotBlank() && secrets.openaiBaseUrl.startsWith("https://")) {
                    AiProviderMode.OPENAI_COMPAT
                } else {
                    AiProviderMode.FIREBASE_GEMINI
                }
                val (fullText, usedModel) = aiGateway.streamOverlayChat(
                    providerMode = provider,
                    secretConfig = secrets,
                    userPrompt = prompt,
                    personaLabel = activePersonaLabel,
                    recentHistory = overlayHistory.dropLast(1),
                    onChunk = { partial ->
                        animHandler.post {
                            replyView.text = partial
                            messagesScroll?.fullScroll(View.FOCUS_DOWN)
                        }
                    }
                )
                replyView.text = fullText
                overlayHistory.add("assistant" to fullText)
                messagesScroll?.post { messagesScroll?.fullScroll(View.FOCUS_DOWN) }
                runCatching {
                    repository?.upsertMessage(
                        ChatMessageEntity(
                            id = "ov_a_${UUID.randomUUID().toString().take(8)}",
                            role = "assistant",
                            content = fullText,
                            modelTag = "${usedModel.uppercase()} · FLOAT"
                        )
                    )
                }
                setStreamingState(false)
            } catch (e: CancellationException) {
                setStreamingState(false)
                throw e
            } catch (e: Exception) {
                replyView.text = "เกิดข้อผิดพลาด: ${e.localizedMessage ?: "ตรวจสอบอินเทอร์เน็ตแล้วลองอีกครั้ง"}"
                setStreamingState(false)
            }
        }
    }

    private fun hideChatPanel() {
        chatPanelView?.let { v -> runCatching { windowManager.removeView(v) } }
        chatPanelView = null
        chatParams = null
        messagesContainer = null
        messagesScroll = null
        statusBadge = null
        sendBtn = null
        inputField = null
    }

    override fun onDestroy() {
        _isRunning.value = false
        snapAnimator?.cancel()
        animHandler.removeCallbacks(animTick)
        streamJob?.cancel()
        hideChatPanel()
        bubbleView?.let { v -> runCatching { windowManager.removeView(v) } }
        bubbleView = null
        serviceScope.cancel()
        super.onDestroy()
    }

    /**
     * Native Canvas renderer for the cross-app Floating AI Bubble:
     * Lighting Aura Radial Gradient + Expanding Sonar Ripple + 36-Bar Waveform Pulse Ring + Rotating Conic Border + Cosmic Avatar.
     */
    private class AuraWaveformBubbleView(
        context: Context,
        private var auraColors: IntArray
    ) : View(context) {

        private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            style = Paint.Style.STROKE
        }
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFF05070D.toInt()
        }
        private val avatarPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var avatarShader: BitmapShader? = null
        private val shaderMatrix = Matrix()

        private var phase = 0f
        private var rotDeg = 0f
        private var sonar = 0f
        private var energetic = false

        init {
            runCatching {
                val bmp = BitmapFactory.decodeResource(resources, R.drawable.artyverse_cosmic_bg)
                if (bmp != null) {
                    val scaled = Bitmap.createScaledBitmap(bmp, 160, 160, true)
                    avatarShader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                    avatarPaint.shader = avatarShader
                }
            }
        }

        fun setAuraColors(colors: IntArray) {
            auraColors = colors
        }

        fun stepAnimation(streaming: Boolean) {
            energetic = streaming
            phase = (phase + if (streaming) 0.24f else 0.085f) % (2f * PI.toFloat())
            rotDeg = (rotDeg + if (streaming) 5.5f else 1.8f) % 360f
            sonar = (sonar + if (streaming) 0.04f else 0.016f) % 1f
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val density = resources.displayMetrics.density
            val orbR = 23f * density
            val haloR = min(width, height) * 0.49f

            // 1. Lighting Aura Radial Gradient Halo
            val c0 = auraColors[0]
            val c1 = auraColors[1]
            val c2 = auraColors[2]
            val alphaBoost = if (energetic) 0x6A else 0x42
            haloPaint.shader = RadialGradient(
                cx, cy, haloR,
                intArrayOf(
                    withAlpha(c0, alphaBoost),
                    withAlpha(c1, alphaBoost / 2),
                    withAlpha(c2, alphaBoost / 4),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.48f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, haloR, haloPaint)

            // 2. Expanding Sonar Ripple Ring
            ripplePaint.strokeWidth = (if (energetic) 1.8f else 1.2f) * density
            ripplePaint.color = withAlpha(c0, ((1f - sonar) * (if (energetic) 150 else 85)).toInt())
            canvas.drawCircle(cx, cy, orbR + (4f + sonar * 16f) * density, ripplePaint)

            // 3. 36-Bar Harmonic Waveform Pulse Ring
            val bars = 36
            val innerR = orbR + 3.5f * density
            val maxAmp = (if (energetic) 9.5f else 4.6f) * density
            barPaint.strokeWidth = 1.9f * density
            for (i in 0 until bars) {
                val angle = (i.toDouble() / bars) * (2.0 * PI) - PI / 2.0
                val h1 = sin(angle * 3.0 + phase * 2.0).toFloat()
                val h2 = cos(angle * 5.0 - phase).toFloat()
                val norm = ((h1 * 0.65f + h2 * 0.35f) + 1f) / 2f
                val len = 1.8f * density + norm * maxAmp
                val x1 = cx + (cos(angle) * innerR).toFloat()
                val y1 = cy + (sin(angle) * innerR).toFloat()
                val x2 = cx + (cos(angle) * (innerR + len)).toFloat()
                val y2 = cy + (sin(angle) * (innerR + len)).toFloat()
                val baseCol = when (i % 3) {
                    0 -> c0
                    1 -> c1
                    else -> c2
                }
                barPaint.color = withAlpha(baseCol, (130 + norm * 115).toInt())
                canvas.drawLine(x1, y1, x2, y2, barPaint)
            }

            // 4. Rotating Sweep-Gradient Aura Ring
            canvas.save()
            canvas.rotate(rotDeg, cx, cy)
            ringPaint.shader = SweepGradient(cx, cy, intArrayOf(c0, c1, c2, c0), null)
            canvas.drawCircle(cx, cy, orbR + 2.5f * density, ringPaint)
            canvas.restore()

            // 5. Circular Cosmic Avatar Core
            val sh = avatarShader
            if (sh != null) {
                val diameter = orbR * 2f
                val scale = diameter / 160f
                shaderMatrix.reset()
                shaderMatrix.setScale(scale, scale)
                shaderMatrix.postTranslate(cx - orbR, cy - orbR)
                sh.setLocalMatrix(shaderMatrix)
                canvas.drawCircle(cx, cy, orbR, avatarPaint)
            } else {
                avatarPaint.color = 0xFF0D1528.toInt()
                canvas.drawCircle(cx, cy, orbR, avatarPaint)
            }
            borderPaint.strokeWidth = 1.5f * density
            canvas.drawCircle(cx, cy, orbR, borderPaint)
        }

        private fun withAlpha(color: Int, alpha: Int): Int =
            (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)
    }

    companion object {
        const val CHANNEL_ID = "astra_overlay_service"
        const val NOTIF_ID = 7077
        const val ACTION_STOP = "com.example.action.STOP_OVERLAY"
        const val ACTION_OPEN_CHAT = "com.example.action.OPEN_OVERLAY_CHAT"
        const val ACTION_REFRESH_THEME = "com.example.action.REFRESH_OVERLAY_THEME"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun canDrawOverlays(context: Context): Boolean =
            Settings.canDrawOverlays(context)

        fun start(context: Context) {
            if (!canDrawOverlays(context)) return
            val intent = Intent(context, FloatingAiOverlayService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingAiOverlayService::class.java))
        }

        fun refreshTheme(context: Context) {
            if (!_isRunning.value) return
            val intent = Intent(context, FloatingAiOverlayService::class.java).setAction(ACTION_REFRESH_THEME)
            runCatching { context.startService(intent) }
        }
    }
}
