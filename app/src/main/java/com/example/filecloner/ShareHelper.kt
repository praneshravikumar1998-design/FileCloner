package com.example.filecloner

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

enum class CloudTarget(val label: String, val pkg: String?) {
    DRIVE("Google Drive", "com.google.android.apps.docs"),
    ONEDRIVE("OneDrive", "com.microsoft.skydrive"),
    DROPBOX("Dropbox", "com.dropbox.android"),
    OTHER("Other apps…", null),
}

sealed interface UiEvent {
    data class Share(val uris: List<Uri>, val mime: String, val pkg: String?) : UiEvent
}

/** Hands the file(s) to the chosen cloud app (or the system share sheet) through the user's own apps. */
fun launchShare(ctx: Context, e: UiEvent.Share) {
    val single = e.uris.size == 1
    val base = Intent(if (single) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply {
        type = e.mime
        if (single) putExtra(Intent.EXTRA_STREAM, e.uris[0])
        else putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(e.uris))
        val clip = ClipData.newRawUri(null, e.uris[0])
        e.uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
        clipData = clip
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    if (e.pkg != null) {
        try {
            ctx.startActivity(Intent(base).setPackage(e.pkg))
            return
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(ctx, "That app isn't installed. Pick another app.", Toast.LENGTH_LONG).show()
        }
    }
    ctx.startActivity(Intent.createChooser(base, "Send to…"))
}
