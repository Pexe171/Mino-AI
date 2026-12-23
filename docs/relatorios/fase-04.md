# Fase 4 - Chat redesenhado e tecla de abertura

Data: 2026-12-22

## Pedido

A tela do chat estava feia: tudo grudado, a chave aparecendo inteira, o texto do campo
de entrada vazando por cima do botao Enviar, botoes cinzas grandes e a linha de consumo
cortada na borda.

## O que mudou

### Tela do chat (`ChatScreen`)

- Um unico painel escuro translucido cobre a tela inteira, com borda fina.
- Cabecalho: titulo a esquerda; a direita, o consumo (`ClientStatusBar`) e o aviso
  "Pensando..." - os dois encolhem com reticencias (`fit`) em vez de sair do painel.
- Conversa: cada mensagem tem margem, prefixo por autor (`Voce:`, `Copilot:`, `Erro:`) e
  espaco entre mensagens; a mais nova fica ancorada embaixo.
- Rolagem real com recorte (`enableScissor`) e barra fina de indicacao na borda.
- Entrada de texto com altura fixa e botao Enviar ao lado, sem sobreposicao.
- Barra de acoes repartida proporcionalmente (`split`): confirmar/negar (so quando ha
  confirmacao pendente), limpar, parar agente e configuracoes. Em tela estreita cada botao
  encolhe junto, nunca uns por cima dos outros.
- Texto dos botoes rola dentro do proprio botao (`renderScrollingString`) quando nao cabe.

### Botoes

- Novo `FlatButton`: fundo escuro, borda neutra que ganha a cor de destaque ao passar o
  mouse, texto cinza que fica branco no hover e apagado quando desativado. Substitui a
  textura cinza padrao no chat e nas configuracoes.

### Tela de configuracoes (`ProviderConfigScreen`)

- Mesmo fundo e mesmo estilo de botoes do chat; rotulos com espaco antes dos campos.
- A chave nunca aparece: o campo e formatado em asteriscos e a chave atual aparece apenas
  mascarada no placeholder e no status (`sk-...dab6`).
- Botao Testar conexao ao lado de Salvar e Voltar, com larguras proporcionais.

### Correcoes

- **Tecla K vazando:** a tecla que abria o chat era entregue ao campo de texto no mesmo
  instante. Agora o campo so recebe foco quando a tecla de abertura ja foi solta
  (`focusOnFirstChance`), verificado no jogo: o chat abre com o campo vazio e digitar
  "k" funciona normalmente depois.
- **Chaves no historico:** o texto exibido passa por `Redaction.redact`, entao uma chave
  colada na conversa aparece mascarada mesmo que esteja gravada no mundo.

## Verificacao

- `gradlew build`: BUILD SUCCESSFUL, 102 testes passando.
- Cliente de teste aberto no jogo (`gradlew runClient`), mundo de teste:
  - chat aberto com K: campo vazio (a tecla nao vazou);
  - digitacao normal, incluindo "k": funciona;
  - tela de configuracoes: campos alinhados, chave mascarada, botoes no estilo do painel.
- JAR verificado instalado no modpack `All the Magic - Arcana`:
  SHA256 `FD1CE2ED00AF889F90258A0830CEAB1B7ACE3541E3747129EAA679C659DE085F`.

## Arquivos

- `src/main/java/com/minecopilot/client/ChatScreen.java` (reescrito)
- `src/main/java/com/minecopilot/client/FlatButton.java` (novo)
- `src/main/java/com/minecopilot/client/ProviderConfigScreen.java` (reescrito)
- `src/main/resources/assets/minecopilot/lang/{pt_br,en_us}.json` (textos usados)
- `releases/v0.1.0/` (regenerada)
- `backups/minecopilot-fase-4-chat-redesenhado-20261222-222923.zip`

## Pendencias conhecidas

- Validar o chat em resolucoes muito altas e com historico longo (rolagem).
- TTS, embeddings reais e testes de jogo autonome continuam pendentes (fases seguintes).
