package com.mazive.app

import org.json.JSONObject

/** Constrói o roteiro de cada operação a partir das Opções USSD que a nuvem entrega (palavras + reserva). */
object Roteiros {
    private fun passos(o: JSONObject?): List<Passo> {
        val a = o?.optJSONArray("passos") ?: return emptyList()
        val r = ArrayList<Passo>()
        for (i in 0 until a.length()) {
            val x = a.optJSONObject(i) ?: continue
            r.add(Passo(listOf(x.optString("palavra", "")), if (x.isNull("reserva")) null else x.optInt("reserva")))
        }
        return r
    }

    private fun seccao(cfg: JSONObject, nome: String): JSONObject? = cfg.optJSONObject("ussdOpcoes")?.optJSONObject(nome)

    /** "2.8GB", "2.8 GB", "2,8GB"... para reconhecer o pacote na lista do menu */
    fun quantidades(mb: Int): List<String> {
        val gb = mb / 1024.0
        val inteiro = Math.round(gb).toDouble() == gb
        val l = ArrayList<String>()
        val s1 = if (inteiro) gb.toInt().toString() else String.format(java.util.Locale.US, "%.1f", gb)
        for (s in listOf(s1, s1.replace('.', ','))) { l.add(s + "gb"); l.add(s + " gb") }
        l.add(mb.toString() + "mb"); l.add(mb.toString() + " mb")
        return l
    }

    fun dados(cfg: JSONObject, sim: Int, mb: Int, numero: String): Roteiro? {
        val o = seccao(cfg, "dados") ?: return null
        val codigo = o.optString("codigo", "")
        if (codigo.isBlank()) return null
        return Roteiro(codigo, sim, passos(o), listOf(Campo(o.optString("campoMegas", ""), mb.toString()), Campo(o.optString("campoNumero", ""), numero)))
    }

    fun pacote(cfg: JSONObject, sim: Int, validade: String, mb: Int, numero: String): Roteiro? {
        val pac = seccao(cfg, "pacotes") ?: return null
        val pp = passos(pac)
        val lista = ArrayList<Passo>()
        var codigo = pac.optString("codigo", "")
        if (validade == "diamante") {
            val d = seccao(cfg, "diamante") ?: return null
            codigo = d.optString("codigo", "")
            lista.addAll(passos(d))
        } else if (pp.size >= 2) {
            lista.add(if (validade == "mensal") pp[1] else pp[0])
        }
        if (pp.size >= 4) { lista.add(pp[2]); lista.add(pp[3]) }          // pagamento com crédito, para outro número
        if (codigo.isBlank()) return null
        return Roteiro(codigo, sim, lista, listOf(Campo("numero", numero)), quantidades(mb))
    }

    fun saldo(cfg: JSONObject, sim: Int, valor: Int, numero: String): Roteiro? {
        val o = seccao(cfg, "saldo") ?: return null
        val codigo = o.optString("codigo", "")
        if (codigo.isBlank()) return null
        return Roteiro(codigo, sim, passos(o), listOf(Campo(o.optString("campoValor", ""), valor.toString()), Campo(o.optString("campoNumero", ""), numero)))
    }

    fun stock(cfg: JSONObject, sim: Int): Roteiro? {
        val o = seccao(cfg, "stock") ?: return null
        val codigo = o.optString("codigo", "")
        if (codigo.isBlank()) return null
        return Roteiro(codigo, sim, passos(o), emptyList())
    }

    fun cartao(cfg: JSONObject, sim: Int): Roteiro? {
        val o = seccao(cfg, "cartao") ?: return null
        val codigo = o.optString("codigo", "")
        if (codigo.isBlank()) return null
        return Roteiro(codigo, sim, passos(o), emptyList())
    }

    fun consulta(cfg: JSONObject, sim: Int): Roteiro {
        val codigo = seccao(cfg, "consulta")?.optString("codigo", "") ?: ""
        return Roteiro(if (codigo.isBlank()) "*100#" else codigo, sim, emptyList(), emptyList())
    }
}
