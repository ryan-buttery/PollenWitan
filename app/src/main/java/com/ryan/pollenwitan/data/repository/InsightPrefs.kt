package com.ryan.pollenwitan.data.repository

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map
import com.ryan.pollenwitan.domain.model.PollenType

private val Context.insightStore by preferencesDataStore(name = "dashboard_insights")

class InsightPrefs(context: Context) {
    private val store = context.insightStore
    private fun dismissed(id: String) = stringSetPreferencesKey("hidden_$id")
    fun hidden(id: String) = store.data.map { it[dismissed(id)].orEmpty() }
    suspend fun hide(id: String, type: PollenType) {
        store.edit { it[dismissed(id)] = it[dismissed(id)].orEmpty() + type.name }
    }

    suspend fun nextIndex(id: String): Int {
        val key = intPreferencesKey("rotation_$id")
        return store.edit { it[key] = (it[key] ?: -1) + 1 }[key] ?: 0
    }
}
