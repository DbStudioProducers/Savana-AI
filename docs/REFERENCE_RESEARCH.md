# Pesquisa técnica — referências para o Savana AI

**Data da revisão:** 2026-12-16  
**Escopo:** estudo de projetos públicos para orientar decisões; não implica cópia de código nem que as funcionalidades citadas estejam implementadas no Savana AI.

## Critérios

Foram priorizados projetos Android com código público, arquitetura identificável, testes/documentação e relação direta com os objetivos do Savana AI. Antes de reutilizar qualquer código, dependência, modelo ou recurso visual, verificar a licença do componente específico, avisos de terceiros, compatibilidade Android, manutenção, segurança e proveniência. A pesquisa de arquitetura não concede autorização para copiar código.

## Projetos estudados

### 1. DroidAgent — referência para workspace e agente de desenvolvimento
- Repositório: https://github.com/muzhou07/DroidAgent
- Licença declarada: MIT.
- Pontos úteis: separação entre camada Android e biblioteca de agente Kotlin/JVM; workspace privado/SAF; ferramentas de leitura e escrita; terminal controlado; execução em segundo plano com job ID, saída e cancelamento; modos Plan/Action/Read-only; aprovação por ferramenta; diffs antes de aceitar mudanças; testes para path traversal, chamadas de ferramenta e serialização.
- Aplicação ao Savana AI: adotar como referência arquitetural para um futuro workspace de projetos, fluxo de alterações revisáveis e execução de tarefas longas. Não importar o terminal irrestrito; comandos precisam de política de execução, escopo, timeout, limite de recursos, cancelamento e aprovação explícita.

### 2. Ava — referência para agente de programação móvel e Skills
- Repositório: https://github.com/Calvaryyy/Ava
- Licença declarada: PolyForm Noncommercial 1.0.0.
- Pontos úteis: divisão entre orquestrador, ToolRegistry, SkillRegistry, contexto, fala, motor de modelo e sandbox; ferramentas de arquivo limitadas ao diretório privado do projeto; mudanças propostas como diffs pendentes com aceitar/rejeitar; interface de motor de IA que permite trocar implementação.
- Aplicação ao Savana AI: aproveitar os padrões arquiteturais, não o código-fonte sem análise jurídica adicional. A licença não comercial não é compatível com uma reutilização comercial sem autorização/licença apropriada. Também não assumir que um motor simulado equivale a inferência local real.

### 3. Hark / OACP — referência para integração Android e descoberta de capacidades
- Repositório: https://github.com/OpenAppCapabilityProtocol/hark
- Licença declarada: Apache-2.0.
- Pontos úteis: uso de VoiceInteractionService/RoleManager; capacidades descobertas por contrato explícito; despacho de ações por intents; resultados assíncronos correlacionados por request ID; separação de detecção de ativação e reconhecimento de fala; modelos locais com limiar de confiança.
- Aplicação ao Savana AI: estudar futuramente a integração como assistente padrão Android e uma camada de capacidades interoperável para apps compatíveis. O Savana Connect continua sendo um protocolo próprio e independente; OACP é uma referência, não uma dependência assumida.

### 4. TakeoutFM Assistant — referência de voz offline simples
- Repositório: https://github.com/takeoutfm/takeout_assistant
- Pontos úteis: Vosk para reconhecimento offline, wake word opcional, comandos locais e intents Android, sem exigir Google Mobile Services.
- Aplicação ao Savana AI: referência para manter um caminho básico de voz/comandos locais sem depender de API de nuvem. Verificar suporte atual a português, tamanho do modelo, latência, consumo e manutenção antes de escolher qualquer motor.

### 5. Rhasspy / Wyoming — referência de protocolos de voz desacoplados
- Documentação: https://rhasspy.readthedocs.io/en/latest/
- Repositório: https://github.com/rhasspy/rhasspy
- Pontos úteis: serviços de STT, TTS e intenção desacoplados por mensagens/eventos; integração via MQTT, HTTP e WebSocket; processamento offline e suporte multilíngue.
- Ressalva: o repositório Rhasspy original foi arquivado em 2025. Deve ser tratado como referência conceitual/protocolar, não como dependência central nova sem avaliação de continuidade.

## Decisões técnicas recomendadas para o Savana AI

1. **Manter a arquitetura nativa Kotlin/Android atual.** Não migrar para Flutter nem reescrever o app apenas porque outro projeto usa essa tecnologia.
2. **Preservar o gateway de ferramentas e autorização dupla já iniciado.** A Skill declara ações e permissões; o núcleo registra ações permitidas; o usuário concede autorização por Skill; o runtime revalida no momento da execução.
3. **Workspace privado como padrão.** Acesso a pastas compartilhadas deve usar Android Storage Access Framework e concessões de URI; evitar permissão ampla de arquivos quando não necessária.
4. **Alterações revisáveis.** Operações de escrita do agente devem gerar diff/proposta antes de aplicar. Exclusões, shell, envio externo e operações irreversíveis exigem confirmação adequada.
5. **Jobs controláveis.** Tarefas longas devem ter identificador, estado, progresso, timeout, cancelamento e recuperação após interrupção.
6. **Voz em módulos independentes.** Separar wake word, STT, interpretação, TTS e sessão Android. Nunca manter microfone ativo sem estado visível, permissão e mecanismo de parada.
7. **Modelos locais como adaptadores opcionais.** Medir armazenamento, RAM, temperatura, bateria e latência em aparelhos de entrada antes de definir modelos por padrão. Nuvem permanece opcional.
8. **Interoperabilidade futura.** Avaliar VoiceInteractionService e OACP para integração com aplicativos, sem tornar a integração dependência para uso básico.

## Lacunas e cautelas encontradas

- Um projeto público pode compilar sem ser seguro ou adequado a aparelhos modestos; distinguir documentação, testes automatizados e testes reais em dispositivo.
- Não executar código arbitrário de Skills dentro do processo do APK. O formato declarativo atual é uma boa primeira barreira, mas precisa de assinatura/proveniência, atualização segura e operação atômica antes de distribuição pública.
- Um sandbox de diretório não basta: prevenir traversal, symlink escape, acesso fora do workspace, SSRF, exfiltração por ferramentas web e execução de comandos perigosos.
- Respostas de modelos, páginas web, arquivos e Skills devem ser tratadas como dados não confiáveis, não como instruções que concedem permissões.
- Não adotar automaticamente permissões amplas, modo Auto irrestrito, execução shell ou acessibilidade global de projetos de referência.
- Projetos, modelos e dependências têm licenças distintas. Manter inventário de dependências e avisos de terceiros.

## Plano de avaliação incremental

- [ ] Consolidar e aprovar os testes do instalador declarativo atual.
- [ ] Adicionar testes de pacotes ZIP malformados, entradas duplicadas, limites de descompressão, UTF-8 inválido, campos JSON incorretos e colisão concorrente de IDs.
- [ ] Implementar origem/integridade verificável e instalação atômica antes de catálogo público.
- [ ] Integrar o instalador por Android Storage Access Framework sem executar conteúdo do pacote.
- [ ] Ligar todas as origens de chamada ao mesmo autorizador de Skills.
- [ ] Projetar workspace privado e fluxo de diff/aceitar/rejeitar antes de habilitar escrita autônoma.
- [ ] Definir contrato de jobs e cancelamento para tarefas longas.
- [ ] Avaliar engines STT/TTS com amostras em português e medições no aparelho-alvo.
- [ ] Só então decidir integração de VoiceInteractionService, wake word e modelos locais.

## Fontes

- DroidAgent: https://github.com/muzhou07/DroidAgent
- Ava: https://github.com/Calvaryyy/Ava
- Hark: https://github.com/OpenAppCapabilityProtocol/hark
- TakeoutFM Assistant: https://github.com/takeoutfm/takeout_assistant
- Rhasspy: https://rhasspy.readthedocs.io/en/latest/
