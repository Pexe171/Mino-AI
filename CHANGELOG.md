# Changelog

Formato baseado em [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/) e versionamento semantico.

## [0.1.0] - 2026-12-22

### Adicionado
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
- Pathfinding seguro (A*) que evita lava, quedas e perigos, com limite de nos.
- Indexador de mods com adaptadores por prioridade e leitura somente-leitura de jars (sem executar codigo).
- Interface de chat no jogo (tecla K), teclas de voz (V) e parada de emergencia (P).
- Captura de microfone com STT plugavel e mensagens de erro claras.
- Configuracoes em tres arquivos TOML (geral, IA, voz).
- Testes unitarios de formatos de provedor, validacao de ferramentas, permissoes, cache, rate limit, uso de tokens e contexto.
- Documentacao inicial em portugues.

### Pendente
- Persistencia do historico de consumo em disco entre reinicios.
- TTS completo (sintese e reproducao).
- Habilidades autonomas de mineracao/combate/construcao (somente navegacao implementada).
- Tela de configuracao customizada de provedores dentro do jogo.
