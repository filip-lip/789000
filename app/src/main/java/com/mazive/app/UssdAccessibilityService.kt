package com.mazive.app

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/** Lê os ecrãs do USSD e carrega nos botões. Só trabalha enquanto o motor está a executar um USSD. */
class UssdAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile var instancia: UssdAccessibilityService? = null
        fun ligado(): Boolean = instancia != null
        fun fecharDialogo() { instancia?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK) }
        val botoesEnviar = listOf("enviar", "send", "responder", "reply", "ok")
        val botoesConfirmar = listOf("confirmar", "ok", "sim", "yes", "continuar", "aceitar", "enviar", "send")
        val botoesFechar = listOf("cancelar", "cancel", "ok", "fechar", "close", "dismiss")   // o ecrã do saldo só tem CANCELAR e ENVIAR: fecha-se com Cancelar, nunca com Enviar
    }

    private val handler = Handler(Looper.getMainLooper())

    private class Leitura {
        val texto = StringBuilder()
        var campo: AccessibilityNodeInfo? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instancia = this
        Registo.add("Acessibilidade ligada")
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instancia = null
        return super.onUnbind(intent)
    }

    override fun onInterrupt() {}

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !UssdRunner.estaAtivo()) return
        val pacote = event.packageName?.toString() ?: return
        val ok = listOf("phone", "dialer", "telecom", "incallui", "ussd", "telephony").any { pacote.contains(it) }
        if (!ok) return
        val raiz = rootInActiveWindow ?: return
        val l = Leitura()
        ler(raiz, l, 0)
        val texto = l.texto.toString().trim()
        if (texto.isEmpty()) return

        when (val acao = UssdRunner.aoVerEcra(texto, l.campo != null)) {
            is Escrever -> {
                val campo = l.campo
                if (campo != null) {
                    val args = Bundle()
                    args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, acao.texto)
                    campo.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
                    handler.postDelayed({ clicar(rootInActiveWindow, botoesEnviar) }, 350)
                }
            }
            is Confirmar -> clicar(raiz, botoesConfirmar)
            is Fechar -> {
                clicar(raiz, botoesFechar)
                UssdRunner.terminar(acao.resultado)
            }
            else -> {}
        }
    }

    private fun ler(no: AccessibilityNodeInfo?, l: Leitura, nivel: Int) {
        if (no == null || nivel > 25) return
        val classe = no.className?.toString() ?: ""
        if (no.isEditable) {
            if (l.campo == null) l.campo = no
        } else if (!classe.endsWith("Button")) {
            val t = no.text
            if (t != null && t.isNotEmpty()) l.texto.append(t).append('\n')
        }
        for (i in 0 until no.childCount) ler(no.getChild(i), l, nivel + 1)
    }

    private fun coletar(no: AccessibilityNodeInfo?, lista: MutableList<AccessibilityNodeInfo>, nivel: Int) {
        if (no == null || nivel > 25) return
        lista.add(no)
        for (i in 0 until no.childCount) coletar(no.getChild(i), lista, nivel + 1)
    }

    private fun clicar(raiz: AccessibilityNodeInfo?, nomes: List<String>): Boolean {
        if (raiz == null) return false
        val todos = ArrayList<AccessibilityNodeInfo>()
        coletar(raiz, todos, 0)
        for (n in todos) {
            val t = n.text?.toString()?.trim()?.lowercase() ?: continue
            if (nomes.contains(t)) {
                var x: AccessibilityNodeInfo? = n
                while (x != null && !x.isClickable) x = x.parent
                if (x != null) return x.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
        }
        return false
    }
}
