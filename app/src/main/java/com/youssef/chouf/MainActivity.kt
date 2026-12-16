package com.youssef.chouf

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The app's own screen: the bubble switch, the Worker address, and the same paste sheet the
 * bubble opens.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shared = intent?.takeIf { it.action == Intent.ACTION_SEND }
            ?.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        setContent {
            ChoufTheme {
                HomeScreen(shared)
            }
        }
    }
}

@Composable
private fun HomeScreen(shared: String) {
    val context = LocalContext.current
    var overlayOn by remember { mutableStateOf(AndroidSettings.canDrawOverlays(context)) }
    var base by remember { mutableStateOf(Settings.workerBase(context)) }
    var saved by remember { mutableStateOf(Settings.isConfigured(context)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(20.dp)
    ) {
        Text("شوف", color = MaterialTheme.colorScheme.onBackground, fontSize = 28.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            "فقاعة صغيرة فوق التطبيقات: الصق رابط فيسبوك وشغّله في مشغّلنا.",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 14.sp
        )
        Spacer(Modifier.height(20.dp))

        Section {
            Text("الفقاعة", fontSize = 17.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                if (overlayOn) "الفقاعة مسموح بها" else "تحتاج إذن الظهور فوق التطبيقات",
                fontSize = 14.sp
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    if (!AndroidSettings.canDrawOverlays(context)) {
                        // The system's own page for this one permission, not a custom imitation.
                        val intent = Intent(
                            AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + context.packageName)
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                    } else if (overlayOn) {
                        context.stopService(Intent(context, BubbleService::class.java))
                        overlayOn = false
                    } else {
                        if (Build.VERSION.SDK_INT >= 33) {
                            runCatching {
                                context.startActivity(
                                    Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
                                )
                            }
                        }
                        BubbleService.start(context)
                        overlayOn = true
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Accent)
            ) {
                Text(if (overlayOn) "إخفاء الفقاعة" else "تشغيل الفقاعة")
            }
            Spacer(Modifier.height(6.dp))
            Text("يمكن إخفاؤها في أي وقت من الإشعار.", fontSize = 12.sp)
        }

        Spacer(Modifier.height(16.dp))

        Section {
            Text("عنوان Worker", fontSize = 17.sp)
            Spacer(Modifier.height(6.dp))
            Text(if (saved) "مضبوط" else "غير مضبوط بعد", fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = base,
                onValueChange = { base = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                placeholder = { Text("https://…workers.dev", fontSize = 14.sp) }
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    Settings.setWorkerBase(context, base)
                    base = Settings.workerBase(context)
                    saved = Settings.isConfigured(context)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Accent)
            ) { Text("حفظ") }
        }

        Spacer(Modifier.height(16.dp))

        LinkSheet(modifier = Modifier.fillMaxWidth(), compact = true)

        val recent = remember { mutableStateOf(Recent.all(context)) }
        if (recent.value.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Section {
                Text("آخر ما شغّلت", fontSize = 17.sp)
                Spacer(Modifier.height(6.dp))
                recent.value.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title.take(48),
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(item.link.take(48), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = {
                            Recent.remove(context, item.link)
                            recent.value = Recent.all(context)
                        }) { Text("حذف", color = Accent, fontSize = 13.sp) }
                    }
                }
            }
        }

        if (shared.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text("رابط مستلم: " + shared.take(60), fontSize = 12.sp)
        }
    }
}

@Composable
private fun Section(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(18.dp)
    ) {
        content()
    }
}
