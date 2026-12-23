# Limites conhecidos e pendencias

Este documento e honesto por definicao: lista o que ainda nao esta pronto e por que.

## Funcionalidades implementadas e validadas por testes automatizados
- Formatos de requisicao/resposta dos provedores compativeis com OpenAI, da Messages API (Anthropic e Cosmos Pro) e do Gemini.
- Validacao de schema das ferramentas, niveis de permissao e confirmacao.
- Confirmacao de acoes perigosas: registro por jogador, aprovacao, negacao, expiracao
  e limpeza no desligamento (nunca assume aprovacao sem resposta).
- Permissao que depende dos argumentos da ferramenta (ex.: minerar exige nivel maior).
- Cancelamento compartilhado entre a pergunta e a sessao do agente (parada de emergencia).
- Historico de conversa: pergunta sempre enviada, pares de ferramenta nunca reenviados,
  limite de mensagens e sobrevivencia a falha de gravacao.
- Codificacao do historico enviado a tela (acentos, quebras de linha e marcadores internos).
- Cache LRU com TTL, limite de requisicoes, agregacao de uso de tokens e precos.
- Montagem de contexto com limite de historico e memoria.
- Erros amigaveis para API ausente, credencial invalida e rede.
- Mascaramento de chaves e redacao de segredos.
- Indice vetorial por cosseno.

- Fase 8 em servidor NeoForge descartável. Há cobertura de mineração, coleta parcial, bloqueios de proteção, navegação, cancelamento, reinício e sequência de ferramentas com provedor simulado. Consulte [o relatório](../Adventure-Fase8/Fase8.md).

## Implementado, precisa de validacao manual no jogo
- Abertura da tela com `K` e envio de mensagens pela rede.
- Indexacao do modpack na entrada do mundo.
- Ferramentas reais (`player_status`, `search_items`, `lookup_recipes`, `list_mods`,
  `nearby_entities`, `waypoints`, `navigate_to`, `scan_surroundings`, `agent_task`).
- Pathfinding seguro (lava, quedas, bordas).
- Fluxo de confirmacao na tela (botoes Sim/Nao) e recarga do historico ao abrir o chat.
- Captura de microfone e transcricao via servico configurado.

## Ainda nao implementado (fundacao preparada)
- O MINO ainda não luta, constrói ou fabrica itens. O combate que usava o jogador foi desativado. A mineração só acompanha alvos autorizados e conectados.
- **TTS**: a sintese e a reproducao de audio ainda nao estao completas.
- **Traducao remota de voz**: a deteccao de idioma e local; a traducao depende de servico externo.
- **Tela customizada de configuracao de provedores no jogo** (as configs TOML funcionam
  e a tela padrao do NeoForge esta disponivel).
- **Integracao Cosmos Pro oficial**: usa a Messages API no endpoint configurado pelo
  jogador; sem documento publico, o formato foi validado contra a API real.
- **Embeddings reais**: a busca semantica funciona quando embeddings forem fornecidos;
  nenhum provedor de embeddings foi integrado ainda (a busca textual cobre o uso atual).
