# Guia de instalacao

## Requisitos

- Minecraft **1.21.1**
- **NeoForge 21.1.x** (o mod é compilado contra 21.1.268 e aceita versões anteriores da mesma linha, como a 21.1.248 usada por vários modpacks)
- Java 21 (o launcher do NeoForge ja cuida disso)
- 4 GB de RAM recomendados

## Passo a passo (jogador)

1. Instale o NeoForge para 1.21.1: https://neoforged.net
2. Abra a pasta da sua instalacao (no launcher oficial: `.minecraft`).
3. Copie o arquivo `minecopilot-0.1.0.jar` para a pasta `mods/`.
4. Inicie o jogo, entre em um mundo e pressione **K**.
5. Clique em **Configuracoes** na tela do chat e informe, no proprio jogo:
   - **Provedor** ativo (por exemplo `cosmospro`, `openai`, `gemini`, `anthropic`
     ou `openai_compatible` para Ollama/LM Studio);
   - **API Key** (o campo mostra apenas asteriscos; ela e gravada em
     `config/minecopilot-secrets.json` pelo mod, com permissao restrita);
   - **Endpoint** e **Modelo** (deixe em branco para manter o que ja existe);
6. Clique em **Salvar** e, se quiser, em **Testar conexao**.

Os arquivos em `config/` continuam existindo para ajustes finos (privacidade,
indexacao, autonomia, voz):

## Instalacao em servidor dedicado

1. Instale o NeoForge 21.1.268 no servidor.
2. Copie o mesmo jar para `mods/`.
3. Copie `config/` com as configuracoes e o `minecopilot-secrets.json` do jogador
   ou crie do zero.
4. Inicie o servidor: `java -jar neoforge-...-installer.jar` (primeira vez) e depois
   `java -jar server.jar`.

O mod funciona no servidor sem as classes de interface do cliente.

## Onde ficam os dados

```
config/minecopilot-ai.toml
config/minecopilot-general.toml
config/minecopilot-voice.toml
config/minecopilot-secrets.json          <- chaves (nunca compartilhe)
config/minecopilot-secrets-client.json   <- chaves de voz
minecopilot/memory.db                   <- memoria SQLite
minecopilot/memory.json                 <- fallback se SQLite nao carregar
minecopilot/usage.json                  <- historico de consumo
```

## Para remover o mod

1. Apague o jar de `mods/`.
2. Apague a pasta `minecopilot/` (dados) e os arquivos `minecopilot-*` de `config/`
   se quiser apagar tudo. O mundo e os saves nao sao afetados.

## Problemas comuns

| Problema | Solucao |
|---|---|
| O jogo nao abre a tela com K | Verifique conflito de tecla em Opcoes > Controles |
| "Nenhum provedor configurado" | Abra Configuracoes (K) e informe a chave, o endpoint e o modelo do provedor |
| "A API recusou as credenciais" | Chave invalida/expirada: gere outra |
| "Sem conexao com a API" | Verifique internet, firewall e o endpoint |
| SQLite indisponivel no log | Use o fallback JSON automatico ou instale o driver empacotado |
