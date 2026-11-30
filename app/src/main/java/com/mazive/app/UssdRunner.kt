package com.mazive.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.telecom.TelecomManager
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Um passo do menu: procura estas palavras; se nenhuma aparecer, usa o número de reserva. */
class Passo(val palavras: List<String>, val reserva: Int?)
/** Um campo a escrever (megas, número...): a "chave" é a palavra que aparece na pergunta. */
class Campo(val chave: String, val valor: String)
class Roteiro(val codigo: String, val sim: Int, val passos: List<Passo>, val campos: List<Campo>, val qtd: List<String> = emptyList())
class ResultadoUssd(val cls: Cls, val texto: String, val motivo: String = "")

sealed class Acao
class Escrever(val texto: String) : Acao()
object Confirmar : Acao()
class Fechar(val resultado: ResultadoUssd) : Acao()
object Nada : Acao()

/**
 * O MOTOR DO USSD. Marca o código, e a cada ecrã que a operadora mostra decide o que fazer:
 *  1) se o menu tem a PALAVRA do passo, escolhe essa opção (se a Vodacom mudar a ordem do menu, continua a funcionar);
 *  2) se a palavra não aparece, usa o número de reserva;
 *  3) escreve os campos (megas, número), confirma, e lê a mensagem final.
 * Só termina quando vê uma mensagem final ou passa o tempo (então devolve "dúvida", nunca repete sozinho).
 */
object UssdRunner {
    @Volatile private var ativo = false
    private var roteiro: Roteiro? = null
    private var passoIdx = 0
    private var qtdFeita = false
    private val camposUsados = HashSet<Int>()
    private var ultimoEcra = ""
    private var ultimoEm = 0L
    private var ultimoTexto = ""
    private var resultado: ResultadoUssd? = null
    private var trinco: CountDownLatch? = null

    fun estaAtivo(): Boolean = ativo

    fun executar(ctx: Context, r: Roteiro, limiteMs: Long): ResultadoUssd {
        if (!UssdAccessibilityService.ligado()) return ResultadoUssd(Cls.FALHA, "A acessibilidade do Mazive está desligada.", "sem_acessibilidade")
        synchronized(this) {
            roteiro = r; passoIdx = 0; qtdFeita = false; camposUsados.clear(); ultimoEcra = ""; ultimoEm = 0L; ultimoTexto = ""; resultado = null
            trinco = CountDownLatch(1); ativo = true
        }
        try {
            discar(ctx, r.codigo, r.sim)
        } catch (e: Exception) {
            synchronized(this) { ativo = false; roteiro = null }
            return ResultadoUssd(Cls.FALHA, "Não consegui marcar " + r.codigo + ": " + (e.message ?: ""), "sem_marcar")
        }
        val chegou = try { trinco!!.await(limiteMs, TimeUnit.MILLISECONDS) } catch (e: InterruptedException) { false }
        var res: ResultadoUssd? = null
        synchronized(this) { ativo = false; roteiro = null; res = resultado }
        if (!chegou || res == null) {
            UssdAccessibilityService.fecharDialogo()
            return ResultadoUssd(Cls.INFO, ultimoTexto, "tempo_esgotado")
        }
        return res
    }

    private fun discar(ctx: Context, codigo: String, sim: Int) {
        val i = Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(codigo)))
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val conta = Sim.contaChamada(ctx, sim)
        if (conta != null) i.putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, conta)
        ctx.startActivity(i)
    }

    @Synchronized
    fun terminar(res: ResultadoUssd) {
        if (resultado == null) resultado = res
        trinco?.countDown()
    }

    @Synchronized
    fun aoVerEcra(texto: String, temCampo: Boolean): Acao {
        val r = roteiro ?: return Nada
        if (!ativo) return Nada
        val t = U.norm(texto)
        val agora = U.agora()
        if (t == ultimoEcra && agora - ultimoEm < 2500) return Nada       // o mesmo ecrã repetido: não responder duas vezes
        ultimoEcra = t; ultimoEm = agora; ultimoTexto = texto

        val cls = Classificador.classificar(texto, temCampo)
        if (cls == Cls.SUCESSO || cls == Cls.BUG || cls == Cls.FALHA) return Fechar(ResultadoUssd(cls, texto))

        // pacotes: se algum menu mostra a quantidade pedida (ex.: 2.8GB), escolhe-a logo
        if (!qtdFeita && r.qtd.isNotEmpty() && temCampo) {
            for (q in r.qtd) {
                val op = Classificador.opcaoDoMenu(texto, q)
                if (op != null) { qtdFeita = true; return Escrever(op) }
            }
        }
        // 1) os passos do menu, por palavra (com o número de reserva)
        while (passoIdx < r.passos.size) {
            val p = r.passos[passoIdx]
            if (p.palavras.all { it.isBlank() } && p.reserva == null) { passoIdx++; continue }
            if (!temCampo) return Nada
            var op: String? = null
            for (pal in p.palavras) { op = Classificador.opcaoDoMenu(texto, pal); if (op != null) break }
            if (op == null && p.reserva != null) op = p.reserva.toString()
            if (op == null) return Fechar(ResultadoUssd(Cls.FALHA, texto, "menu_inesperado"))
            passoIdx++
            return Escrever(op)
        }
        // sem campos a preencher: este ecrã já é o resultado (ex.: número do cartão, saldo)
        if (r.campos.isEmpty()) return Fechar(ResultadoUssd(Cls.INFO, texto, "final"))
        // 2) os campos (megas, número...)
        if (temCampo) {
            var idx = -1
            for ((i, c) in r.campos.withIndex()) if (!camposUsados.contains(i) && c.chave.isNotBlank() && t.contains(U.norm(c.chave))) { idx = i; break }
            if (idx < 0) for (i in r.campos.indices) if (!camposUsados.contains(i)) { idx = i; break }
            if (idx >= 0) { camposUsados.add(idx); return Escrever(r.campos[idx].valor) }
            // 3) tudo escrito: confirma ("1. Confirmar")
            val conf = Classificador.opcaoDoMenu(texto, "confirmar") ?: Classificador.opcaoDoMenu(texto, "sim") ?: Classificador.opcaoDoMenu(texto, "aceitar")
            return Escrever(conf ?: "1")
        }
        if (cls == Cls.CONFIRMAR) return Confirmar
        if (camposUsados.size >= r.campos.size) return Fechar(ResultadoUssd(Cls.INFO, texto, "sem_classe"))   // tudo feito e a mensagem não é conhecida: dúvida
        return Nada
    }
}
