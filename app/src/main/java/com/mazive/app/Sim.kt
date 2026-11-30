package com.mazive.app

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager

class SimInfo(val slot: Int, val subId: Int, val numero: String, val iccid: String, val operadora: String)

/** Que cartões há no telemóvel, em que slot, e qual o número/ICCID (o ICCID permite perceber que trocaram de cartão). */
object Sim {
    @SuppressLint("MissingPermission")
    fun lista(ctx: Context): List<SimInfo> {
        return try {
            val sm = ctx.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as SubscriptionManager
            val l: List<SubscriptionInfo> = sm.activeSubscriptionInfoList ?: return emptyList()
            l.sortedBy { it.simSlotIndex }.map {
                SimInfo(it.simSlotIndex + 1, it.subscriptionId, U.num9(it.number), it.iccId ?: "", (it.carrierName ?: "").toString())
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun doSlot(ctx: Context, slot: Int): SimInfo? = lista(ctx).firstOrNull { it.slot == slot }

    /** há cartão neste slot? (sem permissão de telefone devolve true para não bloquear por engano) */
    fun presente(ctx: Context, slot: Int): Boolean {
        return try {
            val l = lista(ctx)
            if (l.isEmpty()) return true
            l.any { it.slot == slot }
        } catch (e: Exception) { true }
    }

    @SuppressLint("MissingPermission")
    fun contaChamada(ctx: Context, slot: Int): PhoneAccountHandle? {
        return try {
            val t = ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            val contas = t.callCapablePhoneAccounts
            if (contas.isEmpty()) return null
            val info = doSlot(ctx, slot)
            if (info != null && Build.VERSION.SDK_INT >= 26) {
                for (c in contas) {
                    val tm = (ctx.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager).createForSubscriptionId(info.subId)
                    val pa = t.getPhoneAccount(c)
                    val sid = try { tm.subscriberId } catch (e: Exception) { null }
                    if (pa != null && sid != null && pa.address != null && pa.address.toString().contains(sid)) return c
                }
            }
            contas[(slot - 1).coerceIn(0, contas.size - 1)]
        } catch (e: Exception) {
            null
        }
    }

    fun slotDaSubscricao(ctx: Context, subId: Int): Int {
        return lista(ctx).firstOrNull { it.subId == subId }?.slot ?: 0
    }
}
