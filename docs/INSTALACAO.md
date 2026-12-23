# Guia de instalacao

## Requisitos

- Minecraft **1.21.1**
- **NeoForge 21.1.268** ou superior da linha 21.1
- Java 21 (o launcher do NeoForge ja cuida disso)
- 4 GB de RAM recomendados

## Passo a passo (jogador)

1. Instale o NeoForge para 1.21.1: https://neoforged.net
2. Abra a pasta da sua instalacao (no launcher oficial: `.minecraft`).
3. Copie o arquivo `minecopilot-0.1.0.jar` para a pasta `mods/`.
4. Inicie o jogo uma vez.
5. Feche o jogo e edite os arquivos em `config/`:
   - `minecopilot-ai.toml` - provedor, modelo, endpoint
   - `minecopilot-general.toml` - privacidade, interface, autonomia
   - `minecopilot-voice.toml` - voz
6. Coloque a API Key em `config/minecopilot-secrets.json`:

```json
{
  "provider.cosmospro": "SUA-CHAVE-AQUI"
}
```

O nome da chave e `provider.<id do provedor>` (por exemplo `provider.openai`,
`provider.gemini`).

7. Inicie o jogo e pressione **K** para abrir o MineCopilot.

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
| "Nenhum provedor configurado" | Preencha `provider.*` em `minecopilot-secrets.json` e o modelo em `minecopilot-ai.toml` |
| "A API recusou as credenciais" | Chave invalida/expirada: gere outra |
| "Sem conexao com a API" | Verifique internet, firewall e o endpoint |
| SQLite indisponivel no log | Use o fallback JSON automatico ou instale o driver empacotado |
