package com.mazive.app

enum class Cls { SUCESSO, BUG, FALHA, MENU, ENTRADA, CONFIRMAR, INFO }

/**
 * AS DUAS MENSAGENS DA VODACOM E O RESTO, NUM SÓ SÍTIO.
 *  - "Transferiste com sucesso 460MB validos por 24h, para o numero 258..."  -> SUCESSO (entregue e CONTA para o limite)
 *  - "Transferência de megas não permitida. Após a transferência de megas tens que ficar com um mínimo de 0 MB" -> BUG
 *     (a Vodacom entrega na mesma, e NÃO conta para o limite)
 * A nuvem confirma e decide; o app só descreve bem o que viu.
 */
object Classificador {
    private val falha = listOf("insuficiente", "invalido", "invalida", "nao foi possivel", "nao conseguimos", "falhou", "erro", "tente novamente", "indisponivel", "excedeu", "limite diario", "nao tem", "sem saldo", "nao autorizad")
    private val confirmar = listOf("deseja continuar", "confirma", "confirmar")
    private val sucessoOutros = listOf("foi activad", "foi ativad", "activacao efectuada", "ativacao efetuada", "efectuada com sucesso", "efetuada com sucesso", "pedido recebido", "pacote activ")

    fun classificar(texto: String, temCampo: Boolean): Cls {
        val t = U.norm(texto)
        if (t.contains("transferiste com sucesso")) return Cls.SUCESSO
        if (t.contains("nao permitida") || t.contains("nao e permitida")) return Cls.BUG
        if (falha.any { t.contains(it) }) return Cls.FALHA
        if (sucessoOutros.any { t.contains(it) } || (t.contains("sucesso") && !temCampo)) return Cls.SUCESSO
        if (opcoes(texto).size >= 2) return Cls.MENU
        if (temCampo) return Cls.ENTRADA
        if (confirmar.any { t.contains(it) }) return Cls.CONFIRMAR
        return Cls.INFO
    }

    /** linhas "8. Servicos de Internet" -> (8, "servicos de internet") */
    fun opcoes(texto: String): List<Pair<String, String>> {
        val r = ArrayList<Pair<String, String>>()
        val re = Regex("(?:^|\\s)(\\d{1,2})\\s*[.)\\-:]\\s*([^\\n\\d][^\\n]*?)(?=\\s+\\d{1,2}\\s*[.)\\-:]\\s|\\n|$)")
        for (m in re.findAll(texto)) r.add(Pair(m.groupValues[1], U.norm(m.groupValues[2]).trim()))
        return r
    }

    /** número da opção cujo texto contém a palavra (ou null) */
    fun opcaoDoMenu(texto: String, palavra: String): String? {
        val p = U.norm(palavra).trim()
        if (p.isEmpty()) return null
        val lista = opcoes(texto)
        val exacta = lista.firstOrNull { it.second == p }
        if (exacta != null) return exacta.first
        return lista.firstOrNull { it.second.contains(p) }?.first
    }
}
