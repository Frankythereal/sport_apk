package de.endurofit.klaus

import de.endurofit.data.*
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.round

/**
 * Was Klaus bekommt: Tageswerte (so gerechnet, wie die App sie selbst zeigt), Trainings, Essen und Ziele.
 * Bewusst nicht dabei: GPS-Strecken, EKG, Krankheitstage, Präparate und alle Zugangsschlüssel.
 */
object KlausData {
    private val TAG = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val ZEIT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")
    private fun wann(t: Long) = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault())
    private fun r(v: Double, stellen: Int = 0): Double {
        val f = if (stellen == 0) 1.0 else if (stellen == 1) 10.0 else 100.0
        return round(v * f) / f
    }

    fun build(): JSONObject {
        val sessions = Repo.sessions.value
        val food = Repo.food.value
        val water = Repo.water.value
        val steps = Repo.steps.value
        val sleep = Repo.sleep.value
        val weights = Repo.weights.value
        val dayHr = Repo.dayHr.value
        val recovery = Repo.recovery.value
        val p = Repo.profile.value
        val g = Repo.goals.value

        // Je Tag vorsortieren, sonst würde jeder Tag alle Listen durchsuchen
        fun day(t: Long) = Calc.dayStart(t)
        val foodBy = food.groupBy { day(it.t) }
        val waterBy = water.groupBy { day(it.t) }
        val sessionsBy = sessions.groupBy { day(it.start) }
        val sleepBy = sleep.groupBy { day(it.end) }
        val weightBy = weights.groupBy { day(it.t) }
        val days = (foodBy.keys + waterBy.keys + sessionsBy.keys + sleepBy.keys + weightBy.keys +
            (steps.keys + dayHr.keys + recovery.keys).map { day(it) }).toSortedSet()

        val tage = JSONArray()
        for (d in days) {
            val f = foodBy[d].orEmpty()
            val w = waterBy[d].orEmpty()
            val s = Analysis.day(d, sessionsBy[d].orEmpty(), f, w, steps, sleepBy[d].orEmpty(), p, g)
            val o = JSONObject().put("tag", wann(d).format(TAG))
            if (s.steps > 0) o.put("schritte", s.steps)
            if (s.steps > 0 || s.sessions.isNotEmpty()) {
                o.put("verbrauch", r(s.burned))
                o.put("aktiv", s.activeMs / 60_000)
            }
            s.sleep?.let { o.put("schlaf", r(it.asleepMs / 3_600_000.0, 2)) }
            if (f.isNotEmpty()) {
                o.put("gegessen", r(s.eaten)); o.put("eiweiss", r(s.protein))
                o.put("kohlenhydrate", r(f.sumOf { it.carbs })); o.put("fett", r(f.sumOf { it.fat }))
            }
            if (w.isNotEmpty()) o.put("getrunken", r(s.waterMl / 1000.0, 2))
            weightBy[d]?.let { list ->
                val e = list.maxBy { it.t }
                o.put("gewicht", r(e.kg, 1))
                e.fatPct?.let { o.put("koerperfett", r(it, 1)) }
                e.musclePct?.let { o.put("muskeln", r(it, 1)) }
            }
            dayHr[d]?.resting?.let { o.put("ruhepuls", it) }
            recovery[d]?.let { x ->
                x.hrv?.let { o.put("hrv", r(it)) }
                x.status?.let { o.put("erholung", it) }
                x.sleepScore?.let { o.put("schlafwert", it) }
            }
            if (o.length() > 1) tage.put(o)
        }

        val training = JSONArray()
        for (s in sessions) training.put(JSONObject().apply {
            put("id", s.id); put("typ", s.type.label); put("titel", s.title)
            put("start", wann(s.start).format(ZEIT)); put("ende", wann(s.end).format(ZEIT))
            put("kcal", r(s.kcal))
            if (s.samples.isNotEmpty()) { put("puls", s.avgBpm); put("pulsmax", s.maxBpm) }
            put("aktiv", Analysis.activeMs(s, p.effectiveMaxHr) / 60_000)
            s.distanceM?.let { put("km", r(it / 1000, 1)) }
            s.ascentM?.let { put("hoehe", r(it)) }
            if (s.sets.isNotEmpty()) put("uebungen", JSONArray().also { a ->
                s.sets.groupBy { it.exercise }.forEach { (name, sets) ->
                    a.put(name + " " + sets.joinToString(", ") { "${it.reps}×" + (if (it.weightKg > 0) Calc.fmtNum(it.weightKg, 1).removeSuffix(",0") + " kg" else "") })
                }
            })
            if (s.note.isNotBlank()) put("notiz", s.note)
        })

        val essen = JSONArray()
        for (e in food) essen.put(JSONObject().apply {
            put("id", e.id); put("zeit", wann(e.t).format(ZEIT)); put("name", e.name)
            put("kcal", r(e.kcal)); put("eiweiss", r(e.protein, 1)); put("kohlenhydrate", r(e.carbs, 1)); put("fett", r(e.fat, 1))
        })

        return JSONObject().put("tage", tage).put("training", training).put("essen", essen).put("ziele", JSONObject().apply {
            put("schritte", g.steps); put("schlaf", g.sleepHours)
            put("getrunken", r(Analysis.waterGoal(g, p, 0) / 1000.0, 2)); put("eiweiss", r(Analysis.proteinGoal(g, p)))
        })
    }
}
