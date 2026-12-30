package com.shardy.voice.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.shardy.voice.R
import com.shardy.voice.core.VoiceConfig
import com.shardy.voice.core.VoiceSettings
import com.shardy.voice.floating.FloatingVoiceService
import com.shardy.voice.model.PackStatus
import com.shardy.voice.model.VoiceModelManager
import com.shardy.voice.ui.components.ModelPackRow
import com.shardy.voice.ui.components.VoiceCard
import com.shardy.voice.ui.components.VoiceGradientButton
import com.shardy.voice.ui.components.VoicePill
import com.shardy.voice.ui.theme.BrandCyan
import com.shardy.voice.ui.theme.BrandGradient
import com.shardy.voice.ui.theme.BrandTurquoise
import com.shardy.voice.ui.theme.BrandViolet
import com.shardy.voice.ui.theme.NavyElevated
import com.shardy.voice.ui.theme.StatusSuccess
import com.shardy.voice.ui.theme.StatusWarning
import com.shardy.voice.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    modelManager: VoiceModelManager,
    settings: VoiceSettings,
    onOpenOnboarding: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val statuses by modelManager.statuses.collectAsState()
    val isRunning by FloatingVoiceService.isRunningFlow.collectAsState()
    val isHidden by FloatingVoiceService.isHiddenFlow.collectAsState()

    val activeAsrPack = if (settings.language.code == "en") modelManager.enPack else modelManager.faPack
    val activeReady = statuses[activeAsrPack.id] is PackStatus.Ready && statuses[modelManager.vadPack.id] is PackStatus.Ready

    var showOverlayGuide by remember { mutableStateOf(false) }
    var showMicGuide by remember { mutableStateOf(false) }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            if (!Settings.canDrawOverlays(context)) {
                showOverlayGuide = true
            } else {
                FloatingVoiceService.start(context)
                onShowMessage("آیکون شناور صدای شاردی روشن شد.")
            }
        } else {
            showMicGuide = true
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else if (!Settings.canDrawOverlays(context)) {
            showOverlayGuide = true
        } else {
            FloatingVoiceService.start(context)
            onShowMessage("آیکون شناور صدای شاردی روشن شد.")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(R.drawable.shardy_logo),
                    contentDescription = "لوگوی Shardy Voice",
                    modifier = Modifier.size(50.dp).clip(RoundedCornerShape(14.dp))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        VoiceConfig.APP_NAME_EN,
                        style = MaterialTheme.typography.headlineMedium.copy(brush = BrandGradient)
                    )
                    Text(
                        "صدای شاردی • دکمه شناور تبدیل صدای آفلاین به متن",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Privacy Banner
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(BrandTurquoise.copy(alpha = 0.12f), BrandViolet.copy(alpha = 0.12f))
                        )
                    )
                    .border(1.dp, BrandCyan.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Shield, contentDescription = null, tint = BrandTurquoise, modifier = Modifier.size(19.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    "کاملاً آفلاین و اوپن‌سورس؛ هیچ صدا یا متنی از گوشی خارج نمی‌شود و در حالت هواپیما کامل کار می‌کند.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // Floating Icon Master Control Card (single-line pills + equal-sized buttons!)
        item {
            VoiceCard(highlightBorder = true, padding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("آیکون شناور روی برنامه‌ها", style = MaterialTheme.typography.titleLarge, maxLines = 1)
                            Text(
                                "زبان فعال: ${settings.language.labelFa} • بدون مصرف باتری در حالت عادی",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        VoicePill(
                            text = when {
                                isRunning && isHidden -> "موقت پنهان"
                                isRunning -> "روشن"
                                else -> "خاموش"
                            },
                            color = if (isRunning) StatusSuccess else StatusWarning
                        )
                    }

                    if (isRunning && isHidden) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            VoiceGradientButton(
                                text = "نمایش دوباره آیکون",
                                onClick = { FloatingVoiceService.showIcon(context) },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    FloatingVoiceService.stop(context)
                                    onShowMessage("آیکون شناور خاموش شد.")
                                },
                                shape = RoundedCornerShape(15.dp),
                                modifier = Modifier.weight(1f).height(50.dp)
                            ) {
                                Text("خاموش کردن آیکون", maxLines = 1, softWrap = false)
                            }
                        }
                    } else {
                        VoiceGradientButton(
                            text = if (isRunning) "خاموش کردن آیکون شناور" else "روشن کردن آیکون شناور",
                            icon = Icons.Outlined.PowerSettingsNew,
                            onClick = {
                                if (isRunning) {
                                    FloatingVoiceService.stop(context)
                                    onShowMessage("آیکون شناور خاموش شد.")
                                } else {
                                    if (!activeReady) {
                                        onShowMessage("ابتدا مدل صدای ${settings.language.labelFa} را از کارت زیر دانلود کنید.")
                                        return@VoiceGradientButton
                                    }
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else if (!Settings.canDrawOverlays(context)) {
                                        showOverlayGuide = true
                                    } else {
                                        FloatingVoiceService.start(context)
                                        onShowMessage("آیکون شناور روشن شد! حالا در هر برنامه‌ای ضربه بزنید و صحبت کنید.")
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Model Readiness Card (ZERO third-party model/source names in UI!)
        item {
            VoiceCard(padding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("وضعیت مدل‌های آفلاین شاردی", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Text("دانلود یک‌باره، اجرای دائمی بدون اینترنت", style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        VoicePill(if (activeReady) "آماده آفلاین" else "نیاز به دانلود", if (activeReady) StatusSuccess else StatusWarning)
                    }
                    ModelPackRow(
                        pack = activeAsrPack,
                        status = statuses[activeAsrPack.id] ?: PackStatus.NotDownloaded,
                        onDownload = { modelManager.startDownload(activeAsrPack) },
                        onPause = { modelManager.pauseDownload(activeAsrPack.id) },
                        onDelete = { modelManager.deletePack(activeAsrPack) }
                    )
                    ModelPackRow(
                        pack = modelManager.vadPack,
                        status = statuses[modelManager.vadPack.id] ?: PackStatus.NotDownloaded,
                        onDownload = { modelManager.startDownload(modelManager.vadPack) },
                        onPause = { modelManager.pauseDownload(modelManager.vadPack.id) },
                        onDelete = { modelManager.deletePack(modelManager.vadPack) }
                    )
                }
            }
        }

        // 3-Step Illustrated Persian Visual Guide
        item {
            VoiceCard {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("راهنمای سه‌مرحله‌ای استفاده", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = onOpenOnboarding) {
                            Text("اجرای دوباره راهنما")
                        }
                    }

                    IllustratedStepRow(
                        stepNum = 1,
                        title = "۱. روی آیکون شناور بزنید",
                        description = "در واتساپ، تلگرام، یادداشت یا هر برنامه دیگر، روی آیکون گرد صدای شاردی در لبه صفحه ضربه بزنید."
                    )
                    IllustratedStepRow(
                        stepNum = 2,
                        title = "۲. صحبت کنید و متن زنده را ببینید",
                        description = "موج صدا حرکت می‌کند و متن صحبت شما هم‌زمان و آفلاین داخل حباب کنار آیکون تایپ می‌شود."
                    )
                    IllustratedStepRow(
                        stepNum = 3,
                        title = "۳. خودکار کپی شد؛ بچسبان و بفرست",
                        description = "با کلیک دوم یا چند ثانیه سکوت، ضبط پایان می‌یابد، متن خودکار در کلیپ‌بورد کپی می‌شود و در تاریخچه ذخیره می‌گردد."
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }

    if (showOverlayGuide) {
        AlertDialog(
            onDismissRequest = { showOverlayGuide = false },
            title = { Text("اجازه نمایش روی برنامه‌های دیگر") },
            text = {
                Text("برای نمایش آیکون شناور روی برنامه‌های دیگر، در صفحه تنظیمات گوشی گزینه «Shardy Voice» را روشن کنید و سپس به برنامه برگردید.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showOverlayGuide = false
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                        )
                    }
                }) { Text("رفتن به تنظیمات") }
            },
            dismissButton = {
                TextButton(onClick = { showOverlayGuide = false }) { Text("بستن") }
            }
        )
    }

    if (showMicGuide) {
        AlertDialog(
            onDismissRequest = { showMicGuide = false },
            title = { Text("اجازه میکروفون لازم است") },
            text = {
                Text("صدای شاردی فقط هنگام ضبط از میکروفون استفاده می‌کند و هیچ صدایی به اینترنت فرستاده نمی‌شود. لطفاً دسترسی میکروفون را از تنظیمات برنامه فعال کنید.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showMicGuide = false
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                        )
                    }
                }) { Text("تنظیمات برنامه") }
            },
            dismissButton = {
                TextButton(onClick = { showMicGuide = false }) { Text("بستن") }
            }
        )
    }
}

@Composable
private fun IllustratedStepRow(
    stepNum: Int,
    title: String,
    description: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NavyElevated)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Custom vector illustration for each step
        Canvas(
            modifier = Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF061532))
        ) {
            val w = size.width
            val h = size.height
            when (stepNum) {
                1 -> {
                    // Phone edge + glowing floating orb + tap ring
                    drawRoundRect(
                        color = Color(0xFF1E3A6E),
                        topLeft = Offset(w * 0.14f, h * 0.12f),
                        size = Size(w * 0.72f, h * 0.76f),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                    drawCircle(
                        color = BrandTurquoise.copy(alpha = 0.25f),
                        radius = w * 0.22f,
                        center = Offset(w * 0.72f, h * 0.50f)
                    )
                    drawCircle(
                        brush = Brush.linearGradient(listOf(BrandTurquoise, BrandViolet)),
                        radius = w * 0.14f,
                        center = Offset(w * 0.72f, h * 0.50f)
                    )
                }
                2 -> {
                    // Live waveform bars + speech text bubble
                    drawRoundRect(
                        color = Color(0xFF16325F),
                        topLeft = Offset(w * 0.10f, h * 0.16f),
                        size = Size(w * 0.80f, h * 0.42f),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                    val heights = floatArrayOf(0.22f, 0.44f, 0.65f, 0.38f, 0.56f, 0.30f)
                    heights.forEachIndexed { idx, frac ->
                        val bx = w * (0.18f + idx * 0.11f)
                        val bh = h * 0.32f * frac
                        drawRoundRect(
                            color = if (idx % 2 == 0) BrandTurquoise else BrandViolet,
                            topLeft = Offset(bx, h * 0.78f - bh / 2f),
                            size = Size(w * 0.06f, bh),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                    }
                }
                else -> {
                    // Clipboard + green check confirmation pill
                    drawRoundRect(
                        color = Color(0xFF1E3A6E),
                        topLeft = Offset(w * 0.24f, h * 0.16f),
                        size = Size(w * 0.52f, h * 0.66f),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                    drawRoundRect(
                        color = BrandCyan,
                        topLeft = Offset(w * 0.34f, h * 0.34f),
                        size = Size(w * 0.32f, h * 0.07f),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    drawRoundRect(
                        color = BrandTurquoise,
                        topLeft = Offset(w * 0.34f, h * 0.48f),
                        size = Size(w * 0.24f, h * 0.07f),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    drawCircle(
                        color = StatusSuccess,
                        radius = w * 0.13f,
                        center = Offset(w * 0.72f, h * 0.72f)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}
