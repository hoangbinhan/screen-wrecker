package com.hoangbinhan.screenwrecker

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.hoangbinhan.screenwrecker.core.WeaponId
import com.hoangbinhan.screenwrecker.overlay.Icon
import com.hoangbinhan.screenwrecker.overlay.WeaponBar
import com.hoangbinhan.screenwrecker.overlay.WeaponIcons
import com.hoangbinhan.screenwrecker.service.WreckService
import com.hoangbinhan.screenwrecker.settings.WreckPrefs
import com.hoangbinhan.screenwrecker.ui.Ember
import com.hoangbinhan.screenwrecker.ui.Ink
import com.hoangbinhan.screenwrecker.ui.InkDim
import com.hoangbinhan.screenwrecker.ui.Night
import com.hoangbinhan.screenwrecker.ui.Panel
import com.hoangbinhan.screenwrecker.ui.PanelHigh
import com.hoangbinhan.screenwrecker.ui.Spark
import com.hoangbinhan.screenwrecker.ui.WreckTheme
import java.text.NumberFormat

class MainActivity : ComponentActivity() {

    private lateinit var prefs: WreckPrefs

    /** Bumped on every resume so the screen re-reads permission, running state and hit count. */
    private var resumeTick by mutableIntStateOf(0)

    /** Set when the user tapped Start and was sent to the overlay settings. */
    private var startAfterPermission = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        prefs = WreckPrefs(this)
        setContent {
            WreckTheme {
                MainScreen(
                    prefs = prefs,
                    tick = resumeTick,
                    onStart = ::launchOverlay,
                    onAskPermission = ::openOverlaySettings,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
        if (startAfterPermission) {
            startAfterPermission = false
            if (Settings.canDrawOverlays(this)) {
                launchOverlay()
            } else {
                Toast.makeText(this, R.string.perm_missing, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun openOverlaySettings() {
        startAfterPermission = true
        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
            } catch (_: ActivityNotFoundException) {
                startAfterPermission = false
                openAppDetails(this)
            }
        }
    }

    /** Starts the overlay service, then sends the user to their real home screen. */
    private fun launchOverlay() {
        if (!Settings.canDrawOverlays(this)) return
        WreckService.start(this)
        val home = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(home)
        } catch (_: ActivityNotFoundException) {
            moveTaskToBack(true)
        }
    }

    companion object {
        fun openAppDetails(context: Context) {
            try {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            } catch (_: ActivityNotFoundException) {
            }
        }

        /** MIUI / HyperOS keep "pop-up windows while running in background" on a separate page. */
        fun openXiaomiPermissions(context: Context) {
            val miui = Intent("miui.intent.action.APP_PERM_EDITOR")
                .putExtra("extra_pkgname", context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(miui)
            } catch (_: Exception) {
                openAppDetails(context)
            }
        }

        val isXiaomiFamily: Boolean
            get() = Build.MANUFACTURER.lowercase().let { it.contains("xiaomi") || it.contains("redmi") || it.contains("poco") }
    }
}

@Composable
private fun MainScreen(
    prefs: WreckPrefs,
    tick: Int,
    onStart: () -> Unit,
    onAskPermission: () -> Unit,
) {
    val context = LocalContext.current
    // Re-read live state whenever the activity resumes.
    val running = remember(tick) { WreckService.isRunning }
    val totalHits = remember(tick) { prefs.totalHits }
    var runningNow by remember(tick) { mutableStateOf(running) }
    var soundOn by remember { mutableStateOf(prefs.soundOn) }
    var vibrationOn by remember { mutableStateOf(prefs.vibrationOn) }
    var showPermissionDialog by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        // Whatever the answer, carry on: the notification is a convenience, not a requirement.
        if (Settings.canDrawOverlays(context)) onStart() else showPermissionDialog = true
    }

    fun startPressed() {
        val needsNotif = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        when {
            needsNotif -> notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            Settings.canDrawOverlays(context) -> onStart()
            else -> showPermissionDialog = true
        }
    }

    Surface(color = Night, modifier = Modifier) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Header()
            Spacer(Modifier.height(20.dp))

            if (runningNow) {
                Text(stringResource(R.string.main_running), color = Spark, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        WreckService.stop(context)
                        runningNow = false
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text(stringResource(R.string.main_stop)) }
                Spacer(Modifier.height(10.dp))
            }
            Button(
                onClick = { startPressed() },
                modifier = Modifier.fillMaxWidth().height(60.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Ember),
            ) {
                Text(stringResource(R.string.main_start), fontSize = 19.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(22.dp))
            SectionTitle(stringResource(R.string.main_weapons))
            WeaponGrid()

            Spacer(Modifier.height(22.dp))
            SectionTitle(stringResource(R.string.main_how_title))
            Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HowLine("1", stringResource(R.string.main_how_1))
                    HowLine("2", stringResource(R.string.main_how_2))
                    HowLine("3", stringResource(R.string.main_how_3))
                }
            }

            if (MainActivity.isXiaomiFamily) {
                Spacer(Modifier.height(14.dp))
                Card(colors = CardDefaults.cardColors(containerColor = PanelHigh)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.xiaomi_title), color = Ink, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(stringResource(R.string.xiaomi_text), color = InkDim, style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { MainActivity.openXiaomiPermissions(context) }) {
                            Text(stringResource(R.string.xiaomi_open), color = Ember)
                        }
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            SectionTitle(stringResource(R.string.main_settings))
            Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    SwitchRow(stringResource(R.string.main_sound), soundOn) {
                        soundOn = it
                        prefs.soundOn = it
                        WreckService.refreshSettings(context)
                    }
                    SwitchRow(stringResource(R.string.main_vibration), vibrationOn) {
                        vibrationOn = it
                        prefs.vibrationOn = it
                        WreckService.refreshSettings(context)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                stringResource(R.string.main_total_hits, NumberFormat.getIntegerInstance().format(totalHits)),
                color = Spark,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            Text(
                stringResource(R.string.main_footer),
                color = InkDim,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionDialog = false },
            title = { Text(stringResource(R.string.perm_title)) },
            text = { Text(stringResource(R.string.perm_text)) },
            confirmButton = {
                TextButton(onClick = {
                    showPermissionDialog = false
                    onAskPermission()
                }) { Text(stringResource(R.string.perm_open), color = Ember) }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionDialog = false }) { Text(stringResource(R.string.perm_cancel)) }
            },
            containerColor = PanelHigh,
        )
    }
}

@Composable
private fun Header() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconBox(Icon.HAMMER, 56.dp, Ember.toArgb())
        Spacer(Modifier.width(14.dp))
        Column {
            Text(stringResource(R.string.app_name), color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black)
            Text(stringResource(R.string.main_tagline), color = InkDim, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text.uppercase(),
        color = InkDim,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
private fun WeaponGrid() {
    val weapons = WeaponId.entries
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        weapons.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { w ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Panel)
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                    ) {
                        IconBox(Icon.of(w), 40.dp, Ink.toArgb())
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(WeaponBar.nameRes(w)),
                            color = Ink,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            lineHeight = 14.sp,
                        )
                        Text(
                            stringResource(if (w.mode == com.hoangbinhan.screenwrecker.core.FireMode.TAP) R.string.hint_tap else R.string.hint_hold),
                            color = InkDim,
                            fontSize = 10.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun IconBox(icon: Icon, size: androidx.compose.ui.unit.Dp, color: Int) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        Canvas(Modifier.size(size)) {
            drawIntoCanvas { canvas ->
                WeaponIcons.drawCached(canvas.nativeCanvas, icon, this.size.width / 2f, this.size.height / 2f, this.size.minDimension, color)
            }
        }
    }
}

@Composable
private fun HowLine(number: String, text: String) {
    Row {
        Text(number, color = Ember, fontWeight = FontWeight.Bold, modifier = Modifier.width(22.dp))
        Text(text, color = Ink, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        Text(label, color = Ink, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
