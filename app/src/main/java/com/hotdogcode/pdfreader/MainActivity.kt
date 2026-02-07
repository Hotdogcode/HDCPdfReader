package com.hotdogcode.pdfreader

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.hotdogcode.pdfreader.ui.navigation.NavGraph
import com.hotdogcode.pdfreader.ui.picker.GetContentWithReadPermission
import com.hotdogcode.pdfreader.ui.theme.FocusPDFTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLDecoder

class MainActivity : ComponentActivity() {

    private val openDocument = registerForActivityResult(GetContentWithReadPermission()) { uri: Uri? ->
        uri?.let { u ->
            val hasAllFilesAccess = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()

            // 1) With All files access: try opening by file path (works for Downloads etc.).
            if (hasAllFilesAccess) {
                val path = getFilePathFromUri(u)
                if (path != null) {
                    val pfd = openFileByPath(path)
                    if (pfd != null) {
                        (application as? FocusPdfApplication)?.setPendingPfd(u.toString(), pfd)
                        (application as? FocusPdfApplication)?.setPendingUriToNavigate(u.toString())
                        return@let
                    }
                }
            }

            // 2) Try direct open via ContentResolver (works when provider grants URI permission).
            var pfd = try {
                contentResolver.openFileDescriptor(u, "r")
            } catch (_: SecurityException) {
                null
            }
            if (pfd != null) {
                (application as? FocusPdfApplication)?.setPendingPfd(u.toString(), pfd)
                try {
                    contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: SecurityException) { }
                (application as? FocusPdfApplication)?.setPendingUriToNavigate(u.toString())
                return@let
            }

            // 3) Fallback: copy to app cache and open the copy. Only navigate when we have a PFD.
            lifecycleScope.launch(Dispatchers.IO) {
                val copyPfd = copyUriToCacheAndOpen(u)
                withContext(Dispatchers.Main) {
                    copyPfd?.let { fd ->
                        (application as? FocusPdfApplication)?.apply {
                            setPendingPfd(u.toString(), fd)
                            setPendingUriToNavigate(u.toString())
                        }
                    }
                }
            }
        }
    }

    /**
     * Resolve content URI to a file path. Works when app has All files access.
     * Handles: raw: path, _data from query, and MediaStore.Downloads for numeric document IDs.
     */
    private fun getFilePathFromUri(uri: Uri): String? {
        return try {
            val docId = DocumentsContract.getDocumentId(uri)
            when {
                // Some providers (e.g. file managers) expose path as raw:/path
                docId.startsWith("raw:") ->
                    URLDecoder.decode(docId.removePrefix("raw:"), "UTF-8")
                // Downloads provider with numeric ID: resolve via MediaStore when we have All files access
                uri.authority == "com.android.providers.downloads.documents" && docId.toLongOrNull() != null ->
                    getDownloadsPathByMediaStoreId(docId)
                // "msf:123" style ID from Downloads
                uri.authority == "com.android.providers.downloads.documents" && docId.startsWith("msf:") ->
                    docId.removePrefix("msf:").toLongOrNull()?.let { getDownloadsPathByMediaStoreId(it.toString()) }
                // Fallback: query _data (may be null on Android 10+)
                else ->
                    contentResolver.query(uri, arrayOf("_data"), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val idx = cursor.getColumnIndex("_data")
                            if (idx >= 0) cursor.getString(idx) else null
                        } else null
                    }
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Build file path for a Downloads item by its MediaStore row ID (API 29+). Requires All files access. */
    private fun getDownloadsPathByMediaStoreId(id: String): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            val projection = arrayOf(
                MediaStore.Downloads.RELATIVE_PATH,
                MediaStore.Downloads.DISPLAY_NAME
            )
            val selection = "${MediaStore.Downloads._ID}=?"
            contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                arrayOf(id),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val relPathIdx = cursor.getColumnIndex(MediaStore.Downloads.RELATIVE_PATH)
                    val nameIdx = cursor.getColumnIndex(MediaStore.Downloads.DISPLAY_NAME)
                    if (relPathIdx >= 0 && nameIdx >= 0) {
                        val relPath = cursor.getString(relPathIdx) ?: ""
                        val name = cursor.getString(nameIdx) ?: return null
                        val base = Environment.getExternalStorageDirectory().absolutePath
                        val path = if (relPath.endsWith("/")) base + "/" + relPath + name else base + "/" + relPath + "/" + name
                        path
                    } else null
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Open file by absolute path. Only safe when app has All files access (MANAGE_EXTERNAL_STORAGE). */
    private fun openFileByPath(path: String): ParcelFileDescriptor? {
        return try {
            val file = File(path)
            if (file.exists() && file.canRead()) {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            } else null
        } catch (_: Exception) {
            null
        }
    }

    /** Copy content from URI to app cache and return PFD for the copy. */
    private fun copyUriToCacheAndOpen(uri: Uri): ParcelFileDescriptor? {
        return try {
            contentResolver.openInputStream(uri)?.use { input ->
                val copy = File(cacheDir, "pdf_${System.currentTimeMillis()}.pdf")
                copy.outputStream().use { output ->
                    input.copyTo(output)
                }
                ParcelFileDescriptor.open(copy, ParcelFileDescriptor.MODE_READ_ONLY)
            }
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    /** Launches Settings → All files access for this app. When user returns, opens picker if they granted. */
    private val requestAllFilesAccess = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { _ ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()) {
            openDocument.launch("application/pdf")
        }
    }

    /** Open PDF from assets (sample.pdf) for testing. Copies to cache and navigates to reader. */
    fun openSamplePdfFromAssets() {
        val app = application as? FocusPdfApplication ?: return
        val assetUri = "asset:///sample.pdf"
        try {
            assets.open("sample.pdf").use { input ->
                val copy = File(cacheDir, "sample_${System.currentTimeMillis()}.pdf")
                copy.outputStream().use { output -> input.copyTo(output) }
                val pfd = ParcelFileDescriptor.open(copy, ParcelFileDescriptor.MODE_READ_ONLY)
                app.setPendingPfd(assetUri, pfd)
                app.setPendingUriToNavigate(assetUri)
            }
        } catch (_: Exception) { }
    }

    private fun launchAllFilesAccessSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val appIntent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:$packageName")
            }
            val intent = if (packageManager.resolveActivity(appIntent, 0) != null) {
                appIntent
            } else {
                Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
            }
            requestAllFilesAccess.launch(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as FocusPdfApplication
        setContent {
            var darkTheme by remember { mutableStateOf(app.getDarkMode()) }
            LaunchedEffect(darkTheme) {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme
                }
            }
            FocusPDFTheme(darkTheme = darkTheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    NavGraph(
                        onOpenFilePicker = { openDocument.launch("application/pdf") },
                        onRequestAllFilesAccess = { launchAllFilesAccessSettings() },
                        onOpenSamplePdf = { openSamplePdfFromAssets() },
                        onToggleDarkMode = {
                            darkTheme = !darkTheme
                            app.setDarkMode(darkTheme)
                        },
                        isDarkMode = darkTheme
                    )
                }
            }
        }
    }
}
