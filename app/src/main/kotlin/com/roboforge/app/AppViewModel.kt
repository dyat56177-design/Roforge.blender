package com.roboforge.app

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.roboforge.editor.Editor
import com.roboforge.editor.Snap
import com.roboforge.editor.Space
import com.roboforge.editor.ToolMode
import com.roboforge.editor.ViewportController
import com.roboforge.mesh.PrimitiveType
import com.roboforge.project.LoadResult
import com.roboforge.project.Lighting
import com.roboforge.project.ObjExporter
import com.roboforge.project.Project
import com.roboforge.project.ProjectCodec
import com.roboforge.project.ProjectRepository
import com.roboforge.project.ProjectSummary
import com.roboforge.scene.OrbitCamera
import com.roboforge.scene.Scene
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors

enum class Screen { HOME, WORKSPACE, SETTINGS }

/** Immutable view of the open project for Compose and the renderer. */
data class WorkspaceState(
    val projectId: String,
    val name: String,
    val scene: Scene,
    val selectedId: String?,
    val canUndo: Boolean,
    val canRedo: Boolean,
    val camera: OrbitCamera,
    val mode: ToolMode,
    val space: Space,
    val snap: Snap,
    val lighting: Lighting,
    val dirty: Boolean,
) {
    val selected get() = scene.find(selectedId)
}

private class Session(
    var project: Project,
    val editor: Editor,
    var lighting: Lighting,
) {
    lateinit var controller: ViewportController
    var settingsChanges = 0L
    var savedStamp = 0L
    var autosavedStamp = 0L

    /** Changes whenever there is something new to write. */
    val stamp get() = editor.revision + settingsChanges
    val dirty get() = stamp != savedStamp

    fun snapshot() = project.copy(
        scene = editor.scene, camera = controller.camera, snap = controller.snap, lighting = lighting,
    )
}

private const val MAX_IMPORT_BYTES = 40 * 1024 * 1024

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ProjectRepository(File(application.filesDir, "projects"))
    private val settingsStore = SettingsStore(application)

    /** A single thread keeps saves, autosaves and deletes in the order they were requested. */
    private val executor = Executors.newSingleThreadExecutor()
    private val io = executor.asCoroutineDispatcher()

    var screen by mutableStateOf(Screen.HOME)
        private set
    var projects by mutableStateOf<List<ProjectSummary>>(emptyList())
        private set
    var settings by mutableStateOf(settingsStore.load())
        private set
    var workspace by mutableStateOf<WorkspaceState?>(null)
        private set
    var message by mutableStateOf<String?>(null)
    var recovery by mutableStateOf<LoadResult?>(null)
        private set

    private var session: Session? = null
    private var autosaveJob: Job? = null
    private var lastAutosave = 0L

    val controller: ViewportController? get() = session?.controller

    init {
        refresh()
    }

    private fun <T> background(work: () -> T, done: (T) -> Unit = {}) {
        viewModelScope.launch {
            try {
                // NonCancellable: a queued write must still happen if the screen is torn down.
                done(withContext(io + NonCancellable) { work() })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = e.message ?: "Something went wrong"
            }
        }
    }

    fun refresh() = background({ repository.list() }) { projects = it }

    fun showSettings() { screen = Screen.SETTINGS }

    fun showHome() { screen = Screen.HOME }

    fun updateSettings(next: AppSettings) {
        settings = next
        settingsStore.save(next)
    }

    // --- projects ---

    fun newProject(name: String) = background({
        val editor = Editor()
        editor.add(PrimitiveType.CUBE)
        repository.create(name, Project(id = "", name = "", scene = editor.scene))
    }) { start(it, unsaved = false) }

    fun open(id: String) = background({ repository.load(id) }) { result ->
        if (result.restoredFromBackup) message = "The last save was damaged. Opened the previous copy."
        if (result.unsaved != null) recovery = result else start(result.saved, unsaved = false)
    }

    fun resolveRecovery(restore: Boolean) {
        val r = recovery ?: return
        recovery = null
        if (restore) {
            start(r.unsaved ?: r.saved, unsaved = true)
        } else {
            background({ repository.discardAutosave(r.saved.id) })
            start(r.saved, unsaved = false)
        }
    }

    fun dismissRecovery() { recovery = null }

    fun rename(id: String, name: String) = background({ repository.rename(id, name) }) { refresh() }

    fun duplicate(id: String, name: String) = background({ repository.duplicate(id, "$name copy") }) { refresh() }

    fun delete(id: String) = background({ repository.delete(id) }) { refresh() }

    fun importProject(uri: Uri) = background({ repository.import(readText(uri)) }) {
        message = "Imported ${it.name}"
        refresh()
    }

    fun exportProject(id: String, uri: Uri) = background({
        val loaded = repository.load(id)
        writeText(uri, ProjectCodec.encode(loaded.unsaved ?: loaded.saved))
    }) { message = "Project exported" }

    // --- workspace ---

    private fun start(project: Project, unsaved: Boolean) {
        autosaveJob?.cancel()
        val s = Session(project, Editor(project.scene), project.lighting)
        s.controller = ViewportController(s.editor, project.camera) { publish() }
        if (unsaved) s.savedStamp = -1
        s.autosavedStamp = s.stamp
        session = s
        screen = Screen.WORKSPACE
        // Publishes the state; the session must already be current at this point.
        s.controller.update(snap = project.snap)
    }

    private fun publish() {
        val s = session ?: return
        val c = s.controller
        workspace = WorkspaceState(
            s.project.id, s.project.name, s.editor.scene, s.editor.selectedId, s.editor.canUndo,
            s.editor.canRedo, c.camera, c.mode, c.space, c.snap, s.lighting, s.dirty,
        )
        scheduleAutosave()
    }

    fun edit(action: Editor.() -> Unit) {
        val s = session ?: return
        s.editor.action()
        publish()
    }

    fun add(type: PrimitiveType) {
        val target = session?.controller?.camera?.target ?: return
        edit { add(type, target) }
    }

    fun setSnap(snap: Snap) {
        val s = session ?: return
        s.settingsChanges++
        s.controller.update(snap = snap)
    }

    fun setLighting(lighting: Lighting) {
        val s = session ?: return
        s.lighting = lighting
        s.settingsChanges++
        publish()
    }

    private fun scheduleAutosave() {
        val s = session ?: return
        if (!settings.autosave || !s.dirty || s.stamp == s.autosavedStamp) return
        autosaveJob?.cancel()
        // Wait for a short pause in editing, but never longer than 15 seconds between writes.
        val wait = if (SystemClock.elapsedRealtime() - lastAutosave > 15_000) 0L else 1_500L
        autosaveJob = viewModelScope.launch {
            delay(wait)
            writeAutosave()
        }
    }

    private fun writeAutosave() {
        val s = session ?: return
        if (!s.dirty) return
        val snapshot = s.snapshot()
        s.autosavedStamp = s.stamp
        lastAutosave = SystemClock.elapsedRealtime()
        background({ repository.autosave(snapshot) })
    }

    fun autosaveNow() {
        if (settings.autosave) writeAutosave()
    }

    fun save(thenClose: Boolean = false) {
        val s = session ?: return
        autosaveJob?.cancel()
        val snapshot = s.snapshot()
        val stamp = s.stamp
        background({ repository.save(snapshot) }) { saved ->
            if (session !== s) return@background
            s.project = saved
            s.savedStamp = stamp
            s.autosavedStamp = stamp
            message = "Saved"
            if (thenClose) close() else publish()
        }
    }

    /** The original keeps its last explicit save; current work continues in the new project. */
    fun saveAs(name: String) {
        val s = session ?: return
        autosaveJob?.cancel()
        val snapshot = s.snapshot()
        background({
            val copy = repository.create(name, snapshot)
            repository.discardAutosave(snapshot.id)
            copy
        }) {
            message = "Saved as ${it.name}"
            start(it, unsaved = false)
        }
    }

    fun discardAndClose() {
        val s = session ?: return
        autosaveJob?.cancel()
        background({ repository.discardAutosave(s.project.id) })
        close()
    }

    fun close() {
        autosaveJob?.cancel()
        session = null
        workspace = null
        screen = Screen.HOME
        refresh()
    }

    // --- export ---

    fun exportObj(uri: Uri) {
        val scene = session?.editor?.scene ?: return
        background({ writeText(uri, ObjExporter.export(scene)) }) { message = "OBJ exported" }
    }

    fun exportCurrentProject(uri: Uri) {
        val snapshot = session?.snapshot() ?: return
        background({ writeText(uri, ProjectCodec.encode(snapshot)) }) { message = "Project exported" }
    }

    private fun writeText(uri: Uri, text: String) {
        val stream = getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
            ?: throw IOException("Cannot write to the chosen location")
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }

    private fun readText(uri: Uri): String {
        val stream = getApplication<Application>().contentResolver.openInputStream(uri)
            ?: throw IOException("Cannot read the chosen file")
        stream.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
                if (out.size() > MAX_IMPORT_BYTES) throw IOException("File is too large")
            }
            return out.toString("UTF-8")
        }
    }

    override fun onCleared() {
        // Lets queued writes finish before the thread ends.
        executor.shutdown()
    }
}
