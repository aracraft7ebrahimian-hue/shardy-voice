package com.shardy.voice.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shardy.voice.R
import com.shardy.voice.core.PersianFormat
import com.shardy.voice.core.VoiceConfig
import com.shardy.voice.core.VoiceLanguage
import com.shardy.voice.engine.LiveEvent
import com.shardy.voice.engine.LiveEventCodec
import com.shardy.voice.engine.VoiceAsrEngine
import com.shardy.voice.engine.VoiceAudioRecorder
import com.shardy.voice.engine.WordPiece
import com.shardy.voice.floating.AndroidClipboardWriter
import com.shardy.voice.floating.VoiceClipboardHelper
import com.shardy.voice.model.PackStatus
import com.shardy.voice.model.VoiceModelManager
import com.shardy.voice.ui.components.ModelPackRow
import com.shardy.voice.ui.components.VoiceCard
import com.shardy.voice.ui.components.VoiceGradientButton
import com.shardy.voice.ui.components.VoicePill
import com.shardy.voice.ui.theme.BrandCyan
import com.shardy.voice.ui.theme.BrandGradient
import com.shardy.voice.ui.theme.BrandTurquoise
import com.shardy.voice.ui.theme.NavyElevated
import com.shardy.voice.ui.theme.StatusError
import com.shardy.voice.ui.theme.StatusSuccess
import com.shardy.voice.ui.theme.StatusWarning
import com.shardy.voice.ui.theme.TextSecondary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun OnboardingScreen(
    modelManager: VoiceModelManager,
    asrEngine: VoiceAsrEngine,
    audioRecorder: VoiceAudioRecorder,
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val statuses by modelManager.statuses.collectAsState()

    var step by remember { mutableIntStateOf(0) } // 0=Download, 1=Permissions, 2=Short Voice Test
    var hasOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasMic by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    // Refresh permissions when returning from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlay = Settings.canDrawOverlays(context)
                hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasMic = granted
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

    // Live test state for step 2
    var isTesting by remember { mutableStateOf(false) }
    var testTranscript by remember { mutableStateOf("") }
    var testFeedback by remember { mutableStateOf("") }
    var testJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            testJob?.cancel()
            scope.launch(Dispatchers.IO) { runCatching { asrEngine.unload() } }
        }
    }

    val faReady = statuses[modelManager.faPack.id] is PackStatus.Ready
    val vadReady = statuses[modelManager.vadPack.id] is PackStatus.Ready
    val modelsReady = faReady && vadReady

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.shardy_logo),
                        contentDescription = "لوگوی صدای شاردی",
                        modifier = Modifier.size(46.dp).clip(RoundedCornerShape(13.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            VoiceConfig.APP_NAME_EN,
                            style = MaterialTheme.typography.titleLarge.copy(brush = BrandGradient)
                        )
                        Text("راه‌اندازی اولیه صدای شاردی", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
                TextButton(onClick = onFinish) {
                    Text("رد کردن")
                }
            }
        }

        // Step Progress Indicator
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("۱. مدل آفلاین", "۲. اجازه‌ها", "۳. تست کوتاه").forEachIndexed { idx, label ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (idx == step) BrandTurquoise.copy(alpha = 0.2f) else NavyElevated)
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (idx == step) FontWeight.Bold else FontWeight.Normal),
                            color = if (idx == step) BrandTurquoise else TextSecondary
                        )
                    }
                }
            }
        }

        when (step) {
            0 -> {
                item {
                    VoiceCard(highlightBorder = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.CloudDownload, contentDescription = null, tint = BrandCyan)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("قدم اول: دانلود مدل تبدیل صدای فارسی", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                "مدل داخل فایل نصب قرار ندارد تا حجم برنامه سبک بماند. فقط همین یک‌بار از منبع رسمی دانلود می‌شود و بعد از آن کاملاً آفلاین و حتی در حالت هواپیما کار می‌کند.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(NavyElevated)
                                    .padding(12.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("بسته مدل صدای فارسی شاردی و تشخیص گفتار شاردی", style = MaterialTheme.typography.labelSmall, color = BrandCyan)
                                    Text(
                                        "حجم کل مورد نیاز: حدود ${PersianFormat.bytes(VoiceConfig.ASR_FA_COMPRESSED_BYTES + VoiceConfig.VAD_COMPRESSED_BYTES)} (قابل ادامه در صورت قطع اینترنت)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }

                            ModelPackRow(
                                pack = modelManager.faPack,
                                status = statuses[modelManager.faPack.id] ?: PackStatus.NotDownloaded,
                                onDownload = { modelManager.startDownload(modelManager.faPack) },
                                onPause = { modelManager.pauseDownload(modelManager.faPack.id) },
                                onDelete = { modelManager.deletePack(modelManager.faPack) }
                            )
                            ModelPackRow(
                                pack = modelManager.vadPack,
                                status = statuses[modelManager.vadPack.id] ?: PackStatus.NotDownloaded,
                                onDownload = { modelManager.startDownload(modelManager.vadPack) },
                                onPause = { modelManager.pauseDownload(modelManager.vadPack.id) },
                                onDelete = { modelManager.deletePack(modelManager.vadPack) }
                            )

                            if (!modelsReady) {
                                VoiceGradientButton(
                                    text = "دانلود هر دو فایل (۳۶ مگابایت)",
                                    icon = Icons.Outlined.CloudDownload,
                                    onClick = { modelManager.downloadPersianBundle() },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                VoiceGradientButton(
                                    text = "ادامه به مرحله اجازه‌ها",
                                    icon = Icons.Outlined.CheckCircle,
                                    onClick = { step = 1 },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
            1 -> {
                item {
                    VoiceCard(highlightBorder = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text("قدم دوم: دو اجازه ساده برای کارکرد آیکون شناور", style = MaterialTheme.typography.titleMedium)

                            // Overlay Permission
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("۱. نمایش روی برنامه‌های دیگر", style = MaterialTheme.typography.titleMedium)
                                    VoicePill(if (hasOverlay) "فعال شد" else "نیاز به فعال‌سازی", if (hasOverlay) StatusSuccess else StatusWarning)
                                }
                                Text(
                                    "برای اینکه آیکون کوچک صدای شاردی روی پیام‌رسان‌ها و برنامه‌های دیگر دیده شود.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                                if (!hasOverlay) {
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                                                )
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("باز کردن تنظیمات نمایش روی برنامه‌ها")
                                    }
                                }
                            }

                            // Microphone Permission
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("۲. دسترسی میکروفون", style = MaterialTheme.typography.titleMedium)
                                    VoicePill(if (hasMic) "فعال شد" else "نیاز به اجازه", if (hasMic) StatusSuccess else StatusWarning)
                                }
                                Text(
                                    "فقط هنگام کلیک روی آیکون شناور فعال می‌شود و هیچ صدایی از گوشی بیرون نمی‌رود.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                                if (!hasMic) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        VoiceGradientButton(
                                            text = "دادن اجازه میکروفون",
                                            onClick = {
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                }
                                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                                                    )
                                                }
                                            },
                                            shape = RoundedCornerShape(14.dp)
                                        ) {
                                            Text("تنظیمات")
                                        }
                                    }
                                }
                            }

                            VoiceGradientButton(
                                text = "ادامه به تست کوتاه ضبط",
                                onClick = { step = 2 },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
            else -> {
                item {
                    VoiceCard(highlightBorder = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text("قدم سوم: تست کوتاه ضبط آفلاین", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "روی دکمه زیر بزنید و یک جمله فارسی بگویید تا ببینید چطور بدون اینترنت تبدیل و خودکار کپی می‌شود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(NavyElevated)
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = testTranscript.ifBlank { "متن صحبت شما اینجا ظاهر می‌شود..." },
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (testTranscript.isBlank()) TextSecondary else MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (testFeedback.isNotBlank()) {
                                Text(
                                    text = testFeedback,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (testFeedback.contains("خطا")) StatusError else StatusSuccess
                                )
                            }

                            VoiceGradientButton(
                                text = if (isTesting) "توقف و کپی متن" else "شروع تست ضبط",
                                icon = if (isTesting) Icons.Outlined.Stop else Icons.Outlined.Mic,
                                onClick = {
                                    if (isTesting) {
                                        isTesting = false
                                        testJob?.cancel()
                                    } else {
                                        if (!hasMic) {
                                            testFeedback = "خطا: ابتدا اجازه میکروفون را فعال کنید."
                                            return@VoiceGradientButton
                                        }
                                        if (!modelsReady) {
                                            testFeedback = "خطا: ابتدا مدل فارسی را در قدم اول دانلود کنید."
                                            return@VoiceGradientButton
                                        }
                                        isTesting = true
                                        testTranscript = ""
                                        testFeedback = ""
                                        testJob = scope.launch {
                                            val committed = mutableListOf<WordPiece>()
                                            var partial = ""
                                            var session: VoiceAsrEngine.LiveSession? = null
                                            try {
                                                session = withContext(Dispatchers.IO) { asrEngine.openSession(VoiceLanguage.PERSIAN) }
                                                audioRecorder.recordLoop(
                                                    onAmplitude = { _, _ -> },
                                                    onChunk = { samples, len ->
                                                        val evs = session.push(samples, len)
                                                        for (e in evs) {
                                                            when (e) {
                                                                is LiveEvent.Commit -> { committed.addAll(e.words); partial = "" }
                                                                is LiveEvent.Replace -> { committed.clear(); committed.addAll(e.words); partial = "" }
                                                                is LiveEvent.Partial -> partial = LiveEventCodec.wordsToText(e.open + e.tail)
                                                            }
                                                        }
                                                        val c = LiveEventCodec.wordsToText(committed)
                                                        testTranscript = listOf(c, partial).filter { it.isNotBlank() }.joinToString(" ")
                                                    }
                                                )
                                            } catch (_: CancellationException) {
                                                val tail: List<LiveEvent> = withContext(Dispatchers.IO) {
                                                    val t = runCatching { session?.finish() }.getOrNull().orEmpty()
                                                    runCatching { session?.close() }
                                                    runCatching { asrEngine.unload() }
                                                    t
                                                }
                                                for (e in tail) {
                                                    if (e is LiveEvent.Commit) committed.addAll(e.words)
                                                }
                                                val finalTxt = LiveEventCodec.wordsToText(committed).ifBlank { testTranscript }
                                                testTranscript = finalTxt
                                                val res = VoiceClipboardHelper.finalizeRecording(
                                                    rawText = finalTxt,
                                                    autoCopyEnabled = true,
                                                    writer = AndroidClipboardWriter(context)
                                                )
                                                testFeedback = res.feedbackFa
                                            } catch (t: Throwable) {
                                                isTesting = false
                                                testFeedback = "خطا: ${t.message ?: "مشکل در ضبط"}"
                                                withContext(Dispatchers.IO) {
                                                    runCatching { session?.close() }
                                                    runCatching { asrEngine.unload() }
                                                }
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedButton(
                                onClick = {
                                    testJob?.cancel()
                                    onFinish()
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("ورود به صفحه اصلی صدای شاردی")
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Shield, contentDescription = null, tint = BrandTurquoise, modifier = Modifier.size(18.dp))
                Text(
                    "صدای شما هرگز از گوشی خارج نمی‌شود • ۱۰۰٪ آفلاین و اوپن‌سورس (Apache 2.0)",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}
