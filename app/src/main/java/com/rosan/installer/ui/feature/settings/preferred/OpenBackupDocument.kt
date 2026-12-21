// SPDX-License-Identifier: GPL-3.0-only
package com.rosan.installer.ui.feature.settings.preferred

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContract

internal object OpenBackupDocument : ActivityResultContract<Unit, Uri?>() {
    // Some pickers ignore EXTRA_MIME_TYPES and only filter by the primary MIME type.
    override fun createIntent(context: Context, input: Unit): Intent =
        Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/json")

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        if (resultCode == Activity.RESULT_OK) intent?.data else null
}
