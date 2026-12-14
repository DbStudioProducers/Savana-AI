package com.savana.ai.core

import kotlinx.coroutines.TimeoutCancellationException
import java.io.FileNotFoundException
import java.io.IOException

/** Erros do Savana e o embrulho que transforma qualquer falha em frase simples. */
object Errors {
    const val MAX_RESULT_CHARS = 700
    private const val CUT_SUFFIX = " ...(cortado)"

    fun friendlyMessage(error: Throwable): String = when (error) {
        is SecurityException -> "ERRO: não tenho permissão para isso. Avise o senhor em uma frase simples."
        is FileNotFoundException -> "ERRO: não encontrei o arquivo ou o programa. Avise o senhor."
        is TimeoutCancellationException -> "ERRO: a ação demorou demais e eu desisti de esperar. Avise o senhor."
        is IOException -> "ERRO: o sistema recusou a ação. Avise o senhor."
        else -> "ERRO: algo inesperado deu errado nessa ação. Avise o senhor."
    }

    suspend fun safeTool(maxChars: Int = MAX_RESULT_CHARS, block: suspend () -> String): String =
        try {
            val result = block()
            if (result.length > maxChars) result.take(maxChars) + CUT_SUFFIX else result
        } catch (e: Exception) {
            friendlyMessage(e)
        }
}

open class ConfigError(message: String) : Exception(message)
class ChaveInvalidaError(message: String) : ConfigError(message)
class SemRespostaError(message: String) : Exception(message)