package app.buildlog.maintenance

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

const val DAY_MS = 24L * 60 * 60 * 1000
const val FREE_PROPERTIES = 2

data class Property(val id: String, val name: String, val address: String)

data class MTask(
    val id: String,
    val propertyId: String,
    val title: String,
    val category: String,
    val dueMillis: Long,
    val repeatDays: Int,
    val notes: String,
)

data class HistoryItem(
    val id: String,
    val propertyId: String,
    val title: String,
    val category: String,
    val doneMillis: Long,
)

/** Tiny offline JSON store. Everything stays on the device. */
class Store(private val ctx: Context, private val demo: Boolean = false) {
    val properties = mutableStateListOf<Property>()
    val tasks = mutableStateListOf<MTask>()
    val history = mutableStateListOf<HistoryItem>()

    private val file get() = File(ctx.filesDir, "data.json")

    init {
        if (demo) seedDemo() else load()
    }

    /** Sample data for store screenshots (launch extra demo=true). Never written to disk. */
    private fun seedDemo() {
        val now = System.currentTimeMillis()
        val a = Property(newId(), "Maple Court", "120 King St W")
        val b = Property(newId(), "Oak Tower", "45 Bay St")
        properties.addAll(listOf(a, b))
        tasks.add(MTask(newId(), a.id, "Fire alarm test", "Fire safety", now - 2 * DAY_MS, 30, ""))
        tasks.add(MTask(newId(), a.id, "Boiler service", "HVAC", now + 8 * DAY_MS, 365, "Call ABC Heating"))
        tasks.add(MTask(newId(), a.id, "Gutter cleaning", "Roof & exterior", now + 20 * DAY_MS, 180, ""))
        tasks.add(MTask(newId(), b.id, "Elevator inspection", "Elevator", now + 5 * DAY_MS, 365, ""))
        history.add(HistoryItem(newId(), a.id, "HVAC filter change", "HVAC", now - 3 * DAY_MS))
        history.add(HistoryItem(newId(), a.id, "Sprinkler check", "Fire safety", now - 12 * DAY_MS))
    }

    private fun newId() = UUID.randomUUID().toString()

    fun addProperty(name: String, address: String) {
        properties.add(Property(newId(), name.trim(), address.trim()))
        save()
    }

    fun deleteProperty(id: String) {
        properties.removeAll { it.id == id }
        tasks.removeAll { it.propertyId == id }
        history.removeAll { it.propertyId == id }
        save()
    }

    fun addTask(propertyId: String, title: String, category: String, dueMillis: Long, repeatDays: Int, notes: String) {
        tasks.add(MTask(newId(), propertyId, title.trim(), category, dueMillis, repeatDays, notes.trim()))
        save()
    }

    fun deleteTask(id: String) {
        tasks.removeAll { it.id == id }
        save()
    }

    /** Marks a task done: logs it, then either reschedules (recurring) or removes it. */
    fun completeTask(task: MTask) {
        val now = System.currentTimeMillis()
        history.add(0, HistoryItem(newId(), task.propertyId, task.title, task.category, now))
        val idx = tasks.indexOfFirst { it.id == task.id }
        if (idx >= 0) {
            if (task.repeatDays > 0) {
                tasks[idx] = task.copy(dueMillis = now + task.repeatDays * DAY_MS)
            } else {
                tasks.removeAt(idx)
            }
        }
        save()
    }

    fun overdueCount(propertyId: String): Int {
        val now = System.currentTimeMillis()
        return tasks.count { it.propertyId == propertyId && it.dueMillis < now }
    }

    private fun save() {
        if (demo) return
        val root = JSONObject()
        root.put("properties", JSONArray().apply {
            properties.forEach {
                put(JSONObject().put("id", it.id).put("name", it.name).put("address", it.address))
            }
        })
        root.put("tasks", JSONArray().apply {
            tasks.forEach {
                put(
                    JSONObject().put("id", it.id).put("propertyId", it.propertyId).put("title", it.title)
                        .put("category", it.category).put("due", it.dueMillis).put("repeat", it.repeatDays)
                        .put("notes", it.notes)
                )
            }
        })
        root.put("history", JSONArray().apply {
            history.take(500).forEach {
                put(
                    JSONObject().put("id", it.id).put("propertyId", it.propertyId).put("title", it.title)
                        .put("category", it.category).put("done", it.doneMillis)
                )
            }
        })
        val tmp = File(ctx.filesDir, "data.json.tmp")
        tmp.writeText(root.toString())
        tmp.renameTo(file)
    }

    private fun load() {
        if (!file.exists()) return
        try {
            val root = JSONObject(file.readText())
            root.optJSONArray("properties")?.let { a ->
                for (i in 0 until a.length()) {
                    val o = a.getJSONObject(i)
                    properties.add(Property(o.getString("id"), o.getString("name"), o.optString("address")))
                }
            }
            root.optJSONArray("tasks")?.let { a ->
                for (i in 0 until a.length()) {
                    val o = a.getJSONObject(i)
                    tasks.add(
                        MTask(
                            o.getString("id"), o.getString("propertyId"), o.getString("title"),
                            o.optString("category", "General"), o.getLong("due"), o.optInt("repeat", 0),
                            o.optString("notes")
                        )
                    )
                }
            }
            root.optJSONArray("history")?.let { a ->
                for (i in 0 until a.length()) {
                    val o = a.getJSONObject(i)
                    history.add(
                        HistoryItem(
                            o.getString("id"), o.getString("propertyId"), o.getString("title"),
                            o.optString("category", "General"), o.getLong("done")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // Corrupt file: start clean rather than crash.
        }
    }
}
