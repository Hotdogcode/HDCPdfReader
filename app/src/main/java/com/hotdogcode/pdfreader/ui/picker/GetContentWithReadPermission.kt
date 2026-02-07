package com.hotdogcode.pdfreader.ui.picker

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract

/**
 * GetContent contract that adds FLAG_GRANT_READ_URI_PERMISSION to the launch intent.
 * Required on Samsung (and some OEMs) so the app receives read permission for the selected URI.
 */
class GetContentWithReadPermission : ActivityResultContract<String, android.net.Uri?>() {

    override fun createIntent(context: Context, input: String): Intent {
        return Intent(Intent.ACTION_GET_CONTENT).apply {
            type = input
            addCategory(Intent.CATEGORY_OPENABLE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): android.net.Uri? {
        return if (resultCode == Activity.RESULT_OK) intent?.data else null
    }
}
