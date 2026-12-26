package com.tertiaryinfotech.passportphoto

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.io.File

/** Everything the screens share. It outlives a change of theme or tab. */
class AppModel(app: Application) : AndroidViewModel(app) {
    val settings = AppSettings(app)
    // noBackupFilesDir: photos stay on this device, out of Google backups.
    val library = PhotoLibrary(File(app.noBackupFilesDir, "photos"))

    /** The Create tab's photo. */
    val createSession = PhotoSession(library, settings, viewModelScope, settings.defaultCountry)

    /** A kept photo, ready to edit. The Create tab's own photo is shared, so both tabs stay in step. */
    fun open(photo: SavedPhoto): PhotoSession =
        if (photo.id == createSession.savedId) createSession
        else PhotoSession(library, settings, viewModelScope, photo.spec).apply { open(photo) }

    fun setDefaultCountry(spec: PhotoSpec) {
        settings.defaultCountry = spec
        // A new default applies to the next photo, not to one already on screen.
        if (createSession.source == null) createSession.choose(spec)
    }

    fun delete(id: String) {
        if (createSession.savedId == id) createSession.clear()
        library.delete(id)
    }

    fun deleteAll() {
        if (createSession.savedId != null) createSession.clear()
        library.deleteAll()
    }
}

/**
 * One photo being made or edited: its source, settings and finished result.
 * Results are kept in the library as they are made, unless that is turned off in Settings.
 */
class PhotoSession(
    private val library: PhotoLibrary,
    private val settings: AppSettings,
    private val scope: CoroutineScope,
    spec: PhotoSpec,
) {
    private data class Choices(val spec: PhotoSpec, val replaceBackground: Boolean, val edits: PhotoEdits)

    private var choices by mutableStateOf(Choices(spec, spec.allowsBackgroundReplacement, PhotoEdits()))
    val spec: PhotoSpec get() = choices.spec
    val replaceBackground: Boolean get() = choices.replaceBackground
    val edits: PhotoEdits get() = choices.edits

    var result by mutableStateOf<ProcessedPhoto?>(null)
        private set
    var isProcessing by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
    var source by mutableStateOf<Bitmap?>(null)
        private set
    var prepared by mutableStateOf<PreparedPhoto?>(null)
        private set

    /** The photo's id in the library, once kept. */
    var savedId: String? = null
        private set

    private val processor = PassportPhotoProcessor()
    private var job: Job? = null

    /** Makes a passport photo from a new picture. */
    fun start(image: Bitmap) {
        clear()
        source = PassportPhotoProcessor.limited(image)
        run(choices, save = true)
    }

    fun open(photo: SavedPhoto) {
        choices = Choices(photo.spec, photo.replaceBackground, photo.edits)
        savedId = photo.id
        isProcessing = true
        job = scope.launch {
            result = library.image(photo)?.let { ProcessedPhoto(it, emptyList()) }
            source = library.source(photo.id)
            if (source == null) {
                isProcessing = false
                errorMessage = "That photo couldn't be opened."
            } else {
                run(choices, save = false)
            }
        }
    }

    /** Back to the start screen. The kept photo stays in the library. */
    fun clear() {
        job?.cancel()
        job = null
        isProcessing = false
        result = null
        source = null
        prepared = null
        savedId = null
        choices = choices.copy(edits = PhotoEdits())
    }

    /** A new country has its own size and background rule, so the crop starts again. */
    fun choose(spec: PhotoSpec) =
        run(Choices(spec, spec.allowsBackgroundReplacement, edits.withoutCrop()), save = true)

    fun changeBackground(replace: Boolean) = run(choices.copy(replaceBackground = replace), save = true)

    fun apply(edits: PhotoEdits, replaceBackground: Boolean) {
        val next = choices.copy(edits = edits, replaceBackground = replaceBackground)
        if (next != choices) run(next, save = true)
    }

    private fun run(next: Choices, save: Boolean) {
        val previous = choices
        choices = next
        val image = source ?: return
        job?.cancel()
        isProcessing = true
        errorMessage = null
        job = scope.launch {
            try {
                val ready = prepared?.takeIf { it.replacedBackground == next.replaceBackground }
                    ?: processor.prepare(image, next.replaceBackground)
                val finished = processor.finish(ready, next.spec, next.edits)
                ensureActive()
                prepared = ready
                result = finished
                if (save) keep(image, finished.bitmap, next)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Keep showing the photo that worked, with the settings that made it.
                if (result != null) choices = previous
                errorMessage = e.message ?: "Something went wrong. Try another photo."
            }
            isProcessing = false
        }
    }

    private suspend fun keep(image: Bitmap, photo: Bitmap, c: Choices) {
        val id = savedId
        if (id != null) {
            library.update(id, photo, c.spec, c.replaceBackground, c.edits)
        } else if (settings.keepPhotos) {
            savedId = library.add(image, photo, c.spec, c.replaceBackground, c.edits)
        }
    }
}
