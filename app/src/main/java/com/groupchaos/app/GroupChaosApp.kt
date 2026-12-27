package com.groupchaos.app

import android.app.Application
import com.groupchaos.app.cleanup.CleanupScheduler
import com.groupchaos.app.data.MessageRepository
import com.groupchaos.app.data.db.AppDatabase
import com.groupchaos.app.widget.GroupChaosWidgetProvider
import com.groupchaos.app.privacy.LocalCrashReport
import com.groupchaos.app.learning.CommunityKeywords

class GroupChaosApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val repository: MessageRepository by lazy {
        MessageRepository(
            database = database,
            onCardsChanged = { GroupChaosWidgetProvider.requestUpdate(this) },
            sharedWords = { CommunityKeywords.activeWords(this) }
        )
    }

    override fun onCreate() {
        super.onCreate()
        LocalCrashReport.install(this, BuildConfig.VERSION_NAME)
        CleanupScheduler.schedule(this)
    }
}
