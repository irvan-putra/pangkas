package com.vanipy.pangkas

import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Process
import android.os.storage.StorageManager
import android.app.usage.StorageStats

/**
 * Reads Android's per-app storage numbers.
 *
 * This exists because the file scan cannot see `Android/data`: those directories belong to other
 * apps and are closed to every app on Android 11 and later, even with all-files access. Asking
 * the system for each app's own measurement is the documented way to see that space.
 */
class AppUsageReader(private val context: Context) {

    fun read(): AppUsageResult {
        val packageManager = context.packageManager
        val statsManager = context.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
        val apps = ArrayList<AppUsage>()
        var unreadable = 0
        for (app in packageManager.getInstalledApplications(0)) {
            val stats: StorageStats = try {
                statsManager.queryStatsForPackage(StorageManager.UUID_DEFAULT, app.packageName, Process.myUserHandle())
            } catch (missing: PackageManager.NameNotFoundException) {
                unreadable++
                continue
            } catch (denied: SecurityException) {
                unreadable++
                continue
            }
            apps.add(
                AppUsage(
                    packageName = app.packageName,
                    label = packageManager.getApplicationLabel(app).toString(),
                    dataBytes = stats.dataBytes,
                    cacheBytes = stats.cacheBytes,
                    apkBytes = stats.appBytes,
                ),
            )
        }
        return AppUsageSummary.result(apps, unreadable)
    }
}
