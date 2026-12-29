package com.oranos.app.data.repository

import com.oranos.app.data.local.AttachmentDao
import com.oranos.app.data.local.AttachmentEntity
import com.oranos.app.data.local.HabitDao
import com.oranos.app.data.local.HabitEntity
import com.oranos.app.data.local.HabitLogEntity
import com.oranos.app.data.local.MemoryDao
import com.oranos.app.data.local.MemoryEntity
import com.oranos.app.data.local.MessageDao
import com.oranos.app.data.local.MessageEntity
import com.oranos.app.data.local.NoteDao
import com.oranos.app.data.local.NoteEntity
import com.oranos.app.data.local.ProjectDao
import com.oranos.app.data.local.ProjectEntity
import com.oranos.app.data.local.TaskDao
import com.oranos.app.data.local.TaskEntity
import com.oranos.app.data.local.TransactionDao
import com.oranos.app.data.local.TransactionEntity
import kotlinx.coroutines.flow.Flow

class TaskRepository(private val dao: TaskDao) {
    fun observeAll(): Flow<List<TaskEntity>> = dao.observeAll()
    fun observeByProject(projectId: Long): Flow<List<TaskEntity>> = dao.observeByProject(projectId)
    suspend fun getById(id: Long): TaskEntity? = dao.getById(id)
    suspend fun save(task: TaskEntity): Long =
        if (task.id == 0L) dao.insert(task) else { dao.update(task); task.id }
    suspend fun delete(task: TaskEntity) = dao.delete(task)
    suspend fun setDone(id: Long, done: Boolean) =
        dao.setDone(id, done, if (done) System.currentTimeMillis() else null)
}

class ProjectRepository(
    private val dao: ProjectDao,
    private val taskDao: TaskDao
) {
    fun observeAll(): Flow<List<ProjectEntity>> = dao.observeAll()
    fun observeById(id: Long): Flow<ProjectEntity?> = dao.observeById(id)
    suspend fun save(project: ProjectEntity): Long =
        if (project.id == 0L) dao.insert(project) else { dao.update(project); project.id }
    suspend fun delete(project: ProjectEntity) {
        taskDao.unlinkProject(project.id)
        dao.delete(project)
    }
}

class NoteRepository(private val dao: NoteDao) {
    fun observeAll(): Flow<List<NoteEntity>> = dao.observeAll()
    suspend fun getById(id: Long): NoteEntity? = dao.getById(id)
    suspend fun save(note: NoteEntity): Long =
        if (note.id == 0L) dao.insert(note) else { dao.update(note); note.id }
    suspend fun delete(note: NoteEntity) = dao.delete(note)
}

class MemoryRepository(private val dao: MemoryDao) {
    fun observeAll(): Flow<List<MemoryEntity>> = dao.observeAll()
    suspend fun add(content: String, type: String) = dao.insert(MemoryEntity(content = content, type = type))
    suspend fun delete(memory: MemoryEntity) = dao.delete(memory)
}

class ChatRepository(private val dao: MessageDao) {
    fun observeAll(): Flow<List<MessageEntity>> = dao.observeAll()
    suspend fun add(role: String, content: String) = dao.insert(MessageEntity(role = role, content = content))
    suspend fun clear() = dao.clear()
}

class HabitRepository(private val dao: HabitDao) {
    fun observeAll(): Flow<List<HabitEntity>> = dao.observeAll()
    fun observeLogs(): Flow<List<HabitLogEntity>> = dao.observeAllLogs()
    suspend fun save(habit: HabitEntity): Long =
        if (habit.id == 0L) dao.insert(habit) else { dao.update(habit); habit.id }
    suspend fun delete(habit: HabitEntity) {
        dao.deleteLogs(habit.id)
        dao.delete(habit)
    }
    suspend fun toggle(habitId: Long, date: Long) {
        if (dao.getLog(habitId, date) != null) dao.deleteLog(habitId, date)
        else dao.insertLog(HabitLogEntity(habitId = habitId, date = date))
    }
}

class FinanceRepository(private val dao: TransactionDao) {
    fun observeAll(): Flow<List<TransactionEntity>> = dao.observeAll()
    suspend fun save(transaction: TransactionEntity): Long =
        if (transaction.id == 0L) dao.insert(transaction) else { dao.update(transaction); transaction.id }
    suspend fun delete(transaction: TransactionEntity) = dao.delete(transaction)
}

class AttachmentRepository(private val dao: AttachmentDao) {
    fun observeAll(): Flow<List<AttachmentEntity>> = dao.observeAll()
    suspend fun add(attachment: AttachmentEntity): Long = dao.insert(attachment)
    suspend fun update(attachment: AttachmentEntity) = dao.update(attachment)
    suspend fun delete(attachment: AttachmentEntity) = dao.delete(attachment)
}
