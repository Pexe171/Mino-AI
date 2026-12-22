# Documentacao para desenvolvedores

Este documento descreve a arquitetura do MineCopilot AI e como estender cada subsistema.

## Visao geral

```
src/main/java/com/minecopilot/
├── MineCopilot.java          entrada do mod (@Mod), registra configs e rede
├── ServerLifecycle.java      ciclo de vida no servidor logico (memoria, indexacao)
├── ai/                       orquestrador, contexto, prompts, estimativa de tokens
│   ├── cache/                cache LRU de respostas + chaves
│   └── usage/                contagem de tokens, precos, rate limit
├── assistant/                AssistantService (estado central por servidor)
├── config/                   configs TOML (geral, IA, voz)
├── game/                     leitura do estado do jogador, receitas, itens
├── knowledge/                indexacao do modpack
│   ├── adapters/             ModAdapter, ModDataSource, GenericModAdapter
│   └── neoforge/             descoberta de mods, receitas, jars, indexador
├── memory/                   MemoryStore (SQLite + fallback JSON), indice vetorial
├── navigation/               pathfinding seguro e marcadores
├── net/                      pacotes cliente<->servidor
├── provider/                 interface AiProvider + implementacoes
│   ├── anthropic/            Messages API
│   ├── cosmos/               Cosmos Pro (compativel com OpenAI)
│   ├── gemini/               generateContent
│   ├── http/                 transporte HTTP compartilhado
│   └── openai/               chat completions + registro de executores
├── security/                 cofre de segredos, permissoes, redacao de logs
├── tools/                    contrato de ferramenta, executor, validacao
│   └── builtin/              ferramentas do jogo
├── client/                   somente cliente: tela, teclas, voz
└── util/                     JSON, hashes, datas
```

## Regras de arquitetura

1. **Nunca bloquear o tick.** Chamadas de IA e indexacao usam executores de fundo
   (`ProviderExecutors.io()` e o executor de indexacao). Trabalho de mundo volta a
   thread do servidor via `server.execute(...)`; UI via `context.enqueueWork`.
2. **Client vs. server.** Classes que tocam `net.minecraft.client` ficam em
   `client/` ou sao carregadas apenas quando `FMLEnvironment.dist.isClient()`.
   O servidor dedicado nunca as carrega (ver `CopilotNetwork` e `ClientBootstrap`).
3. **Sem provedor fixo.** Todo acesso a IA passa por `AiProvider`. Nomes de modelo e
   endpoint vem da config.
4. **Sem codigo arbitrario de mods.** O indexador le apenas arquivos declarativos
   via `ZipFile` (JSON/TOML/lang/md/txt), com caminho normalizado e tamanho limitado.
5. **Segredos nunca em log.** Use `Redaction.redact(...)` e `Hashes.maskSecret(...)`.

## Adicionando um provedor de IA

```java
public final class MeuProvedor implements AiProvider {
    public String id() { return "meuprovedor"; }
    public String displayName() { return "Meu Provedor"; }
    public CompletableFuture<ChatResponse> chat(ChatRequest request) { /* ... */ }
    public CompletableFuture<ProviderHealth> checkHealth() { /* ... */ }
}
```

Registre em `ProviderRegistry` e adicione os campos em `AiConfig` (`[providers.meuprovedor]`).
Se a API for compativel com OpenAI, basta estender `OpenAiCompatibleProvider`.

## Adicionando uma ferramenta

```java
public final class MinhaFerramenta implements CopilotTool {
    public String name() { return "minha_ferramenta"; }
    public String description() { return "O que ela faz, em portugues"; }
    public String parametersSchema() {
        return "{\"type\":\"object\",\"properties\":{\"x\":{\"type\":\"integer\"}},\"required\":[\"x\"]}";
    }
    public PermissionLevel permission() { return PermissionLevel.READ; }
    public ToolResult execute(ToolContext ctx, Map<String, Object> args) {
        return ToolResult.ok("resultado", "{\"x\":123}");
    }
}
```

Registre em `AssistantService#registerTools`. O executor valida o schema,
checa permissao, evita repeticoes e trata erros automaticamente.

## Adicionando um adaptador de mod

```java
public final class MeuModAdapter implements ModAdapter {
    public String id() { return "meumod"; }
    public int priority() { return 50; }           // maior vence
    public boolean matches(ModInfo mod) { return mod.modId().equals("meumod"); }
    public List<KnowledgeEntry> index(ModInfo mod, ModDataSource source) { /* ler dados */ }
}
```

Registre a lista em `ModDiscovery#defaultAdapters` ou em `ServerLifecycle`.

## Memoria

`MemoryStore` tem duas implementacoes: `SqliteMemoryStore` (preferida) e
`JsonMemoryStore` (fallback quando o driver nativo nao carrega).
`VectorIndex`/`CosineVectorIndex` permitem trocar a busca semantica por um banco
vetorial real no futuro, sem mudar os chamadores.

## Testes

```bash
./gradlew test              # testes unitarios (JUnit 5)
./gradlew runGameTestServer # game tests do NeoForge
```

Nunca declare algo "testado no jogo" se apenas compilou: registre o que foi
automatizado e o que precisa de teste manual em `docs/relatorios/`.

## Requisitos de ambiente

- JDK 21 (toolchain fixada no `build.gradle`)
- Gradle 8.14.2 (wrapper incluido)
- NeoForge 21.1.268 / Minecraft 1.21.1
