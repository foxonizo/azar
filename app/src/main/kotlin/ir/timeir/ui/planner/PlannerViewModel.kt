package ir.timeir.ui.planner

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.timeir.di.AppContainer
import ir.timeir.domain.planner.Anniversary
import ir.timeir.domain.planner.JournalPage
import ir.timeir.domain.planner.PlannerData
import ir.timeir.domain.planner.TaskItem
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Shared ViewModel for the planner surfaces (day board, day summary, planner
 * tab, calendar peek card, journal). It exposes the stored planner data and
 * funnels every change through the repository, then recomputes reminders, the
 * date notification and the widgets.
 */
class PlannerViewModel(private val container: AppContainer) : ViewModel() {

    private val repository = container.plannerRepository

    val data: StateFlow<PlannerData> = repository.data.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        PlannerData(),
    )

    fun saveTask(task: TaskItem) = mutate { repository.saveTask(task) }

    fun setTaskDone(id: String, done: Boolean) = mutate { repository.setTaskDone(id, done) }

    fun deleteTask(id: String) = mutate { repository.deleteTask(id) }

    /** Starts or stops the work timer of a work task. */
    fun toggleWorkTimer(id: String) = mutate { repository.toggleWorkTimer(id) }

    /** Adds [minutes] to the work log of [task] and saves the task if needed. */
    fun logWork(task: TaskItem, minutes: Int) = mutate { repository.addWorkSession(task, minutes) }

    fun saveJournalPage(page: JournalPage) = mutate { repository.saveJournalPage(page) }

    fun deleteJournalPage(id: String) = mutate { repository.deleteJournalPage(id) }

    fun trashJournalPage(id: String) = mutate { repository.trashJournalPage(id) }

    fun restoreJournalPage(id: String) = mutate { repository.restoreJournalPage(id) }

    fun saveAnniversary(anniversary: Anniversary) = mutate { repository.saveAnniversary(anniversary) }

    fun deleteAnniversary(id: String) = mutate { repository.deleteAnniversary(id) }

    /**
     * Copies a picked image into private storage off the main thread and
     * delivers the new photo id (or null on failure) back on the main thread.
     */
    fun importPhoto(uri: Uri, onImported: (String?) -> Unit) {
        viewModelScope.launch {
            val id = container.photoStore.import(uri)
            onImported(id)
        }
    }

    /** Copies a picked video and its thumbnail; delivers the id or null. */
    fun importVideo(uri: Uri, onImported: (String?) -> Unit) {
        viewModelScope.launch {
            val id = container.photoStore.importVideo(uri)
            onImported(id)
        }
    }

    /** Saves a hand-drawn page as a transparent PNG; delivers the new id or null. */
    fun saveDrawing(bitmap: android.graphics.Bitmap, onSaved: (String?) -> Unit) {
        viewModelScope.launch {
            val id = container.photoStore.saveDrawing(bitmap)
            onSaved(id)
        }
    }

    /** Deletes media that was imported for an editor sheet the user cancelled. */
    fun discardMedia(mediaIds: Collection<String>) {
        container.photoStore.delete(mediaIds)
    }

    private fun mutate(block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            container.refreshDerivedState()
        }
    }
}
