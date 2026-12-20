package com.premiumnotes.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.premiumnotes.app.data.db.AppDatabase
import com.premiumnotes.app.data.entity.NoteEntity
import com.premiumnotes.app.data.entity.ReminderEntity
import com.premiumnotes.app.data.repository.NoteRepository
import com.premiumnotes.app.data.repository.ReminderRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NoteDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var notes: NoteRepository
    private lateinit var reminders: ReminderRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        notes = NoteRepository(db.noteDao())
        reminders = ReminderRepository(db.reminderDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun createdNoteAppearsInActiveList() = runBlocking {
        notes.create("Title", "Body text", 0xFFFFFFFF, null)
        val active = notes.observeActive().first()
        assertEquals(1, active.size)
        assertEquals("Title", active[0].title)
    }

    @Test
    fun trashedNoteMovesToTrashAndCanBeRestored() = runBlocking {
        val id = notes.create("Trash me", "", 0xFFFFFFFF, null)
        notes.moveToTrash(id)
        assertEquals(0, notes.observeActive().first().size)
        assertEquals(1, notes.observeTrashed().first().size)

        notes.restore(id)
        assertEquals(1, notes.observeActive().first().size)
        assertTrue(notes.observeTrashed().first().isEmpty())
    }

    @Test
    fun searchMatchesTitleAndContent() = runBlocking {
        notes.create("Groceries", "milk and eggs", 0xFFFFFFFF, null)
        notes.create("Work", "quarterly report", 0xFFFFFFFF, null)
        assertEquals(1, notes.search("milk").first().size)
        assertEquals(1, notes.search("Work").first().size)
        assertEquals(0, notes.search("missing").first().size)
    }

    @Test
    fun pinnedNotesSortFirst() = runBlocking {
        val first = notes.create("First", "", 0xFFFFFFFF, null)
        notes.create("Second", "", 0xFFFFFFFF, null)
        notes.setPinned(first, true)
        assertEquals(first, notes.observeActive().first().first().id)
    }

    @Test
    fun deletingNoteCascadesToReminders() = runBlocking {
        val noteId = notes.create("With reminder", "", 0xFFFFFFFF, null)
        reminders.create(noteId, System.currentTimeMillis() + 60_000)
        assertEquals(1, reminders.observePending().first().size)

        notes.deletePermanently(noteId)
        assertTrue(reminders.observePending().first().isEmpty())
    }

    @Test
    fun completedReminderLeavesPendingList() = runBlocking {
        val noteId = notes.create("Task", "", 0xFFFFFFFF, null)
        val reminderId = reminders.create(noteId, System.currentTimeMillis() + 60_000)
        reminders.setCompleted(reminderId, true)
        assertTrue(reminders.observePending().first().isEmpty())
        assertEquals(1, reminders.observeCompleted().first().size)
    }
}
