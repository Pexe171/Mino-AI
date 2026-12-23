package com.minecopilot.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Cofre de chaves: persistencia, mascaramento e ausencia de segredos em logs. */
class SecretStoreTest {

    @Test
    void savesAndReloadsKeys(@TempDir Path dir) {
        SecretStore store = new SecretStore(dir);
        store.load();
        store.put("openai", "sk-1234567890abcdef");

        SecretStore reloaded = new SecretStore(dir);
        reloaded.load();
        assertEquals("sk-1234567890abcdef", reloaded.get("openai"));
        assertTrue(reloaded.has("openai"));
    }

    @Test
    void describeNeverShowsFullKey(@TempDir Path dir) {
        SecretStore store = new SecretStore(dir);
        store.load();
        store.put("gemini", "AIzaSySuperSecretValue");

        String describe = store.describe().toString();
        assertFalse(describe.contains("AIzaSySuperSecretValue"));
        assertTrue(describe.contains("gemini"));
    }

    @Test
    void removesBlankKeys(@TempDir Path dir) {
        SecretStore store = new SecretStore(dir);
        store.load();
        store.put("openai", "sk-abc");
        store.put("openai", "  ");
        assertFalse(store.has("openai"));
    }

    @Test
    void corruptFileStartsEmptyWithoutThrowing(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("minecopilot-secrets.json"), "{ quebrado");
        SecretStore store = new SecretStore(dir);
        store.load();
        assertFalse(store.has("openai"));
    }

    @Test
    void keyFileIsNotWorldReadableOnPosix(@TempDir Path dir) throws Exception {
        SecretStore store = new SecretStore(dir);
        store.load();
        store.put("openai", "sk-abc");
        Path file = dir.resolve("minecopilot-secrets.json");
        if (Files.getFileStore(dir).supportsFileAttributeView("posix")) {
            var perms = Files.getPosixFilePermissions(file);
            assertEquals(2, perms.size());
        } else {
            // Windows: o icacls remove heranca; o conteudo continua legivel pelo dono.
            assertTrue(Files.readString(file).contains("sk-abc"));
        }
    }
}
