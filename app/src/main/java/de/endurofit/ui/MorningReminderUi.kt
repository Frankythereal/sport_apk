package de.endurofit.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.endurofit.data.Calc
import de.endurofit.morning.MorningReminder

/** Uhrzeit und Tage für die Morgensport-Erinnerung einstellen. */
@Composable
fun MorningReminderDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var c by remember { mutableStateOf(MorningReminder.load(ctx).copy(on = true)) }
    var allowed by remember { mutableStateOf(MorningReminder.allowed(ctx)) }

    fun finish() {
        MorningReminder.save(ctx, c)
        val t = if (c.on) MorningReminder.next(c) else null
        Toast.makeText(ctx, if (t != null) "Bis ${Calc.fmtDateTime(t)} Uhr. Ich freu mich auf dich!" else "Gespeichert ✓", Toast.LENGTH_LONG).show()
        onDismiss()
    }

    val askSave = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = MorningReminder.allowed(ctx)
        if (allowed) finish() else MorningReminder.save(ctx, c)
    }
    val askPreview = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = MorningReminder.allowed(ctx)
        if (allowed) MorningReminder.show(ctx, preview = true)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Deine Morgenzeit") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Erinnerung", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = Ef.Text)
                    Switch(c.on, onCheckedChange = { c = c.copy(on = it) })
                }
                Text(
                    c.timeText, fontFamily = Mono, color = Accent, style = MaterialTheme.typography.displayMedium,
                    modifier = Modifier.clickable {
                        TimePickerDialog(ctx, { _, h, m -> c = c.copy(minute = h * 60 + m) }, c.minute / 60, c.minute % 60, true).show()
                    }.padding(vertical = 6.dp),
                )
                Hint("Uhrzeit antippen zum Ändern")
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MorningReminder.WEEK.forEach { (day, label) ->
                        val sel = day in c.days
                        Box(
                            Modifier.weight(1f).height(44.dp)
                                .background(if (sel) Accent else Ef.PanelHi)
                                .border(1.dp, if (sel) Accent else Ef.Line)
                                .clickable { c = c.copy(days = if (sel) c.days - day else c.days + day) },
                            contentAlignment = Alignment.Center,
                        ) { Text(label, color = if (sel) Color.Black else Ef.Muted, fontWeight = FontWeight.SemiBold, maxLines = 1) }
                    }
                }
                if (c.days.isEmpty()) Hint("Such dir deinen Lieblingstag aus.", Modifier.padding(top = 6.dp))
                if (!allowed) {
                    Hint("Damit ich dich morgens begrüßen kann, erlaube bitte Benachrichtigungen.", Modifier.padding(top = 10.dp))
                    TextButton(onClick = {
                        runCatching { ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)) }
                    }) { Text("Einstellungen öffnen") }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = {
                    if (Build.VERSION.SDK_INT >= 33 && !MorningReminder.allowed(ctx)) askPreview.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else MorningReminder.show(ctx, preview = true)
                }, modifier = Modifier.fillMaxWidth()) { Text("Nachricht ausprobieren") }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(enabled = c.days.isNotEmpty(), onClick = {
                    if (runCatching { ctx.startActivity(MorningReminder.calendarIntent(c)) }.isFailure)
                        Toast.makeText(ctx, "Installiere eine Kalender-App, dann klappt auch das.", Toast.LENGTH_LONG).show()
                }, modifier = Modifier.fillMaxWidth()) { Text("Als Termin in den Kalender") }
            }
        },
        confirmButton = {
            Button(enabled = !c.on || c.days.isNotEmpty(), onClick = {
                if (c.on && Build.VERSION.SDK_INT >= 33 && !MorningReminder.allowed(ctx)) askSave.launch(Manifest.permission.POST_NOTIFICATIONS)
                else finish()
            }) { Text("Speichern") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Zurück") } },
    )
}
