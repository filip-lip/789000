package com.mazive.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import org.json.JSONArray
import org.json.JSONObject

/** Guarda a última SMS de saldo (a resposta do *100# pode chegar por SMS). */
object SmsSaldo {
    @Volatile var texto: String = ""
    @Volatile var quando: Long = 0L
    @Volatile var slot: Int = 0
}

/**
 * Cada SMS que chega vai para a nuvem (pagamentos M-Pesa, respostas de clientes, saldo). Ficam guardadas até a nuvem as aceitar:
 * nunca se perde uma SMS por falta de rede.
 */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val msgs = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (msgs.isEmpty()) return
        val corpo = msgs.joinToString("") { it.messageBody ?: "" }.take(1500)
        val de = msgs[0].originatingAddress ?: ""
        val sub = intent.getIntExtra("subscription", -1)
        val slot = if (sub >= 0) Sim.slotDaSubscricao(ctx, sub) else 0
        val cfg = Config(ctx)
        if (!cfg.ligadoNaNuvem) return

        Sms.guardar(de, corpo)
        val t = U.norm(corpo)
        val pagamentoMpesa = Regex("(confirmado|id\\s*trans)", RegexOption.IGNORE_CASE).containsMatchIn(corpo)
        val ehSaldo = !pagamentoMpesa && t.contains("saldo") && (t.contains("mb") || t.contains("mt"))
        if (ehSaldo) { SmsSaldo.texto = corpo; SmsSaldo.quando = U.agora(); SmsSaldo.slot = slot }

        val numerico = Regex("^\\+?[0-9]{6,}$").matches(de.trim())
        val pagamento = Regex("(confirmado|id\\s*trans)", RegexOption.IGNORE_CASE).containsMatchIn(corpo)
        if (!numerico && !pagamento && !ehSaldo) return                 // publicidade de operadoras: não vale a pena

        val item = JSONObject()
        if (ehSaldo && !pagamento) {
            item.put("caminho", "/d/" + cfg.dispId + "/estado")
            val s = JSONObject().put("saldoTexto", corpo).put("fonteSaldo", "SMS do *100#")
            if (slot == 2) item.put("corpo", JSONObject().put("sims", JSONArray().put(JSONObject()).put(s)))
            else item.put("corpo", JSONObject().put("sims", JSONArray().put(s).put(JSONObject())))
        } else {
            item.put("caminho", "/sms")
            item.put("corpo", JSONObject().put("texto", corpo).put("remetente", de).put("de", de))
        }
        Outbox.juntar(cfg, item)
        val pr = goAsync()
        Thread {
            try { Outbox.descarregar(cfg) } finally { pr.finish() }
        }.start()
    }
}
