package com.shardy.voice.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shardy.voice.core.JalaliCalendar
import com.shardy.voice.core.PersianFormat
import com.shardy.voice.core.VoiceHistoryEntity
import com.shardy.voice.core.VoiceHistoryRepository
import com.shardy.voice.floating.AndroidClipboardWriter
import com.shardy.voice.floating.VoiceClipboardHelper
import com.shardy.voice.ui.components.VoiceCard
import com.shardy.voice.ui.components.VoicePill
import com.shardy.voice.ui.theme.BrandCyan
import com.shardy.voice.ui.theme.BrandTurquoise
import com.shardy.voice.ui.theme.NavyBorder
import com.shardy.voice.ui.theme.NavyElevated
import com.shardy.voice.ui.theme.NavySurface
import com.shardy.voice.ui.theme.StatusError
import com.shardy.voice.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun HistoryScreen(
    history: VoiceHistoryRepository,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    val items by remember(query) { history.search(query) }.collectAsState(initial = emptyList())

    var pendingDelete by remember { mutableStateOf<VoiceHistoryEntity?>(null) }
    var showClearAll by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("تاریخچه متن‌های کپی‌شده", style = MaterialTheme.typography.titleLarge)
                Text(
                    if (items.isEmpty()) "فقط روی گوشی شما ذخیره می‌شود"
                    else "${PersianFormat.number(items.size)} متن ذخیره‌شده",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            if (items.isNotEmpty()) {
                IconButton(onClick = { showClearAll = true }) {
                    Icon(Icons.Outlined.DeleteSweep, contentDescription = "حذف همه", tint = StatusError)
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("جستجو در متن‌های تاریخچه...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = BrandCyan) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Outlined.Close, contentDescription = "پاک کردن")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = BrandTurquoise,
                unfocusedBorderColor = NavyBorder,
                focusedContainerColor = NavySurface,
                unfocusedContainerColor = NavySurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp)
        )

        if (items.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).background(NavyElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.History, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(32.dp))
                    }
                    Text(
                        if (query.isBlank()) "هنوز متنی ضبط نشده است" else "نتیجه‌ای برای «$query» پیدا نشد",
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        "هر بار که با آیکون شناور صحبت کنید، متن نهایی اینجا با تاریخ شمسی ذخیره می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(items, key = { it.id }) { item ->
                    VoiceCard(padding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    VoicePill(
                                        text = if (item.languageCode == "en") "انگلیسی" else "فارسی",
                                        color = BrandCyan
                                    )
                                    Text(
                                        JalaliCalendar.formatDateTime(item.createdAtMillis),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                                if (item.durationSeconds > 0f) {
                                    Text(
                                        PersianFormat.durationSeconds(item.durationSeconds),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }

                            Text(item.text, style = MaterialTheme.typography.bodyLarge)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = {
                                    val writer = AndroidClipboardWriter(context)
                                    val ok = writer.copy("Shardy Voice", item.text)
                                    onShowMessage(if (ok) VoiceClipboardHelper.COPIED_MESSAGE_FA else "خطا در کپی")
                                }) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = "کپی دوباره", tint = BrandTurquoise)
                                }
                                IconButton(onClick = {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, item.text)
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(share, "اشتراک‌گذاری متن")) }
                                }) {
                                    Icon(Icons.Outlined.Share, contentDescription = "اشتراک‌گذاری", tint = BrandCyan)
                                }
                                IconButton(onClick = { pendingDelete = item }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف", tint = StatusError)
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(8.dp)) }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("حذف این متن؟") },
            text = { Text("این مورد برای همیشه از حافظه گوشی حذف خواهد شد.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        scope.launch {
                            history.deleteById(target.id)
                            onShowMessage("مورد حذف شد.")
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = StatusError)
                ) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("انصراف") }
            }
        )
    }

    if (showClearAll) {
        AlertDialog(
            onDismissRequest = { showClearAll = false },
            title = { Text("پاک کردن کل تاریخچه؟") },
            text = { Text("تمام متن‌های ذخیره‌شده به‌طور کامل و برگشت‌ناپذیر حذف می‌شوند.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearAll = false
                        scope.launch {
                            history.deleteAll()
                            onShowMessage("تاریخچه به‌طور کامل پاک شد.")
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = StatusError)
                ) { Text("حذف همه") }
            },
            dismissButton = {
                TextButton(onClick = { showClearAll = false }) { Text("انصراف") }
            }
        )
    }
}
