package com.mazive.app

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** Tudo o que o app guarda no telemóvel (a configuração verdadeira vive na nuvem). */
class Config(ctx: Context) {
    private val p: SharedPreferences = ctx.applicationContext.getSharedPreferences("mazive", Context.MODE_PRIVATE)

    private fun s(k: String, d: String = ""): String = p.getString(k, d) ?: d

    var endereco: String
        get() = s("endereco")
        set(v) { p.edit().putString("endereco", v.trim().trimEnd('/')).apply() }
    var host: String
        get() = s("host")
        set(v) { p.edit().putString("host", v.trim().trimEnd('/')).apply() }
    var dispId: String
        get() = s("dispId")
        set(v) { p.edit().putString("dispId", v).apply() }
    var nome: String
        get() = s("nome")
        set(v) { p.edit().putString("nome", v).apply() }
    var revendedor: String
        get() = s("revendedor")
        set(v) { p.edit().putString("revendedor", v).apply() }
    var ligado: Boolean
        get() = p.getBoolean("ligado", true)
        set(v) { p.edit().putBoolean("ligado", v).apply() }
    var ecra: String
        get() = s("ecra", "trabalho")
        set(v) { p.edit().putString("ecra", v).apply() }
    var ecraSeg: Int
        get() = p.getInt("ecraSeg", 5)
        set(v) { p.edit().putInt("ecraSeg", v).apply() }
    var aparelhoId: String
        get() { var v = s("aparelhoId"); if (v.isEmpty()) { v = java.util.UUID.randomUUID().toString(); p.edit().putString("aparelhoId", v).apply() }; return v }
        set(v) { p.edit().putString("aparelhoId", v).apply() }
    var ussdSlotsAvisados: Boolean
        get() = p.getBoolean("slotsAvisados", false)
        set(v) { p.edit().putBoolean("slotsAvisados", v).apply() }
    /** pedido que estava a ser executado: se o app morrer a meio, NUNCA se repete (fica "a verificar" na nuvem) */
    var emCurso: String
        get() = s("emCurso")
        set(v) { p.edit().putString("emCurso", v).apply() }
    var emCursoSim: Int
        get() = p.getInt("emCursoSim", 1)
        set(v) { p.edit().putInt("emCursoSim", v).apply() }
    var feitasDia: String
        get() = s("feitasDia")
        set(v) { p.edit().putString("feitasDia", v).apply() }
    var feitas: Int
        get() = p.getInt("feitas", 0)
        set(v) { p.edit().putInt("feitas", v).apply() }
    var cfgJson: String
        get() = s("cfgJson", "{}")
        set(v) { p.edit().putString("cfgJson", v).apply() }
    var cfgVersao: Int
        get() = p.getInt("cfgVersao", -1)
        set(v) { p.edit().putInt("cfgVersao", v).apply() }
    var outbox: String
        get() = s("outbox", "[]")
        set(v) { p.edit().putString("outbox", v).apply() }
    var atualizacaoJson: String
        get() = s("atualizacao", "{}")
        set(v) { p.edit().putString("atualizacao", v).apply() }

    val ligadoNaNuvem: Boolean get() = endereco.isNotEmpty() && dispId.isNotEmpty()

    fun cfg(): JSONObject = try { JSONObject(cfgJson) } catch (e: Exception) { JSONObject() }
    fun atualizacao(): JSONObject = try { JSONObject(atualizacaoJson) } catch (e: Exception) { JSONObject() }

    fun contarFeita() {
        val hoje = U.diaChave(U.agora())
        if (feitasDia != hoje) { feitasDia = hoje; feitas = 0 }
        feitas = feitas + 1
    }
    fun feitasHoje(): Int = if (feitasDia == U.diaChave(U.agora())) feitas else 0

    /** esquece a ligação (trocar de código ou de nuvem) */
    fun esquecer() {
        p.edit().remove("endereco").remove("dispId").remove("nome").remove("revendedor").remove("cfgJson").remove("cfgVersao").remove("outbox").remove("emCurso").apply()
    }

    fun guardarOutbox(l: JSONArray) { outbox = l.toString() }
}
