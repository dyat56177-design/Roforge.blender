package com.roboforge.project

import com.roboforge.json.Json
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

data class ProjectSummary(val id: String, val name: String, val modifiedAt: Long, val objectCount: Int)

/** [saved] is the last explicit save; [unsaved] is a newer autosave left behind by an interrupted session. */
data class LoadResult(val saved: Project, val unsaved: Project?, val restoredFromBackup: Boolean)

/**
 * One folder per project: project.json (last save), project.bak (the save before), autosave.json
 * (unsaved work) and meta.json (for the project list). All writes are atomic.
 */
class ProjectRepository(private val root: File, private val clock: () -> Long = System::currentTimeMillis) {

    private fun dir(id: String): File {
        require(id.matches(Regex("[A-Za-z0-9-]{1,64}"))) { "Invalid project id" }
        return File(root, id)
    }

    private fun main(id: String) = File(dir(id), "project.json")
    private fun backup(id: String) = File(dir(id), "project.bak")
    private fun autosaveFile(id: String) = File(dir(id), "autosave.json")
    private fun meta(id: String) = File(dir(id), "meta.json")

    @Synchronized
    fun list(): List<ProjectSummary> = (root.listFiles() ?: emptyArray())
        .filter { it.isDirectory && it.name.matches(Regex("[A-Za-z0-9-]{1,64}")) }
        .mapNotNull { summary(it.name) }
        .sortedByDescending { it.modifiedAt }

    private fun summary(id: String): ProjectSummary? = try {
        val m = Json.parse(meta(id).readText()) as Map<*, *>
        ProjectSummary(id, m["name"] as String, (m["modifiedAt"] as Double).toLong(), (m["objectCount"] as Double).toInt())
    } catch (e: Exception) {
        // Missing or damaged metadata: rebuild it from the project itself.
        (read(main(id)) ?: read(backup(id)))?.let { ProjectSummary(id, it.name, it.modifiedAt, it.scene.objects.size) }
    }

    @Synchronized
    fun create(name: String, template: Project? = null): Project {
        val now = clock()
        val base = template ?: Project(id = "", name = "")
        val p = base.copy(id = UUID.randomUUID().toString(), name = cleanName(name), revision = 0, createdAt = now)
        return save(p)
    }

    @Synchronized
    fun load(id: String): LoadResult {
        var fromBackup = false
        val saved = read(main(id)) ?: read(backup(id))?.also { fromBackup = true }
        val auto = read(autosaveFile(id))
        if (saved == null) {
            // Nothing but the autosave survived.
            if (auto != null) return LoadResult(auto.copy(id = id), null, true)
            // Surface the real reason (for example a newer format) instead of a generic message.
            if (main(id).isFile) ProjectCodec.decode(main(id).readText())
            throw ProjectFormatException("Project could not be read")
        }
        val unsaved = auto?.takeIf { it.revision > saved.revision }?.copy(id = id)
        return LoadResult(saved.copy(id = id), unsaved, fromBackup)
    }

    /** Explicit save. Returns the project as written, with new revision and time. */
    @Synchronized
    fun save(project: Project): Project {
        val next = stamp(project)
        val target = main(next.id)
        target.parentFile?.mkdirs()
        // Only a readable file may replace the backup, so a damaged file cannot destroy the good copy.
        if (read(target) != null) writeAtomic(backup(next.id), target.readText())
        writeAtomic(target, ProjectCodec.encode(next))
        writeMeta(next)
        autosaveFile(next.id).delete()
        return next
    }

    /** Writes unsaved work beside the saved project without overwriting it. */
    @Synchronized
    fun autosave(project: Project) {
        if (!dir(project.id).isDirectory) return
        writeAtomic(autosaveFile(project.id), ProjectCodec.encode(stamp(project)))
    }

    @Synchronized
    fun discardAutosave(id: String) {
        autosaveFile(id).delete()
    }

    private fun stamp(p: Project): Project {
        val latest = maxOf(p.revision, read(main(p.id))?.revision ?: 0, read(autosaveFile(p.id))?.revision ?: 0)
        return p.copy(revision = latest + 1, modifiedAt = clock())
    }

    @Synchronized
    fun rename(id: String, name: String) {
        val loaded = load(id)
        val clean = cleanName(name)
        save(loaded.saved.copy(name = clean))
        loaded.unsaved?.let { autosave(it.copy(name = clean)) }
    }

    /** Copies a project, including unsaved work if there is any. Also used for "Save As". */
    @Synchronized
    fun duplicate(id: String, name: String): Project {
        val loaded = load(id)
        return create(name, loaded.unsaved ?: loaded.saved)
    }

    @Synchronized
    fun delete(id: String) {
        val d = dir(id)
        if (d.exists() && !d.deleteRecursively()) throw IOException("Could not delete project")
    }

    /** Imports an exported project as a new one; the id inside the file is ignored. */
    @Synchronized
    fun import(text: String): Project {
        val source = ProjectCodec.decode(text)
        return create(source.name, source)
    }

    private fun read(file: File): Project? = if (!file.isFile) null else try {
        ProjectCodec.decode(file.readText())
    } catch (e: ProjectFormatException) {
        null
    } catch (e: IOException) {
        null
    }

    private fun writeMeta(p: Project) = writeAtomic(
        meta(p.id),
        Json.write(mapOf("name" to p.name, "modifiedAt" to p.modifiedAt, "objectCount" to p.scene.objects.size)),
    )

    private fun writeAtomic(target: File, text: String) {
        val temp = File(target.parentFile, target.name + ".tmp")
        FileOutputStream(temp).use {
            it.write(text.toByteArray(Charsets.UTF_8))
            it.flush()
            it.fd.sync()
        }
        Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    private fun cleanName(name: String) = name.trim().take(64).ifEmpty { "Untitled" }
}
