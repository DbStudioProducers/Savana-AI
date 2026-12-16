package com.savana.ai.service

import android.app.Service
import android.content.Intent
import android.os.IBinder

/**
 * Ponto de entrada reservado para o acesso flutuante.
 *
 * A janela, os gestos, o posicionamento e a aparência serão implementados
 * somente depois da definição conjunta do conceito visual e das interações.
 * Esta classe ainda não cria uma sobreposição na tela.
 */
class SavanaBubbleService : Service() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Deliberadamente sem UI até a aprovação do conceito visual.
        stopSelf(startId)
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
