package com.mazive.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel("motor", "Motor do Mazive", NotificationManager.IMPORTANCE_LOW))
        }
        Registo.add("Mazive " + BuildConfig.VERSION_NAME + " iniciado")
    }
}
