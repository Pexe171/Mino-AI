# Funcionalidades: implementadas e pendentes

Atualizado em 2026-12-22 (versao 0.1.0).

## Implementadas

### Interface e uso
- Chat dentro do jogo com tecla configuravel, historico persistido, botao de limpar
  historico e botao de parar agente.
- Historico recarregado do servidor ao abrir a tela (a conversa continua de onde parou,
  inclusive apos reiniciar o mundo).
- Botoes **Sim / Nao** para confirmar acoes perigosas pedidas pela IA.
- Mensagens de progresso durante o raciocinio com ferramentas.
- Linha de consumo (provedor ativo, requisicoes, tokens e custo estimado) na tela do chat.
- Configuracao do provedor dentro do jogo (botao Configuracoes): provedor ativo, API Key,
  endpoint e modelo, com campo de chave sempre mascarado e botao de testar conexao.
- Configuracoes em TOML (geral, IA, voz) e tela de configuracao do NeoForge.
- Textos em portugues e ingles.

### IA
- Multiplos provedores: Cosmos Pro, OpenAI, API compativel, Gemini, Anthropic.
- Ferramentas estruturadas (function calling) com loop multi-etapas.
- Contexto com historico limitado, memoria relevante e conhecimento do modpack.
- Erros amigaveis para credencial ausente/invalida, rede e limite.

### Conhecimento
- Indexacao de mods instalados, itens, blocos, entidades, receitas, tags e arquivos
  declarativos (traducoes, guias, configs).
- Busca hibrida textual + vetorial.
- Adaptadores por prioridade para mods conhecidos e genericos.

### Jogo
- Ferramentas de leitura: estado do jogador, itens, receitas, mods, entidades proximas,
  marcadores.
- Navegacao segura com A* que evita lava, quedas e perigos.
- Percepcao do entorno (lava, hostis, itens, blocos).

### Agente autonomo
- Fila de tarefas com timeout, uma por vez, sem travar o tick.
- Caminhar por rota segura.
- Coletar itens.
- Combater monstros hostis com recuo em vida baixa.
- Minerar blocos seguros (desativado por padrao; exige `autonomy.allowMining`).
- Parada de emergencia imediata (tecla e botao): cancela a pergunta em andamento,
  a tarefa do agente e as confirmacoes pendentes.

### Seguranca
- Permissoes por niveis com confirmacao para alteracoes de mundo: a IA espera a
  resposta real do jogador, nunca assume aprovacao.
- Teto de permissao configuravel (`tools.maxPermission`, padrao `world_modify`).
- Cofre local de chaves, nunca em logs nem em pacotes.
- Sem execucao de codigo de mods de terceiros.

### Custo e desempenho
- Contagem de tokens, custo estimado, cache de respostas e limite de requisicoes.
- Historico de consumo persistido em disco.
- Nenhuma chamada de rede na thread principal.

### Memoria
- SQLite com fallback JSON: conversas, mensagens, fatos, preferencias e objetivos.
- Cada jogador tem sua conversa; apenas texto do jogador e respostas finais sao
  gravados (pares de ferramenta incompletos nunca voltam ao provedor).

### Voz
- Captura de microfone (push-to-talk) e transcricao plugavel.
- Sintese de fala local ou por servico.

## Pendentes

| Item | Motivo | Caminho |
|---|---|---|
| `sqlite-jdbc` empacotado no jar | Dependencia adicionada via `jarJar`; validar no jogo | Fallback JSON cobre enquanto o driver nao carregar |
| Mineracao habilitada por padrao | Requer mais testes de seguranca no mundo | Ativar `autonomy.allowMining` apos validar |
| Construcao autonoma de estruturas | Depende do sistema de mineracao validado | Proxima fase do agente |
| Combate com escudo/poção | Precisa de logica de itens e cooldown propria | Fase futura |
| Embeddings reais | Nenhum provedor de embeddings integrado | A busca textual cobre hoje |
| Traducao remota de voz | Depende de servico externo | Opcional |
| Testes de jogo automatizados | Exigem servidor de game test | `gradlew runGameTestServer` |
