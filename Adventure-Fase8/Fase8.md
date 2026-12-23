# MINO AI · Fase 8 · Autonomia física confiável

**Versão local 0.2.0-alpha.1** · 22/12/2026 · Minecraft 1.21.1 · NeoForge 21.1.268 · Java 21 · Windows 11

O MINO quebrou oito blocos de pedra, guardou oito pedregulhos, gastou oito pontos da própria picareta e voltou ao destino. O jogador permaneceu na posição inicial e não recebeu pedregulhos. No cenário com duas maçãs para uma solicitação de seis, a mochila recebeu duas e a tarefa terminou em falha parcial. Os testes críticos automatizados passaram. A versão permanece em validação local.

## Atualização 0.2.0-alpha.2 · 23/12/2026

O registro de uma partida no Arcana apontou falha na indexação de receitas do Wandrous. A sessão também mostrou consultas de inventário ocultas pela configuração, mineração desativada e uma confirmação expirada. A versão 0.2.0-alpha.2 separa os acessos aos dois inventários, informa o motivo de bloqueios, filtra bases prováveis de árvores e mostra um aviso de aprovação com prazo. O dono do mundo individual pode ajustar as permissões com `/mineio acesso`.

A integração com Wandrous usa o serializador quando o tipo não tem registro. A consulta de inscrição inclui glifos, ingrediente, nível e duração quando disponíveis. A falha de uma receita fica isolada.

- Build com 110 testes unitários aprovados. Três GameTests passaram no servidor isolado e na reabertura do mundo. O cenário novo verifica privacidade, bloqueio remoto, coleta de tronco e distinção entre poste sem folhas e árvore.
- Um GameTest separado passou com Wandrous 1.3.1 e Modonomicon 1.120.4, incluindo a consulta de inscrição por item produzido e por ingrediente. Para reproduzir, use `./Adventure-Fase8/server-test.ps1 -WandrousJar 'caminho/para/wandrous-1.3.1.jar'` com o JAR do Modonomicon na mesma pasta. O script verifica a confirmação do GameTest mesmo se o Gradle retornar sucesso.
- Validação com Java 21 e NeoForge 21.1.268. O teste de madeira usa uma árvore construída na estrutura de teste, encurta o atraso de coleta e chama a tarefa no servidor. A interface gráfica, a escolha do alvo pelo provedor real e o modpack completo na versão 21.1.248 ainda exigem verificação. Os dados e resultados a seguir registram a versão anterior.

## Ponto de partida

O Git estava em `master`, no commit `5ee5151`, com alterações locais no companheiro 3D e arquivos de trabalho fora do Git. O backup anterior à intervenção está em `backups/fase8-20261222-231013.zip` com SHA-256 `5589580d6cb93422c9e4505cc62cb7757140c17ab8e61d221dd4f4d1491814ce`. O commit `07b9112` preserva a base do companheiro. O histórico anterior e os arquivos locais de trabalho foram mantidos.

A versão 0.1.0 já tinha modelo, textura, comandos, dono e navegação básica. A conversa, o histórico, a indexação de mods e a consulta de receitas já existiam. A sonda encontrou uma receita para a bancada. O executor autônomo tinha uma fila compartilhada e usava o jogador para andar, coletar, atacar e minerar. A entidade física operava separadamente. A consulta de receitas não executava crafting.

Antes de alterar o executor, rodei a base numa cópia isolada, com mineração habilitada para a prova. Os 104 testes originais passaram e o GameTest reproduziu os seis erros comportamentais. O código da sonda está em `AuditGameTest.java.before`. Os registros estão em [antes.txt](antes.txt). A ausência de mochila persistente e de recuperação foi constatada pela inspeção do ciclo de vida.

| Problema da base | Comportamento verificado agora |
|---|---|
| A coleta declarou seis maçãs com duas no chão e nenhuma no inventário | Item bloqueado rende zero. Uma coleta parcial deixa o excedente no chão. Duas de seis não concluem a tarefa. |
| A busca pela segunda pedra parava após remover a primeira | O plano fixa os alvos conectados antes de começar. Oito quebras e oito drops foram confirmados. |
| O agente quebrou o suporte do jogador | A coluna sob jogadores e companheiros é protegida. Os testes rejeitaram ambos os suportes. |
| A segunda requisição perdeu sistema e pergunta | O provedor de teste recebeu sistema, histórico, pergunta, chamada e resultado na ordem correta. |
| Caminhada fora do raio terminou em FINISHED | A recusa gera FAILED. Chegada exige posição e contato com o chão. |
| Outro jogador conseguia cancelar a sessão | A segunda identidade não abriu a mochila nem cancelou a tarefa da primeira. |
| Inventário e equipamento não sobreviviam ao fechamento | Uma nova JVM recuperou 11 maçãs e a picareta com desgaste 12. |
| Não havia retomada confiável | A nova JVM recuperou objetivo, dono, identidade do robô, progresso 2/6 e recibos em PAUSED. Uma tentativa de retomar com o alvo removido continuou pausada. |

## Fluxo de execução

1. `PlayerContext` consulta dados do jogador. `ToolContext` leva o solicitante, a pergunta e o sinal de interrupção. `CompanionData` mantém um registro por UUID de dono e mundo no SavedData do Overworld. O UUID do corpo é determinístico. A entidade temporária é recriada por `/mineio chamar`. Não existe uma segunda cópia da mochila dentro do NBT da entidade.
2. `CompanionInventory` tem 27 espaços de carga, duas mãos, quatro posições de armadura e três células bloqueadas na interface de baú. O dono abre a mochila com clique direito a até seis blocos. A inserção compara componentes e limites das pilhas, e devolve qualquer sobra. A seleção da ferramenta troca pilhas dentro da mochila.
3. `CompanionSkill` restringe o registro compilado a caminhada, coleta e mineração. Cada entrada descreve requisitos, ferramentas, etapas e permissão. `retomar` identifica uma tarefa existente. Novas habilidades exigem implementação Java, validação de argumentos, planejamento, execução e provas de término. Não há instalação de código pela IA.
4. `CompanionTaskManager` associa uma execução do controlador existente a cada dono. O registro guarda ID, criação, objetivo, dimensão, origem, recurso, alvos, etapas, estado, tempo, progresso, itens recebidos, drops pendentes e motivo. Há uma tarefa atual ou mais recente por dono. Após a aprovação, os estados passam por planejamento, execução e eventuais esperas. Os estados finais distinguem conclusão, falha e cancelamento. A aprovação pendente é separada da tarefa.
5. `CompanionWorldObserver` valida raio, borda, chunks carregados, piso, espaço, altura, visibilidade, líquidos, vizinhança e colunas de suporte. `CompanionActionExecutor` avança por tick na thread do servidor e interrompe rotas inválidas ou sem progresso. O robô não escava para abrir caminhos.
6. `CompanionWorker` adapta as APIs que exigem um jogador com um FakePlayer em sobrevivência, na posição do MINO, usando UUID e ferramenta do MINO. A quebra segue o modo de jogo do servidor e o evento de proteção do NeoForge. A ferramenta volta à mão do robô com o desgaste real. A verificação exige ar na posição e acompanha os UUIDs, tipos e quantidades observados em BlockDropsEvent. Drops desaparecidos ou mesclados invalidam a confirmação.
7. Na coleta, a entidade do item deve continuar disponível e acessível. O executor respeita reserva, atraso e evento prévio, transfere apenas o que cabe, mede a diferença na mochila e reduz a pilha no mundo. O restante fica disponível. Se a capacidade acaba, o resultado inclui a quantidade transferida e a falha. A mineração exige um espaço livre por precaução antes da quebra. Não há estimativa de loot.
8. `AssistantEngine` mantém o histórico durante todo o ciclo, espera o resultado assíncrono e preserva os IDs das chamadas. Após uma falha, as demais ações do lote são puladas com resultado explícito. O modelo recebe o plano, o estado e os recibos. Consultas físicas não reutilizam respostas em cache. A rede e o processamento do modelo ficam no executor de I/O. Aplica-se timeout do provedor, limite de chamadas, repetição e uma estimativa para o orçamento diário configurado.

### Ferramentas e isolamento

| Ferramenta | Origem e efeito |
|---|---|
| `player_status`, `nearby_entities` | Consulta do jogador e do ambiente dele. |
| `list_mods`, `lookup_recipes`, `search_items` | Consulta dos índices e registros. |
| `waypoints`, `navigate_to` | Marcadores separados por dono e cálculo de rota a partir do jogador, sem movimentá-lo. |
| `scan_surroundings` | Usa o MINO presente ou identifica o jogador como origem quando ausente. |
| `companion_status` | Presença, última tarefa e recursos do dono. As opções de privacidade controlam posição e listagem da mochila. |
| `agent_task` | Usa o corpo e os recursos do MINO. Mineração e retomada exigem aprovação. |

A tecla `P` e `/mineio parar` interrompem a pergunta, a confirmação pendente e a tarefa do dono. `/mineio estado` consulta o último registro. Saída, troca de dimensão ou desligamento pausam a execução. Uma tarefa ativa recuperada do disco volta pausada. Chame o MINO e solicite a retomada pelo ID. O sistema revalida dono, corpo, dimensão, área, tempo restante e requisitos da ação. Não repete automaticamente uma quebra incerta. A parada não desfaz alterações já confirmadas.

## Parâmetros de operação

Os valores abaixo são os padrões de `[autonomy]` em `config/minecopilot-general.toml`. O servidor de teste sobrescreveu somente a autorização de mineração.

| Controle | Padrão |
|---|---|
| `enabled` e `allowMining` | true e false |
| `maxRadius`, `mineRadius`, `gatherRadius` | 128 a partir da origem, 8 a partir do primeiro bloco e 12 para coleta |
| `maxFall`, `maxReplans`, `stallTicks` | 2 blocos, 3 novas tentativas e 100 ticks sem avanço |
| `walkSeconds`, `mineSeconds` | 120 para caminhada ou coleta e 180 para mineração |

O raio é um teto de autorização. O alcance prático depende dos chunks, da navegação e do tempo disponível. A pergunta admite seis chamadas de ferramentas por padrão e no máximo duas repetições executadas de uma mesma assinatura.

## Como reproduzir

Na raiz do projeto, com o cache do Gradle e do NeoForge já preenchido, execute em PowerShell.

```powershell
.\gradlew.bat --offline --console=plain build
.\Adventure-Fase8\server-test.ps1
.\Adventure-Fase8\server-test.ps1 -Restart
```

| Execução final | Resultado |
|---|---|
| Gradle 8.14.2, build e JUnit | 110 testes, 0 falhas, 0 erros, 0 ignorados. Inclui seis novos testes de validação, permissões e evidência de conclusão. |
| NeoForge, primeira execução | 2 de 2 GameTests, 39 verificações registradas em [server.txt](server.txt). |
| Nova JVM, mesmo mundo de teste | 2 de 2 GameTests, 39 verificações registradas em [restart.txt](restart.txt). A maioria repete o cenário físico. |
| Snapshot em andamento | Serialização e leitura de EXECUTING em memória produziram PAUSED com o mesmo ID. O teste de reinício em disco usou uma coleta pausada na saída. |

O script copia o código para `.build-temp/fase8-lab`, injeta `Phase8Test.java` e a estrutura apenas na cópia e executa o servidor de GameTest. A segunda execução reabre o mesmo mundo descartável. O jogador do teste é simulado. O provedor de IA é programado para gerar chamadas conhecidas. Os testes exercitam o mecanismo real de ferramentas, o servidor, a navegação, eventos, blocos e inventários. Nenhum mundo pessoal foi usado.

## Limites e próximas verificações

- Validar em cliente gráfico a tela de quatro linhas, a tecla P, o clique de confirmação, o seguimento com obstáculos e a renderização. O modelo e a textura foram preservados.
- Testar dois clientes reais, um provedor externo e as proteções do modpack de destino. O evento de quebra cancelado foi exercitado. Servidores podem impor regras adicionais a FakePlayers. A fala livre de um modelo externo pode divergir do resultado estruturado. O registro do servidor é a referência.
- O teste de retomada mudou o alvo para provar a recusa. Falta um ensaio de retomada bem-sucedida após reinício no mesmo local e um teste de queda abrupta do processo. SavedData e chunks seguem o salvamento normal do Minecraft, sem transação atômica entre os dois.
- A área de mineração pode incluir blocos conectados construídos pelo usuário. A aprovação cobre o tipo, o ponto inicial e a quantidade. Não existe identificação universal de autoria dos blocos. Evite autorizar mineração perto de construções. As verificações conservadoras podem recusar trajetos viáveis. Água, penhascos, blocos modificados e drops complexos exigem mais cenários.
- O equipamento de mão tem uso e desgaste reais. A armadura fica armazenada sem bônus. Combate via jogador foi retirado. Crafting, construção, combate pelo robô, agricultura e engenharia permanecem fora da fase.
- O arquivo LICENSE indica MIT, enquanto a propriedade preexistente `mod_license` declara All Rights Reserved. Definir a declaração correta antes da distribuição pública. Não alterei licenças.
- O Gradle informou uso de APIs obsoletas. A compilação atual passou. Revisar antes de migrar para Gradle 9.

## Entrega local

O identificador do mod continua `minecopilot`. Escolhi `0.2.0-alpha.1` para separar a mudança de executor e persistência da base 0.1.0. O JAR e o pacote de distribuição ficam em `releases/v0.2.0-alpha.1/` junto aos hashes SHA-256. Não houve envio ao GitHub, criação de tag ou publicação no CurseForge.
