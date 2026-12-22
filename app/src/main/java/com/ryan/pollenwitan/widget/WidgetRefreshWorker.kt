package com.ryan.pollenwitan.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class WidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        WidgetDataProvider.refresh(applicationContext)
        PollenWidget().updateAll(applicationContext)
        return Result.success()
    }
}
