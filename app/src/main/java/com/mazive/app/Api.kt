package com.mazive.app

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

class Resp(val codigo: Int, val corpo: String) {
    val ok: Boolean get() = codigo in 200..299
    fun json(): JSONObject? = try { JSONObject(corpo) } catch (e: Exception) { null }
    fun erro(): String = json()?.optString("erro", "") ?: ""
}

/** Conversa com a nuvem. Todas as chamadas têm limite de tempo: nada fica pendurado. */
object Api {
    fun pedir(metodo: String, url: String, corpo: JSONObject?, leituraMs: Int = 20000): Resp {
        var c: HttpURLConnection? = null
        return try {
            c = URL(url).openConnection() as HttpURLConnection
            c.requestMethod = metodo
            c.connectTimeout = 15000
            c.readTimeout = leituraMs
            c.setRequestProperty("Accept", "application/json")
            c.setRequestProperty("User-Agent", "Mazive/" + BuildConfig.VERSION_NAME)
            if (corpo != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                c.outputStream.use { it.write(corpo.toString().toByteArray(Charsets.UTF_8)) }
            }
            val codigo = c.responseCode
            val fluxo = if (codigo >= 400) c.errorStream else c.inputStream
            val texto = if (fluxo == null) "" else BufferedReader(InputStreamReader(fluxo, Charsets.UTF_8)).use { it.readText() }
            Resp(codigo, texto)
        } catch (e: Exception) {
            Resp(0, "sem ligação: " + (e.message ?: e.javaClass.simpleName))
        } finally {
            try { c?.disconnect() } catch (e: Exception) { }
        }
    }

    fun get(cfg: Config, caminho: String): Resp = pedir("GET", cfg.endereco + caminho, null)
    fun post(cfg: Config, caminho: String, j: JSONObject): Resp = pedir("POST", cfg.endereco + caminho, j)

    /** troca o código do dispositivo pelo endereço da conta */
    fun ligar(host: String, codigo: String, aparelhoId: String, modelo: String): Resp {
        val j = JSONObject()
        j.put("codigo", codigo)
        j.put("aparelho", JSONObject().put("id", aparelhoId).put("modelo", modelo))
        return pedir("POST", host.trimEnd('/') + "/api/ligar", j)
    }
}
