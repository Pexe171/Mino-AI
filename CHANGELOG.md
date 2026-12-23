# Changelog

Formato baseado em [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/) e versionamento semantico.

## [0.1.0] - 2026-12-22

### Corrigido
- Cosmos Pro: o provedor falava o formato OpenAI, mas a API usa a Messages API
  (Anthropic) — por isso toda requisicao voltava 403. Agora o Cosmos Pro herda
  `AnthropicProvider` (autenticacao Bearer), com papeis alternados, resultados de
  ferramenta agrupados e descarte de `tool_use` orfao apos corte de historico.
- Mensagens de erro HTTP agora mostram o motivo informado pela API (por exemplo,
  modelo sem acesso para a chave), sempre redigido, em vez de um 403 generico.
- Fundo das telas do chat e de configuracao: removido o desfoque/textura de menu do Minecraft
  que ofuscava o mundo; agora o jogo aparece atras com um leve escurecimento.
- Declaracao de dependencia do NeoForge: o mod exigia 21.1.268 e recusava modpacks na mesma
  linha 21.1.x (por exemplo 21.1.248). Agora aceita qualquer 21.1.x.
- Tecla K: a mesma tecla que abria o chat era digitada no campo de texto logo em seguida.
  O campo so recebe foco depois que a tecla de abertura e solta.
- Chaves de API coladas na conversa agora aparecem mascaradas no historico (e sao
  redigidas antes de qualquer log).

### Adicionado
- Tela de configuracao do provedor dentro do jogo (botao Configuracoes no chat):
  provedor ativo, API Key (campo sempre mascarado), endpoint, modelo e teste de conexao.
  A chave e gravada pelo mod no cofre local com permissao restrita; quem altera
  precisa ser operador (ou o dono do mundo no singleplayer).
- Bootstrap do projeto NeoForge 21.1.268 para Minecraft 1.21.1 com Gradle 8.14.2 e Java 21.
- Arquitetura de provedores intercambiaveis (`AiProvider`): Cosmos Pro, OpenAI, Gemini, Anthropic e APIs compativeis com OpenAI.
- Traducao completa de formatos de requisicao/resposta por provedor, com ferramentas estruturadas.
- Cofre local de credenciais com permissoes restritas, mascaramento e redacao de logs.
- Memoria persistente em SQLite (conversas, mensagens, fatos, preferencias, objetivos) com fallback JSON.
- Indice vetorial plugavel (cosseno) para memoria e conhecimento.
- Cache de respostas LRU com TTL, limite de requisicoes por minuto e controle de tokens/custos.
- Orquestrador com loop de ferramentas multi-etapas, limite de iteracoes e deteccao de repeticao.
- Sistema de ferramentas com schema JSON, validacao, permissoes, confirmacao e cancelamento.
- Ferramentas iniciais: `player_status`, `search_items`, `lookup_recipes`, `list_mods`, `nearby_entities`, `waypoints`, `navigate_to`.
- Ferramentas de entorno e agente: `scan_surroundings` e `agent_task` (caminhar, minerar, coletar, combater).
- Pathfinding seguro (A*) que evita lava, quedas e perigos, com limite de nos.
- Indexador de mods com adaptadores por prioridade e leitura somente-leitura de jars (sem executar codigo).
- Interface de chat no jogo (tecla K), teclas de voz (V) e parada de emergencia (P).
- Captura de microfone com STT plugavel e mensagens de erro claras.
- Configuracoes em tres arquivos TOML (geral, IA, voz).
- Testes unitarios de formatos de provedor, validacao de ferramentas, permissoes, cache, rate limit, uso de tokens e contexto.
- Documentacao inicial em portugues.

### Interface (mesma versao)

- Chat redesenhado: painel unico com cabecalho (titulo, consumo e "Pensando..."), conversa com
  margem, separacao entre mensagens e rolagem com barra, entrada de texto que nao se sobrepoe
  aos botoes e barra de acoes repartida proporcionalmente (nunca sobrepoe em tela estreita).
- Botoes proprios no estilo do painel (`FlatButton`), com destaque ao passar o mouse, usados
  no chat e nas configuracoes.
- Tela de configuracoes reorganizada: rotulos separados dos campos, chave sempre mascarada e
  status do provedor no rodape.

### Agente autonomo e integracao (mesma versao, apos revisao)
- Fila de tarefas do agente com timeout, uma tarefa por vez e execucao sem travar o tick.
- Tarefas reais: caminhar por rota segura, coletar itens, combater monstros hostis com recuo
  em vida baixa e minerar blocos seguros (desativado por padrao).
- Parada de emergencia que cancela a pergunta em andamento, a tarefa do agente e as
  confirmacoes pendentes de uma so vez.
- Historico de conversa por jogador persistido no `MemoryStore`, recarregado ao abrir a tela
  do chat e apagado pelo botao Limpar (tambem no servidor).
- Confirmacao real de acoes perigosas: o servidor envia o pedido, a tela mostra Sim/Nao e o
  modelo espera a resposta (com expiracao) em vez de assumir aprovacao.
- Permissao que depende dos argumentos da ferramenta, com teto configuravel em `tools.maxPermission`.
- Botao e linha de consumo (requisicoes, tokens, custo estimado) na tela do chat.
- Persistencia do historico de consumo em disco (`minecopilot/usage.json`).

### Pendente
- TTS completo (sintese e reproducao).
- Construcao autonoma de estruturas e combate avancado (escudo, pocao).
- Provedores de embeddings reais.
