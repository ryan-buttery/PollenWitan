package com.ryan.pollenwitan

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import com.ryan.pollenwitan.data.repository.ProfileRepository
import com.ryan.pollenwitan.ui.navigation.Screen
import com.ryan.pollenwitan.worker.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

// Dynamic shortcuts use the installed package name in both debug and release builds.
internal suspend fun Context.observeShortcuts() = withContext(Dispatchers.IO) {
    val manager = getSystemService(ShortcutManager::class.java) ?: return@withContext
    val repo = ProfileRepository(this@observeShortcuts)
    combine(repo.getProfiles(), repo.getSelectedProfileId()) { profiles, selected ->
        (profiles.find { it.id == selected } ?: profiles.firstOrNull())?.displayName
    }.distinctUntilChanged().collect { name ->
        fun shortcut(id: String, label: String, route: String, icon: Int) =
            ShortcutInfo.Builder(this@observeShortcuts, id)
                .setShortLabel(label)
                .setIcon(Icon.createWithResource(this@observeShortcuts, icon))
                .setIntent(Intent(this@observeShortcuts, MainActivity::class.java)
                    .setAction(Intent.ACTION_VIEW)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(NotificationHelper.EXTRA_NAVIGATE_TO, route))
                .build()

        val log = listOfNotNull(getString(R.string.shortcut_log), name).joinToString(" · ")
        if (!manager.isRateLimitingActive) {
            manager.dynamicShortcuts = listOf(
                shortcut("today", getString(R.string.shortcut_today), Screen.Dashboard.route,
                    android.R.drawable.ic_menu_today),
                shortcut("log", log, Screen.SymptomCheckIn.createRoute(), android.R.drawable.ic_menu_edit)
            )
        }
    }
}
