package br.sistema.security.crypto;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BcryptPasswordHasherTest {

    private final BcryptPasswordHasher hasher = new BcryptPasswordHasher(4);

    @Test
    void hashProducesBcryptFormat() {
        String hash = hasher.hash("secret".toCharArray());
        assertTrue(hash.startsWith("$2"));
    }

    @Test
    void matchesAcceptsCorrectPassword() {
        char[] password = "secret".toCharArray();
        String hash = hasher.hash(password);
        assertTrue(hasher.matches(password, hash));
    }

    @Test
    void matchesRejectsWrongPassword() {
        String hash = hasher.hash("secret".toCharArray());
        assertFalse(hasher.matches("wrong".toCharArray(), hash));
    }

    @Test
    void samePlaintextYieldsDifferentHashes() {
        char[] password = "secret".toCharArray();
        assertNotEquals(hasher.hash(password), hasher.hash(password));
    }

    @Test
    void blankPasswordThrows() {
        assertThrows(IllegalArgumentException.class, () -> hasher.hash(new char[0]));
        assertThrows(IllegalArgumentException.class, () -> hasher.hash("   ".toCharArray()));
    }
}
