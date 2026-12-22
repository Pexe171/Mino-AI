package com.minecopilot.knowledge.adapters;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Optional;

/**
 * Acesso somente-leitura aos arquivos de um mod.
 *
 * <p>Nunca expoe execucao de codigo: apenas le bytes de recursos declarados
 * (JSON, TOML, lang, markdown). Implementacoes devem limitar tamanho e caminho.</p>
 */
public interface ModDataSource {
    ModDataSource EMPTY = new ModDataSource() {
        @Override
        public Optional<InputStream> open(String path) {
            return Optional.empty();
        }

        @Override
        public List<String> list(String directory, String extension) {
            return List.of();
        }
    };

    Optional<InputStream> open(String path) throws IOException;

    default void close() throws IOException {
        // nada por padrao
    }

    List<String> list(String directory, String extension);

    /** Tamanho maximo permitido por arquivo lido. */
    default long maxBytes() {
        return 2 * 1024 * 1024;
    }
}
