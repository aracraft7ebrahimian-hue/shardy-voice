package com.shardy.voice.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.shardy.voice.R
import com.shardy.voice.core.PersianFormat
import com.shardy.voice.core.VoiceConfig
import com.shardy.voice.ui.components.VoiceCard
import com.shardy.voice.ui.components.VoicePill
import com.shardy.voice.ui.theme.BrandCyan
import com.shardy.voice.ui.theme.BrandGradient
import com.shardy.voice.ui.theme.BrandTurquoise
import com.shardy.voice.ui.theme.BrandViolet
import com.shardy.voice.ui.theme.StatusSuccess
import com.shardy.voice.ui.theme.TextSecondary

@Composable
fun AboutScreen() {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            VoiceCard(highlightBorder = true, padding = PaddingValues(20.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.shardy_logo),
                        contentDescription = "لوگوی صدای شاردی",
                        modifier = Modifier.size(82.dp).clip(RoundedCornerShape(22.dp))
                    )
                    Text(
                        VoiceConfig.APP_NAME_EN,
                        style = MaterialTheme.typography.headlineMedium.copy(brush = BrandGradient)
                    )
                    Text(
                        "صدای شاردی — نسخه ${PersianFormat.toPersianDigits(VoiceConfig.VERSION_NAME)}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VoicePill("اوپن‌سورس", StatusSuccess)
                        VoicePill(VoiceConfig.LICENSE_NAME, BrandViolet)
                    }
                }
            }
        }

        item {
            VoiceCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Shield, contentDescription = null, tint = BrandTurquoise)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تعهد شفاف حریم خصوصی", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "در «صدای شاردی» هیچ صدایی، هیچ متنی و هیچ آمار استفاده‌ای از گوشی شما بیرون نمی‌رود. تمام تبدیل صدا به متن روی پردازنده خود گوشی انجام می‌شود و برنامه در حالت هواپیما کامل کار می‌کند. تنها ارتباط اینترنتی، دانلود اولیه و اختیاری فایل‌های مدل از منبع رسمی Hugging Face با اطلاع قبلی شماست.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }

        item {
            VoiceCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Code, contentDescription = null, tint = BrandCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("نرم‌افزار آزاد و اوپن‌سورس", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "کد کامل این اپلیکیشن تحت مجوز Apache License 2.0 به‌صورت عمومی منتشر شده است تا هرکسی بتواند آن را بررسی، بیلد یا توسعه دهد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Gavel, contentDescription = null, tint = BrandViolet, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("موتور گفتار: TinyASR (Apache 2.0) + Silero VAD (MIT)", style = MaterialTheme.typography.labelSmall, color = BrandCyan)
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(VoiceConfig.GITHUB_URL)))
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("مشاهده سورس در گیت‌هاب")
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}
