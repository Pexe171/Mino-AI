# MineCopilot no modpack All the Magic - Arcana

Guia rapido de instalacao, uso e configuracao.

## Estado da instalacao

- Modpack: **All the Magic - Arcana** (Minecraft 1.21.1 + NeoForge 21.1.248, 344 mods)
- Mod instalado: `mods/minecopilot-0.1.0.jar`
- O jogo precisa ser reiniciado para carregar o mod.

## Usando no jogo

| Tecla | Acao |
|---|---|
| `K` | Abre/fecha o chat do MineCopilot |
| `V` | Falar (push-to-talk, precisa de voz configurada) |
| `P` | Parada de emergencia (cancela pergunta, agente e confirmacoes) |

Se `K`, `V` ou `P` ja estiverem em uso por outro mod do pack, remapeie em
**Opcoes > Controles > MineCopilot AI**.

## Colocando a API Key (sem mexer em pastas)

1. Entre em um mundo e pressione **K**.
2. Clique em **Configuracoes**.
3. Preencha:
   - **Provedor**: `cosmospro`, `openai`, `gemini`, `anthropic` ou `openai_compatible`
   - **API Key**: cole a chave (o campo mostra apenas asteriscos)
   - **Endpoint** e **Modelo**: opcionais; em branco mantem o valor atual
4. Clique em **Salvar** e depois em **Testar conexao**.

O mod grava a chave em `config/minecopilot-secrets.json` com permissao
restrita. A chave nunca aparece na tela, em logs ou no chat.

> Em servidor dedicado, apenas operadores podem alterar a chave. No
> singleplayer, o dono do mundo sempre pode.

## Configuracoes extras (TOML, opcional)

Gerados em `config/` na primeira entrada no mundo:

- `minecopilot-general.toml` - privacidade, indexacao, interface, autonomia
- `minecopilot-ai.toml` - provedor padrao, modelos, temperatura, limites
- `minecopilot-voice.toml` - voz (STT/TTS)

Para este pack (344 mods), se a indexacao incomodar na primeira entrada:

```toml
# minecopilot-general.toml
[knowledge]
indexRecipes = false       # a parte mais pesada
readModConfigs = false
```

## Onde ficam os dados

```
config/minecopilot-*.toml           configuracoes
config/minecopilot-secrets.json    chaves (nunca compartilhe)
minecopilot/memory.db              memoria das conversas
minecopilot/usage.json             consumo de tokens
```

## Problemas comuns

| Sintoma | Solucao |
|---|---|
| Chat nao abre com `K` | Conflito de tecla: remapeie em Controles |
| "Nenhum provedor configurado" | Configure a chave, endpoint e modelo na tela |
| "A API recusou as credenciais" | Chave invalida/expirada: gere outra |
| "Sem conexao com a API" | Internet, firewall ou endpoint errado |
