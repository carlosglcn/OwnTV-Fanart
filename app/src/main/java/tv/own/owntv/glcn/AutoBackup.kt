package tv.own.owntv.glcn

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import org.koin.core.context.GlobalContext
import tv.own.owntv.core.backup.BackupManager
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * glcn: weekly automatic backup. Off until the person turns it on (Settings › Backup), and only after one backup was
 * saved by hand: the automatic one repeats that backup's choices — its folder, what it holds and which profiles (those
 * already went through the profile PIN step) — never with a password, so it can run unattended and never carries the
 * playlists' passwords. Copies go to a subfolder of that folder with dated names; the last [KEEP] stay, older automatic
 * ones are deleted. Backups saved by hand are never touched.
 */
object AutoBackup {
    private const val TAG = "glcn.AutoBackup"
    private const val PREFS = "glcn_auto_backup"
    private const val WORK = "glcn_auto_backup"
    const val SUBFOLDER = "OwnTV-auto"
    const val KEEP = 5
    private const val K_ON = "on"
    private const val K_FOLDER = "folder"
    private const val K_SECTIONS = "sections"
    private const val K_PROFILES = "profiles"
    private const val K_LAST = "last"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isOn(ctx: Context): Boolean = prefs(ctx).getBoolean(K_ON, false)

    /** The folder of the last backup saved by hand, or null before the first one. */
    fun folder(ctx: Context): String? = prefs(ctx).getString(K_FOLDER, null)

    fun lastAt(ctx: Context): Long = prefs(ctx).getLong(K_LAST, 0L)

    /** A backup saved by hand: its choices become the automatic one's. */
    fun remember(ctx: Context, folder: File, sections: Set<BackupManager.Section>, profileIds: Set<Long>) {
        prefs(ctx).edit()
            .putString(K_FOLDER, folder.absolutePath)
            .putStringSet(K_SECTIONS, sections.map { it.name }.toSet())
            .putStringSet(K_PROFILES, profileIds.map { it.toString() }.toSet())
            .apply()
    }

    fun setOn(ctx: Context, on: Boolean) {
        prefs(ctx).edit().putBoolean(K_ON, on).apply()
        val wm = WorkManager.getInstance(ctx)
        if (!on) { wm.cancelUniqueWork(WORK); return }
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(7, TimeUnit.DAYS)
            .setInitialDelay(1, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiresStorageNotLow(true).build())
            .build()
        wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** Writes one automatic backup now. False when there is nothing to repeat yet or it failed. */
    suspend fun runOnce(ctx: Context): Boolean {
        val p = prefs(ctx)
        val folder = p.getString(K_FOLDER, null) ?: return false
        val sections = p.getStringSet(K_SECTIONS, null)
            ?.mapNotNull { name -> BackupManager.Section.entries.firstOrNull { it.name == name } }?.toSet()
            ?.takeIf { it.isNotEmpty() } ?: BackupManager.Section.entries.toSet()
        val profiles = p.getStringSet(K_PROFILES, null)?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet()
        val target = File(folder, SUBFOLDER)
        val backup = GlobalContext.get().get<BackupManager>()
        val result = backup.export(target, sections, null, profiles, dated = true)
        return result.fold(
            onSuccess = {
                p.edit().putLong(K_LAST, System.currentTimeMillis()).apply()
                prune(target)
                true
            },
            onFailure = { Log.w(TAG, "automatic backup failed: ${it.message}"); false },
        )
    }

    /** Keeps the newest [KEEP] backups in the automatic subfolder. */
    private fun prune(dir: File) = runCatching {
        val own = BackupManager.BACKUP_FILENAME.substringAfterLast('.')
        dir.listFiles { f -> f.isFile && f.extension == own }
            ?.sortedByDescending { it.lastModified() }
            ?.drop(KEEP)
            ?.forEach { it.delete() }
    }
}

class AutoBackupWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        if (!AutoBackup.isOn(applicationContext)) return Result.success()
        // A failed run waits for next week rather than retrying in a loop against a missing USB stick.
        AutoBackup.runOnce(applicationContext)
        return Result.success()
    }
}
