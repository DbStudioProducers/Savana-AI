package com.savana.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.savana.ai.core.AppSettings
import com.savana.ai.core.Persona
import com.savana.ai.core.assistant.AssistantEngine
import com.savana.ai.core.assistant.AssistantMessage
import com.savana.ai.core.assistant.AssistantProviderFactory
import com.savana.ai.core.assistant.AssistantTurnResult
import com.savana.ai.core.storage.ConversationStore
import com.savana.ai.core.storage.StoredConversation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Tela técnica inicial. O histórico é persistido localmente; o visual permanece neutro.
 * A sincronização em nuvem ainda não é ativada nesta etapa.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as SavanaApplication
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SavanaAssistantScreen(
                        initialSettings = AppSettings.load(applicationContext),
                        conversationStore = app.conversationStore,
                        onSaveSettings = { AppSettings.save(applicationContext, it) },
                        onSend = { settings, history, prompt ->
                            val systemPrompt = Persona.buildSystemPrompt(
                                userFolders = emptyMap(),
                                appNames = emptyList(),
                                userName = settings.userName,
                                assistantName = settings.assistantName
                            )
                            val model = AssistantProviderFactory.create(settings, systemPrompt)
                            val engine = AssistantEngine(
                                model = model,
                                gateway = app.toolExecutionGateway,
                                availableTools = { emptyList() }
                            )
                            engine.reply(history, prompt)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SavanaAssistantScreen(
    initialSettings: AppSettings,
    conversationStore: ConversationStore,
    onSaveSettings: (AppSettings) -> Unit,
    onSend: suspend (AppSettings, List<AssistantMessage>, String) -> AssistantTurnResult
) {
    var settings by remember { mutableStateOf(initialSettings) }
    var geminiKey by remember { mutableStateOf(initialSettings.apiKey) }
    var nvidiaKey by remember { mutableStateOf(initialSettings.nvidiaNimApiKey) }
    var nvidiaModel by remember { mutableStateOf(initialSettings.nvidiaNimModel) }
    var provider by remember { mutableStateOf(initialSettings.assistantProvider) }
    var prompt by remember { mutableStateOf("") }
    var history by remember { mutableStateOf(emptyList<AssistantMessage>()) }
    var activeConversationId by remember { mutableStateOf<String?>(null) }
    var conversationTitle by remember { mutableStateOf("Carregando histórico...") }
    var status by remember { mutableStateOf("Configure um provedor para iniciar.") }
    var sending by remember { mutableStateOf(false) }
    var storageReady by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    LaunchedEffect(conversationStore) {
        try {
            val conversation = withContext(Dispatchers.IO) {
                conversationStore.list().firstOrNull()
                    ?: conversationStore.get(conversationStore.create("Nova conversa", "Geral"))
            }
            if (conversation != null) {
                activeConversationId = conversation.id
                conversationTitle = conversation.title
                history = conversation.messages.map {
                    AssistantMessage(role = it.role, content = it.content)
                }
                status = "Histórico local carregado."
            }
            storageReady = true
        } catch (error: Exception) {
            status = error.message ?: "Não foi possível abrir o histórico local."
            storageReady = false
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Savana AI — núcleo de conversa", style = MaterialTheme.typography.titleLarge)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(conversationTitle, style = MaterialTheme.typography.titleSmall)
            OutlinedButton(
                enabled = storageReady && !sending,
                onClick = {
                    scope.launch {
                        try {
                            val conversation = withContext(Dispatchers.IO) {
                                conversationStore.get(conversationStore.create("Nova conversa", "Geral"))
                            } ?: error("Não foi possível criar a conversa.")
                            activeConversationId = conversation.id
                            conversationTitle = conversation.title
                            history = emptyList()
                            status = "Nova conversa criada."
                        } catch (error: Exception) {
                            status = error.message ?: "Falha ao criar conversa."
                        }
                    }
                }
            ) { Text("Nova conversa") }
        }

        Text("Provedor de IA", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { provider = AppSettings.PROVIDER_GEMINI }) {
                Text(if (provider == AppSettings.PROVIDER_GEMINI) "✓ Gemini" else "Gemini")
            }
            OutlinedButton(onClick = { provider = AppSettings.PROVIDER_NVIDIA_NIM }) {
                Text(if (provider == AppSettings.PROVIDER_NVIDIA_NIM) "✓ NVIDIA NIM" else "NVIDIA NIM")
            }
        }
        OutlinedTextField(
            value = geminiKey,
            onValueChange = { geminiKey = it },
            label = { Text("Chave da API Gemini") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = nvidiaKey,
            onValueChange = { nvidiaKey = it },
            label = { Text("Chave da API NVIDIA NIM") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (provider == AppSettings.PROVIDER_NVIDIA_NIM) {
            OutlinedTextField(
                value = nvidiaModel,
                onValueChange = { nvidiaModel = it },
                label = { Text("Identificador do modelo NVIDIA") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Button(
            onClick = {
                val updated = settings.copy(
                    apiKey = geminiKey.trim(),
                    nvidiaNimApiKey = nvidiaKey.trim(),
                    assistantProvider = provider,
                    nvidiaNimModel = nvidiaModel.trim()
                )
                try {
                    onSaveSettings(updated)
                    settings = updated
                    status = "Configurações salvas com proteção do Android Keystore."
                } catch (error: Exception) {
                    status = error.message ?: "Não foi possível salvar as configurações."
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Salvar configuração") }

        Text(status, style = MaterialTheme.typography.bodySmall)
        Text("Conversa", style = MaterialTheme.typography.titleMedium)
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(history) { message ->
                if (message.role == AssistantEngine.ROLE_USER ||
                    message.role == AssistantEngine.ROLE_ASSISTANT
                ) {
                    Text(
                        text = (if (message.role == AssistantEngine.ROLE_USER) "Você: " else "Savana: ") +
                            message.content,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("Digite sua mensagem") },
            modifier = Modifier.fillMaxWidth(),
            enabled = !sending && storageReady
        )
        Button(
            onClick = {
                val message = prompt.trim()
                val conversationId = activeConversationId
                if (message.isNotEmpty() && !sending && conversationId != null) {
                    val current = settings.copy(
                        apiKey = geminiKey.trim(),
                        nvidiaNimApiKey = nvidiaKey.trim(),
                        assistantProvider = provider,
                        nvidiaNimModel = nvidiaModel.trim()
                    )
                    if (!AssistantProviderFactory.hasCredentials(current)) {
                        status = "Informe e salve a chave do provedor selecionado."
                    } else {
                        prompt = ""
                        sending = true
                        status = "Salvando mensagem e consultando " +
                            if (provider == AppSettings.PROVIDER_GEMINI) "Gemini..." else "NVIDIA NIM..."
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    conversationStore.appendMessage(conversationId, "user", message)
                                    if (history.isEmpty()) {
                                        conversationStore.updateMetadata(
                                            conversationId,
                                            message.take(60),
                                            "Geral"
                                        )
                                    }
                                }
                                if (history.isEmpty()) conversationTitle = message.take(60)
                                history = history + AssistantMessage(AssistantEngine.ROLE_USER, message)

                                val result = withContext(Dispatchers.IO) {
                                    onSend(current, history.dropLast(1), message)
                                }
                                when (result) {
                                    is AssistantTurnResult.Completed -> {
                                        withContext(Dispatchers.IO) {
                                            conversationStore.appendMessage(
                                                conversationId,
                                                "assistant",
                                                result.text
                                            )
                                        }
                                        history = history + AssistantMessage(
                                            AssistantEngine.ROLE_ASSISTANT,
                                            result.text
                                        )
                                        status = "Resposta recebida e salva localmente."
                                    }
                                    is AssistantTurnResult.LimitReached -> {
                                        withContext(Dispatchers.IO) {
                                            conversationStore.appendMessage(
                                                conversationId,
                                                "assistant",
                                                result.text
                                            )
                                        }
                                        history = history + AssistantMessage(
                                            AssistantEngine.ROLE_ASSISTANT,
                                            result.text
                                        )
                                        status = "Resposta parcial salva; limite de ações atingido."
                                    }
                                    is AssistantTurnResult.Text -> status = result.text
                                }
                            } catch (error: Exception) {
                                status = error.message ?: "Falha ao consultar o provedor ou salvar a conversa."
                            } finally {
                                sending = false
                            }
                        }
                    }
                }
            },
            enabled = !sending && storageReady && activeConversationId != null,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (sending) "Aguarde..." else "Enviar") }
    }
}
