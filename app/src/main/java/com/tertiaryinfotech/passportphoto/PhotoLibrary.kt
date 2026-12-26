package com.tertiaryinfotech.passportphoto

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** One photo kept in the app: what it was made from and how, so it can be edited again. */
data class SavedPhoto(
    val id: String,
    val created: Long,
    val updated: Long,
    val countryId: String,
    val replaceBackground: Boolean,
    val edits: PhotoEdits,
) {
    val spec: PhotoSpec get() = PhotoSpec.byId(countryId)

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("created", created).put("updated", updated).put("country", countryId)
        .put("replaceBackground", replaceBackground).put("edits", edits.toJson())

    companion object {
        fun fromJson(json: JSONObject) = SavedPhoto(
            json.getString("id"), json.getLong("created"), json.getLong("updated"), json.getString("country"),
            json.getBoolean("replaceBackground"), PhotoEdits.fromJson(json.getJSONObject("edits")),
        )
    }
}

/**
 * The photos made in the app, newest first. Each has its own folder on this device: the photo it
 * was made from, the finished photo, and its settings. [root] must be a folder that Android does
 * not back up, because the app promises that photos never leave the device.
 */
class PhotoLibrary(private val root: File) {
    var photos by mutableStateOf(load())
        private set

    private val images = LruCache<String, Bitmap>(24)

    private fun load(): List<SavedPhoto> = root.listFiles().orEmpty().mapNotNull { folder ->
        runCatching { SavedPhoto.fromJson(JSONObject(File(folder, INFO).readText())) }.getOrNull()
    }.sortedByDescending { it.created }

    /** Adds a new photo. Returns null when it could not be written (for example, the device is full). */
    suspend fun add(
        source: Bitmap, result: Bitmap, spec: PhotoSpec, replaceBackground: Boolean, edits: PhotoEdits,
    ): String? {
        val now = System.currentTimeMillis()
        val photo = SavedPhoto(UUID.randomUUID().toString(), now, now, spec.id, replaceBackground, edits)
        val saved = withContext(Dispatchers.IO) {
            val folder = folder(photo.id)
            runCatching {
                check(folder.mkdirs())
                write(File(folder, SOURCE)) { source.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                write(photo, result)
            }.onFailure { folder.deleteRecursively() }.isSuccess
        }
        if (!saved) return null
        photos = listOf(photo) + photos
        return photo.id
    }

    /** Replaces the finished photo after an edit. Returns false when it could not be written. */
    suspend fun update(
        id: String, result: Bitmap, spec: PhotoSpec, replaceBackground: Boolean, edits: PhotoEdits,
    ): Boolean {
        val old = photos.firstOrNull { it.id == id } ?: return false
        val photo = old.copy(
            updated = System.currentTimeMillis(), countryId = spec.id,
            replaceBackground = replaceBackground, edits = edits,
        )
        if (!withContext(Dispatchers.IO) { runCatching { write(photo, result) }.isSuccess }) return false
        photos = photos.map { if (it.id == id) photo else it }
        return true
    }

    fun delete(id: String) {
        folder(id).deleteRecursively()
        photos = photos.filterNot { it.id == id }
    }

    fun deleteAll() = photos.forEach { delete(it.id) }

    suspend fun source(id: String): Bitmap? = decode(File(folder(id), SOURCE))

    /** The finished photo, cached until the photo is edited. */
    suspend fun image(photo: SavedPhoto): Bitmap? {
        val key = "${photo.id}-${photo.updated}"
        return images.get(key) ?: decode(File(folder(photo.id), PHOTO))?.also { images.put(key, it) }
    }

    private suspend fun decode(file: File): Bitmap? = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file.path) }

    private fun folder(id: String) = File(root, id)

    private fun write(photo: SavedPhoto, result: Bitmap) {
        write(File(folder(photo.id), PHOTO)) { result.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        write(File(folder(photo.id), INFO)) { it.write(photo.toJson().toString().toByteArray()); true }
    }

    /** Writes beside the file first, so a failure never leaves half a photo. */
    private fun write(file: File, content: (java.io.OutputStream) -> Boolean) {
        val temp = File(file.path + ".tmp")
        check(temp.outputStream().use(content))
        check(temp.renameTo(file))
    }

    private companion object {
        const val SOURCE = "source.jpg"
        const val PHOTO = "photo.jpg"
        const val INFO = "info.json"
    }
}
