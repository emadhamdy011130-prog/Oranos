package com.oranos.app

import android.app.Application
import android.content.Context
import com.oranos.app.ai.AiRouter
import com.oranos.app.ai.AssistantEngine
import com.oranos.app.data.local.OranosDatabase
import com.oranos.app.data.repository.ChatRepository
import com.oranos.app.data.repository.MemoryRepository
import com.oranos.app.data.repository.NoteRepository
import com.oranos.app.data.repository.ProjectRepository
import com.oranos.app.data.repository.TaskRepository
import com.oranos.app.data.settings.SettingsRepository
import com.oranos.app.reminders.Reminders

class AppContainer(context: Context) {
    private val db = OranosDatabase.getInstance(context)

    val taskRepository = TaskRepository(db.taskDao())
    val projectRepository = ProjectRepository(db.projectDao(), db.taskDao())
    val noteRepository = NoteRepository(db.noteDao())
    val memoryRepository = MemoryRepository(db.memoryDao())
    val chatRepository = ChatRepository(db.messageDao())
    val settingsRepository = SettingsRepository(context)
    val assistantEngine = AssistantEngine(AiRouter())
}

class OranosApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Reminders.createChannel(this)
    }
}
