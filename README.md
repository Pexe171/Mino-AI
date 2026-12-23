# MineCopilot AI

Assistente de inteligencia artificial para Minecraft **1.21.1 (NeoForge)**, feito para funcionar com **qualquer modpack** — Pixelmon, Create, All the Mods ou o que voce instalar.

O MineCopilot conversa por texto (e voz), conhece os mods instalados, consulta o estado real do jogo e pode executar ferramentas seguras dentro do mundo quando voce autoriza.

## Recursos

- **Multiplos provedores de IA**: Cosmos Pro, OpenAI, Google Gemini, Anthropic Claude e qualquer API compativel com OpenAI (Ollama, LM Studio, vLLM...). Trocar de provedor nao exige reinstalar nada.
- **Chat dentro do jogo**: tecla `K` (reconfiguravel), historico, respostas formatadas, indicador de processamento e identificacao do provedor.
- **Voz**: fale (tecla `V`) e o texto aparece no chat; opcionalmente o assistente responde em audio. Sem microfone ou servico, o chat por texto continua funcionando e uma mensagem explica o motivo.
- **Conhecimento do modpack**: indexa itens, blocos, entidades, receitas, tags, traducoes, configuracoes e documentacao dos mods instalados. Mods desconhecidos sao cobertos por adaptadores genericos.
- **Consultas reais do jogo**: o assistente usa ferramentas para ler vida, fome, experiencia, posicao, bioma, inventario, bloco observado, entidades proximas e receitas reais.
- **Copiloto executor**: a IA pode pedir ferramentas (`player_status`, `search_items`, `lookup_recipes`, `list_mods`, `nearby_entities`, `waypoints`, `navigate_to`, `scan_surroundings`, `agent_task`), ler os resultados e continuar raciocinando.
- **Agente autonomo**: executa caminhar, coletar, combater e minerar (quando autorizado) por tarefas encadeadas, com timeout, uma por vez e sem travar o jogo.
- **Permissoes e seguranca**: cada ferramenta tem nivel de permissao; acoes que alteram o mundo pedem confirmacao real na tela (Sim/Nao); tecla `P` interrompe pergunta, agente e confirmacoes de uma vez.
- **Memoria persistida**: conversas por jogador (recarregadas ao abrir o chat), preferencias, fatos e objetivos em SQLite (com fallback JSON automatico).
- **Controle de custo**: contagem de tokens, historico de consumo em disco, limite de requisicoes por minuto, orcamento diario, cache de respostas e linha de consumo no chat.

## Instalacao

1. Instale o **NeoForge 21.1.268** para Minecraft **1.21.1** (https://neoforged.net).
2. Copie `minecopilot-<versao>.jar` para a pasta `mods` da sua instalacao.
3. Inicie o jogo uma vez para gerar os arquivos de configuracao em `config/`.
4. Opcional: copie tambem o SQLite (ja esta dentro do jar) ou deixe o fallback JSON cuidar da memoria.

## Configuracao das API Keys

As chaves **nunca** ficam no codigo, nos logs ou nos pacotes. Elas sao gravadas em:

- `config/minecopilot-secrets.json` (lado servidor/jogo)
- `config/minecopilot-secrets-client.json` (voz, no cliente)

Formato:

```json
{
  "provider.cosmospro": "sua-chave",
  "provider.openai": "sk-...",
  "gemini": "chave-de-voz-se-necessario"
}
```

O arquivo recebe permissao restrita (somente o dono) e deve ser mantido fora de compartilhamento. Em jogo, a chave aparece sempre mascarada (`sk-…abcd`).

### Configurando o Cosmos Pro

O formato do endpoint do Cosmos Pro e o da Messages API (Anthropic); o mod ja fala esse formato.

1. Abra `config/minecopilot-ai.toml`.
2. Em `[providers.cosmospro]`, defina `endpoint` (URL fornecida pelo Cosmos Pro, ex.: `https://br1-api.cosmospro.dev/v1`) e `model` (ex.: `claude-sonnet-5-5`).
3. Coloque a chave em `minecopilot-secrets.json` sob `provider.cosmospro` (ou cole na tela de configuracoes dentro do jogo).
4. Em `[general]`, mantenha `defaultProvider = "cosmospro"`.
5. Use "testar conexao" na tela de configuracao para validar.

Sem endpoint/credenciais, o provedor informa claramente que falta configuracao em vez de falhar em silencio. Se a API recusar a requisicao, a mensagem mostra o motivo informado por ela (por exemplo, modelo sem acesso para a sua chave).

### Adicionando outro provedor

- Provedores prontos: escolha o id em `[providers.<id>]` (`openai`, `gemini`, `anthropic`, `openai_compatible`) e informe `endpoint`, `model` e a chave correspondente.
- Provedor novo: implemente `AiProvider` (ou estenda `OpenAiCompatibleProvider` / `AnthropicProvider`) e registre em `ProviderRegistry`. Nenhum codigo existente precisa mudar.

## Uso do chat

- `K` abre/fecha o MineCopilot.
- Digite a mensagem e pressione Enter ou Enviar.
- Ao abrir, o chat recarrega a conversa salva no servidor.
- Quando a IA pede uma acao perigosa, aparecem os botoes **Sim** / **Nao**: nada acontece no mundo antes da sua resposta (o pedido expira em alguns minutos).
- "Limpar historico" apaga a conversa exibida e a salva no servidor; "Parar agente" interrompe tudo o que estiver rodando.
- "Configuracoes" abre a tela do provedor para colar a API Key e ajustar endpoint e modelo sem sair do jogo.
- O jogo nao pausa quando `keepGameRunning = true`.

## Voz

- Segure `V` para falar; solte para transcrever.
- Configure em `minecopilot-voice.toml`: provedor (`openai`, `groq`, `deepgram`, `custom`), endpoint, modelo, idioma, voz do TTS e volume.
- Sem servico de voz configurado, o texto continua funcionando normalmente.

## Descoberta de mods

Ao entrar em um mundo, o MineCopilot:

1. Le os metadados de todos os mods instalados (id, nome, versao, dependencias).
2. Percorre os registries carregados (itens, blocos, entidades, biomas).
3. Indexa as receitas reais do servidor.
4. Le arquivos declarativos dos jars (traducoes, README, guias, configs TOML) **sem executar codigo**.
5. Escolhe adaptadores por prioridade: registries > receitas > dados do jar > generico.

A indexacao roda em segundo plano e nao trava o jogo. Mods adicionados ou removidos sao reindexados na proxima entrada no mundo.

## Executor e permissoes

Niveis de permissao: `READ` < `SUGGEST` < `ACT` < `WORLD_MODIFY` < `DANGEROUS`.

- Leitura e sugestao rodam direto.
- Alteracoes de mundo exigem confirmacao do jogador na tela.
- O teto do que a IA pode pedir e configuravel em `tools.maxPermission` (padrao `world_modify`); acima disso a acao e negada antes mesmo de perguntar.
- O executor valida os parametros contra o schema, evita repeticao infinita, roda na thread do servidor e respeita o cancelamento imediato (`P`), inclusive durante uma confirmacao pendente.

## Solucao de problemas

| Sintoma | Causa provavel | Solucao |
|---|---|---|
| "Nenhum provedor configurado" | Falta chave/endpoint | Preencha a chave e o modelo nas configuracoes |
| "A API recusou as credenciais" | Chave invalida | Gere nova chave no provedor |
| "Sem conexao com a API" | Rede/DNS/timeout | Verifique internet; o chat local continua |
| Voz nao captura | Sem microfone/servico | Configure STT ou use texto |
| SQLite indisponivel | Driver nativo ausente | O fallback JSON entra automaticamente |

## Limitacoes conhecidas

- O agente autonomo executa caminhada, coleta, combate e mineracao supervisionada; construcao autonoma de estruturas e combate avancado (escudo, pocao) ainda nao existem. Detalhes em `docs/LIMITES.md`.
- Traducao automatica de voz depende de servico externo configurado.
- Nenhuma inteligencia artificial e executada offline: sem servico, o chat responde apenas com erro explicativo.
- Testes de jogo real precisam de uma sessao grafica; os testes automatizados cobrem logica e formatos.

## Desenvolvimento

```bash
./gradlew compileJava test     # compilar e testar
./gradlew runClient            # abrir o Minecraft com o mod
./gradlew runServer            # servidor dedicado
./gradlew runGameTestServer    # game tests
./gradlew build                # gerar o jar em build/libs
```

Requisitos: JDK 21, internet na primeira execucao (Gradle e NeoForge sao baixados automaticamente).

Documentacao tecnica em `docs/DEVELOPERS.md`.

## Licenca

MIT (2026). Consulte `LICENSE`.
