package com.wellsey.stillon.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

/** Every plan found so far, saved in a small file on the phone. */
object PlanStore {
    private var file: File? = null
    private val _plans = MutableStateFlow<List<Plan>>(emptyList())
    val plans: StateFlow<List<Plan>> = _plans

    @Synchronized
    fun init(ctx: Context) {
        if (file != null) return
        val f = File(ctx.filesDir, "plans.json")
        file = f
        _plans.value = try {
            if (f.exists()) fromJson(JSONArray(f.readText())) else emptyList()
        } catch (e: Exception) {
            Log.w("StillOn", "Couldn't read saved plans", e)
            emptyList()
        }
    }

    fun get(id: Long): Plan? = _plans.value.firstOrNull { it.id == id }

    @Synchronized
    fun add(plan: Plan) {
        save(_plans.value + plan)
    }

    /** Changes one plan; returns the changed plan, or null if it's gone. */
    @Synchronized
    fun update(id: Long, change: (Plan) -> Plan): Plan? {
        var result: Plan? = null
        save(_plans.value.map { p ->
            if (p.id == id) change(p).copy(updated = System.currentTimeMillis()).also { result = it } else p
        })
        return result
    }

    @Synchronized
    fun remove(id: Long) = save(_plans.value.filterNot { it.id == id })

    @Synchronized
    fun clearDismissed() = save(_plans.value.filterNot { it.review == Review.Dismissed })

    @Synchronized
    fun clearAll() = save(emptyList())

    /**
     * The plan a new message in this chat is most likely talking about: the latest one that
     * isn't dismissed and hasn't happened yet (or has no day and was found in the last two days).
     */
    fun openPlanFor(source: Source, chat: String, now: Long, today: LocalDate): Plan? =
        _plans.value
            .filter { it.source == source && it.chat == chat && it.review != Review.Dismissed }
            .filter { p ->
                val d = p.date
                if (d != null) !d.isBefore(today) && now - p.created < 30L * DAY
                else now - p.created < 2 * DAY
            }
            .maxByOrNull { it.updated }

    private const val DAY = 24L * 60 * 60 * 1000

    // ---------- Saving ----------

    private fun save(list: List<Plan>) {
        // Keep the file small: forget dismissed plans and anything over 90 days old
        val cutoff = System.currentTimeMillis() - 90 * DAY
        val kept = list.filter { it.updated > cutoff }.sortedBy { it.created }
        _plans.value = kept
        val f = file ?: return
        try {
            val tmp = File(f.parentFile, "plans.json.tmp")
            tmp.writeText(toJson(kept).toString())
            tmp.renameTo(f)
        } catch (e: Exception) {
            Log.w("StillOn", "Couldn't save plans", e)
        }
    }

    private fun toJson(list: List<Plan>) = JSONArray().apply {
        list.forEach { p ->
            put(JSONObject().apply {
                put("id", p.id)
                put("source", p.source.name)
                put("pkg", p.pkg)
                put("chat", p.chat)
                put("title", p.title)
                put("activity", p.activity ?: JSONObject.NULL)
                put("date", p.date?.toString() ?: JSONObject.NULL)
                put("time", p.time?.toString() ?: JSONObject.NULL)
                put("place", p.place ?: JSONObject.NULL)
                put("review", p.review.name)
                put("status", p.status.name)
                put("note", p.note ?: JSONObject.NULL)
                put("created", p.created)
                put("updated", p.updated)
                put("eventId", p.eventId ?: JSONObject.NULL)
                put("lines", JSONArray().apply {
                    p.lines.forEach { l ->
                        put(JSONObject().put("sender", l.sender).put("text", l.text).put("at", l.at))
                    }
                })
            })
        }
    }

    private fun fromJson(arr: JSONArray): List<Plan> = (0 until arr.length()).mapNotNull { i ->
        try {
            val o = arr.getJSONObject(i)
            val linesArr = o.optJSONArray("lines") ?: JSONArray()
            Plan(
                id = o.getLong("id"),
                source = Source.valueOf(o.getString("source")),
                pkg = o.optString("pkg"),
                chat = o.getString("chat"),
                title = o.getString("title"),
                activity = o.str("activity"),
                date = o.str("date")?.let { LocalDate.parse(it) },
                time = o.str("time")?.let { LocalTime.parse(it) },
                place = o.str("place"),
                lines = (0 until linesArr.length()).map { j ->
                    val l = linesArr.getJSONObject(j)
                    Line(l.getString("sender"), l.getString("text"), l.getLong("at"))
                },
                review = Review.valueOf(o.getString("review")),
                status = Status.valueOf(o.getString("status")),
                note = o.str("note"),
                created = o.getLong("created"),
                updated = o.getLong("updated"),
                eventId = if (o.isNull("eventId")) null else o.getLong("eventId"),
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun JSONObject.str(key: String): String? = if (isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }
}
