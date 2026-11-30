package com.mazive.app

import android.content.Context
import android.os.Build
import android.telephony.SmsManager

object SmsEnviador {
    /** envia uma SMS pelo cartão do slot indicado; devolve null se correu bem, ou o motivo do erro */
    fun enviar(ctx: Context, slot: Int, numero: String, texto: String): String? {
        return try {
            val info = Sim.doSlot(ctx, slot)
            val sm: SmsManager =
                if (info != null && Build.VERSION.SDK_INT >= 31) ctx.getSystemService(SmsManager::class.java).createForSubscriptionId(info.subId)
                else if (info != null && Build.VERSION.SDK_INT >= 22) SmsManager.getSmsManagerForSubscriptionId(info.subId)
                else SmsManager.getDefault()
            val partes = sm.divideMessage(texto)
            if (partes.size > 1) sm.sendMultipartTextMessage(numero, null, partes, null, null) else sm.sendTextMessage(numero, null, texto, null, null)
            null
        } catch (e: Exception) {
            e.message ?: "erro ao enviar SMS"
        }
    }
}
