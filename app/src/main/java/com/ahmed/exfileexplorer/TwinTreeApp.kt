package com.ahmed.exfileexplorer

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.ahmed.exfileexplorer.data.db.PreferencesRepository
import com.ahmed.exfileexplorer.data.db.TwinTreeDatabase
import com.ahmed.exfileexplorer.data.fs.LocalFileProvider

class TwinTreeApp : Application() {
    lateinit var database: TwinTreeDatabase
        private set
    lateinit var prefs: PreferencesRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = TwinTreeDatabase.getInstance(this)
        prefs = PreferencesRepository(this)
        LocalFileProvider.ensureStarterWorkspace(this)
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                TRANSFER_CHANNEL_ID,
                "File Transfers",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows progress for background copy, move, and archive operations"
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    companion object {
        const val TRANSFER_CHANNEL_ID = "twintree_transfers"
        const val TRANSFER_NOTIFICATION_ID = 4201
    }
}
