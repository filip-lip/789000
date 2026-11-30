package com.mazive.app

/** O que o motor está a fazer agora (o ecrã principal lê isto). */
object Estado {
    @Volatile var mensagem: String = ""
    @Volatile var emCurso: String = ""
    @Volatile var ultimoSinal: Long = 0L
    @Volatile var semRede: Boolean = false
    @Volatile var desligadoServidor: Boolean = false
    @Volatile var bloqueado: Boolean = false
    @Volatile var precisaAtualizar: Boolean = false
}
