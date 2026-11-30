package com.mazive.app

import android.content.Context
import android.os.PowerManager

/** Acende o ecrã quando há trabalho e apaga-o quando a fila acaba (ou deixa sempre aceso). */
object Ecra {
    private var wl: PowerManager.WakeLock? = null

    @Suppress("DEPRECATION")
    fun acordar(ctx: Context) {
        try {
            val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
            if (wl == null) wl = pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP, "mazive:ecra")
            val w = wl!!
            if (!w.isHeld) w.acquire(5 * 60 * 1000L)
        } catch (e: Exception) { }
    }

    fun soltar() {
        try { val w = wl; if (w != null && w.isHeld) w.release() } catch (e: Exception) { }
    }
}
