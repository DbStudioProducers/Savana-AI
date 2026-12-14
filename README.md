# Savana AI — Assistente de voz para Android

Assistente pessoal por voz em português, com Gemini Live, lista fechada de ferramentas seguras, 9 visuais animados e permissões granulares.

## Como compilar

1. Faça upload desta pasta para um repositório no GitHub.
2. Vá em **Actions** → **Build Android APK** → **Run workflow**.
3. Baixe o APK em **Artifacts**.

## Estrutura

- `app/src/main/java/com/savana/ai/core/` — persona, permissões, segurança, registro de ferramentas
- `voice/` — áudio, Gemini Live, ElevenLabs, saída de voz
- `tools/android/` — ferramentas de sistema, apps, web, arquivos e escritório
- `service/` — serviço em primeiro plano e bolha flutuante
- `ui/` — telas Compose (principal, configurações, assistente)
- `visuals/` — 9 visuais em Canvas

## Licença

MIT