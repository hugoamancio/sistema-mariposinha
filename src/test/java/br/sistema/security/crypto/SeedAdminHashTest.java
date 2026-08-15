package br.sistema.security.crypto;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies the Flyway V2 seed hash matches the documented dev password.
 */
class SeedAdminHashTest {

    private static final String SEED_HASH =
            "$2a$12$8l/gyQR3dl4c7TIk4bhj9.AWKQCa0tf06WRvdLSRYof9XJ0Shg/9K";

    @Test
    void seedHashMatchesDocumentedDevPassword() {
        BcryptPasswordHasher hasher = new BcryptPasswordHasher(12);
        assertTrue(hasher.matches("Admin@123".toCharArray(), SEED_HASH));
    }
}
