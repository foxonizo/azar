package ir.timeir.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import ir.timeir.domain.planner.Anniversary
import ir.timeir.domain.planner.MemoryItem
import ir.timeir.domain.planner.PlannerData
import ir.timeir.domain.planner.TaskColor
import ir.timeir.domain.planner.TaskItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

private val Context.plannerDataStore by preferencesDataStore(name = "planner")

/**
 * Stores the whole planner (tasks, memories, anniversaries) as one JSON document
 * in a Preferences DataStore. The data set is small and always read as a whole,
 * so a document is simpler than a relational database and needs no annotation
 * processor; see DECISIONS.md.
 *
 * Mutations are atomic: DataStore serializes [edit] calls, and each mutation
 * reads, transforms and writes the document in one transaction.
 */
class PlannerRepository(
    context: Context,
    private val photoStore: PhotoStore,
    private val now: () -> Long = System::currentTimeMillis,
    private val dataStore: DataStore<Preferences> = context.applicationContext.plannerDataStore,
) {
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val DATA = stringPreferencesKey("planner_json")
    }

    /** The current planner data; empty until something is saved. */
    val data: Flow<PlannerData> = dataStore.data
        .map { prefs -> prefs[Keys.DATA]?.let(::decode) ?: PlannerData() }
        .catch { emit(PlannerData()) }

    /** The current snapshot. */
    suspend fun snapshot(): PlannerData = data.first()

    /**
     * Inserts or updates [task]. A blank id creates a new task and returns its
     * generated id. Photos that were removed from an existing task are deleted
     * from disk.
     */
    suspend fun saveTask(task: TaskItem): String {
        val isNew = task.id.isBlank()
        val id = if (isNew) UUID.randomUUID().toString() else task.id
        val clean = task.copy(
            id = id,
            title = task.title.trim(),
            note = task.note.trim(),
            reminder = task.reminder && task.time != null,
            createdAt = if (isNew) now() else task.createdAt,
        )
        val removedPhotos = ArrayList<String>()
        edit { current ->
            val existing = current.tasks.firstOrNull { it.id == id }
            if (existing != null) removedPhotos += existing.photoIds - clean.photoIds.toSet()
            val stored = if (existing == null && !isNew) clean.copy(createdAt = now()) else clean
            current.copy(tasks = current.tasks.filterNot { it.id == id } + stored)
        }
        photoStore.delete(removedPhotos)
        return id
    }

    /** Ticks a task off or back on. */
    suspend fun setTaskDone(id: String, done: Boolean) {
        edit { current ->
            current.copy(tasks = current.tasks.map { if (it.id == id) it.copy(done = done) else it })
        }
    }

    /** Removes a task and its attached photos. */
    suspend fun deleteTask(id: String) {
        var removedPhotos: List<String> = emptyList()
        edit { current ->
            removedPhotos = current.tasks.firstOrNull { it.id == id }?.photoIds.orEmpty()
            current.copy(tasks = current.tasks.filterNot { it.id == id })
        }
        photoStore.delete(removedPhotos)
    }

    /** Inserts or updates [memory]; a blank id creates a new one. */
    suspend fun saveMemory(memory: MemoryItem): String {
        val isNew = memory.id.isBlank()
        val id = if (isNew) UUID.randomUUID().toString() else memory.id
        val clean = memory.copy(
            id = id,
            caption = memory.caption.trim(),
            createdAt = if (isNew) now() else memory.createdAt,
        )
        val removedPhotos = ArrayList<String>()
        edit { current ->
            val existing = current.memories.firstOrNull { it.id == id }
            if (existing != null) removedPhotos += existing.photoIds - clean.photoIds.toSet()
            val stored = if (existing == null && !isNew) clean.copy(createdAt = now()) else clean
            current.copy(memories = current.memories.filterNot { it.id == id } + stored)
        }
        photoStore.delete(removedPhotos)
        return id
    }

    /** Removes a memory and its photos. */
    suspend fun deleteMemory(id: String) {
        var removedPhotos: List<String> = emptyList()
        edit { current ->
            removedPhotos = current.memories.firstOrNull { it.id == id }?.photoIds.orEmpty()
            current.copy(memories = current.memories.filterNot { it.id == id })
        }
        photoStore.delete(removedPhotos)
    }

    /** Inserts or updates [anniversary]; a blank id creates a new one. */
    suspend fun saveAnniversary(anniversary: Anniversary): String {
        val isNew = anniversary.id.isBlank()
        val id = if (isNew) UUID.randomUUID().toString() else anniversary.id
        val clean = anniversary.copy(
            id = id,
            title = anniversary.title.trim(),
            month = anniversary.month.coerceIn(1, 12),
            day = anniversary.day.coerceAtLeast(1),
            createdAt = if (isNew) now() else anniversary.createdAt,
        )
        edit { current ->
            val existing = current.anniversaries.firstOrNull { it.id == id }
            val stored = if (existing == null && !isNew) clean.copy(createdAt = now()) else clean
            current.copy(anniversaries = current.anniversaries.filterNot { it.id == id } + stored)
        }
        return id
    }

    /** Removes an anniversary. */
    suspend fun deleteAnniversary(id: String) {
        edit { current ->
            current.copy(anniversaries = current.anniversaries.filterNot { it.id == id })
        }
    }

    private suspend fun edit(transform: (PlannerData) -> PlannerData) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.DATA]?.let(::decode) ?: PlannerData()
            prefs[Keys.DATA] = json.encodeToString(encode(transform(current)))
        }
    }

    private fun decode(raw: String): PlannerData {
        val stored = runCatching { json.decodeFromString<StoredPlanner>(raw) }.getOrNull() ?: return PlannerData()
        return PlannerData(
            tasks = stored.tasks.mapNotNull(::decodeTask),
            memories = stored.memories.mapNotNull(::decodeMemory),
            anniversaries = stored.anniversaries.mapNotNull(::decodeAnniversary),
        )
    }

    private fun encode(data: PlannerData): StoredPlanner = StoredPlanner(
        tasks = data.tasks.map(::encodeTask),
        memories = data.memories.map(::encodeMemory),
        anniversaries = data.anniversaries.map(::encodeAnniversary),
    )

    private fun decodeTask(dto: StoredTask): TaskItem? = runCatching {
        TaskItem(
            id = dto.id,
            date = LocalDate.parse(dto.date),
            title = dto.title,
            note = dto.note,
            time = dto.time?.let(LocalTime::parse),
            reminder = dto.reminder,
            done = dto.done,
            color = runCatching { TaskColor.valueOf(dto.color) }.getOrDefault(TaskColor.VIOLET),
            photoIds = dto.photoIds,
            createdAt = dto.createdAt,
        )
    }.getOrNull()

    private fun encodeTask(task: TaskItem) = StoredTask(
        id = task.id,
        date = task.date.toString(),
        title = task.title,
        note = task.note,
        time = task.time?.toString(),
        reminder = task.reminder,
        done = task.done,
        color = task.color.name,
        photoIds = task.photoIds,
        createdAt = task.createdAt,
    )

    private fun decodeMemory(dto: StoredMemory): MemoryItem? = runCatching {
        MemoryItem(
            id = dto.id,
            date = LocalDate.parse(dto.date),
            caption = dto.caption,
            photoIds = dto.photoIds,
            createdAt = dto.createdAt,
        )
    }.getOrNull()

    private fun encodeMemory(memory: MemoryItem) = StoredMemory(
        id = memory.id,
        date = memory.date.toString(),
        caption = memory.caption,
        photoIds = memory.photoIds,
        createdAt = memory.createdAt,
    )

    private fun decodeAnniversary(dto: StoredAnniversary): Anniversary? = runCatching {
        require(dto.month in 1..12 && dto.day in 1..31)
        Anniversary(
            id = dto.id,
            title = dto.title,
            month = dto.month,
            day = dto.day,
            startYear = dto.startYear,
            reminder = dto.reminder,
            createdAt = dto.createdAt,
        )
    }.getOrNull()

    private fun encodeAnniversary(a: Anniversary) = StoredAnniversary(
        id = a.id,
        title = a.title,
        month = a.month,
        day = a.day,
        startYear = a.startYear,
        reminder = a.reminder,
        createdAt = a.createdAt,
    )
}

@Serializable
private data class StoredTask(
    val id: String,
    val date: String,
    val title: String,
    val note: String = "",
    val time: String? = null,
    val reminder: Boolean = true,
    val done: Boolean = false,
    val color: String = "VIOLET",
    val photoIds: List<String> = emptyList(),
    val createdAt: Long = 0L,
)

@Serializable
private data class StoredMemory(
    val id: String,
    val date: String,
    val caption: String = "",
    val photoIds: List<String> = emptyList(),
    val createdAt: Long = 0L,
)

@Serializable
private data class StoredAnniversary(
    val id: String,
    val title: String,
    val month: Int,
    val day: Int,
    val startYear: Int,
    val reminder: Boolean = true,
    val createdAt: Long = 0L,
)

@Serializable
private data class StoredPlanner(
    val version: Int = 1,
    val tasks: List<StoredTask> = emptyList(),
    val memories: List<StoredMemory> = emptyList(),
    val anniversaries: List<StoredAnniversary> = emptyList(),
)
