package com.mazive.app

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

/** Mantém o motor vivo mesmo com o app fechado. */
class MotorService : Service() {
    companion object {
        @Volatile var motor: Motor? = null

        fun iniciar(ctx: Context) {
            try {
                val i = Intent(ctx, MotorService::class.java)
                if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
            } catch (e: Exception) {
                Registo.add("Não consegui iniciar o motor: " + (e.message ?: ""))
            }
        }

        fun parar(ctx: Context) {
            motor?.parar(); motor = null
            ctx.stopService(Intent(ctx, MotorService::class.java))
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "motor") else Notification.Builder(this)
        val n = b.setContentTitle("Mazive").setContentText("A trabalhar para a tua loja").setSmallIcon(android.R.drawable.stat_notify_sync).setOngoing(true).build()
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) else startForeground(1, n)
        } catch (e: Exception) {
            Registo.add("Primeiro plano recusado: " + (e.message ?: ""))
        }
        if (motor == null) {
            val m = Motor(applicationContext)
            motor = m
            Thread { try { m.correr() } catch (e: Exception) { Registo.add("O motor parou: " + (e.message ?: "")) } finally { if (motor === m) motor = null } }.start()
            Registo.add("Motor ligado")
        }
        return START_STICKY
    }

    override fun onDestroy() {
        motor?.parar(); motor = null
        super.onDestroy()
    }
}
