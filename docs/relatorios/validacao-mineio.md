# MineIO · Validação do companheiro e da autonomia

**Decisão para esta versão** — O companheiro já pode ser testado em um mundo separado. Para um mundo de sobrevivência importante, mantenha a mineração automática desativada. A execução de objetivos completos pelo robô depende de mudanças no controle das tarefas e de novas habilidades de jogo.

## O que você consegue fazer agora

Use `/mineio chamar` em uma área livre com piso firme. O robô aparece perto de você. Ande alguns blocos e observe o robô seguir. Use `/mineio esperar`, afaste-se e depois digite `/mineio seguir`. Use `/mineio dispensar` para removê-lo. São comandos de jogador, sem exigência de operador. Ao voltar ao mundo ou sair da área carregada, use `/mineio chamar` novamente se necessário.

O companheiro é temporário, vinculado ao jogador, com navegação própria. A implementação usa `noSave()` e não guarda inventário no robô. Se o dono desaparecer ou morrer, a entidade ativa é descartada. Ao incluir um inventário próprio, será necessário migrar para persistência por mundo e dono antes de permitir que o robô carregue itens.

**Atenção ao testar o chat** — Os comandos acima controlam o novo robô. As ações antigas de `agent_task` seguem usando o personagem do jogador. Por exemplo, pedir à IA para caminhar pode deslocar você, mesmo que o robô esteja esperando. A tecla de emergência do sistema antigo cancela a fila de tarefas. Use `/mineio esperar` para o acompanhamento do robô.

## Como foi verificado

- Base local `5ee515191ff819cc99a83f3104027192252f6bea`, Minecraft 1.21.1, NeoForge 21.1.268 e Java 21. A revisão local inclui alterações posteriores à tag publicada. O núcleo de autonomia, AssistantEngine e as ferramentas de jogo eram iguais aos da tag v0.1.0 na comparação por Git.
- Antes da integração, os 151 arquivos de `src` foram comparados com a cópia da revisão, normalizando fins de linha. A comparação encontrou zero diferenças. A revisão manual aprofundada acompanhou os caminhos de ação, percepção, permissões, sessão e resposta. A comparação de bytes comprova a origem dos arquivos, sem provar que todos os comportamentos funcionam.
- Build isolado sem o cache de resultados do Gradle, com 102 testes em 16 suítes. Build após integração com 104 em 17 suítes, zero falhas, erros ou testes ignorados. A suíte antiga de autonomia usa seis testes com tarefas simuladas para a fila.
- Dois cenários GameTest em servidor local descartável, com piso de pedra de 12 × 12 blocos. Um cenário registrou comportamentos do agente, inclusive resultados incorretos. O outro verificou por asserções os comandos e o movimento da entidade e registrou casos de sessão. O sucesso do executor de testes indica que as sondas rodaram até o fim. Os comportamentos observados estão avaliados individualmente abaixo.
- Um provedor local simulado registrou as mensagens do ciclo da IA, sem consumir API externa. Os testes usaram FakePlayer e um jogador de teste do próprio Minecraft com conexão simulada. O FakePlayer não reproduziu a caminhada por teleporte. Para medir o deslocamento foi usada a segunda implementação. Algumas ações foram exercitadas diretamente por chamadas de tick em sequência, sem esperar ticks de física entre elas.
- A validação não cobriu a imagem desenhada na tela de um cliente gráfico, a experiência de conversar com uma IA real, um modpack específico, longas sessões com portais ou o funcionamento sob carga. A instância de teste usou a memória JSON de contingência após falha ao abrir SQLite. Isso merece um teste separado na instalação empacotada.

## Resultado por capacidade

| Capacidade | Resultado | Evidência e consequência |
| --- | --- | --- |
| Companheiro em terceira pessoa | Confirmado no servidor | Duas chamadas criaram uma única entidade. Parada por 15 ticks, deslocou 0 bloco. Após seguir, ficou a 1,48 bloco do jogador simulado. O jogador permaneceu na posição. A dispensa removeu a entidade. |
| Modelo e textura | Verificados no build | Conferidos 21 cubos, posições e UVs entre o Java e o Blockbench. A textura PNG de 64 × 64 foi extraída sem recompressão. O teste montou a hierarquia, girou a cabeça e conferiu os membros andando e em repouso. A camada emissiva citada no comentário original não veio nos arquivos. |
| Consulta de receita | Confirmada em um caso | O servidor encontrou uma receita para `minecraft:crafting_table`. A consulta não consome ingredientes. |
| Crafting, colocação e construção | Ausentes | Os três pedidos foram recusados na validação da ação. O registro tinha nove ferramentas e só quatro ações físicas. Também faltam ações para abrir baú, transferir itens, operar forno e equipar ferramentas. |
| Caminhada antiga | Parcial | O jogador de teste parou a dois blocos e a tarefa anunciou chegada. Essa tolerância pode servir para aproximação. Para colocar um bloco será preciso conferir alcance, face e linha de visão. |
| Coleta | Falhou | Uma pilha de duas maçãs com coleta bloqueada gerou contagem de seis. As duas ficaram no chão e zero entraram no inventário. |
| Mineração | Falhou com dois blocos | Com mineração habilitada na cópia e picareta de ferro, após 80 chamadas a tarefa continuava em execução com apenas uma de duas pedras quebrada. Em outro ensaio a tarefa removeu o bloco sob o jogador. |
| Lava | Proteção inconsistente | A varredura identificou lava. O método de apoio considerou seguro ficar com os pés e a cabeça no ar sobre uma fonte de lava. A caminhada verifica perigo adicional. Coleta e combate chamam diretamente o movimento. |
| Combate com pouca vida | Recuo ausente | Com quatro pontos de vida, a tarefa informou que recuava e terminou em falha com deslocamento zero. A eficácia contra monstros em combate prolongado segue sem medição. |
| Planejamento com ferramentas | Perde a instrução | A primeira requisição levou SYSTEM e USER. Depois de `player_status`, a segunda levou somente ASSISTANT e TOOL. A pergunta e as regras originais saíram da requisição. |
| Estado final da tarefa | Inconsistente | O retorno de caminhada chegou com a fila ainda ocupada a seis blocos do alvo. Uma caminhada fora do limite gerou mensagem de recusa e estado FINISHED. |
| Isolamento entre jogadores | Falhou | A segunda identidade recebeu a sessão da primeira e conseguiu cancelar a tarefa dela. Relevante ao abrir o mundo em LAN ou usar servidor. |

## Causas por ordem de correção

Os caminhos abaixo partem de `src/main/java/com/minecopilot/`. As referências indicam o código inspecionado.

### 1. Proteger o jogador e medir efeitos reais

- `autonomy/MineTask.java:126–155` consulta de novo o bloco da posição original depois de quebrá-lo. Quando vira ar, a busca pode selecionar ar repetidamente. Guardar o tipo inicial, limitar a busca a alvos válidos e interromper quando acabarem. Recusar apoio do jogador e do robô, líquidos adjacentes perigosos, queda de blocos, falta de ferramenta e alvos fora de alcance. Respeitar tempo de quebra, permissões e drops.
- `autonomy/GatherTask.java:59–68` soma a pilha por proximidade. Confirmar o que o destinatário realmente recebeu, inclusive se parte da pilha coube ou outro jogador pegou. Um item bloqueado não pode contar como coletado.
- `autonomy/PlayerMover.java:53–68` desloca por teleporte e aceita como apoio qualquer bloco diferente de ar. Verificar colisão e suporte reais, fluidos, perigos e percurso até o alvo. `autonomy/CombatTask.java:58–80` sinaliza recuo sem traçar rota. A pausa entre ataques é fixa. Exigir linha de visão, alvo válido e uma saída viável.
- `tools/builtin/AgentTaskTool.java:39–50,86–106` exige somente a ação. Caminhar sem coordenadas passou e os valores ausentes podem virar zero. `tools/ToolArguments.java:85` aceitou 3,9 como 3. Validar campos por ação e rejeitar frações e estouro antes da aprovação.

### 2. Fechar o ciclo entre IA e mundo

- `ai/AssistantEngine.java:97,167` inicia a rodada seguinte com uma lista base vazia. Preservar instruções, pergunta e histórico em todas as rodadas, acrescentando cada chamada e resultado uma vez.
- `tools/builtin/AgentTaskTool.java:115–117` retorna sucesso ao pôr a tarefa na fila. `assistant/AssistantService.java:408–415` encerra a sessão quando a fila esvazia. Criar um resultado assíncrono por tarefa com estado, motivo, quantidade e evidência do mundo. Entregar ao chat e à IA sem bloquear o tick. Só liberar etapas dependentes depois de verificar a anterior.
- `assistant/AssistantService.java:91–96,425–469` compartilha controlador e sessão. Separar por jogador e validar dono, dimensão e ciclo de vida. Cancelar na saída, morte e troca de mundo. A parada de um jogador deve alcançar somente as solicitações e tarefas desse jogador.
- `autonomy/AutonomyController.java` permite continuar a fila após uma falha. Para um plano com dependências, interromper ou recalcular as etapas que precisavam do resultado ausente. Preservar a possibilidade de tarefas independentes.
- `config/GeneralConfig.java` expõe opções de confirmação e dados próximos. Na revisão inspecionada, a confirmação efetiva usa o nível da ferramenta. A opção de compartilhar entidades próximas não é verificada em todas as ferramentas de leitura. Revisar as garantias exibidas ao jogador.

### 3. Dar capacidade física ao companheiro

Manter explícito quem executa cada tarefa. O robô deve ter posição, inventário, ferramenta equipada, alcance e permissões próprios. Usar a navegação do robô para buscar recursos e voltar ao dono. O sistema antigo de pilotar o personagem precisa de uma seleção explícita antes de iniciar esse tipo de controle.

Para crafting, encontrar receitas pelo servidor, escolher uma alternativa disponível para cada ingrediente, reservar quantidades sem usar o mesmo item duas vezes, respeitar a grade e a bancada, tratar recipientes devolvidos e conferir a saída. `game/GameLookup.java:105–136` resume ingredientes sem as células vazias e limita as alternativas exibidas. A execução precisará consultar a receita original.

Para construção, começar com uma colocação. Conferir dimensão, alcance, suporte, orientação, colisão com entidades, permissão e custo. Verificar o estado final e a variação de inventário. Uma estrutura poderá usar uma lista de colocações com dependências, pausa e retomada. Máquinas e receitas especiais de mods exigem validação por integração.

### 4. Transformar histórico em companhia

O histórico de conversa por jogador já existe. A execução examinada não retoma um objetivo salvo depois de reiniciar o mundo. Para acompanhar o jogador, registrar por mundo a meta aceita, etapas concluídas, materiais pendentes e preferências que ele autorizou guardar. Ao retomar, verificar o mundo outra vez e permitir que o jogador pause ou esqueça a meta.

## Prova de autonomia que eu exigiria antes de liberar

**Pedido** — “Pegue um tronco, faça uma bancada e coloque aqui ao meu lado enquanto eu continuo jogando.”

1. Identificar um tronco autorizado, um destino livre e o dono. O jogador continua com o controle do próprio personagem.
2. Caminhar até o recurso, verificar a ferramenta e quebrar apenas o alvo aprovado. Se a coleta falhar, informar o que faltou.
3. Comprovar no inventário do robô a entrada de um tronco. Consultar as receitas carregadas, produzir tábuas e uma bancada consumindo os materiais reais.
4. Voltar, confirmar a permissão para o local e posicionar a bancada. Conferir o bloco no mundo e a saída do item do inventário.
5. Informar o que foi feito e onde. Repetir com inventário cheio, obstáculo novo, receita alterada, local ocupado, permissão negada, parada de emergência e reconexão. Nenhuma repetição pode duplicar item ou gastar material duas vezes.

## Arquivos e reprodução local

- Modelo em `client/MinoAIModel.java`, renderizador em `client/MineIORenderer.java`, entidade em `companion/MineIOCompanion.java` e textura em `assets/minecopilot/textures/entity/mino_ai.png` dentro do JAR.
- Build local com `gradlew.bat build`. JAR de teste em `build/libs/minecopilot-0.1.0.jar`. A versão interna foi mantida. O arquivo local inclui o companheiro e difere do Alpha enviado antes ao CurseForge.
- SHA-256 do JAR verificado nesta execução — `313e81c4d697b00a1b9dd96f2209c8e39f7908ed9d4217b13b052b66501a426d`.
- Cópia de teste local em `.build-temp/validation-5ee5151`. Nela, `gradlew.bat runGameTestServer` executa as sondas. O código fica em `src/main/java/com/minecopilot/AuditGameTest.java` dentro da cópia. Procure `AUDIT` em `run/logs/latest.log`. Os testes descartáveis, o mundo e a opção de mineração habilitada ficaram fora do JAR distribuível.
