# Limites conhecidos e pendencias

Este documento e honesto por definicao: lista o que ainda nao esta pronto e por que.

## Funcionalidades implementadas e validadas por testes automatizados
- Formatos de requisicao/resposta dos provedores compatíveis com OpenAI (inclui Cosmos Pro).
- Validacao de schema das ferramentas, niveis de permissao e confirmacao.
- Cache LRU com TTL, limite de requisicoes, agregacao de uso de tokens e precos.
- Montagem de contexto com limite de historico e memoria.
- Erros amigaveis para API ausente, credencial invalida e rede.
- Mascaramento de chaves e redacao de segredos.
- Indice vetorial por cosseno.

## Implementado, precisa de validacao manual no jogo
- Abertura da tela com `K` e envio de mensagens pela rede.
- Indexacao do modpack na entrada do mundo.
- Ferramentas reais (`player_status`, `search_items`, `lookup_recipes`, `list_mods`,
  `nearby_entities`, `waypoints`, `navigate_to`).
- Pathfinding seguro (lava, quedas, bordas).
- Captura de microfone e transcricao via servico configurado.

## Ainda nao implementado (fundacao preparada)
- **Jogador autonomo completo**: percepcao, navegacao e marcadores existem; mineracao,
  coleta, combate e construcao autonoma ainda nao executam. Motivo: exigem validacao
  cuidadosa de seguranca no mundo e testes de jogo reais.
- **TTS**: a sintese e a reproducao de audio ainda nao estao completas.
- **Traducao remota de voz**: a deteccao de idioma e local; a traducao depende de servico externo.
- **Persistencia do historico de consumo** entre reinicios (hoje em memoria).
- **Tela customizada de configuracao de provedores no jogo** (as configs TOML funcionam
  e a tela padrao do NeoForge esta disponivel).
- **Integracao Cosmos Pro oficial**: pronta para receber endpoint/credenciais;
  sem documento oficial, usa o formato compativel com OpenAI.
- **Embeddings reais**: a busca semantica funciona quando embeddings forem fornecidos;
  nenhum provedor de embeddings foi integrado ainda (a busca textual cobre o uso atual).
