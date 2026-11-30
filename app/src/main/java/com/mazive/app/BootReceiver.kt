package com.mazive.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

/** Depois de reiniciar o telemóvel, o motor volta a ligar sozinho. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val cfg = Config(ctx)
        if (!cfg.ligadoNaNuvem || !cfg.ligado) return
        try {
            val i = Intent(ctx, MotorService::class.java)
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
        } catch (e: Exception) {
            Registo.add("Não consegui arrancar depois de reiniciar: abre o app uma vez.")
        }
    }
}
