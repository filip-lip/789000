package com.mazive.app

import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object U {
    fun agora(): Long = System.currentTimeMillis()

    fun norm(s: String): String =
        Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD).replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")

    fun hhmm(ts: Long): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ts))
    fun dataHora(ts: Long): String = SimpleDateFormat("dd/MM · HH:mm", Locale.getDefault()).format(Date(ts))
    fun diaChave(ts: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(ts))

    fun mb(v: Double): String =
        if (v >= 1024.0) String.format(Locale.US, "%.1f GB", v / 1024.0) else v.toInt().toString() + " MB"

    /** só os 9 dígitos (84xxxxxxx) de um texto qualquer */
    fun num9(s: String?): String {
        val d = (s ?: "").replace(Regex("[^0-9]"), "")
        return if (d.length >= 9) d.substring(d.length - 9) else ""
    }
}
