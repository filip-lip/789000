package com.mazive.app

import org.json.JSONArray
import org.json.JSONObject

/** Fila de envios para a nuvem (SMS recebidas, resultados). Só sai da fila quando a nuvem aceita. */
object Outbox {
    private val trinco = Any()

    fun juntar(cfg: Config, item: JSONObject) {
        synchronized(trinco) {
            val l = try { JSONArray(cfg.outbox) } catch (e: Exception) { JSONArray() }
            item.put("criadoEm", U.agora())
            l.put(item)
            val nova = JSONArray()
            val inicio = if (l.length() > 200) l.length() - 200 else 0
            for (i in inicio until l.length()) nova.put(l.get(i))
            cfg.guardarOutbox(nova)
        }
    }

    /** tenta enviar tudo; devolve quantos ficaram por enviar */
    fun descarregar(cfg: Config): Int {
        synchronized(trinco) {
            val l = try { JSONArray(cfg.outbox) } catch (e: Exception) { JSONArray() }
            if (l.length() == 0) return 0
            val ficam = JSONArray()
            var parou = false
            for (i in 0 until l.length()) {
                val it = l.getJSONObject(i)
                if (parou) { ficam.put(it); continue }
                if (U.agora() - it.optLong("criadoEm", 0L) > 24 * 3600e3) continue       // passado um dia já não interessa
                val r = Api.post(cfg, it.optString("caminho"), it.optJSONObject("corpo") ?: JSONObject())
                if (r.ok) continue
                if (r.codigo in 400..499 && r.codigo != 429 && r.codigo != 408) { Registo.add("Nuvem recusou " + it.optString("caminho") + " (" + r.codigo + "): " + r.erro()); continue }
                parou = true; ficam.put(it)                                                // sem rede ou erro do servidor: tenta depois, pela mesma ordem
            }
            cfg.guardarOutbox(ficam)
            return ficam.length()
        }
    }
}
