package com.mazive.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager

object Permissoes {
    fun lista(): Array<String> {
        val l = ArrayList<String>()
        l.add(Manifest.permission.CALL_PHONE)
        l.add(Manifest.permission.READ_PHONE_STATE)
        if (Build.VERSION.SDK_INT >= 26) l.add(Manifest.permission.READ_PHONE_NUMBERS)
        l.add(Manifest.permission.RECEIVE_SMS)
        l.add(Manifest.permission.SEND_SMS)
        if (Build.VERSION.SDK_INT >= 33) l.add(Manifest.permission.POST_NOTIFICATIONS)
        return l.toTypedArray()
    }

    fun tem(ctx: Context, p: String): Boolean = ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    fun telefone(ctx: Context): Boolean = tem(ctx, Manifest.permission.CALL_PHONE) && tem(ctx, Manifest.permission.READ_PHONE_STATE) && (Build.VERSION.SDK_INT < 26 || tem(ctx, Manifest.permission.READ_PHONE_NUMBERS))
    fun sms(ctx: Context): Boolean = tem(ctx, Manifest.permission.RECEIVE_SMS) && tem(ctx, Manifest.permission.SEND_SMS)
    fun notificacoes(ctx: Context): Boolean = Build.VERSION.SDK_INT < 33 || tem(ctx, Manifest.permission.POST_NOTIFICATIONS)

    /** permissões que se pedem numa janela; a acessibilidade e a bateria têm ecrãs próprios */
    fun todas(ctx: Context): Boolean = telefone(ctx) && sms(ctx)

    fun bateria(ctx: Context): Boolean {
        return try { (ctx.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(ctx.packageName) } catch (e: Exception) { false }
    }

    fun instalar(ctx: Context): Boolean = Build.VERSION.SDK_INT < 26 || ctx.packageManager.canRequestPackageInstalls()
}
