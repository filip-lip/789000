package com.mazive.app

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

object Cor {
    val primaria = Color.parseColor("#0F8B8D")
    val primariaEscura = Color.parseColor("#0A6F71")
    val tinta = Color.parseColor("#0E2A33")
    val mudo = Color.parseColor("#62767F")
    val fundo = Color.parseColor("#F1F7FA")
    val borda = Color.parseColor("#D8E6EB")
    val ok = Color.parseColor("#1E8E5A")
    val okFundo = Color.parseColor("#E1F5EA")
    val alerta = Color.parseColor("#B3261E")
    val alertaFundo = Color.parseColor("#FCE8E6")
    val sinal = Color.parseColor("#A15F00")
    val sinalFundo = Color.parseColor("#FFF0D6")
    val infoFundo = Color.parseColor("#E3F4F5")
    val cinzaFundo = Color.parseColor("#E9EEF1")
}

const val LARGO = ViewGroup.LayoutParams.MATCH_PARENT
const val AUTO = ViewGroup.LayoutParams.WRAP_CONTENT

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun Context.forma(cor: Int, raio: Int = 16, borda: Int = 0): GradientDrawable {
    val g = GradientDrawable()
    g.setColor(cor)
    g.cornerRadius = dp(raio).toFloat()
    if (borda != 0) g.setStroke(dp(1), borda)
    return g
}

fun Context.tv(t: String, tam: Float = 14f, cor: Int = Cor.tinta, negrito: Boolean = false): TextView {
    val v = TextView(this)
    v.text = t
    v.textSize = tam
    v.setTextColor(cor)
    if (negrito) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
    return v
}

fun Context.caixa(vertical: Boolean = true): LinearLayout {
    val l = LinearLayout(this)
    l.orientation = if (vertical) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
    return l
}

fun Context.cartaoUi(fundo: Int = Color.WHITE, borda: Int = Cor.borda): LinearLayout {
    val l = caixa()
    l.background = forma(fundo, 16, borda)
    l.setPadding(dp(16), dp(14), dp(16), dp(14))
    return l
}

fun Context.botaoUi(t: String, primario: Boolean = true, pequeno: Boolean = false, acao: () -> Unit): TextView {
    val v = tv(t, if (pequeno) 13f else 15f, if (primario) Color.WHITE else Cor.primariaEscura, true)
    v.gravity = Gravity.CENTER
    v.background = forma(if (primario) Cor.primaria else Color.WHITE, 14, if (primario) 0 else Cor.primaria)
    v.setPadding(dp(if (pequeno) 12 else 16), dp(if (pequeno) 8 else 13), dp(if (pequeno) 12 else 16), dp(if (pequeno) 8 else 13))
    v.setOnClickListener { acao() }
    return v
}

fun Context.chipUi(t: String, ligado: Boolean, acao: () -> Unit): TextView {
    val v = tv(t, 13f, if (ligado) Cor.primariaEscura else Cor.mudo, true)
    v.gravity = Gravity.CENTER
    v.background = forma(if (ligado) Cor.infoFundo else Color.WHITE, 12, if (ligado) Cor.primaria else Cor.borda)
    v.setPadding(dp(14), dp(9), dp(14), dp(9))
    v.setOnClickListener { acao() }
    return v
}

fun Context.selo(t: String, fundo: Int, cor: Int): TextView {
    val v = tv(t, 12f, cor, true)
    v.background = forma(fundo, 10)
    v.setPadding(dp(10), dp(4), dp(10), dp(4))
    return v
}

fun Context.campoUi(dica: String, valor: String = "", numerico: Boolean = false, largura: Int = LARGO): EditText {
    val e = EditText(this)
    e.hint = dica
    e.setText(valor)
    e.textSize = 15f
    e.setTextColor(Cor.tinta)
    e.setSingleLine(true)
    e.inputType = if (numerico) InputType.TYPE_CLASS_NUMBER else InputType.TYPE_CLASS_TEXT
    e.background = forma(Color.WHITE, 12, Cor.borda)
    e.setPadding(dp(14), dp(11), dp(14), dp(11))
    e.layoutParams = LinearLayout.LayoutParams(largura, AUTO)
    return e
}

fun LinearLayout.mais(ctx: Context, v: View, topo: Int = 10): View {
    val lp = LinearLayout.LayoutParams(LARGO, AUTO)
    lp.topMargin = ctx.dp(topo)
    addView(v, lp)
    return v
}

fun LinearLayout.peso(ctx: Context, v: View, w: Float = 1f, margem: Int = 4): View {
    val lp = LinearLayout.LayoutParams(0, AUTO, w)
    lp.leftMargin = ctx.dp(margem)
    lp.rightMargin = ctx.dp(margem)
    addView(v, lp)
    return v
}
