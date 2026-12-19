# Histórico e sincronização de conversas

## Objetivo

O histórico do Savana AI deve pertencer ao usuário, não à janela de contexto de um modelo. Conversas antigas não podem desaparecer porque o assistente decidiu enviar menos mensagens à API.

## Armazenamento local

A primeira camada é um banco SQLite privado do aplicativo (savana_conversations.db), independente de conexão com a internet. O contrato ConversationStore oferece:

- criação e identificação estável de conversas;
- título e assunto/categoria editáveis;
- registro cronológico de mensagens;
- listagem por assunto e pesquisa por texto;
- leitura e exclusão de uma conversa.

A implementação inicial é LocalConversationStore. A tela já restaura a conversa mais recente, permite iniciar outra e grava mensagens localmente. Ela não sincroniza dados e não envia conteúdo para terceiros. A exclusão local usa chave estrangeira com cascata para remover as mensagens associadas.

## Nuvem — preparada, ainda não conectada

CloudConversationSync define o limite entre o histórico local e um futuro provedor remoto. Operações previstas: upload, download incremental e exclusão remota. O contrato não escolhe fornecedor nem presume que uma conta esteja configurada.

A integração futura deverá incluir, antes de ativar sincronização:

1. escolha explícita do provedor e autenticação;
2. consentimento separado para sincronizar histórico;
3. criptografia HTTPS em trânsito e proteção dos dados armazenados no servidor;
4. política de conflito e deduplicação entre dispositivos;
5. sincronização incremental, retomada após falha e fila offline;
6. exclusão propagada e opção de exportar os dados;
7. transparência sobre região, retenção, custos e política de privacidade do provedor.

Até que esses pontos sejam implementados e testados, a sincronização deve permanecer indisponível/desativada. Não há serviço de nuvem, conta, servidor ou backup remoto criado nesta etapa.

## Assuntos e organização

Cada conversa tem um campo topic independente do título. A primeira categoria padrão é Geral; a interface poderá oferecer categorias sugeridas e permitir renomear/criar assuntos. A classificação automática por IA deve ser opcional e não pode impedir a organização manual.

## Contexto do modelo versus histórico

O histórico persistido não deve ter um teto fixo de mensagens. A preparação do contexto para cada chamada ao modelo será uma função separada: orçamento de tokens, janela do provedor, mensagens recentes e resumos recuperáveis. Resumir o contexto não exclui nem altera o registro original.

## Estado da implementação

- [x] Contrato de armazenamento e modelos de dados.
- [x] Banco local SQLite com CRUD, assunto e busca.
- [x] Contrato independente para futuro provedor de nuvem.
- [x] Conectar o armazenamento local ao fluxo da tela: restauração da conversa mais recente, criação de nova conversa e gravação de mensagens do usuário e do assistente.
- [ ] Interface para lista, pesquisa, assunto e gerenciamento do histórico.
- [ ] Resumos e recuperação inteligente de contexto.
- [ ] Implementar e validar um provedor de nuvem após decisão de produto.
- [ ] Testes de migração, concorrência, recuperação e sincronização.