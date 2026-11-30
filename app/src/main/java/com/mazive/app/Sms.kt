package com.mazive.app

/** Guarda as últimas SMS recebidas para o motor poder esperar por uma resposta (ex.: transferência de saldo por SMS). */
object Sms {
    private class Item(val de: String, val texto: String, val quando: Long)
    private val lista = ArrayList<Item>()

    fun guardar(de: String, texto: String) {
        synchronized(lista) { lista.add(Item(de, texto, U.agora())); while (lista.size > 30) lista.removeAt(0) }
    }

    fun ultimaDe(numero: String, desde: Long): String? = synchronized(lista) {
        val n = U.num9(numero).ifEmpty { numero }
        lista.lastOrNull { it.quando >= desde && (it.de.endsWith(n) || it.de == numero) }?.texto
    }
}
