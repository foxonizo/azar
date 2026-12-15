package ir.timeir.ui.planner

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.timeir.di.AppContainer
import ir.timeir.domain.planner.Anniversary
import ir.timeir.domain.planner.MemoryItem
import ir.timeir.domain.planner.PlannerData
import ir.timeir.domain.planner.TaskItem
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Shared ViewModel for the planner surfaces (day board, planner tab, calendar
 * peek card). It exposes the stored planner data and funnels every change
 * through the repository, then recomputes reminders, the date notification and
 * the widgets.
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

    fun saveMemory(memory: MemoryItem) = mutate { repository.saveMemory(memory) }

    fun deleteMemory(id: String) = mutate { repository.deleteMemory(id) }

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

    /** Deletes photos that were imported for an editor sheet the user cancelled. */
    fun discardPhotos(photoIds: Collection<String>) {
        container.photoStore.delete(photoIds)
    }

    private fun mutate(block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            container.refreshDerivedState()
        }
    }
}
