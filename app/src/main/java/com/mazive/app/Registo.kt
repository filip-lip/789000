package com.mazive.app

/** Diário do app (as últimas linhas): ajuda a perceber o que se passou. */
object Registo {
    private val linhas = ArrayList<String>()
    @Volatile var aoMudar: (() -> Unit)? = null

    fun add(t: String) {
        synchronized(linhas) {
            linhas.add(U.hhmm(U.agora()) + "  " + t)
            while (linhas.size > 300) linhas.removeAt(0)
        }
        try { aoMudar?.invoke() } catch (e: Exception) { }
    }

    fun todas(): List<String> = synchronized(linhas) { ArrayList(linhas).reversed() }
}
