package np.kharcha

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.result.contract.ActivityResultContract

enum class DocumentTask(val mime: String, val filename: String? = null) {
    IMPORT("*/*"),
    CSV("text/csv", "Kharcha-transactions.csv"),
    PDF("application/pdf", "Kharcha-report.pdf")
}

internal const val MAX_IMPORT_FILES = 4

internal class LocalDocument : ActivityResultContract<DocumentTask, List<Uri>>() {
    override fun createIntent(context: Context, input: DocumentTask): Intent {
        val open = input == DocumentTask.IMPORT
        val action = if (open) Intent.ACTION_OPEN_DOCUMENT else Intent.ACTION_CREATE_DOCUMENT
        return Intent(action).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            putExtra(Intent.EXTRA_LOCAL_ONLY, true)
            type = input.mime
            if (open) {
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(
                    "text/csv", "text/comma-separated-values", "text/plain", "application/csv",
                    "application/vnd.ms-excel", "application/x-excel", "application/xls",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "application/pdf", "application/zip", "application/octet-stream"
                ))
            } else putExtra(Intent.EXTRA_TITLE, input.filename)
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): List<Uri> {
        if (resultCode != Activity.RESULT_OK || intent == null) return emptyList()
        val clip = intent.clipData ?: return listOfNotNull(intent.data)
        // Retain one overflow item so the model rejects the whole selection, never a partial import.
        val uris = List(minOf(clip.itemCount, MAX_IMPORT_FILES + 1)) { clip.getItemAt(it).uri ?: Uri.EMPTY }
        return uris + listOfNotNull(intent.data?.takeUnless { it in uris })
    }
}

// The local-only hint is advisory. Restrict the returned document to Android's on-device providers as well.
internal fun onDevice(uri: Uri): Boolean {
    if (uri.scheme != "content" || uri.authority !in setOf(
            "com.android.externalstorage.documents", "com.android.providers.downloads.documents",
            "com.android.providers.media.documents"
        )
    ) return false
    return try {
        val id = DocumentsContract.getDocumentId(uri)
        id.isNotBlank()
    } catch (_: IllegalArgumentException) {
        false
    }
}
