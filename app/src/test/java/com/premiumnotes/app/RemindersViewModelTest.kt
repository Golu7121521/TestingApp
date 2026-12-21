package com.premiumnotes.app

import com.premiumnotes.app.data.database.CategoryEntity
import com.premiumnotes.app.data.database.NoteEntity
import com.premiumnotes.app.data.database.ReminderEntity
import com.premiumnotes.app.notifications.ReminderScheduler
import com.premiumnotes.app.repository.NotesRepository
import com.premiumnotes.app.viewmodels.RemindersViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RemindersViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun addReminder_savesAndSchedulesAlarm() = runTest {
        val fakeRepo = FakeNotesRepository()
        val fakeScheduler = FakeReminderScheduler()
        val vm = RemindersViewModel(fakeRepo, fakeScheduler)

        val futureTime = System.currentTimeMillis() + 3_600_000L
        vm.addOrUpdateReminder(
            noteId = 10L,
            title = "Pay Electricity Bill",
            preview = "Due tonight",
            triggerAtMillis = futureTime
        )
        advanceUntilIdle()

        assertEquals(1, fakeScheduler.scheduledIds.size)
        assertTrue(fakeRepo.remindersFlow.value.any { it.title == "Pay Electricity Bill" })
    }

    private class FakeReminderScheduler : ReminderScheduler {
        val scheduledIds = mutableListOf<Long>()
        val cancelledIds = mutableListOf<Long>()
        override fun schedule(reminder: ReminderEntity): Boolean {
            scheduledIds.add(reminder.id)
            return true
        }
        override fun cancel(reminderId: Long) {
            cancelledIds.add(reminderId)
        }
        override fun canScheduleExactAlarms(): Boolean = true
    }

    private class FakeNotesRepository : NotesRepository {
        val remindersFlow = MutableStateFlow<List<ReminderEntity>>(emptyList())
        private var nextId = 1L

        override fun getActiveNotes(): Flow<List<NoteEntity>> = flowOf(emptyList())
        override fun getArchivedNotes(): Flow<List<NoteEntity>> = flowOf(emptyList())
        override fun getTrashedNotes(): Flow<List<NoteEntity>> = flowOf(emptyList())
        override fun observeNoteById(id: Long): Flow<NoteEntity?> = flowOf(null)
        override suspend fun getNoteById(id: Long): NoteEntity? = null
        override suspend fun getAllNotesSnapshot(): List<NoteEntity> = emptyList()
        override suspend fun saveNote(note: NoteEntity): Long = 1L
        override suspend fun updateNote(note: NoteEntity) {}
        override suspend fun deleteNotePermanently(note: NoteEntity) {}
        override suspend fun emptyTrash() {}
        override suspend fun setPinned(id: Long, pinned: Boolean) {}
        override suspend fun setArchived(id: Long, archived: Boolean) {}
        override suspend fun setTrashed(id: Long, trashed: Boolean) {}
        override fun getAllCategories(): Flow<List<CategoryEntity>> = flowOf(emptyList())
        override suspend fun addCategory(name: String, colorHex: Long): Long = 1L
        override suspend fun deleteCategory(category: CategoryEntity) {}
        override fun getAllReminders(): Flow<List<ReminderEntity>> = remindersFlow
        override fun getRemindersForNote(noteId: Long): Flow<List<ReminderEntity>> = remindersFlow
        override suspend fun getUpcomingRemindersSnapshot(): List<ReminderEntity> = remindersFlow.value
        override suspend fun getReminderById(id: Long): ReminderEntity? = remindersFlow.value.find { it.id == id }
        override suspend fun saveReminder(reminder: ReminderEntity): Long {
            val id = nextId++
            remindersFlow.value = remindersFlow.value + reminder.copy(id = id)
            return id
        }
        override suspend fun updateReminder(reminder: ReminderEntity) {
            remindersFlow.value = remindersFlow.value.map { if (it.id == reminder.id) reminder else it }
        }
        override suspend fun deleteReminder(reminder: ReminderEntity) {
            remindersFlow.value = remindersFlow.value.filterNot { it.id == reminder.id }
        }
        override suspend fun setReminderCompleted(id: Long, completed: Boolean) {
            remindersFlow.value = remindersFlow.value.map { if (it.id == id) it.copy(isCompleted = completed) else it }
        }
    }
}
