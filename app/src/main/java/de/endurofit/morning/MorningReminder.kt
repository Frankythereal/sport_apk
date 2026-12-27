package de.endurofit.morning

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.CalendarContract
import android.util.Log
import androidx.core.content.ContextCompat
import de.endurofit.MainActivity
import de.endurofit.R
import de.endurofit.data.Calc
import de.endurofit.data.Repo
import de.endurofit.data.Session
import de.endurofit.data.Sick
import de.endurofit.widget.WidgetLinks
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Calendar

/** Fortschritt beim Morgensport. */
object MorningStats {
    const val ID_PREFIX = "morning_"
    const val BACK_PREFIX = "back_"

    fun days(sessions: List<Session>, prefix: String = ID_PREFIX): Set<Long> =
        sessions.filter { it.id.startsWith(prefix) }.map { Calc.dayStart(it.start) }.toSet()

    /** Tage in Folge; heute zählt mit, sobald es geschafft ist. */
    fun streak(days: Set<Long>, today: Long): Int {
        var d = if (today in days) today else Calc.addDays(today, -1)
        var n = 0
        while (d in days) { n++; d = Calc.addDays(d, -1) }
        return n
    }
}

/** Aufmunternde Sätze. Grundsatz: immer freundlich, nie Vorwurf oder schlechtes Gewissen. */
object Cheer {
    private val go = listOf(
        "Guten Morgen! 15 Minuten nur für dich.",
        "Heute wird ein guter Tag. Fang ihn stark an!",
        "Dein Körper freut sich schon auf dich.",
        "Musik an, los geht's!",
        "Jede Wiederholung macht dich stärker.",
        "15 Minuten, und du strahlst den ganzen Tag.",
        "Du kannst das. Und es macht Spaß!",
        "Kleiner Start, großes Gefühl danach.",
        "Frische Energie wartet auf dich.",
        "Stark in den Tag, stark auf der Enduro.",
        "Einmal strecken, lächeln, loslegen!",
        "Heute schenkst du dir 15 gute Minuten.",
        "Du wirst dich danach großartig fühlen.",
        "Dein bester Moment des Morgens beginnt jetzt.",
    )
    private val done = listOf(
        "Geschafft! Du bist großartig.",
        "Stark gemacht! Genieß deinen Tag.",
        "Was für ein Start in den Tag!",
        "Erledigt! Darauf kannst du stolz sein.",
        "Bravo! Dein Körper sagt danke.",
    )

    private fun idx(day: Long) = Calendar.getInstance().apply { timeInMillis = day }.get(Calendar.DAY_OF_YEAR)

    fun line(day: Long, isDone: Boolean): String = if (isDone) done[idx(day) % done.size] else go[idx(day) % go.size]

    fun streak(n: Int, isDone: Boolean): String = when {
        n >= 2 && isDone -> "$n Tage in Folge, weiter so!"
        n >= 2 -> "$n Tage in Folge, heute wird Tag ${n + 1}!"
        isDone -> "Der erste Tag deiner neuen Serie!"
        n == 1 -> "Gestern stark, heute wieder!"
        else -> "Heute startet deine Serie."
    }

    /** Jeden Tag eine andere Übung als Bild */
    fun image(day: Long): Int = when (idx(day) % 4) {
        0 -> R.drawable.morgensport
        1 -> R.drawable.morgensport_2
        2 -> R.drawable.morgensport_3
        else -> R.drawable.morgensport_4
    }
}

/** Einstellbare Erinnerung: Uhrzeit und Wochentage. */
object MorningReminder {
    private const val NOTIF_ID = 77
    private const val CHANNEL = "morning"
    const val ACTION_FIRE = "de.endurofit.morning.FIRE"
    const val ACTION_LATER = "de.endurofit.morning.LATER"

    /** [days]: Calendar.MONDAY usw. */
    data class Config(val on: Boolean = false, val minute: Int = 7 * 60, val days: Set<Int> = ALL_DAYS) {
        val timeText: String get() = String.format("%d:%02d", minute / 60, minute % 60)
        val daysText: String
            get() = when (days) {
                ALL_DAYS -> "jeden Tag"
                WEEKDAYS -> "Mo–Fr"
                setOf(Calendar.SATURDAY, Calendar.SUNDAY) -> "am Wochenende"
                else -> WEEK.filter { it.first in days }.joinToString(", ") { it.second }
            }
    }

    val WEEK = listOf(
        Calendar.MONDAY to "Mo", Calendar.TUESDAY to "Di", Calendar.WEDNESDAY to "Mi", Calendar.THURSDAY to "Do",
        Calendar.FRIDAY to "Fr", Calendar.SATURDAY to "Sa", Calendar.SUNDAY to "So",
    )
    val ALL_DAYS = WEEK.map { it.first }.toSet()
    val WEEKDAYS = ALL_DAYS - setOf(Calendar.SATURDAY, Calendar.SUNDAY)

    val config = MutableStateFlow(Config())

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("morning", Context.MODE_PRIVATE)

    fun load(ctx: Context): Config {
        val p = prefs(ctx)
        val c = Config(
            p.getBoolean("on", false), p.getInt("minute", 7 * 60),
            p.getStringSet("days", null)?.mapNotNull { it.toIntOrNull() }?.toSet() ?: ALL_DAYS,
        )
        config.value = c
        return c
    }

    fun save(ctx: Context, c: Config) {
        prefs(ctx).edit().putBoolean("on", c.on).putInt("minute", c.minute)
            .putStringSet("days", c.days.map { it.toString() }.toSet()).apply()
        config.value = c
        schedule(ctx)
    }

    private fun pi(ctx: Context, action: String, code: Int) = PendingIntent.getBroadcast(
        ctx, code, Intent(ctx, MorningReceiver::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Nächster Termin nach [from] oder null, wenn kein Tag gewählt ist. */
    fun next(c: Config, from: Long = System.currentTimeMillis()): Long? {
        for (i in 0..7) {
            val cal = Calendar.getInstance().apply {
                timeInMillis = from; add(Calendar.DAY_OF_YEAR, i)
                set(Calendar.HOUR_OF_DAY, c.minute / 60); set(Calendar.MINUTE, c.minute % 60); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            if (cal.timeInMillis > from + 5_000 && cal.get(Calendar.DAY_OF_WEEK) in c.days) return cal.timeInMillis
        }
        return null
    }

    fun schedule(ctx: Context) {
        val c = load(ctx)
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        am.cancel(pi(ctx, ACTION_FIRE, 770))
        if (!c.on) { am.cancel(pi(ctx, ACTION_FIRE, 771)); return }
        next(c)?.let { set(am, it, pi(ctx, ACTION_FIRE, 770)) }
    }

    /** Pünktlich, auch wenn das Handy nachts im Tiefschlaf ist. */
    private fun set(am: AlarmManager, t: Long, p: PendingIntent) {
        try {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, p)
                return
            }
        } catch (e: SecurityException) {
            Log.w("MorningReminder", "Genauer Wecker nicht erlaubt", e)
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, p)
    }

    fun later(ctx: Context) {
        cancel(ctx)
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        set(am, System.currentTimeMillis() + 10 * 60_000L, pi(ctx, ACTION_FIRE, 771))
    }

    fun cancel(ctx: Context) { ctx.getSystemService(NotificationManager::class.java)?.cancel(NOTIF_ID) }

    fun allowed(ctx: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            ctx.getSystemService(NotificationManager::class.java)?.areNotificationsEnabled() == true

    /** [preview] zeigt die Nachricht zum Ausprobieren in jedem Fall. */
    fun show(ctx: Context, preview: Boolean = false) {
        Repo.init(ctx)
        if (!allowed(ctx)) return
        val today = Calc.dayStart(System.currentTimeMillis())
        val days = MorningStats.days(Repo.sessions.value)
        // Schon geschafft oder krank: dann ist Ruhe genau richtig
        if (!preview && (today in days || Sick.isSickDay(Repo.sick.value, today))) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Morgensport", NotificationManager.IMPORTANCE_HIGH))
        }
        val open = PendingIntent.getActivity(
            ctx, 772,
            Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_VIEW)
                .setData(Uri.parse("endurofit://widget/morning")).putExtra(WidgetLinks.EXTRA, "morning"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = Cheer.streak(MorningStats.streak(days, today), false)
        val n = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_heart)
            .setColor(0xFF59EBD8.toInt())
            .setLargeIcon(BitmapFactory.decodeResource(ctx.resources, Cheer.image(today)))
            .setContentTitle("☀️ " + Cheer.line(today, false))
            .setContentText(text)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(Notification.Action.Builder(null, "Los geht's", open).build())
            .addAction(Notification.Action.Builder(null, "In 10 Minuten", pi(ctx, ACTION_LATER, 773)).build())
            .build()
        nm.notify(NOTIF_ID, n)
    }

    /** Öffnet die Kalender-App mit einem fertigen Serientermin zum Bestätigen. */
    fun calendarIntent(c: Config): Intent {
        val codes = mapOf(
            Calendar.MONDAY to "MO", Calendar.TUESDAY to "TU", Calendar.WEDNESDAY to "WE", Calendar.THURSDAY to "TH",
            Calendar.FRIDAY to "FR", Calendar.SATURDAY to "SA", Calendar.SUNDAY to "SU",
        )
        val start = next(c) ?: System.currentTimeMillis()
        return Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.Events.TITLE, "☀️ Morgensport")
            .putExtra(CalendarContract.Events.DESCRIPTION, "15 gute Minuten nur für dich. Du schaffst das!")
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, start + 15 * 60_000L)
            .putExtra(CalendarContract.Events.RRULE, "FREQ=WEEKLY;BYDAY=" + WEEK.filter { it.first in c.days }.joinToString(",") { codes.getValue(it.first) })
            .putExtra(CalendarContract.Events.AVAILABILITY, CalendarContract.Events.AVAILABILITY_FREE)
    }
}

class MorningReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            MorningReminder.ACTION_LATER -> MorningReminder.later(ctx)
            MorningReminder.ACTION_FIRE -> try {
                MorningReminder.show(ctx)
                de.endurofit.widget.Widgets.updateAll(ctx)
            } finally {
                MorningReminder.schedule(ctx)
            }
        }
    }
}
