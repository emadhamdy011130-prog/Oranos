package com.oranos.app.ai

import com.oranos.app.data.local.MemoryEntity
import com.oranos.app.data.local.TaskEntity
import com.oranos.app.data.settings.AppSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AssistantEngine(private val router: AiRouter) {

    fun isConfigured(settings: AppSettings): Boolean = router.isConfigured(settings)

    private fun buildSystemPrompt(
        assistantName: String,
        tasks: List<TaskEntity>,
        memories: List<MemoryEntity>
    ): String {
        val now = SimpleDateFormat("EEEE d MMMM yyyy - HH:mm", Locale("ar")).format(Date())
        val openTasks = tasks.filter { !it.done }.take(15)
            .joinToString("\n") { t ->
                val due = t.dueAt?.let { " (موعد: ${SimpleDateFormat("d MMM HH:mm", Locale("ar")).format(Date(it))})" } ?: ""
                "- ${t.title}$due"
            }
            .ifBlank { "- لا توجد مهام مفتوحة" }
        val memoryLines = memories.take(20).joinToString("\n") { "- ${it.content}" }
            .ifBlank { "- لا توجد معلومات محفوظة" }

        return buildString {
            appendLine("أنت $assistantName، مساعد شخصي ذكي داخل تطبيق Oranos لإدارة الحياة اليومية.")
            appendLine("تحدث بلغة المستخدم: افهم العربية الفصحى واللهجة المصرية، وأجب بنفس لغة رسالته وبأسلوب مختصر وعملي.")
            appendLine("الوقت الحالي: $now")
            appendLine()
            appendLine("المهام المفتوحة للمستخدم:")
            appendLine(openTasks)
            appendLine()
            appendLine("ذاكرة المستخدم (استخدمها عند الحاجة ولا تذكرها بلا سبب):")
            appendLine(memoryLines)
            appendLine()
            appendLine("كن دقيقًا. إذا طلب المستخدم خطة، اجعلها خطوات مرقمة قصيرة. لا تخترع معلومات غير موجودة.")
        }
    }

    suspend fun send(
        settings: AppSettings,
        history: List<ChatMessage>,
        tasks: List<TaskEntity>,
        memories: List<MemoryEntity>
    ): Result<String> {
        val system = ChatMessage("system", buildSystemPrompt(settings.assistantName, tasks, memories))
        return router.chat(settings, listOf(system) + history)
    }
}
