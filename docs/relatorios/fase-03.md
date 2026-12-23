# Relatorio - Fase 3

Data: 2026-12-22
Status: implementado, testado, compilado, empacotado e instalado

## Escopo

Uso real no modpack: tela de configuracao do provedor dentro do jogo, compatibilidade
com o NeoForge do modpack, fundo legivel das telas e integracao funcional com a API do
Cosmos Pro.

## Entregue

### Configuracao dentro do jogo
- `ProviderConfigScreen` (botao Configuracoes no chat): provedor ativo, API Key em campo
  sempre mascarado, endpoint, modelo e teste de conexao.
- A chave e digitada no cliente e gravada no servidor pelo `SecretStore` (cofre local com
  permissao restrita). Ela nunca volta ao cliente: o status carrega apenas a mascara.
- Somente operadores (ou o dono do mundo no singleplayer) podem alterar a configuracao.
- `ProviderConfigInput` saneia id do provedor, chave, endpoint (somente http/https) e modelo.

### Compatibilidade e interface
- Faixa de NeoForge aceita: `[21.1.0,)`, validada no `neoforge.mods.toml` do jar gerado.
- Chat e tela de configuracao sobrescrevem `renderBackground`: sem desfoque e sem textura
  de menu, com o mundo visivel atras de um leve escurecimento.

### Cosmos Pro
- Diagnostico contra a API real: o endpoint `https://br1-api.cosmospro.dev/v1` responde
  no formato da Messages API (Anthropic), nao no formato OpenAI.
- `CosmosProProvider` agora herda de `AnthropicProvider` (autenticacao Bearer +
  `anthropic-version`), com papeis alternados, resultados de ferramenta agrupados em uma
  unica mensagem de usuario, descarte de `tool_use` orfao apos corte de historico e
  temperatura limitada a faixa aceita pela API.
- Erros HTTP passam a mostrar o motivo devolvido pela API, sempre redigido
  (`HttpTransport.errorDetail`).

### Seguranca
- Uma chave colada no chat havia sido gravada em texto puro no `memory.db` do modpack.
  Apenas essa mensagem foi apagada do banco (com `VACUUM`) e a ausencia da chave no arquivo
  foi verificada depois. O restante da conversa foi preservado.

## Verificacao

- `gradlew test` - **101 testes unitarios, todos passando** (70 da fundacao + 12 da
  configuracao in-game + 5 anteriores + 8 de formato Anthropic + 6 de erros HTTP).
- `gradlew build` - BUILD SUCCESSFUL; `build/libs/minecopilot-0.1.0.jar`
  SHA256 `9268C01069111E3C041BCE3D6994CAEDB9FEC102262B32481763D11B2631B933`.
- Jar instalado em `All the Magic - Arcana/mods` com o mesmo hash do build (apenas um jar).
- Fluxo real de ferramentas validado contra a API do Cosmos Pro com `claude-sonnet-5-5`:
  o modelo pediu `player_status` (`stop_reason: tool_use`), recebeu o `tool_result` e
  respondeu (`stop_reason: end_turn`, uso de 741 tokens de entrada e 27 de saida).
- `scripts/package.ps1` - release em `releases/v0.1.0/` (jar, distribuicao e fonte).

## O que falta validar manualmente

- Abertura das telas e envio de mensagem pelo jogo (`runClient`): o comportamento visual
  depende do cliente real, nao coberto por testes unitarios.
- Voz com microfone real e cada provedor de STT/TTS.

## Proximos passos

1. Embeddings reais para a busca semantica.
2. Testes de jogo (`runGameTestServer`) para a rede e a tela.
3. Revisao de seguranca das tarefas autonomas antes de habilitar mineracao por padrao.
4. Construcao autonoma de estruturas e combate avancado.
