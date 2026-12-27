package de.endurofit.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import de.endurofit.R
import de.endurofit.data.Calc
import de.endurofit.data.HrSample
import de.endurofit.data.Repo
import de.endurofit.data.SOURCE_SENSOR
import de.endurofit.data.Session
import de.endurofit.data.SessionType
import de.endurofit.hr.HrState
import de.endurofit.morning.Cheer
import de.endurofit.morning.MorningReminder
import de.endurofit.morning.MorningStats
import de.endurofit.hr.Recorder
import kotlinx.coroutines.flow.MutableStateFlow

/*
 * Morgensport: 15 Minuten Calisthenics mit 3D-Figur.
 * Figur und Timer laufen als lokale Seite (assets/morgensport), gespeichert wird hier in der App.
 */
object Morning {
    const val MORNING = "morgen"
    const val BACK = "ruecken"
    /** Kürzer geübte Runden werden nicht gespeichert */
    private const val MIN_SECONDS = 180
    /** Ohne Pulssensor: vorsichtig geschätzter Mehrverbrauch über dem Grundumsatz in kcal je kg und Stunde */
    private const val NET_MET = 4.0
    private const val NET_MET_BACK = 1.8

    val open = MutableStateFlow(false)

    /** Gewähltes Training: [MORNING] oder [BACK] */
    @Volatile var program: String = MORNING

    fun show(which: String) {
        program = which
        open.value = true
    }

    /** Stand der Seite – übersteht z. B. das Drehen des Handys */
    @Volatile var pageState: String = ""
    private val samples = ArrayList<HrSample>()
    private var start = 0L
    private var lastTick = 0L
    private var seconds = 0

    fun bpm(): Int = if (HrState.conn.value == HrState.Conn.CONNECTED) HrState.bpm.value else 0

    /** Kommt jede Sekunde, solange der Timer läuft */
    @Synchronized
    fun tick(activeSeconds: Int, state: String) {
        val now = System.currentTimeMillis()
        if (start == 0L) start = now - 1000
        lastTick = now
        seconds = activeSeconds
        pageState = state
        bpm().let { if (it > 0) samples.add(HrSample(now, it)) }
    }

    /** Speichert die Runde (wenn lang genug) und setzt alles zurück. Liefert die ID des Trainings. */
    @Synchronized
    fun finish(complete: Boolean = false): String? {
        val back = program == BACK
        val list = ArrayList(samples)
        val s = if (seconds < (if (complete) 60 else MIN_SECONDS) || start == 0L) null else Session(
            id = (if (back) MorningStats.BACK_PREFIX else MorningStats.ID_PREFIX) + start,
            type = if (back) SessionType.OTHER else SessionType.GYM,
            title = if (back) "Rücken & Haltung" else "Morgensport",
            start = start,
            end = lastTick,
            source = SOURCE_SENSOR,
            samples = list,
            kcal = if (list.size > 60) Calc.sessionKcal(list, Repo.profile.value)
            else (if (back) NET_MET_BACK else NET_MET) * Repo.profile.value.weightKg * seconds / 3600.0,
            note = if (list.size > 60) "" else "Kalorien geschätzt, mit Pulssensor wird es noch genauer",
        )
        samples.clear(); start = 0L; lastTick = 0L; seconds = 0; pageState = ""
        // Läuft gerade eine normale Aufnahme, ist die Zeit dort schon enthalten
        if (s == null || Recorder.live.value != null) return null
        Repo.saveSession(s)
        return s.id
    }
}

/** Kachel für „Heute“ und den Training-Tab: Start, erledigt heute, letzte 7 Tage. */
@Composable
fun MorningTile() {
    val sessions by Repo.sessions.collectAsState()
    val today = Calc.dayStart(System.currentTimeMillis())
    val days = remember(sessions) { MorningStats.days(sessions) }
    val week = (6 downTo 0).map { Calc.addDays(today, -it) }
    val done = today in days
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { MorningReminder.load(ctx) }
    val reminder by MorningReminder.config.collectAsState()
    var edit by remember { mutableStateOf(false) }
    if (edit) MorningReminderDialog(onDismiss = { edit = false })

    Tile(Modifier.fillMaxWidth().padding(bottom = 12.dp), title = "Morgensport", onClick = { Morning.show(Morning.MORNING) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(Cheer.image(today)), null, Modifier.size(width = 96.dp, height = 116.dp), contentScale = ContentScale.Fit)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    BigNumber("15", size = 34, color = Accent)
                    Caps("Minuten", Modifier.padding(start = 6.dp, bottom = 7.dp))
                }
                Text(Cheer.line(today, done), style = MaterialTheme.typography.bodyMedium, color = Ef.Text)
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    week.forEach { d ->
                        Box(
                            Modifier.size(13.dp)
                                .then(if (d in days) Modifier.background(Accent) else Modifier.border(1.dp, if (d == today) Accent else Ef.Line))
                        )
                    }
                }
                Hint(Cheer.streak(MorningStats.streak(days, today), done), Modifier.padding(top = 5.dp))
            }
        }
        if (!done) Button(onClick = { Morning.show(Morning.MORNING) }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Text("LOS GEHT'S  ▶", fontWeight = FontWeight.SemiBold)
        }
        FilledTonalButton(onClick = { edit = true }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text(if (reminder.on) "⏰ ${reminder.timeText} · ${reminder.daysText}" else "⏰ Morgenzeit einstellen", maxLines = 1)
        }
    }
}

/** Kachel „Rücken & Haltung“: Ausgleich zu viel Sitzen, gegen Hohlkreuz. */
@Composable
fun BackTile() {
    val sessions by Repo.sessions.collectAsState()
    val today = Calc.dayStart(System.currentTimeMillis())
    val days = remember(sessions) { MorningStats.days(sessions, MorningStats.BACK_PREFIX) }
    val n = (0..6).count { Calc.addDays(today, -it) in days }
    Tile(Modifier.fillMaxWidth().padding(bottom = 12.dp), title = "Rücken & Haltung", onClick = { Morning.show(Morning.BACK) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.ruecken), null, Modifier.size(width = 120.dp, height = 84.dp), contentScale = ContentScale.Crop)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    BigNumber("10", size = 30, color = Accent)
                    Caps("Minuten", Modifier.padding(start = 6.dp, bottom = 6.dp))
                }
                Text("Dein Ausgleich zum Sitzen, gut gegen Hohlkreuz", style = MaterialTheme.typography.bodyMedium, color = Ef.Text)
                Hint(
                    when {
                        today in days -> "Heute geschafft, dein Rücken sagt danke!"
                        n > 0 -> "${n}× in den letzten 7 Tagen, stark!"
                        else -> "Dein Rücken freut sich auf dich."
                    },
                    Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

/** Global: Training bildschirmfüllend anzeigen. */
@Composable
fun MorningHost() {
    val open by Morning.open.collectAsState()
    if (open) MorningPlayer()
}

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
private fun MorningPlayer() {
    val ctx = LocalContext.current

    fun leave() {
        if (!Morning.open.value) return
        val id = Morning.finish()
        Morning.open.value = false
        if (id != null) Toast.makeText(ctx, "Super! Dein Training ist gespeichert", Toast.LENGTH_SHORT).show()
    }

    val web = remember {
        WebView(ctx).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            keepScreenOn = true
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.textZoom = 100
            // Nur die eigene Seite läuft hier drin, Links gehen in den Browser bzw. die YouTube-App
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    if (request.url.scheme != "https") return true
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, request.url)) }
                    return true
                }
            }
            val view = this
            addJavascriptInterface(object {
                @JavascriptInterface fun load(): String = Morning.pageState
                @JavascriptInterface fun bpm(): Int = Morning.bpm()
                @JavascriptInterface fun progress(seconds: Int, state: String) = Morning.tick(seconds, state)
                @JavascriptInterface fun start(): String = Morning.program
                @JavascriptInterface fun program(name: String) { Morning.program = name }
                @JavascriptInterface fun finished(seconds: Int, complete: Boolean) {
                    // Gleich hier abschließen, damit ein Wechsel des Trainings danach sauber neu beginnt
                    val id = Morning.finish(complete)
                    if (id != null) view.post { Toast.makeText(ctx, "Stark! Dein Training ist gespeichert ✓", Toast.LENGTH_LONG).show() }
                }
                @JavascriptInterface fun close() { view.post { leave() } }
            }, "EnduroFit")
            loadUrl("file:///android_asset/morgensport/index.html")
        }
    }

    // Verlässt du die App, hält der Timer an
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_PAUSE) web.onPause() else if (e == Lifecycle.Event.ON_RESUME) web.onResume()
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    // Zurück: erst zur Übersicht, dann schließen
    BackHandler { web.evaluateJavascript("window.zurueck?zurueck():false") { if (it != "true") leave() } }

    Box(Modifier.fillMaxSize().background(Ef.Ink).systemBarsPadding()) {
        AndroidView(factory = { web }, modifier = Modifier.fillMaxSize(), onRelease = { it.destroy() })
    }
}
