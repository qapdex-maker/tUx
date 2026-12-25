package com.example.core.data

import com.example.core.model.LineType
import com.example.core.model.TerminalLine
import com.example.core.model.TerminalSessionState
import com.example.core.runtime.EnvironmentPaths
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists open terminal sessions, working directories, recent scrollback lines,
 * and command history locally so tabs are restored when reopening tUx.
 */
class SessionRepository(private val paths: EnvironmentPaths) {

    data class PersistedWorkspace(
        val activeSessionId: String?,
        val sessions: List<TerminalSessionState>
    )

    suspend fun save(activeSessionId: String?, sessions: List<TerminalSessionState>) =
        withContext(Dispatchers.IO) {
            runCatching {
                paths.baseDir.mkdirs()
                val root = JSONObject()
                root.put("activeSessionId", activeSessionId ?: "")
                val arr = JSONArray()
                sessions.forEach { session ->
                    val obj = JSONObject()
                    obj.put("id", session.id)
                    obj.put("title", session.title)
                    obj.put("workingDirDisplay", session.workingDirDisplay)
                    obj.put("workingDirPath", session.workingDirPath)
                    obj.put("createdAt", session.createdAt)

                    val linesArr = JSONArray()
                    session.lines.takeLast(MAX_SAVED_LINES).forEach { line ->
                        linesArr.put(
                            JSONObject().apply {
                                put("id", line.id)
                                put("text", line.text)
                                put("type", line.type.name)
                            }
                        )
                    }
                    obj.put("lines", linesArr)

                    val histArr = JSONArray()
                    session.commandHistory.takeLast(MAX_SAVED_HISTORY).forEach { histArr.put(it) }
                    obj.put("history", histArr)
                    arr.put(obj)
                }
                root.put("sessions", arr)
                paths.sessionsFile.writeText(root.toString())
            }
        }

    suspend fun load(): PersistedWorkspace = withContext(Dispatchers.IO) {
        if (!paths.sessionsFile.exists()) {
            return@withContext PersistedWorkspace(null, emptyList())
        }
        runCatching {
            val root = JSONObject(paths.sessionsFile.readText())
            val activeId = root.optString("activeSessionId").ifBlank { null }
            val arr = root.optJSONArray("sessions") ?: JSONArray()
            val sessions = mutableListOf<TerminalSessionState>()

            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val linesArr = obj.optJSONArray("lines") ?: JSONArray()
                val lines = mutableListOf<TerminalLine>()
                for (j in 0 until linesArr.length()) {
                    val lObj = linesArr.getJSONObject(j)
                    val typeName = lObj.optString("type", LineType.STDOUT.name)
                    val lineType = LineType.entries.firstOrNull { it.name == typeName }
                        ?: LineType.STDOUT
                    lines.add(
                        TerminalLine(
                            id = lObj.optLong("id", j.toLong()),
                            text = lObj.optString("text", ""),
                            type = lineType
                        )
                    )
                }

                val histArr = obj.optJSONArray("history") ?: JSONArray()
                val history = mutableListOf<String>()
                for (k in 0 until histArr.length()) {
                    history.add(histArr.getString(k))
                }

                sessions.add(
                    TerminalSessionState(
                        id = obj.getString("id"),
                        title = obj.optString("title", "bash"),
                        workingDirDisplay = obj.optString("workingDirDisplay", "~"),
                        workingDirPath = obj.optString("workingDirPath", ""),
                        lines = lines,
                        commandHistory = history,
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
            PersistedWorkspace(activeId, sessions)
        }.getOrElse { PersistedWorkspace(null, emptyList()) }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        if (paths.sessionsFile.exists()) {
            paths.sessionsFile.delete()
        }
    }

    companion object {
        private const val MAX_SAVED_LINES = 160
        private const val MAX_SAVED_HISTORY = 60
    }
}
