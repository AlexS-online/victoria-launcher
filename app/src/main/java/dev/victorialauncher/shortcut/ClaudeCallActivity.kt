package dev.victorialauncher.shortcut

import android.app.Activity
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.Bundle
import android.os.Process
import android.widget.Toast

/**
 * Fork: an app-list entry of its own, «Звонок Claude», that starts Claude Duet's «Голосовой чат»
 * shortcut straight away. It exists so that something outside the launcher (the phone's side key,
 * whose double press can only open an app) can start that shortcut: only the default launcher may
 * start another app's shortcut, and this is that launcher.
 *
 * Nothing is shown: the shortcut is started through LauncherApps and the activity is gone.
 */
class ClaudeCallActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val message = start()
        if (message != null) Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        finish()
    }

    /** Null when the voice chat started; otherwise what to tell the person. */
    private fun start(): String? {
        val la = getSystemService(LauncherApps::class.java)
        if (!la.hasShortcutHostPermission()) {
            openDuet()
            return "Звонок Claude работает, только когда Victoria Launcher — основной лаунчер"
        }
        val q = LauncherApps.ShortcutQuery()
            .setPackage(DUET)
            .setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
            )
        val all = runCatching { la.getShortcuts(q, Process.myUserHandle()) }.getOrNull().orEmpty()
        val voice = all.firstOrNull { it.isEnabled && isVoice(it) }
        if (voice == null) {
            if (!openDuet()) return "Claude Duet не установлен"
            return if (all.isEmpty()) null else "У Claude Duet нет ярлыка «Голосовой чат» — открыл Duet"
        }
        // Through LauncherApps only: the publisher's own Intent is never rebuilt or touched.
        return runCatching { la.startShortcut(voice, null, null); null }
            .getOrElse { openDuet(); "Голосовой чат не открылся — открыл Duet" }
    }

    private fun isVoice(s: ShortcutInfo): Boolean {
        val label = "${s.shortLabel} ${s.longLabel} ${s.id}".lowercase()
        return listOf("голос", "voice").any { it in label }
    }

    private fun openDuet(): Boolean {
        val i = packageManager.getLaunchIntentForPackage(DUET) ?: return false
        return runCatching { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)
    }

    private companion object {
        const val DUET = "com.anthropic.aibo"
    }
}
