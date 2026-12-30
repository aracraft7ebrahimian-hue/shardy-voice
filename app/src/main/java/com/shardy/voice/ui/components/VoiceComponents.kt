package com.shardy.voice.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shardy.voice.core.PersianFormat
import com.shardy.voice.model.PackStatus
import com.shardy.voice.model.VoiceModelPack
import com.shardy.voice.ui.theme.BrandCyan
import com.shardy.voice.ui.theme.BrandGradient
import com.shardy.voice.ui.theme.BrandTurquoise
import com.shardy.voice.ui.theme.NavyBorder
import com.shardy.voice.ui.theme.NavySurface
import com.shardy.voice.ui.theme.StatusError
import com.shardy.voice.ui.theme.StatusSuccess
import com.shardy.voice.ui.theme.StatusWarning
import com.shardy.voice.ui.theme.TextSecondary

@Composable
fun VoiceCard(
    modifier: Modifier = Modifier,
    highlightBorder: Boolean = false,
    padding: PaddingValues = PaddingValues(16.dp),
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(NavySurface)
            .border(
                width = 1.dp,
                color = if (highlightBorder) BrandCyan.copy(alpha = 0.45f) else NavyBorder,
                shape = shape
            )
            .padding(padding)
    ) {
        content()
    }
}

@Composable
fun VoicePill(
    text: String,
    color: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color
        )
    }
}

@Composable
fun VoiceGradientButton(
    text: String,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .height(52.dp)
            .clip(shape)
            .background(if (enabled) BrandGradient else androidx.compose.ui.graphics.SolidColor(NavyBorder))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) Color(0xFF04121F) else TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (enabled) Color(0xFF04121F) else TextSecondary
            )
        }
    }
}

@Composable
fun ModelPackRow(
    pack: VoiceModelPack,
    status: PackStatus,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onDelete: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(pack.titleFa, style = MaterialTheme.typography.titleMedium)
                Text(pack.subtitleFa, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Spacer(modifier = Modifier.width(8.dp))
            when (status) {
                is PackStatus.Ready -> VoicePill("آماده", StatusSuccess)
                is PackStatus.Downloading -> VoicePill(PersianFormat.percent(status.progress), BrandCyan)
                PackStatus.Extracting -> VoicePill("استخراج...", BrandCyan)
                is PackStatus.Paused -> VoicePill("متوقف", StatusWarning)
                is PackStatus.Error -> VoicePill("خطا", StatusError)
                PackStatus.NotDownloaded -> VoicePill(PersianFormat.bytes(pack.expectedCompressedBytes), StatusWarning)
            }
        }

        when (status) {
            is PackStatus.Downloading -> {
                LinearProgressIndicator(
                    progress = { status.progress },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                    color = BrandTurquoise,
                    trackColor = NavyBorder
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "${PersianFormat.bytes(status.downloadedBytes)} از ${PersianFormat.bytes(status.totalBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        PersianFormat.speed(status.bytesPerSecond),
                        style = MaterialTheme.typography.labelSmall,
                        color = BrandCyan
                    )
                }
                OutlinedButton(onClick = onPause, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Text("توقف موقت (با قابلیت ادامه)")
                }
            }
            PackStatus.Extracting -> {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                    color = BrandTurquoise,
                    trackColor = NavyBorder
                )
            }
            is PackStatus.Paused -> {
                LinearProgressIndicator(
                    progress = { status.progress },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                    color = StatusWarning,
                    trackColor = NavyBorder
                )
                VoiceGradientButton("ادامه دانلود از همان نقطه", onClick = onDownload, modifier = Modifier.fillMaxWidth())
            }
            is PackStatus.Error -> {
                Text(status.messageFa, style = MaterialTheme.typography.bodySmall, color = StatusError)
                VoiceGradientButton(
                    if (status.downloadedBytes > 0L) "ادامه دانلود از همان نقطه" else "تلاش دوباره",
                    onClick = onDownload,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            PackStatus.NotDownloaded -> {
                VoiceGradientButton("دانلود (${PersianFormat.bytes(pack.expectedCompressedBytes)})", onClick = onDownload, modifier = Modifier.fillMaxWidth())
            }
            is PackStatus.Ready -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("حجم روی گوشی: ${PersianFormat.bytes(status.diskBytes)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    OutlinedButton(onClick = onDelete, shape = RoundedCornerShape(10.dp)) {
                        Text("حذف مدل", color = StatusError)
                    }
                }
            }
        }
    }
}
