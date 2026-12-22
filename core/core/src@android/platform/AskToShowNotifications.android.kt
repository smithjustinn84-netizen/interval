package dev.justinsmith.interval.platform

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * Android 13 and up: the permission to post notifications, asked for when a workout starts, a Lift session first
 * rests or a reminder is turned on, whichever comes first, and it is not yet granted. The system would show its
 * prompt twice; the app keeps that it asked ([PromptRecord]) and takes the first answer. A refusal costs the
 * notifications only: the workout and the rest run on either way, the reminder's alarms fire into nothing, and
 * Settings says they are off ([NotificationCheck]).
 */
@Composable
actual fun AskToShowNotifications() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        val record = PromptRecord(context)
        if (granted || record.asked) return@LaunchedEffect
        // Kept as the prompt goes up, not once it is answered: a rotation under it would ask again.
        record.asked = true
        ask.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

/**
 * That the app has asked to show notifications on this phone, in a file of its own: a backup leaves it out
 * (`backup_rules.xml`, `data_extraction_rules.xml` in androidApp), as a new phone has not been asked.
 */
private class PromptRecord(context: Context) {
    private val preferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var asked: Boolean
        get() = preferences.getBoolean(ASKED, false)
        set(value) = preferences.edit().putBoolean(ASKED, value).apply()

    private companion object {
        const val FILE = "notification_prompt"
        const val ASKED = "asked"
    }
}
