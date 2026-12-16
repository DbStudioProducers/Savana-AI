# Arquitetura-base do Savana AI

**Status:** documento de arquitetura inicial. Não representa funcionalidades já implementadas.

## 1. Objetivo

O Savana AI é um aplicativo Android nativo, autônomo e orientado a voz, com interface touchscreen. Deve continuar oferecendo suas funções locais essenciais sem depender do Savana OS ou de um computador. Serviços externos e processamento remoto são capacidades opcionais, sujeitos à conectividade, credenciais e permissões.

## 2. Princípios

- Android primeiro: Kotlin, Jetpack Compose e APIs Android apropriadas; não transportar diretamente dependências ou pressupostos de interface do projeto Windows/Python.
- Autonomia: funções locais não dependem do Savana OS.
- Módulos desacoplados: interface, voz, orquestração, ferramentas, Skills, armazenamento e conectores têm contratos claros.
- Permissão mínima: cada ferramenta e Skill declara o que precisa; a autorização é verificada no momento da execução.
- Execução controlada: código de terceiros não recebe acesso irrestrito ao processo do aplicativo, aos arquivos ou ao dispositivo.
- Rede opcional: recursos locais continuam funcionando quando serviços externos estão indisponíveis.
- Rastreabilidade: tarefas, aprovações, erros e ações externas produzem eventos compreensíveis.

## 3. Camadas propostas

| Camada | Responsabilidade |
|---|---|
| UI | Telas Compose, acessibilidade, touchscreen, estado e preferências |
| Voice | Captura de áudio, reconhecimento, síntese e sessão de voz |
| Assistant Core | Contexto, planejamento, ciclo de ferramentas e estado das tarefas |
| Tool Gateway | Catálogo fechado, validação de argumentos, permissões e execução |
| Skills | Descoberta, instalação, ativação, atualização e compatibilidade |
| Device Services | Serviço em primeiro plano, notificação e bolha flutuante |
| Storage | Preferências, histórico, metadados de Skills e segredos protegidos |
| Connectors | Adaptadores opcionais para APIs e serviços externos |
| Remote Execution | Delegação autenticada de tarefas pesadas para ambientes remotos |

As camadas devem comunicar-se por interfaces Kotlin, evitando dependências circulares. A implementação será adaptada à estrutura real já existente no repositório.

## 4. Contrato inicial de uma Skill

Uma Skill instalável deve possuir:
- identificador estável e nome legível;
- versão e compatibilidade com versões do Savana AI;
- descrição e capacidades declaradas;
- lista explícita de permissões solicitadas;
- ferramentas/ações expostas por identificadores conhecidos;
- origem, integridade e estado de validação do pacote;
- política de ativação, atualização e remoção.

Estados previstos: disponível, instalada, ativa, incompatível, bloqueada e com erro.

A instalação não concede permissões automaticamente. Ativar uma Skill não equivale a autorizar todas as suas ações. Cada execução passa pelo Tool Gateway. Na primeira versão, Skills devem ser declarativas e compostas por ferramentas autorizadas; não devem carregar bibliotecas nativas ou executar código arbitrário dentro do processo do APK.

## 5. Permissões e segurança

- Separar permissões Android de permissões internas do Savana.
- Solicitar permissões Android no contexto em que a função for usada.
- Exigir consentimento claro para microfone, sobreposição, arquivos, localização e ações sensíveis.
- Guardar tokens e chaves em armazenamento seguro, sem incluí-los no APK, logs ou repositório.
- Validar entradas, argumentos e caminhos de arquivos antes da execução.
- Exigir confirmação para exclusões, alterações irreversíveis, compras, envio de dados e operações administrativas.
- Permitir cancelar tarefas e revogar autorizações.
- Tratar respostas de modelos e conteúdo remoto como dados não confiáveis, nunca como instruções capazes de ampliar permissões.

## 6. Voz, segundo plano e acesso rápido

A sessão de voz, o serviço em primeiro plano e a bolha flutuante são componentes distintos. O serviço só deve manter microfone ativo quando houver uma sessão autorizada e compatível com as regras atuais do Android. A bolha oferece acesso rápido à interface, mas não contorna bloqueios de tela, permissões ou restrições do sistema.

## 7. Serviços externos e processamento remoto

Conectores para Gemini, OpenAI, NVIDIA NIM/NeMo, GitHub e outros serviços devem ser adaptadores independentes. Credenciais são fornecidas pelo usuário e armazenadas fora do código-fonte. A disponibilidade depende de conta, plano, região, rede e API vigente.

Tarefas remotas devem declarar entradas, saídas, limites, prazo, custo estimado quando disponível e permissões necessárias. O resultado remoto deve ser validado antes de ser usado localmente.

## 8. Preparação para o Savana Connect

Savana Connect será uma camada futura e opcional, não uma dependência do Savana AI. A integração deverá usar protocolo versionado, identidade dos dispositivos, pareamento explícito, comunicação autenticada e criptografada, autorização por tarefa e registro de auditoria.

O contrato futuro deverá permitir:
- descobrir e parear dispositivos autorizados;
- enviar tarefa com escopo e permissões explícitos;
- acompanhar estado, progresso, cancelamento e resultado;
- compartilhar somente arquivos/workspaces selecionados;
- delegar processamento sem transferir credenciais desnecessárias.

O Savana AI deverá continuar funcional quando o Savana OS estiver desligado, desconectado ou não instalado.

## 9. Sequência de implementação

1. Auditar a estrutura real e estabelecer compilação reproduzível.
2. Consolidar contratos de ferramentas, permissões e tratamento de erros.
3. Implementar o núcleo de Skills e seu ciclo de vida.
4. Integrar voz, serviço em segundo plano e bolha flutuante com estados explícitos.
5. Implementar conectores e delegação remota como recursos opcionais.
6. Validar instalação, atualização, revogação, funcionamento offline e recuperação de falhas.
7. Só então especificar e implementar o protocolo Savana Connect em conjunto com a evolução do Savana OS.

## 10. Critérios mínimos de validação

Antes de cada compilação:
- verificar estrutura, versões e configuração Gradle;
- executar verificações estáticas e testes unitários disponíveis;
- confirmar que permissões e componentes Android correspondem às funções implementadas;
- registrar falhas sem mascará-las.

Antes de considerar uma entrega pronta:
- compilar APK debug em ambiente reproduzível;
- instalar e executar em emulador ou dispositivo Android;
- testar inicialização, permissões, fluxo de voz, serviço/bolha, cancelamento e modo sem rede;
- registrar artefato, commit e resultados reais dos testes.

**Nota:** este documento estabelece direção e contratos. Nenhuma capacidade descrita deve ser considerada implementada apenas por constar aqui.
