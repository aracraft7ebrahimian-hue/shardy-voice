package com.shardy.voice.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shardy.voice.core.PersianFormat
import com.shardy.voice.core.VoiceLanguage
import com.shardy.voice.core.VoicePreferencesRepository
import com.shardy.voice.core.VoiceSettings
import com.shardy.voice.model.PackStatus
import com.shardy.voice.model.VoiceModelManager
import com.shardy.voice.ui.components.ModelPackRow
import com.shardy.voice.ui.components.VoiceCard
import com.shardy.voice.ui.theme.BrandCyan
import com.shardy.voice.ui.theme.BrandTurquoise
import com.shardy.voice.ui.theme.NavyBorder
import com.shardy.voice.ui.theme.NavyElevated
import com.shardy.voice.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    preferences: VoicePreferencesRepository,
    settings: VoiceSettings,
    modelManager: VoiceModelManager,
    onShowMessage: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val statuses by modelManager.statuses.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("تنظیمات صدای شاردی", style = MaterialTheme.typography.titleLarge)
                Text("ظاهر آیکون شناور، زبان، پایان خودکار با سکوت و مدیریت مدل‌ها", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }

        // Language Selection (Persian / English)
        item {
            VoiceCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("زبان تبدیل صدا به متن", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        VoiceLanguage.entries.forEach { lang ->
                            val selected = settings.language == lang
                            val shape = RoundedCornerShape(14.dp)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(shape)
                                    .background(if (selected) BrandTurquoise.copy(alpha = 0.2f) else NavyElevated)
                                    .border(1.dp, if (selected) BrandTurquoise else NavyBorder, shape)
                                    .clickable {
                                        scope.launch {
                                            preferences.setLanguage(lang)
                                            onShowMessage("زبان تبدیل صدا روی «${lang.labelFa}» تنظیم شد.")
                                        }
                                    }
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lang.labelFa,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) BrandTurquoise else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    Text(
                        "در صورت انتخاب زبان انگلیسی، می‌توانید مدل انگلیسی آفلاین را از بخش «مدل‌های آفلاین» در پایین همین صفحه دانلود کنید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Auto-copy & Silence Auto-Stop
        item {
            VoiceCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("کپی خودکار در کلیپ‌بورد", style = MaterialTheme.typography.titleMedium)
                            Text("بلافاصله پس از پایان ضبط، متن خودکار کپی شود", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Switch(
                            checked = settings.autoCopyEnabled,
                            onCheckedChange = { enabled -> scope.launch { preferences.setAutoCopyEnabled(enabled) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = BrandTurquoise)
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("مدت سکوت برای پایان خودکار ضبط", style = MaterialTheme.typography.bodyMedium)
                        Text("${PersianFormat.number(settings.silenceTimeoutSec)} ثانیه", style = MaterialTheme.typography.labelLarge, color = BrandCyan)
                    }
                    Slider(
                        value = settings.silenceTimeoutSec.toFloat(),
                        onValueChange = { v -> scope.launch { preferences.setSilenceTimeoutSec(v.roundToInt()) } },
                        valueRange = 2f..6f,
                        steps = 3,
                        colors = SliderDefaults.colors(thumbColor = BrandTurquoise, activeTrackColor = BrandTurquoise)
                    )
                }
            }
        }

        // Floating Icon Appearance & Bubble Font Size
        item {
            VoiceCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("ظاهر آیکون شناور و حباب متن", style = MaterialTheme.typography.titleMedium)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("اندازه آیکون شناور", style = MaterialTheme.typography.bodyMedium)
                        Text("${PersianFormat.number(settings.iconSizeDp)} واحد", style = MaterialTheme.typography.labelLarge, color = BrandCyan)
                    }
                    Slider(
                        value = settings.iconSizeDp.toFloat(),
                        onValueChange = { v -> scope.launch { preferences.setIconSizeDp(v.roundToInt()) } },
                        valueRange = 48f..76f,
                        colors = SliderDefaults.colors(thumbColor = BrandTurquoise, activeTrackColor = BrandTurquoise)
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("شفافیت آیکون", style = MaterialTheme.typography.bodyMedium)
                        Text(PersianFormat.percent(settings.iconOpacity), style = MaterialTheme.typography.labelLarge, color = BrandCyan)
                    }
                    Slider(
                        value = settings.iconOpacity,
                        onValueChange = { v -> scope.launch { preferences.setIconOpacity(v) } },
                        valueRange = 0.45f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = BrandTurquoise, activeTrackColor = BrandTurquoise)
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("اندازه فونت حباب متن", style = MaterialTheme.typography.bodyMedium)
                        Text("${PersianFormat.number(settings.bubbleFontSizeSp.roundToInt())} واحد", style = MaterialTheme.typography.labelLarge, color = BrandCyan)
                    }
                    Slider(
                        value = settings.bubbleFontSizeSp,
                        onValueChange = { v -> scope.launch { preferences.setBubbleFontSizeSp(v) } },
                        valueRange = 13f..22f,
                        steps = 8,
                        colors = SliderDefaults.colors(thumbColor = BrandTurquoise, activeTrackColor = BrandTurquoise)
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(NavyElevated)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "پیش‌نمایش حباب متن: سلام! این متن نمونه داخل حباب زنده صدای شاردی است.",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = settings.bubbleFontSizeSp.sp,
                                lineHeight = (settings.bubbleFontSizeSp * 1.6f).sp,
                                color = Color(0xFFF8FAFC)
                            )
                        )
                    }
                }
            }
        }

        // Offline Models Management (Persian, Silero VAD, Optional English)
        item {
            VoiceCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("مدل‌های آفلاین روی گوشی", style = MaterialTheme.typography.titleMedium)
                        Text(PersianFormat.bytes(modelManager.totalOccupiedBytes()), style = MaterialTheme.typography.labelSmall, color = BrandCyan)
                    }
                    modelManager.allPacks.forEach { pack ->
                        ModelPackRow(
                            pack = pack,
                            status = statuses[pack.id] ?: PackStatus.NotDownloaded,
                            onDownload = { modelManager.startDownload(pack) },
                            onPause = { modelManager.pauseDownload(pack.id) },
                            onDelete = {
                                modelManager.deletePack(pack)
                                onShowMessage("فایل «${pack.titleFa}» حذف شد.")
                            }
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}
