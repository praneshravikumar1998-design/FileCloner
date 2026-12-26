package com.example.filecloner

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

data class UiState(
    val source: SourceFile? = null,
    val countText: String = "100",
    val prefix: String = "",
    val names: List<String> = emptyList(),
    val selected: Set<Int> = emptySet(),
    val busy: String? = null,
    val progress: Float? = null,
    val message: String? = null,
)

class CloneViewModel(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent.Share>(extraBufferCapacity = 4)
    val events: SharedFlow<UiEvent.Share> = _events.asSharedFlow()

    private val ctx: Context get() = getApplication<Application>()

    // ---- simple state edits ----
    fun setCount(text: String) = _state.update { it.copy(countText = text.filter(Char::isDigit).take(4)) }
    fun setPrefix(text: String) = _state.update { it.copy(prefix = text.take(80)) }
    fun dismissMessage() = _state.update { it.copy(message = null) }
    fun toggle(i: Int) = _state.update {
        it.copy(selected = if (i in it.selected) it.selected - i else it.selected + i)
    }
    fun selectAll() = _state.update { it.copy(selected = it.names.indices.toSet()) }
    fun clearSelection() = _state.update { it.copy(selected = emptySet()) }

    private fun message(text: String) = _state.update { it.copy(message = text) }
    private fun setProgress(p: Float) = _state.update { it.copy(progress = p) }

    private fun launchJob(label: String, block: suspend () -> Unit) {
        if (_state.value.busy != null) return
        viewModelScope.launch {
            _state.update { it.copy(busy = label, progress = null) }
            try {
                withContext(Dispatchers.IO) { block() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message(e.message ?: "Something went wrong")
            } finally {
                _state.update { it.copy(busy = null, progress = null) }
            }
        }
    }

    // ---- actions ----
    fun pickSource(uri: Uri) = launchJob("Importing file…") {
        CloneEngine.clearCache(ctx)
        val src = CloneEngine.importSource(ctx, uri)
        _state.update { it.copy(source = src, names = emptyList(), selected = emptySet()) }
    }

    fun generate() {
        val s = _state.value
        val src = s.source ?: return
        val n = s.countText.toIntOrNull()
        if (n == null || n !in 1..CloneEngine.MAX_COPIES) {
            message("Enter a number of copies from 1 to ${CloneEngine.MAX_COPIES}")
            return
        }
        CloneEngine.clearCache(ctx)
        _state.update { it.copy(names = CloneEngine.namesFor(src, n, s.prefix), selected = emptySet()) }
    }

    private fun targetIndices(): List<Int> {
        val s = _state.value
        return if (s.selected.isEmpty()) s.names.indices.toList() else s.selected.sorted()
    }

    /** Save a ZIP (of the selected copies, or all if none selected) to a place the user chose. */
    fun saveZip(uri: Uri) = launchJob("Creating ZIP…") {
        val src = _state.value.source ?: return@launchJob
        val all = _state.value.names
        val names = targetIndices().map { all[it] }
        val out = ctx.contentResolver.openOutputStream(uri) ?: throw IOException("Couldn't open the destination")
        out.use { CloneEngine.writeZip(src, names, it, ::setProgress) }
        message("Saved ZIP with ${names.size} files")
    }

    fun shareZip(target: CloudTarget) = launchJob("Preparing ZIP…") {
        val src = _state.value.source ?: return@launchJob
        val all = _state.value.names
        val names = targetIndices().map { all[it] }
        val zip = java.io.File(CloneEngine.cacheDir(ctx), CloneEngine.zipName(src))
        zip.outputStream().use { CloneEngine.writeZip(src, names, it, ::setProgress) }
        _events.emit(UiEvent.Share(listOf(CloneEngine.uriFor(ctx, zip)), "application/zip", target.pkg))
    }

    fun saveOne(index: Int, uri: Uri) = launchJob("Saving file…") {
        val src = _state.value.source ?: return@launchJob
        val out = ctx.contentResolver.openOutputStream(uri) ?: throw IOException("Couldn't open the destination")
        out.use { o -> src.file.inputStream().use { it.copyTo(o) } }
        message("Saved ${_state.value.names[index]}")
    }

    fun shareOne(index: Int, target: CloudTarget) = launchJob("Preparing file…") {
        val src = _state.value.source ?: return@launchJob
        val f = CloneEngine.materialize(ctx, src, _state.value.names[index])
        _events.emit(UiEvent.Share(listOf(CloneEngine.uriFor(ctx, f)), src.mime, target.pkg))
    }

    fun shareSelected(target: CloudTarget) {
        if (_state.value.selected.isEmpty()) {
            message("Select some files first")
            return
        }
        launchJob("Preparing files…") {
            val src = _state.value.source ?: return@launchJob
            val all = _state.value.names
            val picked = _state.value.selected.sorted()
            val uris = picked.mapIndexed { n, i ->
                val f = CloneEngine.materialize(ctx, src, all[i])
                setProgress((n + 1f) / picked.size)
                CloneEngine.uriFor(ctx, f)
            }
            _events.emit(UiEvent.Share(uris, src.mime, target.pkg))
        }
    }

    override fun onCleared() {
        CloneEngine.clearCache(ctx)
    }
}
