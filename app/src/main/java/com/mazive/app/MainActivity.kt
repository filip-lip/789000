package com.mazive.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject

/**
 * Janela única do app. Cada ecrã é uma função (telaX) que desenha cartões a partir do que a nuvem entrega.
 * A nuvem é a fonte da verdade: ao guardar um modo, um cartão ou as opções USSD, o app envia para a nuvem.
 */
class MainActivity : Activity() {
    lateinit var cfg: Config
    val h = Handler(Looper.getMainLooper())
    val pilha = ArrayList<String>()
    var qual = ""
    var resumo: JSONObject = JSONObject()
    var tabUssd = "dados"
    var slotHist = 1
    var estadoAtualizar = ""
    private var tick: Runnable? = null

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        cfg = Config(this)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        if (cfg.ligadoNaNuvem) {
            abrir("principal")
            if (Permissoes.todas(this)) MotorService.iniciar(this)
        } else abrir("boasvindas")
        Registo.aoMudar = null
    }

    override fun onResume() {
        super.onResume()
        aplicarEcra()
        val t = object : Runnable {
            override fun run() {
                if (qual == "principal" || qual == "fila") refrescar()
                h.postDelayed(this, 4000)
            }
        }
        tick = t
        h.postDelayed(t, 1500)
        if (qual == "permissoes" || qual == "permissoes2") abrir(qual)
    }

    override fun onPause() {
        super.onPause()
        tick?.let { h.removeCallbacks(it) }
    }

    override fun onBackPressed() {
        if (pilha.isNotEmpty()) { val ant = pilha.removeAt(pilha.size - 1); abrir(ant) } else super.onBackPressed()
    }

    fun aplicarEcra() {
        if (cfg.ecra == "aceso") window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    // ───────────── navegação ─────────────
    fun ir(nome: String) { if (qual.isNotEmpty()) pilha.add(qual); abrir(nome) }
    fun voltar() { onBackPressed() }

    fun abrir(nome: String) {
        qual = nome
        when (nome) {
            "boasvindas" -> telaBoasVindas()
            "permissoes", "permissoes2" -> telaPermissoes()
            "principal" -> telaPrincipal()
            "modo" -> telaModo()
            "cartoes" -> telaCartoes()
            "ussd" -> telaUssd()
            "sobras" -> telaSobras()
            "ecra" -> telaEcra()
            "historico" -> telaHistorico()
            "fila" -> telaFila()
            "config" -> telaConfig()
            else -> telaPrincipal()
        }
    }

    fun bg(f: () -> Unit) {
        Thread {
            try { f() } catch (e: Exception) { Registo.add("Erro: " + (e.message ?: e.javaClass.simpleName)) }
        }.start()
    }

    fun aviso(t: String) { runOnUiThread { Toast.makeText(this, t, Toast.LENGTH_LONG).show() } }

    fun confirmar(titulo: String, msg: String, ok: () -> Unit) {
        AlertDialog.Builder(this).setTitle(titulo).setMessage(msg).setNegativeButton("Voltar", null).setPositiveButton("Confirmar") { _, _ -> ok() }.show()
    }

    /** envia para a nuvem e mostra o resultado; depois corre `depois` no ecrã */
    fun enviar(caminho: String, corpo: JSONObject, msgOk: String, depois: (() -> Unit)? = null) {
        bg {
            val r = Api.post(cfg, caminho, corpo)
            if (r.ok) {
                aviso(msgOk)
                val c = Api.get(cfg, "/d/" + cfg.dispId + "/config")
                c.json()?.let { cfg.cfgJson = it.toString(); cfg.cfgVersao = it.optInt("cfgVersao", -1); Estado.desligadoServidor = !it.optBoolean("ligado", true) }
                runOnUiThread { depois?.invoke() }
            } else aviso(if (r.erro().isNotEmpty()) r.erro() else "Não consegui falar com a nuvem (" + r.codigo + ")")
        }
    }

    fun refrescar() {
        bg {
            if (qual == "principal") {
                val r = Api.get(cfg, "/d/" + cfg.dispId + "/resumo")
                r.json()?.let { resumo = it }
            }
            runOnUiThread { if (qual == "principal" || qual == "fila") abrir(qual) }
        }
    }

    /** moldura de cada ecrã: rolagem, título e botão de voltar */
    fun base(titulo: String?, conteudo: (LinearLayout) -> Unit) {
        val sv = ScrollView(this)
        sv.setBackgroundColor(Cor.fundo)
        sv.isFillViewport = true
        val col = caixa()
        col.setPadding(dp(16), dp(22), dp(16), dp(28))
        sv.addView(col, LinearLayout.LayoutParams(LARGO, AUTO))
        if (titulo != null) {
            val topo = caixa(false)
            topo.gravity = Gravity.CENTER_VERTICAL
            val v = tv("‹", 30f, Cor.primariaEscura, true)
            v.setPadding(0, 0, dp(14), dp(4))
            v.setOnClickListener { voltar() }
            topo.addView(v)
            topo.addView(tv(titulo, 22f, Cor.tinta, true))
            col.addView(topo)
        }
        conteudo(col)
        setContentView(sv)
    }

    // ───────────── 1. ligar este telemóvel ─────────────
    fun telaBoasVindas() {
        base(null) { col ->
            col.addView(tv("Passo 1 de 2", 13f, Cor.mudo))
            col.mais(this, tv("Bem-vindo ao Mazive", 28f, Cor.primariaEscura, true), 14)
            col.mais(this, tv("Liga este telemóvel à tua conta com o código que aparece no painel (Telemóveis).", 15f, Cor.mudo), 6)
            val host = campoUi("Endereço da nuvem (https://...)", if (cfg.host.isNotEmpty()) cfg.host else BuildConfig.NUVEM_URL)
            col.mais(this, tv("Endereço da nuvem", 13f, Cor.mudo, true), 20)
            col.mais(this, host, 6)
            val cod = campoUi("Código do dispositivo (ex.: K7F2-9QXM)")
            col.mais(this, tv("Código do dispositivo", 13f, Cor.mudo, true), 14)
            col.mais(this, cod, 6)
            var slots = "ambos"
            col.mais(this, tv("Cartões a usar", 13f, Cor.mudo, true), 18)
            val linha = caixa(false)
            val chips = ArrayList<android.widget.TextView>()
            fun desenhar() {
                linha.removeAllViews(); chips.clear()
                for ((v, t) in listOf("ambos" to "Os dois slots", "1" to "Só o slot 1", "2" to "Só o slot 2")) {
                    val c = chipUi(t, slots == v) { slots = v; desenhar() }
                    linha.peso(this, c, 1f, 3)
                }
            }
            desenhar()
            col.mais(this, linha, 6)
            col.mais(this, tv("O outro slot nunca é usado pelo app. Podes mudar depois em Cartões.", 12f, Cor.mudo), 6)
            col.mais(this, botaoUi("Ligar") {
                val hh = host.text.toString().trim()
                val cc = cod.text.toString().trim()
                if (hh.isEmpty() || cc.length < 8) { aviso("Escreve o endereço da nuvem e o código de 8 letras."); return@botaoUi }
                bg {
                    aviso("A ligar...")
                    val r = Api.ligar(if (hh.startsWith("http")) hh else "https://" + hh, cc, cfg.aparelhoId, Build.MANUFACTURER + " " + Build.MODEL)
                    val j = r.json()
                    if (!r.ok || j == null) { aviso(if (r.erro().isNotEmpty()) r.erro() else "Não consegui ligar (" + r.codigo + "): " + r.corpo.take(80)); return@bg }
                    cfg.host = if (hh.startsWith("http")) hh else "https://" + hh
                    cfg.endereco = j.optString("endereco")
                    cfg.dispId = j.optString("dispositivoId")
                    cfg.nome = j.optString("nome")
                    cfg.revendedor = j.optString("revendedor")
                    j.optJSONObject("config")?.let { cfg.cfgJson = it.toString(); cfg.cfgVersao = it.optInt("cfgVersao", -1) }
                    if (slots != "ambos") Api.post(cfg, "/d/" + cfg.dispId + "/slots", JSONObject().put("slots", slots))
                    Registo.add("Ligado à nuvem como " + cfg.nome)
                    runOnUiThread { ir("permissoes2") }
                }
            }, 22)
        }
    }

    // ───────────── 2. permissões ─────────────
    fun telaPermissoes() {
        val passo2 = qual == "permissoes2"
        base(if (passo2) null else "Permissões") { col ->
            if (passo2) {
                col.addView(tv("Passo 2 de 2", 13f, Cor.mudo))
                col.mais(this, tv("Permissões", 28f, Cor.primariaEscura, true), 10)
            }
            col.mais(this, tv("O Mazive precisa disto para marcar o USSD, ler o ecrã da operadora, receber SMS e trabalhar com o ecrã apagado.", 14f, Cor.mudo), 8)
            fun item(titulo: String, desc: String, ok: Boolean, acao: () -> Unit) {
                val c = cartaoUi(if (ok) Cor.okFundo else Color.WHITE, if (ok) Cor.okFundo else Cor.borda)
                val l = caixa(false); l.gravity = Gravity.CENTER_VERTICAL
                val t = caixa(); t.addView(tv(titulo, 15f, Cor.tinta, true)); t.addView(tv(desc, 12f, Cor.mudo))
                l.peso(this, t, 1f, 0)
                if (ok) l.addView(tv("✓ Ligado", 13f, Cor.ok, true)) else l.addView(botaoUi("Ligar", true, true) { acao() })
                c.addView(l)
                col.mais(this, c, 10)
            }
            item("Telefone", "Marcar o USSD e ler os cartões.", Permissoes.telefone(this)) { requestPermissions(arrayOf(android.Manifest.permission.CALL_PHONE, android.Manifest.permission.READ_PHONE_STATE) + (if (Build.VERSION.SDK_INT >= 26) arrayOf(android.Manifest.permission.READ_PHONE_NUMBERS) else emptyArray()), 11) }
            item("SMS", "Receber pagamentos e respostas dos clientes e enviar SMS.", Permissoes.sms(this)) { requestPermissions(arrayOf(android.Manifest.permission.RECEIVE_SMS, android.Manifest.permission.SEND_SMS), 12) }
            if (Build.VERSION.SDK_INT >= 33) item("Notificações", "Mostrar que o motor está a trabalhar.", Permissoes.notificacoes(this)) { requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 13) }
            item("Acessibilidade", "Ler e responder aos menus do USSD. Em Definições > Acessibilidade > Mazive, liga.", UssdAccessibilityService.ligado()) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            item("Bateria sem limites", "Para o Android não adormecer o motor.", Permissoes.bateria(this)) {
                try { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + packageName))) } catch (e: Exception) { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            }
            item("Instalar atualizações", "Para o app se atualizar sozinho com a versão nova.", Permissoes.instalar(this)) { startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + packageName))) }
            if (passo2) col.mais(this, botaoUi("Concluir") {
                MotorService.iniciar(this); pilha.clear(); abrir("principal")
            }, 20)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        abrir(qual)
    }

    // ───────────── 3. principal ─────────────
    fun alternarLigado() {
        val novo = !cfg.ligado
        cfg.ligado = novo
        bg {
            val r = Api.post(cfg, "/d/" + cfg.dispId + "/ligar", JSONObject().put("ligado", novo))
            if (r.ok) Estado.desligadoServidor = !novo
            runOnUiThread { abrir("principal") }
        }
    }

    fun telaPrincipal() {
        val c = cfg.cfg()
        base(null) { col ->
            val topo = caixa(false)
            topo.gravity = Gravity.CENTER_VERTICAL
            val tit = caixa()
            tit.addView(tv("Mazive", 28f, Cor.primariaEscura, true))
            tit.addView(tv(cfg.revendedor + " · " + cfg.nome, 13f, Cor.mudo))
            topo.peso(this, tit, 1f, 0)
            val on = cfg.ligado && !Estado.desligadoServidor
            val pill = selo(if (on) "● Ligado" else "● Desligado", if (on) Cor.okFundo else Cor.cinzaFundo, if (on) Cor.ok else Cor.mudo)
            pill.setOnClickListener { alternarLigado() }
            topo.addView(pill)
            val m = botaoUi("☰", true, true) { menuDialogo() }
            val lp = LinearLayout.LayoutParams(AUTO, AUTO); lp.leftMargin = dp(10)
            topo.addView(m, lp)
            col.addView(topo)

            // modo
            val ma = c.optJSONObject("modoAtual")
            val cm = cartaoUi()
            val lm = caixa(false); lm.gravity = Gravity.CENTER_VERTICAL
            val tm = caixa()
            tm.addView(tv("MODO", 11f, Cor.mudo, true))
            tm.addView(tv(ma?.optString("rotulo", "—") ?: "—", 15f, Cor.tinta, true))
            lm.peso(this, tm, 1f, 0)
            lm.addView(tv("Mudar", 14f, Cor.primariaEscura, true))
            cm.addView(lm)
            cm.setOnClickListener { ir("modo") }
            col.mais(this, cm, 14)

            if (!cfg.ligado || Estado.desligadoServidor) {
                val x = cartaoUi(Cor.cinzaFundo, Cor.cinzaFundo)
                x.addView(tv(if (Estado.desligadoServidor) "Desligado pelo servidor" else "Desligado neste telemóvel", 15f, Cor.tinta, true))
                x.addView(tv("Não busca nem processa pedidos. A fila é devolvida ao servidor.", 13f, Cor.mudo))
                col.mais(this, x, 10)
            }
            val nova = Atualizador.versaoNova(cfg)
            if (nova > 0) {
                val x = cartaoUi(Cor.infoFundo, Cor.infoFundo)
                x.addView(tv("Nova versão " + nova + " pronta", 15f, Cor.tinta, true))
                x.addView(tv(cfg.atualizacao().optString("notas", "") + (if (estadoAtualizar.isNotEmpty()) "\n" + estadoAtualizar else "\nToca em Instalar e depois em Instalar no ecrã do Android. A app volta sozinha."), 13f, Cor.mudo))
                x.mais(this, botaoUi("Instalar", true, true) {
                    bg { val e = Atualizador.instalar(this, cfg) { p -> estadoAtualizar = p; runOnUiThread { if (qual == "principal") abrir("principal") } }; if (e != null) { estadoAtualizar = e; runOnUiThread { abrir("principal") } } }
                }, 8)
                col.mais(this, x, 10)
            }
            if (!Permissoes.todas(this) || !UssdAccessibilityService.ligado()) {
                val x = cartaoUi(Cor.alertaFundo, Cor.alertaFundo)
                x.addView(tv("⚠ Faltam permissões — toca para corrigir", 14f, Cor.alerta, true))
                x.setOnClickListener { ir("permissoes") }
                col.mais(this, x, 10)
            }

            for (slot in 1..2) cartaoSim(col, c, slot)

            val pc = cartaoUi()
            val lp1 = caixa(false)
            lp1.addView(tv("Pedido em curso", 15f, Cor.primariaEscura, true), LinearLayout.LayoutParams(0, AUTO, 1f))
            val emCurso = if (Estado.emCurso.isNotEmpty()) Estado.emCurso else (resumo.optJSONObject("pedidoEmCurso")?.let { it.optString("ref") + " · " + it.optString("destino") } ?: "")
            lp1.addView(tv(if (emCurso.isEmpty()) "● Nenhum" else "● A executar", 13f, if (emCurso.isEmpty()) Cor.mudo else Cor.ok, true))
            pc.addView(lp1)
            pc.mais(this, tv(if (!UssdAccessibilityService.ligado()) "A acessibilidade está desligada" else if (emCurso.isNotEmpty()) emCurso else if (Estado.mensagem.isNotEmpty()) Estado.mensagem else "À espera de pedidos", 16f, Cor.tinta, true), 6)
            col.mais(this, pc, 10)

            val est = caixa(false)
            fun numero(t: String, v: String, cor: Int = Cor.tinta) {
                val b = cartaoUi(); b.addView(tv(v, 22f, cor, true)); b.addView(tv(t, 12f, Cor.mudo)); est.peso(this, b, 1f, 4)
            }
            val sinal = if (Estado.ultimoSinal > 0) ((U.agora() - Estado.ultimoSinal) / 1000).toString() + " s" else "—"
            numero("Na fila", resumo.optInt("fila", 0).toString())
            numero("Feitas hoje", cfg.feitasHoje().toString())
            numero("Último sinal", sinal, if (Estado.semRede) Cor.alerta else Cor.ok)
            col.mais(this, est, 10)
        }
    }

    private fun cartaoSim(col: LinearLayout, c: JSONObject, slot: Int) {
        val cs = c.optJSONArray("sims")?.optJSONObject(slot - 1)
        val r = resumo.optJSONArray("sims")?.optJSONObject(slot - 1)
        if (cs != null && !cs.optBoolean("ativo", true)) return
        val limite = cs?.optInt("limite", 9) ?: 9
        val tx = r?.optInt("tx", 0) ?: 0
        val cod = r?.optString("estadoCod", "") ?: ""
        val x = cartaoUi()
        val t = caixa(false); t.gravity = Gravity.CENTER_VERTICAL
        val nome = caixa()
        nome.addView(tv("SIM" + slot, 17f, Cor.primariaEscura, true))
        val num = cs?.optString("numero", "") ?: ""
        nome.addView(tv(if (num.isEmpty()) "número por ler" else num, 12f, Cor.mudo))
        t.peso(this, nome, 1f, 0)
        val bom = cod == "activo"
        t.addView(selo(r?.optString("estado", "A verificar") ?: "A verificar", if (bom) Cor.okFundo else if (cod == "limite" || cod == "sem_saldo" || cod == "suspenso" || cod == "sem_cartao") Cor.alertaFundo else Cor.sinalFundo, if (bom) Cor.ok else if (cod == "limite" || cod == "sem_saldo" || cod == "suspenso" || cod == "sem_cartao") Cor.alerta else Cor.sinal))
        x.addView(t)
        val l2 = caixa(false)
        l2.addView(tv("Transacções hoje", 13f, Cor.mudo), LinearLayout.LayoutParams(0, AUTO, 1f))
        l2.addView(tv(tx.toString() + "/" + limite, 13f, Cor.tinta, true))
        x.mais(this, l2, 10)
        val barra = caixa(false)
        barra.background = forma(Cor.cinzaFundo, 6)
        val cheio = View(this); cheio.background = forma(Cor.primaria, 6)
        val resto = View(this)
        val total = if (limite < 1) 1 else limite
        val usado = if (tx > total) total else tx
        if (usado > 0) barra.addView(cheio, LinearLayout.LayoutParams(0, dp(8), usado.toFloat()))
        if (total - usado > 0) barra.addView(resto, LinearLayout.LayoutParams(0, dp(8), (total - usado).toFloat()))
        x.mais(this, barra, 6)
        val l3 = caixa(false)
        fun col3(t0: String, v0: String) { val b = caixa(); b.addView(tv(t0, 12f, Cor.mudo)); b.addView(tv(v0, 15f, Cor.tinta, true)); l3.peso(this, b, 1f, 0) }
        val gerido = r?.optBoolean("gerido", false) ?: false
        col3("Dados", if (gerido) U.mb(r?.optDouble("mb", 0.0) ?: 0.0) else "—")
        col3("Saldo", String.format(java.util.Locale.US, "%.2f MT", r?.optDouble("saldoMt", 0.0) ?: 0.0))
        col3("Protecção", cs?.optString("protecao", "Reserva") ?: "Reserva")
        x.mais(this, l3, 12)
        if (!gerido) x.mais(this, tv("Saldo por confirmar: *100# depois de ligar o telemóvel", 12f, Cor.sinal), 8)
        col.mais(this, x, 10)
    }

    // ───────────── menu ─────────────
    fun menuDialogo() {
        val sv = ScrollView(this)
        val col = caixa()
        col.setPadding(dp(18), dp(16), dp(18), dp(10))
        sv.addView(col)
        val d = AlertDialog.Builder(this).setView(sv).create()
        fun seccao(t: String) { col.mais(this, tv(t.uppercase(), 12f, Cor.mudo, true), 14) }
        fun item(t: String, perigo: Boolean = false, acao: () -> Unit) {
            val v = tv(t, 16f, if (perigo) Cor.alerta else Cor.tinta, false)
            v.setPadding(0, dp(11), 0, dp(11))
            v.setOnClickListener { d.dismiss(); acao() }
            col.addView(v)
        }
        col.addView(tv("Menu", 22f, Cor.primariaEscura, true))
        seccao("Trabalho")
        item("Fila e histórico") { ir("fila") }
        item("Cartões") { ir("cartoes") }
        seccao("Acções")
        item("Processar fila") { MotorService.motor?.forcarCiclo(); aviso("A procurar pedidos...") }
        item("Actualizar cartões") { enviar("/d/" + cfg.dispId + "/consultar", JSONObject(), "A ler número e saldo dos cartões...") }
        item("Tirar sobras") { ir("sobras") }
        item("Limpar fila", true) { confirmar("Limpar fila", "Os pedidos que estão neste telemóvel voltam ao servidor e seguem noutro sítio. Continuar?") { enviar("/d/" + cfg.dispId + "/limpar", JSONObject().put("tipo", "fila"), "Fila devolvida ao servidor") } }
        item("Limpar pendentes", true) { confirmar("Limpar pendentes", "Vai cancelar as consultas e comandos agendados (sobras, saldo...). Não toca na fila de pedidos.") { enviar("/d/" + cfg.dispId + "/limpar", JSONObject().put("tipo", "pendentes"), "Pendentes cancelados") } }
        seccao("Definições")
        item("Modo") { ir("modo") }
        item("Opções USSD") { ir("ussd") }
        item("Configuração") { ir("config") }
        item("Permissões") { ir("permissoes") }
        item("Ecrã") { ir("ecra") }
        seccao("Registos")
        item("Histórico de trocas") { slotHist = 1; ir("historico") }
        d.show()
    }
}
