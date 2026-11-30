package com.mazive.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * O MOTOR. Em ciclo: diz à nuvem que está vivo (cartões, números, saldos), pede trabalho, executa UM pedido de cada vez e devolve o resultado.
 * REGRAS DE OURO (sem envios duplos):
 *  - um pedido de cada vez; antes de marcar o USSD fica guardado "em curso";
 *  - se o app morrer a meio, esse pedido volta à nuvem como DÚVIDA e nunca se repete sozinho;
 *  - o resultado fica numa fila persistente até a nuvem o aceitar; um pedido nunca é executado duas vezes por falta de rede.
 */
class Motor(private val ctx: Context) {
    private val cfg = Config(ctx)
    @Volatile private var correndo = true
    @Volatile private var forcar = false
    private var ultimoEstado = 0L
    private val saldoPendente = arrayOfNulls<String>(3)
    private val numeroLido = arrayOfNulls<String>(3)
    private var ultimaTarefa = 0L

    fun parar() { correndo = false }
    fun forcarCiclo() { forcar = true }

    fun correr() {
        recuperarEmCurso()
        while (correndo) {
            var espera = 4000L
            try { espera = passo() } catch (e: Exception) { Registo.add("Erro no motor: " + (e.message ?: e.javaClass.simpleName)); espera = 6000L }
            val fim = U.agora() + espera
            while (correndo && !forcar && U.agora() < fim) { try { Thread.sleep(250) } catch (e: InterruptedException) { break } }
            forcar = false
        }
        Ecra.soltar()
    }

    private fun recuperarEmCurso() {
        val ref = cfg.emCurso
        if (ref.isEmpty()) return
        Registo.add("O app reiniciou durante o pedido " + ref + ": fica a verificar (não se repete sozinho)")
        postarResultado(ref, "duvidoso", "O app reiniciou durante o envio", cfg.emCursoSim)
        cfg.emCurso = ""
    }

    private fun id(): String = cfg.dispId

    private fun passo(): Long {
        if (!cfg.ligadoNaNuvem) return 5000L
        val agora = U.agora()
        if (agora - ultimoEstado > 20000L) { enviarEstado(); ultimoEstado = U.agora() }
        Outbox.descarregar(cfg)
        if (!cfg.ligado) { Estado.mensagem = "Desligado"; return 5000L }
        if (Estado.desligadoServidor) { Estado.mensagem = "Desligado pelo servidor"; atualizarConfig(); return 5000L }

        val r = Api.get(cfg, "/d/" + id() + "/proxima?v=" + BuildConfig.VERSION_CODE)
        if (!r.ok) {
            Estado.semRede = r.codigo == 0
            Estado.mensagem = if (r.codigo == 0) "Sem ligação à nuvem" else "A nuvem respondeu " + r.codigo + " " + r.erro()
            return 8000L
        }
        Estado.semRede = false
        Estado.ultimoSinal = U.agora()
        val j = r.json() ?: return 5000L
        if (j.has("cfgVersao") && j.optInt("cfgVersao", -1) != cfg.cfgVersao) atualizarConfig()
        Estado.bloqueado = j.optBoolean("bloqueado", false)
        if (Estado.bloqueado) { Estado.mensagem = "Licença inativa"; return 15000L }
        if (j.optBoolean("atualizar", false)) {
            Estado.precisaAtualizar = true
            cfg.atualizacaoJson = JSONObject().put("apkUrl", j.optString("apkUrl")).put("notas", j.optString("notas")).put("obrigatoria", true).put("appAtual", 99999).toString()
            Estado.mensagem = "Atualização obrigatória: abre o app e toca em Instalar"
            return 15000L
        }
        if (!j.optBoolean("tarefaDisponivel", false)) {
            Estado.emCurso = ""
            Estado.mensagem = "À espera de pedidos"
            if (cfg.ecra == "aceso") Ecra.acordar(ctx)
            else if (ultimaTarefa > 0 && U.agora() - ultimaTarefa > cfg.ecraSeg * 1000L) { Ecra.soltar(); ultimaTarefa = 0 }
            val e = j.optInt("esperar", 5)
            return (if (e < 2) 2 else if (e > 6) 6 else e) * 1000L
        }
        Ecra.acordar(ctx)
        ultimaTarefa = U.agora()
        if (j.optString("tipo") == "comando") executarComando(j) else executarVenda(j)
        return 300L
    }

    // ───────────── estado (cartões, números, saldos) ─────────────
    private fun enviarEstado() {
        val c = cfg.cfg()
        val slots = c.optString("slots", "ambos")
        val sims = JSONArray()
        val enviados = BooleanArray(3)
        for (slot in 1..2) {
            val o = JSONObject()
            val usa = slots == "ambos" || slots == slot.toString()
            if (usa) {
                o.put("ausente", !Sim.presente(ctx, slot))
                val info = Sim.doSlot(ctx, slot)
                val n = numeroLido[slot] ?: (info?.numero ?: "")
                if (n.isNotEmpty()) o.put("numero", n)
                if (info != null && info.iccid.isNotEmpty()) o.put("iccid", info.iccid)
                val s = saldoPendente[slot]
                if (s != null) { o.put("saldoTexto", s); enviados[slot] = true }
            }
            sims.put(o)
        }
        val problemas = JSONArray()
        if (!UssdAccessibilityService.ligado()) problemas.put("Acessibilidade desligada")
        if (!Permissoes.todas(ctx)) problemas.put("Faltam permissões")
        val corpo = JSONObject().put("ligado", cfg.ligado).put("versaoApp", BuildConfig.VERSION_NAME).put("versaoCodigo", BuildConfig.VERSION_CODE).put("sims", sims).put("problemas", problemas)
        val r = Api.post(cfg, "/d/" + id() + "/estado", corpo)
        if (r.ok) { for (s in 1..2) if (enviados[s]) saldoPendente[s] = null }
        else if (r.codigo == 404) Registo.add("A nuvem já não conhece este dispositivo: liga outra vez com um código.")
    }

    private fun atualizarConfig() {
        val r = Api.get(cfg, "/d/" + id() + "/config")
        val j = r.json() ?: return
        if (!r.ok) return
        cfg.cfgJson = j.toString()
        cfg.cfgVersao = j.optInt("cfgVersao", -1)
        cfg.nome = j.optString("nome", cfg.nome)
        Estado.desligadoServidor = !j.optBoolean("ligado", true)
        val at = j.optJSONObject("atualizacao")
        if (at != null) cfg.atualizacaoJson = at.toString()
    }

    // ───────────── vendas ─────────────
    private fun paraEstado(r: ResultadoUssd): String {
        if (r.motivo == "sem_stock") return "sem_stock"
        return when (r.cls) {
            Cls.SUCESSO -> "sucesso"
            Cls.BUG -> "bug_vodacom"
            Cls.FALHA -> if (U.norm(r.texto).contains("insuficiente")) "sem_stock" else "falha"
            else -> "duvidoso"
        }
    }

    private fun simulado(modo: String, mb: Int, numero: String): ResultadoUssd = when (modo) {
        "sucesso" -> ResultadoUssd(Cls.SUCESSO, "Transferiste com sucesso " + mb + "MB validos por 24h, para o numero 258" + numero)
        "bug_vodacom" -> ResultadoUssd(Cls.BUG, "Transferencia de megas nao permitida. Apos a transferencia de megas tens que ficar com um minimo de 0 MB")
        "falha" -> ResultadoUssd(Cls.FALHA, "Erro de teste")
        "sem_stock" -> ResultadoUssd(Cls.FALHA, "Stock insuficiente", "sem_stock")
        else -> ResultadoUssd(Cls.INFO, "Tempo esgotado", "tempo_esgotado")
    }

    private fun executarVenda(j: JSONObject) {
        val ref = j.optString("ref")
        val sim = j.optInt("sim", 1)
        val secao = j.optString("secao", "dados")
        val mb = if (j.optInt("mbPedido", 0) > 0) j.optInt("mbPedido") else j.optInt("quantidadeMegas", 0)
        val numero = U.num9(j.optString("numeroCliente"))
        val validade = j.optString("validade", "diario")
        val c = cfg.cfg()

        cfg.emCurso = ref; cfg.emCursoSim = sim            // guardado ANTES de marcar: se o app morrer, nunca se repete
        Estado.emCurso = ref + " · " + numero + " · " + (if (mb > 0) U.mb(mb.toDouble()) else secao)
        Estado.mensagem = "A executar " + ref
        Registo.add("Pedido " + ref + ": " + secao + " " + mb + "MB para " + numero + " (SIM " + sim + ")")

        val simu = j.optJSONObject("simulacao")
        val res: ResultadoUssd = if (simu != null) {
            Thread.sleep(1500); simulado(simu.optString("resultado", "sucesso"), mb, numero)
        } else when (secao) {
            "pacotes", "diamante" -> {
                val r = Roteiros.pacote(c, sim, if (secao == "diamante") "diamante" else validade, mb, numero)
                if (r == null) ResultadoUssd(Cls.FALHA, "Falta o código dos pacotes em Opções USSD", "sem_ussd") else UssdRunner.executar(ctx, r, 120000)
            }
            "saldo" -> saldoTransferir(c, sim, j.optInt("saldoMt", j.optInt("valor", 0)), numero)
            else -> {
                val r = Roteiros.dados(c, sim, mb, numero)
                if (r == null) ResultadoUssd(Cls.FALHA, "Falta o código de transferência em Opções USSD", "sem_ussd") else UssdRunner.executar(ctx, r, 90000)
            }
        }
        val estado = paraEstado(res)
        Registo.add("Resultado " + ref + ": " + estado + " — " + res.texto.replace('\n', ' ').take(120))
        postarResultado(ref, estado, res.texto, sim)
        cfg.emCurso = ""
        Estado.emCurso = ""
        if (estado == "sucesso" || estado == "bug_vodacom") {
            cfg.contarFeita()
            if (simu == null) { lerSaldo(sim)?.let { saldoPendente[sim] = it; enviarEstado(); ultimoEstado = U.agora() } }
        }
    }

    private fun saldoTransferir(c: JSONObject, sim: Int, valor: Int, numero: String): ResultadoUssd {
        val r = Roteiros.saldo(c, sim, valor, numero)
        if (r != null) return UssdRunner.executar(ctx, r, 90000)
        val o = c.optJSONObject("ussdOpcoes")?.optJSONObject("saldo")
        val modelo = o?.optString("smsComando", "") ?: ""
        val para = o?.optString("smsPara", "") ?: ""
        if (modelo.isBlank() || para.isBlank()) return ResultadoUssd(Cls.FALHA, "Falta o código ou o comando SMS da transferência de saldo em Opções USSD", "sem_ussd")
        val desde = U.agora()
        val erro = SmsEnviador.enviar(ctx, sim, para, modelo.replace("{valor}", valor.toString()).replace("{numero}", numero))
        if (erro != null) return ResultadoUssd(Cls.FALHA, "Não consegui enviar o SMS: " + erro, "sem_sms")
        val fim = U.agora() + 60000
        while (U.agora() < fim) {
            val s = Sms.ultimaDe(para, desde)
            if (s != null) return ResultadoUssd(Classificador.classificar(s, false).let { if (it == Cls.INFO) Cls.INFO else it }, s)
            Thread.sleep(700)
        }
        return ResultadoUssd(Cls.INFO, "Sem resposta ao SMS", "tempo_esgotado")
    }

    private fun postarResultado(ref: String, estado: String, texto: String, sim: Int) {
        val corpo = JSONObject().put("ref", ref).put("idTransacao", ref).put("estado", estado).put("texto", texto.take(500)).put("sim", sim).put("versaoApp", BuildConfig.VERSION_NAME)
        val caminho = "/d/" + id() + "/resultado"
        val r = Api.post(cfg, caminho, corpo)
        if (!r.ok && !(r.codigo in 400..499 && r.codigo != 429 && r.codigo != 408)) Outbox.juntar(cfg, JSONObject().put("caminho", caminho).put("corpo", corpo))
    }

    // ───────────── saldo e cartões ─────────────
    private fun lerSaldo(slot: Int): String? {
        val desde = U.agora()
        val res = UssdRunner.executar(ctx, Roteiros.consulta(cfg.cfg(), slot), 45000)
        var texto = res.texto
        if (!U.norm(texto).contains("saldo")) {                      // a resposta vem por SMS
            val fim = U.agora() + 25000
            while (U.agora() < fim) {
                if (SmsSaldo.quando >= desde && (SmsSaldo.slot == 0 || SmsSaldo.slot == slot)) { texto = SmsSaldo.texto; break }
                Thread.sleep(500)
            }
        }
        val t = U.norm(texto)
        return if (t.contains("saldo") || t.contains("mb")) texto else null
    }

    private fun verificarCartao(slot: Int) {
        val c = cfg.cfg()
        var numero = ""
        val r = Roteiros.cartao(c, slot)
        if (r != null) {
            val res = UssdRunner.executar(ctx, r, 60000)
            val m = Regex("(?:258)?(8[2-7][0-9]{7})").find(res.texto.replace(" ", ""))
            if (m != null) numero = m.groupValues[1]
        }
        if (numero.isEmpty()) numero = Sim.doSlot(ctx, slot)?.numero ?: ""
        if (numero.isNotEmpty()) numeroLido[slot] = numero
        val saldo = lerSaldo(slot)
        if (saldo != null) saldoPendente[slot] = saldo
        Registo.add("SIM " + slot + " verificado: número " + (if (numero.isEmpty()) "?" else numero) + ", saldo " + (if (saldo == null) "?" else "lido"))
        enviarEstado(); ultimoEstado = U.agora()
    }

    // ───────────── comandos da nuvem ─────────────
    private fun postarComando(acao: String, sim: Int, estado: String, texto: String, extra: JSONObject?) {
        val corpo = JSONObject().put("acao", acao).put("sim", sim).put("estado", estado).put("texto", texto.take(300))
        if (extra != null) for (k in extra.keys()) corpo.put(k, extra.get(k))
        val caminho = "/d/" + id() + "/comando"
        val r = Api.post(cfg, caminho, corpo)
        if (!r.ok && !(r.codigo in 400..499 && r.codigo != 429 && r.codigo != 408)) Outbox.juntar(cfg, JSONObject().put("caminho", caminho).put("corpo", corpo))
    }

    private fun executarComando(j: JSONObject) {
        val c = j.optJSONObject("comando") ?: return
        val acao = c.optString("acao")
        val sim = c.optInt("sim", 1)
        Estado.mensagem = "Comando: " + acao
        Registo.add("Comando " + acao + " (SIM " + sim + ")")
        val simu = j.optJSONObject("simulacao") != null
        when (acao) {
            "verificar-cartao", "consultar-saldo" -> { if (!simu) verificarCartao(sim); postarComando(acao, sim, "sucesso", "", null) }
            "tirar-sobras", "distribuir" -> {
                val mb = c.optInt("mb", 0)
                val numero = U.num9(c.optString("numero"))
                val extra = JSONObject().put("mb", mb)
                if (acao == "distribuir") { extra.put("alvoDev", c.optString("alvoDev")).put("alvoSim", c.optInt("alvoSim", 0)); if (c.has("pedidoStockId")) extra.put("pedidoStockId", c.optString("pedidoStockId")) }
                val r = Roteiros.dados(cfg.cfg(), sim, mb, numero)
                val res = if (r == null) ResultadoUssd(Cls.FALHA, "Falta o código de transferência", "sem_ussd") else UssdRunner.executar(ctx, r, 90000)
                val estado = paraEstado(res)
                Registo.add(acao + ": " + estado + " " + mb + "MB para " + numero)
                postarComando(acao, sim, estado, res.texto, extra)
                if (estado == "sucesso" || estado == "bug_vodacom") lerSaldo(sim)?.let { saldoPendente[sim] = it; enviarEstado(); ultimoEstado = U.agora() }
            }
            "produzir" -> produzir(c)
            "enviar-sms" -> {
                val erro = SmsEnviador.enviar(ctx, sim, c.optString("numero"), c.optString("texto"))
                postarComando(acao, sim, if (erro == null) "sucesso" else "falha", erro ?: "", null)
            }
            else -> postarComando(acao, sim, "sucesso", "", null)
        }
    }

    /** produção de stock: compra o pacote (ex.: 150 MT = 7 GB) no próprio cartão, as vezes que a nuvem mandar */
    private fun produzir(c: JSONObject) {
        val planos = c.optJSONArray("planos") ?: return
        val gb = c.optDouble("gbPacote", 7.0)
        val mt = c.optDouble("precoPacote", 150.0)
        for (i in 0 until planos.length()) {
            val p = planos.getJSONObject(i)
            val sim = p.optInt("sim", 1)
            val vezes = p.optInt("vezes", 0)
            for (n in 1..vezes) {
                if (!correndo) return
                val r = Roteiros.stock(cfg.cfg(), sim)
                val res = if (r == null) ResultadoUssd(Cls.FALHA, "Falta o código de compra de stock", "sem_ussd") else UssdRunner.executar(ctx, r, 120000)
                val t = U.norm(res.texto)
                val ok = res.cls == Cls.SUCESSO || (res.cls == Cls.INFO && res.motivo != "tempo_esgotado" && (t.contains("sucesso") || t.contains("activ") || t.contains("ativ")))
                Registo.add("Produção SIM " + sim + " " + n + "/" + vezes + ": " + (if (ok) "ok" else "falhou"))
                val corpo = JSONObject().put("sim", sim).put("ok", ok).put("gb", gb).put("mt", mt).put("texto", res.texto.take(200))
                val rr = Api.post(cfg, "/d/" + id() + "/producao", corpo)
                if (!rr.ok && !(rr.codigo in 400..499)) Outbox.juntar(cfg, JSONObject().put("caminho", "/d/" + id() + "/producao").put("corpo", corpo))
                if (!ok) break
                val ativa = Api.get(cfg, "/d/" + id() + "/config").json()?.optBoolean("producaoAtiva", true) ?: true
                if (!ativa) { Registo.add("Produção parada pela nuvem"); return }
                try { Thread.sleep(2500) } catch (e: InterruptedException) { return }
            }
        }
        lerSaldo(planos.getJSONObject(0).optInt("sim", 1))?.let { saldoPendente[planos.getJSONObject(0).optInt("sim", 1)] = it; enviarEstado(); ultimoEstado = U.agora() }
    }
}
