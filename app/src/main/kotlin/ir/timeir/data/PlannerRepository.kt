package ir.timeir.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import ir.timeir.domain.planner.Anniversary
import ir.timeir.domain.planner.JournalAlign
import ir.timeir.domain.planner.JournalBlock
import ir.timeir.domain.planner.JournalBlockKind
import ir.timeir.domain.planner.JournalDirection
import ir.timeir.domain.planner.JournalFont
import ir.timeir.domain.planner.JournalPage
import ir.timeir.domain.planner.JournalPaper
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
 * Stores the whole planner (tasks, journal, anniversaries) as one JSON document
 * in a Preferences DataStore. The data set is small and always read as a whole,
 * so a document is simpler than a relational database and needs no annotation
 * processor; see DECISIONS.md.
 *
 * Mutations are atomic: DataStore serializes [edit] calls, and each mutation
 * reads, transforms and writes the document in one transaction.
 *
 * The old `memories` list from version 1 is still read: each memory becomes a
 * journal page (caption block + one photo block per photo) and is dropped the
 * next time anything is saved.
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
            alarm = task.alarm && task.time != null,
            estimateMinutes = task.estimateMinutes.coerceAtLeast(0),
            loggedMinutes = task.loggedMinutes.coerceAtLeast(0),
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

    /**
     * Logs a finished work session of [minutes] on a task. When the task is not
     * stored yet it is saved first, so the timer can run on unsaved drafts.
     */
    suspend fun addWorkSession(task: TaskItem, minutes: Int): String {
        val id = saveTask(task)
        edit { current ->
            current.copy(
                tasks = current.tasks.map {
                    if (it.id == id) {
                        it.copy(
                            loggedMinutes = (it.loggedMinutes + minutes.coerceAtLeast(0)),
                            workStartedAt = null,
                        )
                    } else {
                        it
                    }
                },
            )
        }
        return id
    }

    /** Starts or stops the work timer of [id], keeping elapsed time on stop. */
    suspend fun toggleWorkTimer(id: String) {
        val nowMillis = now()
        edit { current ->
            current.copy(
                tasks = current.tasks.map { task ->
                    if (task.id != id) return@map task
                    val started = task.workStartedAt
                    if (started == null) {
                        task.copy(workStartedAt = nowMillis)
                    } else {
                        val elapsed = ((nowMillis - started).coerceAtLeast(0L) / 60_000L).toInt()
                            .coerceIn(0, TaskItem.MAX_SESSION_MINUTES)
                        task.copy(
                            loggedMinutes = (task.loggedMinutes + elapsed).coerceAtLeast(0),
                            workStartedAt = null,
                        )
                    }
                },
            )
        }
    }

    /** Inserts or updates [page]; a blank id creates a new one. */
    suspend fun saveJournalPage(page: JournalPage): String {
        val isNew = page.id.isBlank()
        val id = if (isNew) UUID.randomUUID().toString() else page.id
        val timestamp = now()
        val clean = page.copy(
            id = id,
            title = page.title.trim(),
            blocks = page.blocks
                .map { block ->
                    block.copy(
                        id = block.id.ifBlank { UUID.randomUUID().toString() },
                        text = if (block.kind == JournalBlockKind.TEXT) block.text.trim() else block.text,
                        caption = block.caption.trim(),
                    )
                }
                .filterNot { it.kind == JournalBlockKind.TEXT && it.text.isBlank() },
            createdAt = if (isNew) timestamp else page.createdAt,
            updatedAt = timestamp,
        )
        val removedMedia = ArrayList<String>()
        edit { current ->
            val existing = current.journal.firstOrNull { it.id == id }
            if (existing != null) {
                val kept = clean.blocks.flatMap { listOf(it.mediaId, it.thumbId) }.filter { it.isNotBlank() }.toSet()
                removedMedia += existing.blocks.flatMap { listOf(it.mediaId, it.thumbId) }
                    .filter { it.isNotBlank() && it !in kept }
            }
            val stored = if (existing == null && !isNew) clean.copy(createdAt = timestamp) else clean
            current.copy(journal = current.journal.filterNot { it.id == id } + stored)
        }
        photoStore.delete(removedMedia)
        return id
    }

    /** Moves a journal page to the recycle bin (recoverable for 30 days). */
    suspend fun trashJournalPage(id: String) {
        val timestamp = now()
        edit { current ->
            current.copy(
                journal = current.journal.map {
                    if (it.id == id) it.copy(trashedAt = timestamp, updatedAt = timestamp) else it
                },
            )
        }
    }

    /** Restores a journal page from the recycle bin. */
    suspend fun restoreJournalPage(id: String) {
        val timestamp = now()
        edit { current ->
            current.copy(
                journal = current.journal.map {
                    if (it.id == id) it.copy(trashedAt = null, updatedAt = timestamp) else it
                },
            )
        }
    }

    /** Permanently removes trash items older than 30 days and their media. */
    suspend fun purgeExpiredTrash(nowMillis: Long = now(), maxAgeMs: Long = TRASH_RETENTION_MS) {
        val removedMedia = ArrayList<String>()
        edit { current ->
            val expired = current.journal.filter {
                val trashTime = it.trashedAt
                trashTime != null && nowMillis - trashTime > maxAgeMs
            }
            if (expired.isEmpty()) return@edit current
            val expiredIds = expired.map { it.id }.toSet()
            val stillUsed = current.journal.asSequence()
                .filter { it.id !in expiredIds }
                .flatMap { it.blocks.asSequence() }
                .flatMap { sequenceOf(it.mediaId, it.thumbId) }
                .filter { it.isNotBlank() }
                .toSet()
            removedMedia += expired.flatMap { page -> page.blocks.flatMap { b -> listOf(b.mediaId, b.thumbId) } }
                .filter { it.isNotBlank() && it !in stillUsed }
            current.copy(journal = current.journal.filterNot { it.id in expiredIds })
        }
        photoStore.delete(removedMedia)
    }

    /** Removes a journal page and all media only it referenced. */
    suspend fun deleteJournalPage(id: String) {
        val removedMedia = ArrayList<String>()
        edit { current ->
            val page = current.journal.firstOrNull { it.id == id }
            if (page != null) {
                val stillUsed = current.journal.asSequence()
                    .filter { it.id != id }
                    .flatMap { it.blocks.asSequence() }
                    .flatMap { sequenceOf(it.mediaId, it.thumbId) }
                    .filter { it.isNotBlank() }
                    .toSet()
                removedMedia += page.blocks.flatMap { listOf(it.mediaId, it.thumbId) }
                    .filter { it.isNotBlank() && it !in stillUsed }
            }
            current.copy(journal = current.journal.filterNot { it.id == id })
        }
        photoStore.delete(removedMedia)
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

    companion object {
        /** Recycle-bin retention window before automatic permanent deletion. */
        const val TRASH_RETENTION_MS = 30L * 24 * 60 * 60 * 1000
    }

    private suspend fun edit(transform: (PlannerData) -> PlannerData) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.DATA]?.let(::decode) ?: PlannerData()
            prefs[Keys.DATA] = json.encodeToString(encode(transform(current)))
        }
    }

    private fun decode(raw: String): PlannerData {
        val stored = runCatching { json.decodeFromString<StoredPlanner>(raw) }.getOrNull()
            ?: return PlannerData()
        val journal = stored.journal.mapNotNull(::decodePage) +
            stored.memories.mapNotNull(::migrateMemory)
        return PlannerData(
            tasks = stored.tasks.mapNotNull(::decodeTask),
            journal = journal,
            anniversaries = stored.anniversaries.mapNotNull(::decodeAnniversary),
        )
    }

    private fun encode(data: PlannerData): StoredPlanner = StoredPlanner(
        tasks = data.tasks.map(::encodeTask),
        journal = data.journal.map(::encodePage),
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
            alarm = dto.alarm,
            done = dto.done,
            color = runCatching { TaskColor.valueOf(dto.color) }.getOrDefault(TaskColor.VIOLET),
            photoIds = dto.photoIds,
            work = dto.work,
            estimateMinutes = dto.estimateMinutes.coerceAtLeast(0),
            loggedMinutes = dto.loggedMinutes.coerceAtLeast(0),
            workStartedAt = dto.workStartedAt,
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
        alarm = task.alarm,
        done = task.done,
        color = task.color.name,
        photoIds = task.photoIds,
        work = task.work,
        estimateMinutes = task.estimateMinutes,
        loggedMinutes = task.loggedMinutes,
        workStartedAt = task.workStartedAt,
        createdAt = task.createdAt,
    )

    private fun decodePage(dto: StoredPage): JournalPage? = runCatching {
        JournalPage(
            id = dto.id,
            date = LocalDate.parse(dto.date),
            title = dto.title,
            paper = runCatching { JournalPaper.valueOf(dto.paper) }.getOrDefault(JournalPaper.LINED),
            blocks = dto.blocks.mapNotNull(::decodeBlock),
            createdAt = dto.createdAt,
            updatedAt = dto.updatedAt,
            folder = dto.folder,
            tags = dto.tags.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
            favorite = dto.favorite,
            pinned = dto.pinned,
            locked = dto.locked,
            trashedAt = dto.trashedAt,
            backgroundColor = dto.backgroundColor,
            ink = dto.ink.map(::decodeInkStroke),
        )
    }.getOrNull()

    private fun encodePage(page: JournalPage) = StoredPage(
        id = page.id,
        date = page.date.toString(),
        title = page.title,
        paper = page.paper.name,
        blocks = page.blocks.map(::encodeBlock),
        createdAt = page.createdAt,
        updatedAt = page.updatedAt,
        folder = page.folder,
        tags = page.tags,
        favorite = page.favorite,
        pinned = page.pinned,
        locked = page.locked,
        trashedAt = page.trashedAt,
        backgroundColor = page.backgroundColor,
        ink = page.ink.map(::encodeInkStroke),
    )

    private fun decodeInkStroke(stroke: StoredInkStroke): ir.timeir.domain.planner.JournalInkStroke =
        ir.timeir.domain.planner.JournalInkStroke(
            points = stroke.points,
            color = stroke.color,
            width = stroke.width.coerceIn(0.002f, 0.2f),
            opacity = stroke.opacity.coerceIn(0f, 1f),
            tool = runCatching { ir.timeir.domain.planner.JournalInkTool.valueOf(stroke.tool) }
                .getOrDefault(ir.timeir.domain.planner.JournalInkTool.PEN),
        )

    private fun encodeInkStroke(stroke: ir.timeir.domain.planner.JournalInkStroke): StoredInkStroke =
        StoredInkStroke(
            points = stroke.points,
            color = stroke.color,
            width = stroke.width,
            opacity = stroke.opacity,
            tool = stroke.tool.name,
        )

    private fun decodePosition(value: Float): Float =
        if (value < 0f) -1f else value.coerceIn(0f, 1f)

    private fun decodeBlock(dto: StoredBlock): JournalBlock? = runCatching {
        JournalBlock(
            id = dto.id,
            kind = JournalBlockKind.valueOf(dto.kind),
            text = dto.text,
            font = runCatching { JournalFont.valueOf(dto.font) }.getOrDefault(JournalFont.VAZIR),
            fontSize = dto.fontSize.coerceIn(10, 48),
            color = dto.color,
            bold = dto.bold,
            italic = dto.italic,
            underline = dto.underline,
            strike = dto.strike,
            highlight = dto.highlight,
            style = runCatching {
                ir.timeir.domain.planner.JournalBlockStyle.valueOf(dto.style)
            }.getOrDefault(ir.timeir.domain.planner.JournalBlockStyle.BODY),
            checked = dto.checked,
            align = runCatching { JournalAlign.valueOf(dto.align) }.getOrDefault(JournalAlign.START),
            direction = runCatching { JournalDirection.valueOf(dto.direction) }
                .getOrDefault(JournalDirection.RTL),
            indent = dto.indent.coerceIn(0, 6),
            mediaId = dto.mediaId,
            thumbId = dto.thumbId,
            caption = dto.caption,
            widthFraction = dto.widthFraction.coerceIn(0.25f, 1f),
            rotation = dto.rotation.coerceIn(-45f, 45f),
            shadow = dto.shadow,
            posX = decodePosition(dto.posX),
            posY = decodePosition(dto.posY),
            ink = dto.ink.map(::decodeInkStroke),
        )
    }.getOrNull()

    private fun encodeBlock(block: JournalBlock) = StoredBlock(
        id = block.id,
        kind = block.kind.name,
        text = block.text,
        font = block.font.name,
        fontSize = block.fontSize,
        color = block.color,
        bold = block.bold,
        italic = block.italic,
        underline = block.underline,
        strike = block.strike,
        highlight = block.highlight,
        style = block.style.name,
        checked = block.checked,
        align = block.align.name,
        direction = block.direction.name,
        indent = block.indent.coerceIn(0, 6),
        mediaId = block.mediaId,
        thumbId = block.thumbId,
        caption = block.caption,
        widthFraction = block.widthFraction,
        rotation = block.rotation,
        shadow = block.shadow,
        posX = decodePosition(block.posX),
        posY = decodePosition(block.posY),
        ink = block.ink.map(::encodeInkStroke),
    )

    /** Converts a version-1 memory into a journal page. */
    private fun migrateMemory(dto: StoredMemory): JournalPage? = runCatching {
        val blocks = ArrayList<JournalBlock>()
        if (dto.caption.isNotBlank()) {
            blocks += JournalBlock(kind = JournalBlockKind.TEXT, text = dto.caption)
        }
        dto.photoIds.forEach { photoId ->
            blocks += JournalBlock(
                kind = JournalBlockKind.PHOTO,
                mediaId = photoId,
                widthFraction = 0.72f,
            )
        }
        JournalPage(
            id = "memory-${dto.id}",
            date = LocalDate.parse(dto.date),
            blocks = blocks,
            createdAt = dto.createdAt,
            updatedAt = dto.createdAt,
        )
    }.getOrNull()

    private fun decodeAnniversary(dto: StoredAnniversary): Anniversary? = runCatching {
        require(dto.month in 1..12 && dto.day in 1..31)
        Anniversary(
            id = dto.id,
            title = dto.title,
            month = dto.month,
            day = dto.day,
            startYear = dto.startYear,
            reminder = dto.reminder,
            alarm = dto.alarm,
            recurrence = ir.timeir.domain.planner.AnniversaryRecurrence.entries
                .firstOrNull { it.name == dto.recurrence }
                ?: ir.timeir.domain.planner.AnniversaryRecurrence.YEARLY,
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
        alarm = a.alarm,
        recurrence = a.recurrence.name,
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
    val alarm: Boolean = false,
    val done: Boolean = false,
    val color: String = "VIOLET",
    val photoIds: List<String> = emptyList(),
    val work: Boolean = false,
    val estimateMinutes: Int = 0,
    val loggedMinutes: Int = 0,
    val workStartedAt: Long? = null,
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
private data class StoredBlock(
    val id: String,
    val kind: String,
    val text: String = "",
    val font: String = "VAZIR",
    val fontSize: Int = 18,
    val color: Long = 0xFF2B2740,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strike: Boolean = false,
    val highlight: Long = 0L,
    val style: String = "BODY",
    val checked: Boolean = false,
    val align: String = "START",
    val direction: String = "RTL",
    val indent: Int = 0,
    val mediaId: String = "",
    val thumbId: String = "",
    val caption: String = "",
    val widthFraction: Float = 0.72f,
    val rotation: Float = 0f,
    val shadow: Boolean = true,
    val posX: Float = -1f,
    val posY: Float = -1f,
    val ink: List<StoredInkStroke> = emptyList(),
)

@Serializable
private data class StoredInkStroke(
    val points: List<Float> = emptyList(),
    val color: Long = 0xFF2B2740,
    val width: Float = 0.015f,
    val opacity: Float = 1f,
    val tool: String = "PEN",
)

@Serializable
private data class StoredPage(
    val id: String,
    val date: String,
    val title: String = "",
    val paper: String = "LINED",
    val blocks: List<StoredBlock> = emptyList(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val folder: String = "",
    val tags: List<String> = emptyList(),
    val favorite: Boolean = false,
    val pinned: Boolean = false,
    val locked: Boolean = false,
    val trashedAt: Long? = null,
    val backgroundColor: Long = 0L,
    val ink: List<StoredInkStroke> = emptyList(),
)

@Serializable
private data class StoredAnniversary(
    val id: String,
    val title: String,
    val month: Int,
    val day: Int,
    val startYear: Int,
    val reminder: Boolean = true,
    val alarm: Boolean = false,
    /** "YEARLY" (سالگرد) or "MONTHLY" (ماهگرد); old stored items default to yearly. */
    val recurrence: String = "YEARLY",
    val createdAt: Long = 0L,
)

@Serializable
private data class StoredPlanner(
    val version: Int = 2,
    val tasks: List<StoredTask> = emptyList(),
    val memories: List<StoredMemory> = emptyList(),
    val journal: List<StoredPage> = emptyList(),
    val anniversaries: List<StoredAnniversary> = emptyList(),
)
