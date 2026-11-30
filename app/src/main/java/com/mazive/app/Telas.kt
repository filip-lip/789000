package com.mazive.app

import android.app.AlertDialog
import android.graphics.Color
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject

// ───────────── componentes pequenos ─────────────

/** [ − n + ] */
fun MainActivity.stepper(valor: Int, min: Int, max: Int, aoMudar: (Int) -> Unit): LinearLayout {
    val l = caixa(false)
    l.gravity = Gravity.CENTER_VERTICAL
    var v = valor
    val n = tv(v.toString(), 18f, Cor.tinta, true)
    n.gravity = Gravity.CENTER
    n.minWidth = dp(44)
    val menos = botaoUi("−", false, true) { if (v > min) { v--; n.text = v.toString(); aoMudar(v) } }
    val mais = botaoUi("+", false, true) { if (v < max) { v++; n.text = v.toString(); aoMudar(v) } }
    l.addView(menos); l.addView(n); l.addView(mais)
    return l
}

fun MainActivity.precisaResumo(): Boolean {
    if (resumo.length() > 0) return false
    bg { val r = Api.get(cfg, "/d/" + cfg.dispId + "/resumo"); r.json()?.let { resumo = it }; runOnUiThread { if (resumo.length() > 0) abrir(qual) } }
    return true
}

fun MainActivity.slotAtivo(c: JSONObject, slot: Int): Boolean = c.optJSONArray("sims")?.optJSONObject(slot - 1)?.optBoolean("ativo", true) ?: true

// ───────────── Modo ─────────────
fun MainActivity.telaModo() {
    val c = cfg.cfg()
    val modos = c.optJSONObject("modos") ?: JSONObject()
    var trabalho = if (c.optBoolean("modoDist", false)) "distribuicao" else "revenda"
    val ativo = HashMap<String, Boolean>()
    val sims = HashMap<String, HashSet<Int>>()
    for (k in listOf("dados", "saldo", "pacotes")) {
        val m = modos.optJSONObject(k)
        ativo[k] = m?.optBoolean("ativo", false) ?: false
        val s = HashSet<Int>()
        val a = m?.optJSONArray("sims")
        if (a != null) for (i in 0 until a.length()) s.add(a.optInt(i))
        sims[k] = s
    }
    val producaoAtiva = c.optBoolean("producaoAtiva", false)
    base("Modo") { col ->
        col.mais(this, tv("Agora: " + (c.optJSONObject("modoAtual")?.optString("rotulo", "—") ?: "—"), 15f, Cor.primariaEscura, true), 6)
        col.mais(this, tv("Escolha para que serve este telemóvel. Os pedidos são feitos um de cada vez, pela ordem de chegada.", 14f, Cor.mudo), 6)
        val corpo = caixa()
        col.mais(this, corpo, 6)
        fun desenhar() {
            corpo.removeAllViews()
            fun radio(v: String, titulo: String, desc: String) {
                val on = trabalho == v
                val x = cartaoUi(if (on) Cor.infoFundo else Color.WHITE, if (on) Cor.primaria else Cor.borda)
                x.addView(tv((if (on) "◉  " else "○  ") + titulo, 16f, Cor.tinta, true))
                x.addView(tv(desc, 13f, Cor.mudo))
                x.setOnClickListener { trabalho = v; desenhar() }
                corpo.mais(this, x, 10)
            }
            radio("revenda", "Vender aos clientes", "Escolhe abaixo o que faz e em que SIMs.")
            if (trabalho == "revenda") {
                val nomes = listOf(Triple("dados", "Transferência de Dados", "Transfere megas pelo código de dados (SIM1, depois SIM2)."), Triple("saldo", "Transferência de Saldo", "Transfere crédito. Até 20 000 MT por SIM por dia."), Triple("pacotes", "Activação de Pacotes", "Activa pacotes Semanais, Mensais e Diamante para o número do cliente."))
                for ((k, t, d) in nomes) {
                    val on = ativo[k] == true
                    val x = cartaoUi(if (on) Cor.infoFundo else Color.WHITE, if (on) Cor.primaria else Cor.borda)
                    x.addView(tv((if (on) "☑  " else "☐  ") + t, 16f, Cor.tinta, true))
                    x.addView(tv(d, 13f, Cor.mudo))
                    if (on) {
                        val l = caixa(false)
                        l.addView(tv("SIMs:  ", 13f, Cor.mudo))
                        for (s in 1..2) if (slotAtivo(c, s)) l.addView(chipUi("SIM" + s, sims[k]!!.contains(s)) { if (!sims[k]!!.remove(s)) sims[k]!!.add(s); desenhar() }, LinearLayout.LayoutParams(AUTO, AUTO).also { it.rightMargin = dp(8) })
                        x.mais(this, l, 8)
                    }
                    val topoClique = x.getChildAt(0)
                    topoClique.setOnClickListener { ativo[k] = !on; if (ativo[k] == true && sims[k]!!.isEmpty()) { for (s in 1..2) if (slotAtivo(c, s)) sims[k]!!.add(s) }; desenhar() }
                    corpo.mais(this, x, 8)
                }
            }
            radio("distribuicao", "Distribuição de stock", "Não vende. Recebe as sobras dos outros telemóveis e abastece os que ficam com pouco.")
            corpo.mais(this, tv("OU, SOZINHO", 12f, Cor.mudo, true), 14)
            val p = cartaoUi(if (producaoAtiva) Cor.sinalFundo else Color.WHITE, if (producaoAtiva) Cor.sinal else Cor.borda)
            val pr = c.optJSONObject("producao")
            p.addView(tv("Produção de Stock" + (if (producaoAtiva) "  ● a produzir" else ""), 16f, Cor.tinta, true))
            p.addView(tv("Compra o pacote " + (pr?.optDouble("precoPacote", 150.0)?.toInt() ?: 150) + "MT = " + (pr?.optDouble("gbPacote", 7.0)?.toInt() ?: 7) + "GB com crédito, várias vezes, no próprio cartão. Enquanto produz, não vende.", 13f, Cor.mudo))
            if (producaoAtiva) p.mais(this, botaoUi("Parar produção", false, true) { confirmar("Parar produção", "O telemóvel volta ao modo de venda.") { enviar("/d/" + cfg.dispId + "/parar-producao", JSONObject(), "Produção parada") { abrir("modo") } } }, 8)
            else p.mais(this, botaoUi("Produzir stock...", false, true) { dialogoProduzir(c) }, 8)
            corpo.mais(this, p, 8)
        }
        desenhar()
        col.mais(this, botaoUi("Aplicar") {
            val j = JSONObject().put("trabalho", trabalho)
            for (k in listOf("dados", "saldo", "pacotes")) {
                val a = JSONArray(); for (s in sims[k]!!.sorted()) a.put(s)
                j.put(k, JSONObject().put("ativo", ativo[k] == true).put("sims", a))
            }
            enviar("/d/" + cfg.dispId + "/modos", j, "Modo guardado") { voltar() }
        }, 18)
    }
}

fun MainActivity.dialogoProduzir(c: JSONObject) {
    val col = caixa()
    col.setPadding(dp(18), dp(14), dp(18), dp(6))
    col.addView(tv("Quantas ativações em cada SIM?", 16f, Cor.tinta, true))
    val usar = HashMap<Int, Boolean>()
    val vezes = HashMap<Int, Int>()
    for (s in 1..2) if (slotAtivo(c, s)) {
        usar[s] = s == 1; vezes[s] = 15
        val l = caixa(false); l.gravity = Gravity.CENTER_VERTICAL
        val chk = chipUi("SIM" + s, s == 1) { }
        var on = s == 1
        chk.setOnClickListener { on = !on; usar[s] = on; chk.background = forma(if (on) Cor.infoFundo else Color.WHITE, 12, if (on) Cor.primaria else Cor.borda) }
        l.peso(this, chk, 1f, 0)
        l.addView(stepper(15, 1, 200) { vezes[s] = it })
        col.mais(this, l, 10)
    }
    AlertDialog.Builder(this).setView(col).setNegativeButton("Voltar", null).setPositiveButton("Iniciar") { _, _ ->
        val planos = JSONArray()
        for (s in 1..2) if (usar[s] == true) planos.put(JSONObject().put("sim", s).put("vezes", vezes[s] ?: 15))
        if (planos.length() == 0) { aviso("Escolhe pelo menos um SIM"); return@setPositiveButton }
        enviar("/d/" + cfg.dispId + "/produzir", JSONObject().put("planos", planos), "Produção iniciada") { abrir("modo") }
    }.show()
}

// ───────────── Cartões ─────────────
fun MainActivity.telaCartoes() {
    if (precisaResumo()) { base("Cartões") { it.mais(this, tv("A carregar...", 15f, Cor.mudo)) }; return }
    val c = cfg.cfg()
    base("Cartões") { col ->
        var slots = c.optString("slots", "ambos")
        val ls = caixa(false)
        for ((v, t) in listOf("ambos" to "Os dois slots", "1" to "Só slot 1", "2" to "Só slot 2")) ls.peso(this, chipUi(t, slots == v) { slots = v; enviar("/d/" + cfg.dispId + "/slots", JSONObject().put("slots", v), "Cartões guardados") { abrir("cartoes") } }, 1f, 3)
        col.mais(this, tv("Cartões a usar", 13f, Cor.mudo, true), 4)
        col.mais(this, ls, 6)
        for (slot in 1..2) {
            val cs = c.optJSONArray("sims")?.optJSONObject(slot - 1)
            val r = resumo.optJSONArray("sims")?.optJSONObject(slot - 1)
            val x = cartaoUi()
            if (cs != null && !cs.optBoolean("ativo", true)) { x.addView(tv("SIM" + slot + " · Slot " + slot + " — não usado", 16f, Cor.mudo, true)); col.mais(this, x, 12); continue }
            val limite = cs?.optInt("limite", 9) ?: 9
            val tx = r?.optInt("tx", 0) ?: 0
            x.addView(tv("SIM" + slot + " · Slot " + slot, 17f, Cor.primariaEscura, true))
            val num = cs?.optString("numero", "") ?: ""
            x.mais(this, tv("Número: " + (if (num.isEmpty()) "a ler..." else num), 14f, Cor.tinta, true), 6)
            x.mais(this, botaoUi("Ler de novo (*111#)", false, true) { enviar("/d/" + cfg.dispId + "/consultar", JSONObject(), "A ler o número e o saldo...") }, 8)
            var restantes = if (limite - tx < 0) 0 else limite - tx
            val l1 = caixa(false); l1.gravity = Gravity.CENTER_VERTICAL
            val t1 = caixa(); t1.addView(tv("Transacções restantes hoje", 14f, Cor.tinta, true)); t1.addView(tv("Feitas: " + tx + " de " + limite, 12f, Cor.mudo))
            l1.peso(this, t1, 1f, 0)
            l1.addView(stepper(restantes, 0, limite) { restantes = it })
            x.mais(this, l1, 12)
            val fl = campoUi("Limite por dia", limite.toString(), true)
            x.mais(this, tv("Limite de transacções por dia (máximo " + ((cfg.cfg().optInt("limite", 9))) + ")", 13f, Cor.mudo, true), 12)
            x.mais(this, fl, 4)
            val fs = campoUi("Saldo inicial (MB)", (r?.optDouble("mb", 0.0) ?: 0.0).toInt().toString(), true)
            x.mais(this, tv("Saldo inicial (MB)", 13f, Cor.mudo, true), 10)
            x.mais(this, fs, 4)
            var prot = cs?.optString("protecao", "Reserva") ?: "Reserva"
            x.mais(this, tv("Protecção de limite", 13f, Cor.mudo, true), 10)
            val lp = caixa(false)
            fun chipsProt() {
                lp.removeAllViews()
                for (p in listOf("Nenhuma", "Sobras auto", "Reserva")) lp.peso(this, chipUi(p, prot == p) { prot = p; chipsProt() }, 1f, 3)
            }
            chipsProt()
            x.mais(this, lp, 6)
            x.mais(this, tv("Reserva: guarda a última transferência do dia para as sobras. Sobras auto: tira as sobras sozinho quando chega ao limite.", 12f, Cor.mudo), 6)
            x.mais(this, botaoUi("Consultar saldo (*100#)", false) { enviar("/d/" + cfg.dispId + "/consultar", JSONObject(), "A consultar o saldo...") }, 12)
            val lb = caixa(false)
            lb.peso(this, botaoUi("Histórico de trocas", false) { slotHist = slot; ir("historico") }, 1f, 3)
            lb.peso(this, botaoUi("Guardar") {
                val j = JSONObject().put("protecao", prot).put("restantes", restantes).put("limite", fl.text.toString().trim()).put("saldoInicialMb", fs.text.toString().trim())
                enviar("/d/" + cfg.dispId + "/sim/" + slot, j, "SIM" + slot + " guardado") { resumo = JSONObject(); abrir("cartoes") }
            }, 1f, 3)
            x.mais(this, lb, 12)
            col.mais(this, x, 12)
        }
    }
}

// ───────────── Opções USSD ─────────────
fun MainActivity.telaUssd() {
    val c = cfg.cfg()
    val op = c.optJSONObject("ussdOpcoes") ?: JSONObject()
    val grupos = listOf("dados" to listOf("dados", "cartao", "consulta"), "saldo" to listOf("saldo"), "stock" to listOf("stock"), "pacotes" to listOf("pacotes", "diamante"))
    val rotulos = mapOf("dados" to "Dados", "saldo" to "Saldo", "stock" to "Stock", "pacotes" to "Pacotes")
    base("Opções USSD") { col ->
        col.mais(this, tv("A app procura estas palavras em cada menu. O número (reserva) só é usado se a palavra não aparecer.", 14f, Cor.mudo), 6)
        val tabs = caixa(false)
        for ((g, _) in grupos) tabs.peso(this, chipUi(rotulos[g] ?: g, tabUssd == g) { tabUssd = g; abrir("ussd") }, 1f, 2)
        col.mais(this, tabs, 10)
        val secoes = grupos.firstOrNull { it.first == tabUssd }?.second ?: listOf("dados")
        for (sec in secoes) {
            val o = op.optJSONObject(sec) ?: continue
            val x = cartaoUi()
            val cab = caixa(false); cab.gravity = Gravity.CENTER_VERTICAL
            cab.peso(this, tv(o.optString("titulo", sec), 17f, Cor.primariaEscura, true), 1f, 0)
            if (o.optString("codigo", "").isEmpty()) cab.addView(selo("Falta preencher", Cor.sinalFundo, Cor.sinal))
            x.addView(cab)
            val av = o.optString("aviso", "")
            if (av.isNotEmpty() && o.optString("codigo", "").isEmpty()) x.mais(this, tv(av, 12f, Cor.sinal), 6)
            val fc = campoUi("Ex.: *162#", o.optString("codigo", ""))
            x.mais(this, tv("Código", 12f, Cor.mudo, true), 10)
            x.mais(this, fc, 4)
            val pal = ArrayList<EditText>()
            val res = ArrayList<EditText>()
            val passos = o.optJSONArray("passos") ?: JSONArray()
            if (passos.length() > 0) {
                val h = caixa(false)
                h.addView(tv("Palavra procurada", 12f, Cor.mudo, true), LinearLayout.LayoutParams(0, AUTO, 1f))
                h.addView(tv("Reserva", 12f, Cor.mudo, true), LinearLayout.LayoutParams(dp(78), AUTO))
                x.mais(this, h, 10)
            }
            for (i in 0 until passos.length()) {
                val p = passos.optJSONObject(i) ?: continue
                val linha = caixa(false)
                val fp = campoUi("palavra", p.optString("palavra", ""), false, 0)
                val fr = campoUi("—", if (p.isNull("reserva")) "" else p.optInt("reserva").toString(), true, dp(70))
                linha.addView(fp, LinearLayout.LayoutParams(0, AUTO, 1f).also { it.rightMargin = dp(8) })
                linha.addView(fr)
                x.mais(this, linha, 6)
                pal.add(fp); res.add(fr)
            }
            val extras = LinkedHashMap<String, EditText>()
            for ((k, rot) in listOf("campoMegas" to "Campo dos megas", "campoNumero" to "Campo do número", "campoValor" to "Campo do valor", "smsComando" to "Comando por SMS", "smsPara" to "Enviar SMS para")) {
                if (!o.has(k)) continue
                val f = campoUi(rot, o.optString(k, ""))
                x.mais(this, tv(rot, 12f, Cor.mudo, true), 10)
                x.mais(this, f, 4)
                extras[k] = f
            }
            val lb = caixa(false)
            lb.peso(this, botaoUi("Repor por defeito", false, true) { confirmar("Repor", "Repor os valores de fábrica desta secção?") { enviar("/ussd/repor", JSONObject().put("secao", sec), "Valores repostos") { abrir("ussd") } } }, 1f, 3)
            lb.peso(this, botaoUi("Guardar", true, true) {
                val j = JSONObject().put("secao", sec).put("codigo", fc.text.toString().trim())
                for (i in pal.indices) { j.put("p" + (i + 1), pal[i].text.toString().trim()); j.put("r" + (i + 1), res[i].text.toString().trim()) }
                for ((k, f) in extras) j.put(k, f.text.toString().trim())
                enviar("/ussd", j, "Guardado") { abrir("ussd") }
            }, 1f, 3)
            x.mais(this, lb, 12)
            col.mais(this, x, 12)
        }
    }
}

// ───────────── Tirar sobras ─────────────
fun MainActivity.telaSobras() {
    if (precisaResumo()) { base("Tirar sobras") { it.mais(this, tv("A carregar...", 15f, Cor.mudo)) }; return }
    val c = cfg.cfg()
    base("Tirar sobras") { col ->
        col.mais(this, tv("Transfere o saldo de dados que sobrou para o número de sobras de cada SIM, em partes de 100–10 240 MB. Começa quando a fila estiver vazia.", 14f, Cor.mudo), 6)
        val escolhidos = HashSet<Int>()
        val limite = c.optInt("limite", 9)
        val campo = campoUi("9 dígitos", "", true)
        for (slot in 1..2) {
            if (!slotAtivo(c, slot)) continue
            val r = resumo.optJSONArray("sims")?.optJSONObject(slot - 1)
            val x = cartaoUi()
            var on = false
            val tt = tv("☐  SIM" + slot, 17f, Cor.primariaEscura, true)
            tt.setOnClickListener { on = !on; if (on) escolhidos.add(slot) else escolhidos.remove(slot); tt.text = (if (on) "☑  SIM" else "☐  SIM") + slot }
            x.addView(tt)
            val l = caixa(false)
            val b1 = caixa(); b1.addView(tv("Saldo de dados", 12f, Cor.mudo)); b1.addView(tv(if (r != null && r.optBoolean("gerido", false)) U.mb(r.optDouble("mb", 0.0)) else "—", 16f, Cor.tinta, true)); l.peso(this, b1, 1f, 0)
            val livres = (limite + 1) - (r?.optInt("tx", 0) ?: 0) - (r?.optInt("reservas", 0) ?: 0)
            val b2 = caixa(); b2.addView(tv("Transacções livres", 12f, Cor.mudo)); b2.addView(tv((if (livres < 0) 0 else livres).toString() + " de " + (limite + 1), 16f, Cor.tinta, true)); l.peso(this, b2, 1f, 0)
            x.mais(this, l, 10)
            col.mais(this, x, 10)
        }
        col.mais(this, tv("Enviar para (número de sobras)", 13f, Cor.mudo, true), 14)
        col.mais(this, campo, 4)
        col.mais(this, tv("No fim: *100# em cada SIM para confirmar que não sobrou nada.", 12f, Cor.mudo), 6)
        col.mais(this, botaoUi("Tirar sobras") {
            if (escolhidos.isEmpty()) { aviso("Escolhe um SIM"); return@botaoUi }
            val a = JSONArray(); for (s in escolhidos.sorted()) a.put(s)
            val n = campo.text.toString().trim()
            val j = JSONObject().put("sims", a)
            if (n.isNotEmpty()) j.put("numero", n)
            enviar("/d/" + cfg.dispId + "/sobras", j, "Pedido enviado: o telemóvel vai tirar as sobras") { voltar() }
        }, 16)
    }
}

// ───────────── Ecrã ─────────────
fun MainActivity.telaEcra() {
    base("Ecrã") { col ->
        col.mais(this, tv("Como a app controla o ecrã", 14f, Cor.primariaEscura, true), 6)
        val corpo = caixa()
        col.mais(this, corpo, 8)
        fun desenhar() {
            corpo.removeAllViews()
            for ((v, t, d) in listOf(Triple("trabalho", "Só quando há trabalho (recomendado)", "Acende o ecrã quando chega um pedido e apaga-o sozinho quando não houver mais nenhum pendente. Poupa bateria e o ecrã."), Triple("aceso", "Sempre aceso", "O ecrã fica aceso enquanto a app estiver a trabalhar. Útil para acompanhar os pedidos ao vivo."))) {
                val on = cfg.ecra == v
                val x = cartaoUi(if (on) Cor.infoFundo else Color.WHITE, if (on) Cor.primaria else Cor.borda)
                x.addView(tv((if (on) "◉  " else "○  ") + t, 16f, Cor.tinta, true))
                x.addView(tv(d, 13f, Cor.mudo))
                x.setOnClickListener { cfg.ecra = v; aplicarEcra(); desenhar() }
                corpo.mais(this, x, 10)
            }
            val x = cartaoUi()
            val l = caixa(false); l.gravity = Gravity.CENTER_VERTICAL
            val t = caixa(); t.addView(tv("Apagar depois de", 15f, Cor.tinta, true)); t.addView(tv("Espera com a fila vazia antes de apagar (segundos)", 12f, Cor.mudo))
            l.peso(this, t, 1f, 0)
            l.addView(stepper(cfg.ecraSeg, 1, 120) { cfg.ecraSeg = it })
            x.addView(l)
            corpo.mais(this, x, 10)
        }
        desenhar()
        col.mais(this, tv("A escolha fica guardada e volta depois de reiniciar.", 12f, Cor.mudo), 14)
    }
}

// ───────────── Histórico de trocas ─────────────
fun MainActivity.telaHistorico() {
    base("Histórico de trocas") { col ->
        val tabs = caixa(false)
        for (s in 1..2) tabs.peso(this, chipUi("SIM" + s, slotHist == s) { slotHist = s; abrir("historico") }, 1f, 3)
        col.mais(this, tabs, 6)
        val lista = caixa()
        col.mais(this, lista, 8)
        lista.addView(tv("A carregar...", 14f, Cor.mudo))
        val slot = slotHist
        bg {
            val r = Api.get(cfg, "/d/" + cfg.dispId + "/historico/" + slot)
            val j = r.json()
            runOnUiThread {
                if (qual != "historico" || slotHist != slot) return@runOnUiThread
                lista.removeAllViews()
                val a = j?.optJSONArray("trocas") ?: JSONArray()
                if (a.length() == 0) lista.addView(tv("Sem trocas registadas.", 14f, Cor.mudo))
                for (i in 0 until a.length()) {
                    val e = a.optJSONObject(i) ?: continue
                    val x = cartaoUi()
                    x.addView(tv(U.dataHora(e.optLong("quando", 0L)), 15f, Cor.tinta, true))
                    val tipo = e.optString("tipo")
                    val texto = when (tipo) {
                        "retirado" -> "Cartão retirado: " + e.optString("numero")
                        "inserido" -> (if (e.optString("de").isEmpty()) "—" else e.optString("de")) + " → " + e.optString("para") + (if (e.isNull("saldoMb")) "" else "\nSaldo encontrado: " + e.optInt("saldoMb") + " MB")
                        else -> "Saldo corrigido " + e.optInt("de") + " → " + e.optInt("para") + " MB pelo " + e.optString("via")
                    }
                    x.addView(tv(texto, 13f, Cor.mudo))
                    lista.mais(this, x, 8)
                }
                val dt = j?.optJSONObject("desdeTroca")
                if (dt != null) lista.mais(this, tv("Desde a troca: " + dt.optInt("tx") + " transacções · " + U.mb(dt.optDouble("mb", 0.0)), 13f, Cor.tinta, true), 10)
                lista.mais(this, tv("Os contadores \"desde a troca\" não voltam a zero à meia-noite.", 12f, Cor.mudo), 6)
            }
        }
    }
}

// ───────────── Fila e histórico ─────────────
fun MainActivity.telaFila() {
    base("Fila e histórico") { col ->
        val lista = caixa()
        col.mais(this, lista, 6)
        lista.addView(tv("A carregar...", 14f, Cor.mudo))
        bg {
            val r = Api.get(cfg, "/d/" + cfg.dispId + "/fila")
            val j = r.json()
            runOnUiThread {
                if (qual != "fila") return@runOnUiThread
                lista.removeAllViews()
                val a = j?.optJSONArray("itens") ?: JSONArray()
                if (a.length() == 0) lista.addView(tv("Ainda sem pedidos neste telemóvel.", 14f, Cor.mudo))
                for (i in 0 until a.length()) {
                    val e = a.optJSONObject(i) ?: continue
                    val st = e.optString("status")
                    val bom = st == "Concluido"
                    val mau = st == "Falhou" || st == "Verificar"
                    val x = cartaoUi()
                    val l = caixa(false)
                    val t = caixa(); t.addView(tv(e.optString("destino") + " · " + U.mb(e.optDouble("mb", 0.0)), 15f, Cor.tinta, true)); t.addView(tv(e.optString("ref") + " · SIM" + e.optInt("sim") + " · " + U.hhmm(e.optLong("quando", 0L)) + (if (e.optBoolean("teste")) " · teste" else ""), 12f, Cor.mudo))
                    l.peso(this, t, 1f, 0)
                    l.addView(selo(st, if (bom) Cor.okFundo else if (mau) Cor.alertaFundo else Cor.sinalFundo, if (bom) Cor.ok else if (mau) Cor.alerta else Cor.sinal))
                    x.addView(l)
                    lista.mais(this, x, 8)
                }
            }
        }
    }
}

// ───────────── Configuração ─────────────
fun MainActivity.telaConfig() {
    base("Configuração") { col ->
        val x = cartaoUi()
        x.addView(tv(cfg.nome, 18f, Cor.primariaEscura, true))
        x.addView(tv("Conta: " + cfg.revendedor, 14f, Cor.tinta))
        x.addView(tv("Nuvem: " + cfg.host, 12f, Cor.mudo))
        x.addView(tv("Versão do app: " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")", 12f, Cor.mudo))
        col.mais(this, x, 8)
        col.mais(this, botaoUi("Verificar atualização", false) {
            bg {
                val r = Api.get(cfg, "/versao")
                val at = r.json()?.optJSONObject("atualizacao")
                if (at != null) cfg.atualizacaoJson = at.toString()
                aviso(if (Atualizador.versaoNova(cfg) > 0) "Há uma versão nova: abre o ecrã principal e toca em Instalar." else "Já tens a versão mais recente.")
            }
        }, 12)
        col.mais(this, botaoUi("Reiniciar o motor", false) { MotorService.parar(this); MotorService.iniciar(this); aviso("Motor reiniciado") }, 8)
        col.mais(this, botaoUi("Ligar com outro código", false) {
            confirmar("Ligar com outro código", "Este telemóvel deixa de trabalhar para esta conta até ligares outro código.") { MotorService.parar(this); cfg.esquecer(); pilha.clear(); resumo = JSONObject(); abrir("boasvindas") }
        }, 8)
        col.mais(this, tv("DIÁRIO", 12f, Cor.mudo, true), 18)
        val lg = cartaoUi()
        for (l in Registo.todas().take(60)) lg.addView(tv(l, 11f, Cor.tinta))
        col.mais(this, lg, 6)
    }
}
