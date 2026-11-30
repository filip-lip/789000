package com.mazive.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Atualização dentro do próprio app: a nuvem diz qual é a versão mais recente e onde está; o app descarrega e abre o instalador. */
object Atualizador {
    fun versaoNova(cfg: Config): Int {
        val a = cfg.atualizacao().optInt("appAtual", 0)
        return if (a > BuildConfig.VERSION_CODE) a else 0
    }

    fun obrigatoria(cfg: Config): Boolean {
        val a = cfg.atualizacao()
        return a.optBoolean("obrigatoria", false) && a.optInt("appMinima", 0) > BuildConfig.VERSION_CODE
    }

    fun url(cfg: Config): String {
        val u = cfg.atualizacao().optString("apkUrl", "")
        if (u.startsWith("http")) return u
        if (u.isEmpty()) return ""
        return cfg.host + (if (u.startsWith("/")) u else "/" + u)
    }

    /** descarrega o APK (em segundo plano) e abre o instalador do Android; devolve null se correu bem, ou o motivo */
    fun instalar(ctx: Context, cfg: Config, progresso: (String) -> Unit): String? {
        val endereco = url(cfg)
        if (endereco.isEmpty()) return "A nuvem ainda não tem o link do app novo."
        if (!Permissoes.instalar(ctx)) {
            val i = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.packageName))
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
            return "Permite instalar apps deste (Mazive) e toca outra vez em Instalar."
        }
        val ficheiro = File(ctx.cacheDir, "atualizacao.apk")
        var c: HttpURLConnection? = null
        try {
            progresso("A descarregar...")
            c = URL(endereco).openConnection() as HttpURLConnection
            c.connectTimeout = 20000
            c.readTimeout = 60000
            c.instanceFollowRedirects = true
            if (c.responseCode !in 200..299) return "O servidor respondeu " + c.responseCode
            val total = c.contentLength
            c.inputStream.use { entrada ->
                ficheiro.outputStream().use { saida ->
                    val buf = ByteArray(32768)
                    var lido = 0L
                    while (true) {
                        val n = entrada.read(buf)
                        if (n <= 0) break
                        saida.write(buf, 0, n)
                        lido += n
                        if (total > 0) progresso("A descarregar... " + (lido * 100 / total) + "%")
                    }
                }
            }
            if (ficheiro.length() < 100000) return "O ficheiro descarregado é pequeno demais: confirma o link do app."
        } catch (e: Exception) {
            return "Falhou o descarregamento: " + (e.message ?: "")
        } finally {
            try { c?.disconnect() } catch (e: Exception) { }
        }
        return try {
            val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".arquivos", ficheiro)
            val i = Intent(Intent.ACTION_VIEW)
            i.setDataAndType(uri, "application/vnd.android.package-archive")
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
            null
        } catch (e: Exception) {
            "Não consegui abrir o instalador: " + (e.message ?: "")
        }
    }
}
