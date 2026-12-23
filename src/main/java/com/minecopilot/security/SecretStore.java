package com.minecopilot.security;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Armazenamento local de credenciais de API.
 *
 * <p>Regras de seguranca aplicadas aqui:</p>
 * <ul>
 *   <li>As chaves ficam fora do codigo-fonte e fora do JAR distribuivel, em um
 *       arquivo JSON no diretorio de configuracao do jogo.</li>
 *   <li>O arquivo recebe permissoes restritas (somente o usuario dono).</li>
 *   <li>Nenhuma chave e escrita em log: {@link #describe()} devolve apenas
 *       valores mascarados.</li>
 *   <li>O arquivo nunca e empacotado nas releases (ver .gitignore e scripts).</li>
 * </ul>
 *
 * <p>Nao ha criptografia de segredo real: qualquer esquema com chave embutida no
 * mod seria obscuridade, nao seguranca. A protecao real vem das permissoes do
 * sistema de arquivos e de manter o arquivo fora de compartilhamento.</p>
 */
public final class SecretStore {
    private static final String FILE_NAME = "minecopilot-secrets.json";

    private final Path file;
    private final Map<String, String> secrets = new ConcurrentHashMap<>();

    public SecretStore(Path configDir) {
        this.file = configDir.resolve(FILE_NAME);
    }

    public Path file() {
        return file;
    }

    public synchronized void load() {
        secrets.clear();
        if (!Files.exists(file)) return;
        try {
            String text = Files.readString(file);
            Map<?, ?> raw = com.minecopilot.util.Json.COMPACT.fromJson(text, Map.class);
            if (raw != null) {
                raw.forEach((k, v) -> {
                    if (k != null && v != null) secrets.put(k.toString(), v.toString());
                });
            }
        } catch (IOException | RuntimeException e) {
            // Arquivo corrompido: comeca vazio, mas nunca derruba o jogo.
        }
        restrictPermissions();
    }

    public synchronized void save() {
        try {
            Files.createDirectories(file.getParent());
            String json = com.minecopilot.util.Json.PRETTY.toJson(secrets);
            Files.writeString(file, json);
            restrictPermissions();
        } catch (IOException e) {
            throw new IllegalStateException("Nao foi possivel salvar as credenciais locais", e);
        }
    }

    public String get(String providerId) {
        return secrets.getOrDefault(key(providerId), "");
    }

    public synchronized void put(String providerId, String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            secrets.remove(key(providerId));
        } else {
            secrets.put(key(providerId), apiKey.trim());
        }
        save();
    }

    public synchronized void remove(String providerId) {
        secrets.remove(key(providerId));
        save();
    }

    public boolean has(String providerId) {
        return !get(providerId).isBlank();
    }

    /** Resumo seguro para log: provedor -> chave mascarada. */
    public Map<String, String> describe() {
        Map<String, String> out = new java.util.LinkedHashMap<>();
        secrets.forEach((k, v) -> out.put(k, com.minecopilot.util.Hashes.maskSecret(v)));
        return out;
    }

    private static String key(String providerId) {
        return "provider." + (providerId == null ? "" : providerId.toLowerCase(Locale.ROOT));
    }

    private void restrictPermissions() {
        try {
            if (!Files.exists(file)) return;
            if (Files.getFileStore(file.getParent()).supportsFileAttributeView("posix")) {
                Set<PosixFilePermission> perms = EnumSet.of(
                        PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE);
                Files.setPosixFilePermissions(file, perms);
            } else if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
                try {
                    restrictWindowsAcl();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        } catch (IOException | RuntimeException ignored) {
            // FS sem suporte: ACL herdadas do perfil do usuario aplicam.
        }
    }

    /**
     * Remove heranca e concede acesso apenas ao usuario atual no Windows.
     *
     * <p>Sem isso o arquivo de chaves herdaria permissoes da pasta pai e poderia
     * ser lido por outros usuarios da mesma maquina.</p>
     */
    private void restrictWindowsAcl() throws IOException, InterruptedException {
        String user = System.getProperty("user.name", "");
        if (user.isBlank()) return;
        String path = file.toAbsolutePath().toString();
        boolean removed = runIcacls(new String[]{path, "/inheritance:r"});
        boolean granted = runIcacls(new String[]{path, "/grant:r", user + ":F"});
        if (!removed || !granted) {
            com.minecopilot.MineCopilot.LOGGER.warn(
                    "Nao foi possivel restringir as permissoes de {}; proteja o arquivo manualmente", file);
        }
    }

    private static boolean runIcacls(String[] arguments) throws IOException, InterruptedException {
        String[] command = new String[arguments.length + 1];
        command[0] = "icacls";
        System.arraycopy(arguments, 0, command, 1, arguments.length);
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        process.getInputStream().readAllBytes();
        return process.waitFor(5, java.util.concurrent.TimeUnit.SECONDS) && process.exitValue() == 0;
    }
}
