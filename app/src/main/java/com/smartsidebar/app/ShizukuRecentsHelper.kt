package com.smartsidebar.app

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader

data class RecentAppItem(
    val packageName: String,
    val label: String,
    val icon: Drawable
)

object ShizukuRecentsHelper {

    fun isShizukuReady(): Boolean {
        return try {
            Shizuku.pingBinder() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (e: Exception) {
            false
        }
    }

    private fun runShizukuCommand(cmd: Array<String>): Process {
        val method = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        )
        method.isAccessible = true
        return method.invoke(null, cmd, null, null) as Process
    }

    fun getRecentApps(context: Context, maxCount: Int = 10): List<RecentAppItem> {
        if (!isShizukuReady()) return emptyList()

        val packages = mutableListOf<String>()
        try {
            val process = runShizukuCommand(arrayOf("sh", "-c", "dumpsys activity recents"))
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val regex = Regex("""A=\d+:([a-zA-Z0-9._]+)""")
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                val match = regex.find(line ?: "")
                if (match != null) {
                    val pkg = match.groupValues[1]
                    if (pkg != context.packageName && !packages.contains(pkg)) {
                        packages.add(pkg)
                    }
                }
                if (packages.size >= maxCount) break
            }
            reader.close()
            process.waitFor()
        } catch (e: Exception) {
            e.printStackTrace()
        }

        val pm = context.packageManager
        val result = mutableListOf<RecentAppItem>()
        for (pkg in packages) {
            try {
                pm.getLaunchIntentForPackage(pkg) ?: continue
                val appInfo = pm.getApplicationInfo(pkg, 0)
                val label = pm.getApplicationLabel(appInfo).toString()
                val icon = pm.getApplicationIcon(appInfo)
                result.add(RecentAppItem(pkg, label, icon))
            } catch (_: Exception) {
                // Skip system/unlaunchable packages
            }
        }
        return result
    }
}
