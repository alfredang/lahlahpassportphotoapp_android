package com.tertiaryinfotech.passportphoto.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tertiaryinfotech.passportphoto.AppModel
import com.tertiaryinfotech.passportphoto.PhotoLibrary
import com.tertiaryinfotech.passportphoto.PhotoSession
import com.tertiaryinfotech.passportphoto.SavedPhoto
import java.text.DateFormat
import java.util.Date

/** The Photo tab: every photo made in the app, newest first. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotosScreen(model: AppModel, onEdit: (PhotoSession) -> Unit, onCreate: () -> Unit) {
    val library = model.library
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<SavedPhoto?>(null) }

    val open = library.photos.firstOrNull { it.id == openId }
    if (open != null) {
        // Keyed by id, not by the photo, so an edit does not reopen it.
        val session = remember(open.id) { model.open(open) }
        val close = { openId = null }
        BackHandler(onBack = close)
        ErrorDialog(session)
        if (session.result == null) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), Alignment.Center) {
                CircularProgressIndicator(color = Brand.Accent)
            }
        } else {
            ResultScreen(
                session, title = "Passport Photo", onEdit = { onEdit(session) }, onBack = close,
                onDelete = { close(); model.delete(open.id) },
            )
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Your Photos", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (library.photos.isEmpty()) {
            EmptyPhotos(Modifier.padding(padding), onCreate)
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(104.dp),
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(library.photos, key = { it.id }) { photo ->
                    PhotoCell(library, photo, onOpen = { openId = photo.id }, onDelete = { deleting = photo })
                }
            }
        }
    }

    deleting?.let { photo ->
        ConfirmDelete("Delete this photo?", onConfirm = { model.delete(photo.id) }, onDismiss = { deleting = null })
    }
}

@Composable
private fun EmptyPhotos(modifier: Modifier, onCreate: () -> Unit) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = muted, modifier = Modifier.size(56.dp))
        Text("No photos yet", fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Text(
            "Passport photos you create are kept here, on this device only.",
            color = muted, fontSize = 14.sp, textAlign = TextAlign.Center,
        )
        TextButton(onClick = onCreate) {
            Text("Create a Photo", color = Brand.Accent, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        }
    }
}

/** Tap to open, hold to delete. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhotoCell(library: PhotoLibrary, photo: SavedPhoto, onOpen: () -> Unit, onDelete: () -> Unit) {
    val image by produceState<Bitmap?>(null, photo) { value = library.image(photo) }
    val date = remember(photo.created) { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(photo.created)) }
    val shape = RoundedCornerShape(10.dp)
    Column(
        Modifier
            .clip(shape)
            .combinedClickable(onClick = onOpen, onLongClick = onDelete, onLongClickLabel = "Delete")
            .clearAndSetSemantics {
                contentDescription = "${photo.spec.country} photo, $date"
                onClick("Open") { onOpen(); true }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(35f / 45f).clip(shape).background(Brand.Surface)
                .border(1.dp, Brand.Hairline, shape),
            contentAlignment = Alignment.Center,
        ) {
            image?.let { Image(it.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize()) }
        }
        Text(
            "${photo.spec.flag} ${photo.spec.country}", fontSize = 12.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(date, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
