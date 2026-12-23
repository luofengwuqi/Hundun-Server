package com.hundun.server.android.files

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts

class FileChooserHandler(
    activity: ComponentActivity,
) {
    private var pendingCallback: ValueCallback<Array<Uri>>? = null
    private var allowMultiple = false

    private val launcher: ActivityResultLauncher<Intent> =
        activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val callback = pendingCallback ?: return@registerForActivityResult
            pendingCallback = null
            if (result.resultCode != Activity.RESULT_OK) {
                callback.onReceiveValue(null)
                return@registerForActivityResult
            }
            val uris = collectUris(result.data, allowMultiple)
            callback.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
        }

    fun open(
        filePathCallback: ValueCallback<Array<Uri>>,
        params: WebChromeClient.FileChooserParams,
        onUnavailable: () -> Unit,
    ): Boolean {
        cancelPending()
        val intent = createIntent(params)
        pendingCallback = filePathCallback
        allowMultiple = params.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE
        return try {
            launcher.launch(intent)
            true
        } catch (_: ActivityNotFoundException) {
            pendingCallback = null
            filePathCallback.onReceiveValue(null)
            onUnavailable()
            false
        }
    }

    fun cancelPending() {
        val callback = pendingCallback
        pendingCallback = null
        callback?.onReceiveValue(null)
    }

    private fun createIntent(params: WebChromeClient.FileChooserParams): Intent {
        val mimeTypes = FileChooserMimePolicy.mimeTypesForAccept(params.acceptTypes)
        return Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            if (mimeTypes != null) {
                putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes)
            }
            if (params.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE) {
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun collectUris(data: Intent?, allowMultiple: Boolean): List<Uri> {
        val uris = mutableListOf<Uri>()
        val clipData = data?.clipData
        if (clipData != null) {
            for (index in 0 until clipData.itemCount) {
                clipData.getItemAt(index).uri?.let { uris += it }
            }
        }
        if (uris.isEmpty()) {
            data?.data?.let { uris += it }
        }
        val distinct = uris.distinct()
        return if (allowMultiple) distinct else distinct.take(1)
    }
}
