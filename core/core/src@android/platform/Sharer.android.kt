package dev.justinsmith.interval.platform

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.IntentSender
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The share sheet. A file is written under the cache directory's `exports/` and offered through the app's
 * `FileProvider` (declared in androidApp's manifest, its paths in `res/xml/file_paths.xml`): the app picked
 * reads it through the provider, and the cache is the system's to clear.
 */
internal class AndroidSharer(private val context: Context) : Sharer {
    /** The receiver waiting on the last chooser's pick, let go when another chooser opens. */
    private var waiting: BroadcastReceiver? = null

    override suspend fun shareFile(file: ShareableFile, onShared: () -> Unit) {
        offer(file.name, file.mimeType, onShared) { it.writeText(file.content) }
    }

    override suspend fun shareImage(name: String, png: ByteArray) {
        offer(name, PNG_MIME_TYPE) { it.writeBytes(png) }
    }

    /** [name] written by [write] under the exports, then offered as a stream, its clip giving the chooser a preview. */
    private suspend fun offer(name: String, mimeType: String, onShared: (() -> Unit)? = null, write: (File) -> Unit) {
        val uri = withContext(Dispatchers.IO) {
            val target = File(File(context.cacheDir, EXPORTS_DIR).apply { mkdirs() }, name)
            write(target)
            FileProvider.getUriForFile(context, context.packageName + AUTHORITY_SUFFIX, target)
        }
        open(
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            },
            onShared,
        )
    }

    override fun shareText(text: String) {
        open(
            Intent(Intent.ACTION_SEND).apply {
                type = TEXT_MIME_TYPE
                putExtra(Intent.EXTRA_TEXT, text)
            },
        )
    }

    /** From the application context, so the chooser needs a task of its own. */
    private fun open(send: Intent, onShared: (() -> Unit)? = null) {
        val chosen = onShared?.let(::whenChosen)
        context.startActivity(Intent.createChooser(send, null, chosen).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /**
     * What the chooser fires as a target is picked: a broadcast to a receiver of the app's own, which runs
     * [onShared] once and lets itself go. Closed with nothing picked, it hears nothing, and the next chooser lets it
     * go. The system says only which target was picked, not whether it then saved the file.
     */
    private fun whenChosen(onShared: () -> Unit): IntentSender {
        waiting?.let(::release)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                release(this)
                onShared()
            }
        }
        waiting = receiver
        val action = context.packageName + CHOSEN_ACTION
        ContextCompat.registerReceiver(context, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        return PendingIntent.getBroadcast(context, 0, Intent(action).setPackage(context.packageName), flags)
            .intentSender
    }

    private fun release(receiver: BroadcastReceiver) {
        if (waiting === receiver) waiting = null
        runCatching { context.unregisterReceiver(receiver) }
    }

    private companion object {
        const val EXPORTS_DIR = "exports"
        const val CHOSEN_ACTION = ".SHARE_TARGET_CHOSEN"
        const val AUTHORITY_SUFFIX = ".files"
        const val TEXT_MIME_TYPE = "text/plain"
        const val PNG_MIME_TYPE = "image/png"
    }
}
