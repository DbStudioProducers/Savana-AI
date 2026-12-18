# Provedores de IA — Savana AI

## Objetivo

Manter o núcleo do assistente independente de fornecedor. O `AssistantEngine` conversa com contratos de modelo; cada provedor implementa seu adaptador e recebe suas credenciais por configuração protegida. A indisponibilidade de um provedor não deve impedir o uso dos demais.

## Gemini

- API inicial: Gemini REST `generateContent`.
- Autenticação: chave Gemini no cabeçalho `x-goog-api-key`.
- Histórico e chamadas de ferramentas são enviados pelo adaptador.
- A chave deve permanecer no Android Keystore por meio de `SecretSettingsStore`.
- Voz em tempo real (Gemini Live) é uma etapa separada; não confundir com a API de texto.

Documentação: https://ai.google.dev/gemini-api/docs

## NVIDIA

### Caminho prioritário: NVIDIA NIM hospedado

- API de inferência LLM: `POST https://integrate.api.nvidia.com/v1/chat/completions`.
- A API segue o formato compatível com OpenAI Chat Completions; o adaptador NVIDIA deve traduzir o contrato interno do Savana para esse formato.
- Autenticação: chave de API NVIDIA/NGC no cabeçalho `Authorization: Bearer ...`.
- O catálogo NVIDIA publica modelos e identificadores próprios; o modelo deve ser configurável e validado contra o catálogo/documentação atual, sem fixar uma lista desatualizada.
- O uso de endpoints hospedados depende da conta, das permissões, dos limites e dos termos do programa NVIDIA.

### Caminho complementar: NIM auto-hospedado

- Permitir endpoint configurável para um servidor NIM próprio na rede local ou nuvem privada.
- NIM é distribuído como contêiner e exige infraestrutura compatível com NVIDIA GPU/CUDA e memória suficiente para o modelo escolhido.
- A aplicação Android será cliente do endpoint; não tentará executar contêiner NIM no celular.
- Para implantação/uso em produção, verificar os requisitos de licença NVIDIA AI Enterprise e os termos aplicáveis ao modelo.

### Credenciais e segurança

- Adicionar campo independente para a chave NVIDIA ao armazenamento criptografado existente; nunca incluir chave em código, logs, analytics, exportações ou commits.
- Não reutilizar a chave Gemini nem a chave ElevenLabs.
- Permitir remover/rotacionar credenciais e exibir estado de conexão sem revelar o segredo.
- Para endpoint customizado, exigir HTTPS por padrão. Exceções para HTTP em LAN devem ser explícitas e limitadas à configuração local do usuário.
- Toda chamada de ferramenta originada pelo modelo continua passando pelo `ToolExecutionGateway` e pelas permissões globais/individuais existentes.

## Sequência de implementação

1. Estabilizar e testar o adaptador Gemini e a orquestração.
2. Ampliar `SecretSettingsStore` com chave NVIDIA independente e migração compatível.
3. Implementar adaptador `NvidiaNimChatModel` usando a API Chat Completions e testes com transporte HTTP simulado.
4. Integrar seleção de provedor/modelo nas configurações, sem antecipar o redesign visual.
5. Testar endpoint hospedado quando o usuário fornecer/configurar sua própria chave; testar NIM local somente quando houver endpoint e hardware disponíveis.

## Referências oficiais

- NVIDIA NIM API Catalog Quickstart: https://docs.api.nvidia.com/nim/docs/api-quickstart
- NVIDIA LLM API reference: https://docs.api.nvidia.com/nim/reference/llm-apis
- NVIDIA NIM deployment FAQ: https://docs.api.nvidia.com/nim/docs/deployment
- NVIDIA NIM overview: https://docs.api.nvidia.com/nim/docs/overview
