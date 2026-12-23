# Decisoes tecnicas

Registro das escolhas de arquitetura e por que foram feitas.

## D-001: ModDevGradle em vez do NeoGradle legado
O ModDevGradle e o sistema de build atual recomendado pelo NeoForge para 1.21.x.
Ele integra o NFRT, suporta configuration cache e fornece `runClient`/`runServer`/
`runGameTestServer` sem configuracao extra.

## D-002: Gradle 8.14.2
Versao usada pelo MDK oficial da linha 1.21 (branch `archive/1.21-mdg`), garantindo
compatibilidade com o plugin `net.neoforged.moddev` 2.0.151.

## D-003: Java 21 fixado por toolchain
O PATH da maquina aponta para Java 8/17. O toolchain fixa Java 21 explicitamente,
e o wrapper roda com `JAVA_HOME` apontando para o JDK 21 instalado.

## D-004: Provedores como interface, nao hierarquia unica
`AiProvider` e a unica dependencia do orquestrador. OpenAI-compatible cobre endpoints
locais; Cosmos Pro fala a Messages API e herda de `AnthropicProvider`; Gemini tem formato
proprio e implementacao isolada.
Isso evita um "if (provider == ...)" central.

## D-005: SQLite com fallback JSON
SQLite via JDBC e o formato pedido (e preparado para vetores), mas o driver nativo pode
nao carregar em ambientes restritos. O fallback JSON mantem o mod funcional e a troca e
transparente para o resto do codigo (ambos implementam `MemoryStore`).

## D-006: Sem criptografia "de fachada" para chaves
Uma chave embutida no mod seria seguranca teatral. A protecao real e: arquivo fora do
jar, permissoes restritas do sistema de arquivos, mascaramento em UI/logs e redacao
de erros.

## D-007: Ferramentas sempre na thread do servidor
Cada ferramenta recebe `ToolContext` com `ServerPlayer` e roda via `server.execute`.
Resultados voltam ao modelo como texto JSON estruturado (`ok/erro/negado/cancelado`).

## D-008: Cancelamento cooperativo
`AgentSession` compartilha uma `AtomicBoolean` com as ferramentas; o botao de emergencia
a marca e cada etapa longa verifica antes de prosseguir. Nao ha `Thread.stop()`.

## D-009: Indexacao profunda sem executar codigo de mods
Metadados via `ModList`, registries vivos via `BuiltInRegistries`, receitas via
`RecipeManager` e arquivos declarativos via `ZipFile`. Nada de carregar classes ou
classes de mods de terceiros.

## D-010: Adaptadores por prioridade
O `GenericModAdapter` sempre casa (prioridade minima), entao nenhum mod fica sem
conhecimento basico. Adaptadores especificos declaram prioridade maior e se sobrepoem
sem acoplamento.
