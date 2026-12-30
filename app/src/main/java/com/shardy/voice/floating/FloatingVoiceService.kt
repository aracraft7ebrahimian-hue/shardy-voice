package com.shardy.voice.floating

import android.Manifest
import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.shardy.voice.MainActivity
import com.shardy.voice.R
import com.shardy.voice.ShardyVoiceApp
import com.shardy.voice.VoiceContainer
import com.shardy.voice.core.VoiceSettings
import com.shardy.voice.engine.LiveEvent
import com.shardy.voice.engine.LiveEventCodec
import com.shardy.voice.engine.VoiceAsrEngine
import com.shardy.voice.engine.WordPiece
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

class FloatingVoiceService : Service() {

    companion object {
        const val ACTION_START = "com.shardy.voice.START"
        const val ACTION_STOP = "com.shardy.voice.STOP"
        const val ACTION_SHOW_ICON = "com.shardy.voice.SHOW_ICON"

        const val EXTRA_NAV_TARGET = "nav_target"
        const val TARGET_HOME = "home"
        const val TARGET_HISTORY = "history"
        const val TARGET_SETTINGS = "settings"

        private const val CHANNEL_ID = "shardy_voice_overlay_channel"
        private const val NOTIF_ID = 4011

        private val _isRunning = MutableStateFlow(false)
        val isRunningFlow: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _isHidden = MutableStateFlow(false)
        val isHiddenFlow: StateFlow<Boolean> = _isHidden.asStateFlow()

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, FloatingVoiceService::class.java).setAction(ACTION_START)
            )
        }

        fun showIcon(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, FloatingVoiceService::class.java).setAction(ACTION_SHOW_ICON)
            )
        }

        fun stop(context: Context) {
            context.startService(Intent(context, FloatingVoiceService::class.java).setAction(ACTION_STOP))
        }
    }

    private lateinit var windowManager: WindowManager
    private lateinit var container: VoiceContainer
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var settings = VoiceSettings()
    private var vazirFont: Typeface? = null

    private var bubbleView: FrameLayout? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var pulseRing: View? = null

    private var liveBubble: LinearLayout? = null
    private var liveBubbleParams: WindowManager.LayoutParams? = null
    private var liveStatusTv: TextView? = null
    private var liveTextTv: TextView? = null
    private var waveformView: FloatingWaveformView? = null

    private var dismissZone: FrameLayout? = null
    private var quickMenu: LinearLayout? = null
    private var toastPill: TextView? = null
    private var hideToastTask: Runnable? = null

    @Volatile
    private var isRecording = false
    private var recordJob: Job? = null
    private var activeSession: VoiceAsrEngine.LiveSession? = null
    private var committedWords = mutableListOf<WordPiece>()
    private var latestText = ""
    private var recStartMs = 0L
    private var pulseAnim: ValueAnimator? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        container = (application as ShardyVoiceApp).container
        vazirFont = runCatching { ResourcesCompat.getFont(this, R.font.vazirmatn_regular) }.getOrNull()
        createChannel()
        serviceScope.launch {
            container.preferences.settingsFlow.collectLatest { s ->
                settings = s
                applyBubbleSettings()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopAllAndExit()
                return START_NOT_STICKY
            }
            ACTION_SHOW_ICON, ACTION_START, null -> {
                if (!Settings.canDrawOverlays(this)) {
                    stopAllAndExit()
                    return START_NOT_STICKY
                }
                _isRunning.value = true
                _isHidden.value = false
                updateForeground(recording = isRecording, hidden = false)
                ensureBubbleAttached()
                bubbleView?.visibility = View.VISIBLE
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        stopRecording(finalize = false)
        removeAllViews()
        _isRunning.value = false
        _isHidden.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createChannel() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "صدای شاردی (آیکون شناور)", NotificationManager.IMPORTANCE_LOW).apply {
                description = "اعلان سبک هنگام فعال بودن آیکون شناور آفلاین"
                setShowBadge(false)
            }
        )
    }

    private fun buildNotification(recording: Boolean, hidden: Boolean): Notification {
        val openPending = PendingIntent.getActivity(
            this, 1,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPending = PendingIntent.getService(
            this, 2,
            Intent(this, FloatingVoiceService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = when {
            recording -> "صدای شاردی در حال ضبط..."
            hidden -> "آیکون صدای شاردی پنهان است"
            else -> "صدای شاردی فعال است"
        }
        val subtitle = when {
            recording -> "صحبت کنید؛ پس از مکث یا کلیک دوم خودکار کپی می‌شود"
            hidden -> "برای نمایش دوباره آیکون روی دکمه زیر بزنید"
            else -> "آفلاین و آماده • در حالت عادی بدون مصرف باتری"
        }

        val b = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_shardy)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(openPending)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (hidden) {
            val showPending = PendingIntent.getService(
                this, 3,
                Intent(this, FloatingVoiceService::class.java).setAction(ACTION_SHOW_ICON),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            b.addAction(0, "نمایش دوباره آیکون", showPending)
        }
        b.addAction(0, "توقف سرویس", stopPending)
        return b.build()
    }

    private fun updateForeground(recording: Boolean, hidden: Boolean) {
        val notif = buildNotification(recording, hidden)
        try {
            val hasMic = ContextCompat.checkSelfPermission(
                this, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val type = if (recording && hasMic) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                }
                startForeground(NOTIF_ID, notif, type)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && recording && hasMic) {
                startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            } else {
                startForeground(NOTIF_ID, notif)
            }
        } catch (_: Throwable) {
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIF_ID, notif)
        }
    }

    private fun ensureBubbleAttached() {
        if (bubbleView != null) return
        val sizePx = dp(settings.iconSizeDp)
        val dm = resources.displayMetrics
        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dm.widthPixels - sizePx - dp(12)
            y = (dm.heightPixels * 0.40f).roundToInt()
        }

        val root = FrameLayout(this).apply {
            alpha = settings.iconOpacity
            setBackgroundColor(Color.TRANSPARENT)
        }

        val ring = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#3300E5C4"))
                setStroke(dp(3), Color.parseColor("#00E5C4"))
            }
            visibility = View.GONE
        }
        root.addView(ring, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val logo = ImageView(this).apply {
            setImageResource(R.drawable.shardy_logo_circle)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.TRANSPARENT)
            outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(view: View, outline: android.graphics.Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
            clipToOutline = true
            elevation = dp(6).toFloat()
        }

        val m = dp(3)
        root.addView(
            logo,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT).apply {
                setMargins(m, m, m, m)
            }
        )

        attachTouch(root, params)
        bubbleView = root
        bubbleParams = params
        pulseRing = ring
        runCatching { windowManager.addView(root, params) }
    }

    private fun applyBubbleSettings() {
        val v = bubbleView ?: return
        val p = bubbleParams ?: return
        v.alpha = settings.iconOpacity
        val sizePx = dp(settings.iconSizeDp)
        if (p.width != sizePx || p.height != sizePx) {
            p.width = sizePx
            p.height = sizePx
            runCatching { windowManager.updateViewLayout(v, p) }
        }
        liveTextTv?.setTextSize(TypedValue.COMPLEX_UNIT_SP, settings.bubbleFontSizeSp)
    }

    private fun attachTouch(view: View, params: WindowManager.LayoutParams) {
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        val longPressMs = ViewConfiguration.getLongPressTimeout().toLong()

        var startX = 0
        var startY = 0
        var downX = 0f
        var downY = 0f
        var dragging = false
        var longPressed = false

        val lpTask = Runnable {
            if (!dragging) {
                longPressed = true
                showQuickMenu()
            }
        }

        view.setOnTouchListener { _, ev ->
            val dm = resources.displayMetrics
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    dismissQuickMenu()
                    startX = params.x
                    startY = params.y
                    downX = ev.rawX
                    downY = ev.rawY
                    dragging = false
                    longPressed = false
                    mainHandler.postDelayed(lpTask, longPressMs)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (ev.rawX - downX).roundToInt()
                    val dy = (ev.rawY - downY).roundToInt()
                    if (!dragging && (abs(dx) > slop || abs(dy) > slop)) {
                        dragging = true
                        mainHandler.removeCallbacks(lpTask)
                        showDismissZone()
                    }
                    if (dragging) {
                        params.x = (startX + dx).coerceIn(0, dm.widthPixels - params.width)
                        params.y = (startY + dy).coerceIn(dp(24), dm.heightPixels - params.height - dp(24))
                        runCatching { windowManager.updateViewLayout(view, params) }
                        repositionLiveBubble()
                        scaleDismissZone(isOverDismiss(ev.rawX, ev.rawY))
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(lpTask)
                    val dismissed = dragging && isOverDismiss(ev.rawX, ev.rawY)
                    hideDismissZone()
                    if (dismissed) {
                        hideTemporarily()
                    } else if (dragging) {
                        snapToEdge(view, params)
                    } else if (!longPressed) {
                        onBubbleTapped()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun isOverDismiss(rawX: Float, rawY: Float): Boolean {
        val dm = resources.displayMetrics
        val cx = dm.widthPixels / 2f
        val cy = dm.heightPixels - dp(92).toFloat()
        return sqrt((rawX - cx) * (rawX - cx) + (rawY - cy) * (rawY - cy)) <= dp(78)
    }

    private fun snapToEdge(view: View, params: WindowManager.LayoutParams) {
        val dm = resources.displayMetrics
        val margin = dp(10)
        val endX = if (params.x + params.width / 2 < dm.widthPixels / 2) margin else dm.widthPixels - params.width - margin
        ValueAnimator.ofInt(params.x, endX).apply {
            duration = 220L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                params.x = it.animatedValue as Int
                runCatching { windowManager.updateViewLayout(view, params) }
                repositionLiveBubble()
            }
            start()
        }
    }

    private fun showDismissZone() {
        if (dismissZone != null) return
        val z = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CCEF4444"))
                setStroke(dp(2), Color.WHITE)
            }
            elevation = dp(8).toFloat()
        }
        val tv = TextView(this).apply {
            text = "×"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        z.addView(tv, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val lp = WindowManager.LayoutParams(
            dp(64), dp(64),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(48)
        }
        dismissZone = z
        runCatching { windowManager.addView(z, lp) }
    }

    private fun scaleDismissZone(active: Boolean) {
        val s = if (active) 1.22f else 1f
        dismissZone?.animate()?.scaleX(s)?.scaleY(s)?.setDuration(100L)?.start()
    }

    private fun hideDismissZone() {
        dismissZone?.let { runCatching { windowManager.removeView(it) } }
        dismissZone = null
    }

    private fun showQuickMenu() {
        dismissQuickMenu()
        val bp = bubbleParams ?: return
        val dm = resources.displayMetrics
        val menu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#F20F172A"))
                setStroke(dp(1), Color.parseColor("#5522D3EE"))
            }
            elevation = dp(10).toFloat()
            val p = dp(8)
            setPadding(p, p, p, p)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        fun addRow(label: String, color: Int = Color.parseColor("#F1F5F9"), action: () -> Unit) {
            val tv = TextView(this).apply {
                text = label
                setTextColor(color)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                vazirFont?.let { typeface = it }
                setPadding(dp(14), dp(10), dp(14), dp(10))
                setOnClickListener {
                    dismissQuickMenu()
                    action()
                }
            }
            menu.addView(tv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }

        addRow("تاریخچه") { openApp(TARGET_HISTORY) }
        addRow("تنظیمات") { openApp(TARGET_SETTINGS) }
        addRow("بستن آیکون", Color.parseColor("#F87171")) { stopAllAndExit() }

        val w = dp(164)
        val lp = WindowManager.LayoutParams(
            w, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (bp.x > dm.widthPixels / 2) (bp.x - w - dp(10)).coerceAtLeast(dp(12))
            else (bp.x + bp.width + dp(10)).coerceAtMost(dm.widthPixels - w - dp(12))
            y = bp.y.coerceIn(dp(48), dm.heightPixels - dp(210))
        }
        menu.setOnTouchListener { _, ev ->
            if (ev.action == MotionEvent.ACTION_OUTSIDE) {
                dismissQuickMenu()
                true
            } else false
        }
        quickMenu = menu
        runCatching { windowManager.addView(menu, lp) }
    }

    private fun dismissQuickMenu() {
        quickMenu?.let { runCatching { windowManager.removeView(it) } }
        quickMenu = null
    }

    private fun openApp(target: String) {
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_NAV_TARGET, target)
            }
        )
    }

    private fun hideTemporarily() {
        if (isRecording) stopRecording(finalize = true)
        dismissQuickMenu()
        removeLiveBubble()
        bubbleView?.visibility = View.GONE
        _isHidden.value = true
        updateForeground(recording = false, hidden = true)
        showToast("آیکون پنهان شد؛ از اعلان می‌توانید برگردانید")
    }

    private fun onBubbleTapped() {
        dismissQuickMenu()
        if (isRecording) stopRecording(finalize = true) else startRecording()
    }

    private fun startRecording() {
        if (isRecording) return
        val hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            showToast("اجازه میکروفون داده نشده؛ از برنامه فعال کنید")
            openApp(TARGET_HOME)
            return
        }
        if (!container.modelManager.isReadyFor(settings.language)) {
            showToast("مدل زبان ${settings.language.labelFa} هنوز دانلود نشده است")
            openApp(TARGET_HOME)
            return
        }

        isRecording = true
        committedWords = mutableListOf()
        latestText = ""
        recStartMs = SystemClock.elapsedRealtime()
        updateForeground(recording = true, hidden = false)
        startPulse()
        showLiveBubble("در حال آماده‌سازی میکروفون...")

        val activeLang = settings.language
        val silenceTracker = SilenceAutoStopTracker(silenceThresholdMs = settings.silenceTimeoutMs).also {
            it.reset(SystemClock.elapsedRealtime())
        }

        recordJob = serviceScope.launch {
            var latestPartial = ""
            try {
                val session = withContext(Dispatchers.IO) { container.asrEngine.openSession(activeLang) }
                activeSession = session
                updateLiveBubble("در حال گوش دادن (${activeLang.labelFa})...", "")

                var latestRms = 0f
                container.audioRecorder.recordLoop(
                    onAmplitude = { visual, rawRms ->
                        latestRms = rawRms
                        waveformView?.push(visual)
                    },
                    onChunk = { samples, len ->
                        if (!isRecording) return@recordLoop
                        val events = session.push(samples, len)
                        var changed = false
                        for (e in events) {
                            when (e) {
                                is LiveEvent.Commit -> {
                                    committedWords.addAll(e.words)
                                    latestPartial = ""
                                    changed = true
                                }
                                is LiveEvent.Replace -> {
                                    committedWords.clear()
                                    committedWords.addAll(e.words)
                                    latestPartial = ""
                                    changed = true
                                }
                                is LiveEvent.Partial -> {
                                    latestPartial = LiveEventCodec.wordsToText(e.open + e.tail)
                                    changed = true
                                }
                            }
                        }
                        val combined = combineText(committedWords, latestPartial)
                        latestText = combined
                        if (changed) {
                            mainHandler.post { updateLiveBubble("در حال ضبط آفلاین...", combined) }
                        }
                        if (silenceTracker.onSample(SystemClock.elapsedRealtime(), latestRms, combined) && isRecording) {
                            mainHandler.post { stopRecording(finalize = true) }
                        }
                    }
                )
            } catch (_: CancellationException) {
                // Expected on user tap or silence auto-stop
            } catch (t: Throwable) {
                isRecording = false
                stopPulse()
                removeLiveBubble()
                updateForeground(recording = false, hidden = _isHidden.value)
                showToast(t.message ?: "خطا در ضبط صدای آفلاین")
            }
        }
    }

    private fun stopRecording(finalize: Boolean) {
        if (!isRecording && activeSession == null) return
        isRecording = false
        stopPulse()
        recordJob?.cancel()
        recordJob = null

        val session = activeSession
        activeSession = null
        val durSec = ((SystemClock.elapsedRealtime() - recStartMs).coerceAtLeast(500L)) / 1000f

        if (!finalize || session == null) {
            serviceScope.launch(Dispatchers.IO) {
                runCatching { session?.close() }
                runCatching { container.asrEngine.unload() }
            }
            removeLiveBubble()
            updateForeground(recording = false, hidden = _isHidden.value)
            return
        }

        val fallback = latestText
        val wordsCopy = committedWords.toMutableList()
        val langCode = settings.language.code
        updateLiveBubble("در حال نهایی‌سازی...", fallback)

        serviceScope.launch {
            val finalWords = withContext(Dispatchers.IO) {
                val tail = runCatching { session.finish() }.getOrDefault(emptyList())
                for (e in tail) {
                    when (e) {
                        is LiveEvent.Commit -> wordsCopy.addAll(e.words)
                        is LiveEvent.Replace -> {
                            wordsCopy.clear()
                            wordsCopy.addAll(e.words)
                        }
                        is LiveEvent.Partial -> Unit
                    }
                }
                runCatching { session.close() }
                // Unload model immediately after stop -> zero idle RAM & battery usage
                runCatching { container.asrEngine.unload() }
                wordsCopy
            }

            removeLiveBubble()
            updateForeground(recording = false, hidden = _isHidden.value)

            val raw = LiveEventCodec.wordsToText(finalWords).ifBlank { fallback }
            val outcome = VoiceClipboardHelper.finalizeRecording(
                rawText = raw,
                autoCopyEnabled = settings.autoCopyEnabled,
                writer = AndroidClipboardWriter(this@FloatingVoiceService)
            )
            if (outcome.sanitizedText.isNotBlank()) {
                withContext(Dispatchers.IO) {
                    runCatching { container.history.add(outcome.sanitizedText, langCode, durSec) }
                }
            }
            showToast(outcome.feedbackFa)
        }
    }

    private fun combineText(committed: List<WordPiece>, partial: String): String {
        val c = LiveEventCodec.wordsToText(committed)
        return when {
            c.isBlank() -> partial
            partial.isBlank() -> c
            else -> "$c $partial"
        }.trim()
    }

    private fun showLiveBubble(status: String) {
        removeLiveBubble()
        val bp = bubbleParams ?: return
        val dm = resources.displayMetrics

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#F20F172A"))
                setStroke(dp(1), Color.parseColor("#6600E5C4"))
            }
            elevation = dp(10).toFloat()
            val p = dp(12)
            setPadding(p, dp(10), p, dp(10))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val stTv = TextView(this).apply {
            text = status
            setTextColor(Color.parseColor("#00E5C4"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            vazirFont?.let { typeface = it }
        }
        val wave = FloatingWaveformView(this)
        header.addView(stTv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(wave, LinearLayout.LayoutParams(dp(86), dp(22)))

        val body = TextView(this).apply {
            text = "صحبت کنید..."
            setTextColor(Color.parseColor("#F8FAFC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, settings.bubbleFontSizeSp)
            maxLines = 4
            vazirFont?.let { typeface = it }
            setPadding(0, dp(8), 0, dp(10))
        }

        val actionsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val stopCopyBtn = TextView(this).apply {
            text = "قطع و کپی"
            setTextColor(Color.parseColor("#04121F"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            vazirFont?.let { typeface = Typeface.create(it, Typeface.BOLD) }
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#00E5C4"), Color.parseColor("#22D3EE"))
            ).apply { cornerRadius = dp(12).toFloat() }
            setPadding(dp(14), dp(8), dp(14), dp(8))
            setOnClickListener { stopRecording(finalize = true) }
        }
        val cancelBtn = TextView(this).apply {
            text = "لغو"
            setTextColor(Color.parseColor("#F87171"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            vazirFont?.let { typeface = it }
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#22EF4444"))
                setStroke(dp(1), Color.parseColor("#55EF4444"))
            }
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener { stopRecording(finalize = false) }
        }
        actionsRow.addView(stopCopyBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) })
        actionsRow.addView(cancelBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        box.addView(header)
        box.addView(body)
        box.addView(actionsRow)

        val w = (dm.widthPixels * 0.68f).roundToInt().coerceIn(dp(220), dp(310))
        val lp = WindowManager.LayoutParams(
            w, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = calcBubbleX(bp, w, dm.widthPixels)
            y = bp.y.coerceIn(dp(36), dm.heightPixels - dp(220))
        }

        liveBubble = box
        liveBubbleParams = lp
        liveStatusTv = stTv
        liveTextTv = body
        waveformView = wave
        runCatching { windowManager.addView(box, lp) }
    }

    private fun calcBubbleX(bp: WindowManager.LayoutParams, w: Int, sw: Int): Int =
        if (bp.x > sw / 2) (bp.x - w - dp(10)).coerceAtLeast(dp(10))
        else (bp.x + bp.width + dp(10)).coerceAtMost(sw - w - dp(10))

    private fun repositionLiveBubble() {
        val box = liveBubble ?: return
        val lp = liveBubbleParams ?: return
        val bp = bubbleParams ?: return
        val dm = resources.displayMetrics
        lp.x = calcBubbleX(bp, lp.width, dm.widthPixels)
        lp.y = bp.y.coerceIn(dp(36), dm.heightPixels - dp(220))
        runCatching { windowManager.updateViewLayout(box, lp) }
    }

    private fun updateLiveBubble(status: String, body: String) {
        liveStatusTv?.text = status
        liveTextTv?.text = body.ifBlank { "صحبت کنید..." }
    }

    private fun removeLiveBubble() {
        liveBubble?.let { runCatching { windowManager.removeView(it) } }
        liveBubble = null
        liveBubbleParams = null
        liveStatusTv = null
        liveTextTv = null
        waveformView = null
    }

    private fun startPulse() {
        val ring = pulseRing ?: return
        ring.visibility = View.VISIBLE
        pulseAnim?.cancel()
        pulseAnim = ValueAnimator.ofFloat(1f, 1.28f).apply {
            duration = 650L
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener {
                val s = it.animatedValue as Float
                ring.scaleX = s
                ring.scaleY = s
                ring.alpha = 1.45f - s * 0.65f
            }
            start()
        }
    }

    private fun stopPulse() {
        pulseAnim?.cancel()
        pulseAnim = null
        pulseRing?.apply {
            visibility = View.GONE
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
        }
    }

    private fun showToast(msg: String) {
        mainHandler.post {
            hideToastTask?.let { mainHandler.removeCallbacks(it) }
            toastPill?.let { runCatching { windowManager.removeView(it) } }
            toastPill = null

            val pill = TextView(this).apply {
                text = msg
                setTextColor(Color.parseColor("#04121F"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                vazirFont?.let { typeface = Typeface.create(it, Typeface.BOLD) }
                gravity = Gravity.CENTER
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#00E5C4"), Color.parseColor("#38BDF8"))
                ).apply { cornerRadius = dp(24).toFloat() }
                elevation = dp(10).toFloat()
                setPadding(dp(20), dp(10), dp(20), dp(10))
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                y = dp(116)
            }
            toastPill = pill
            runCatching { windowManager.addView(pill, lp) }
            val task = Runnable {
                toastPill?.let { runCatching { windowManager.removeView(it) } }
                toastPill = null
            }
            hideToastTask = task
            mainHandler.postDelayed(task, 2800L)
        }
    }

    private fun removeAllViews() {
        stopPulse()
        hideDismissZone()
        dismissQuickMenu()
        removeLiveBubble()
        hideToastTask?.let { mainHandler.removeCallbacks(it) }
        toastPill?.let { runCatching { windowManager.removeView(it) } }
        toastPill = null
        bubbleView?.let { runCatching { windowManager.removeView(it) } }
        bubbleView = null
        bubbleParams = null
    }

    private fun stopAllAndExit() {
        stopRecording(finalize = false)
        removeAllViews()
        _isRunning.value = false
        _isHidden.value = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).roundToInt()
}
