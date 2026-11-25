package mx.com.bienestarpos.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PasswordHasherTest {
    @Test void verifiesHashAndRejectsWrongPassword() {
        char[] password = "clave-segura".toCharArray();
        String encoded = PasswordHasher.hash(password);
        assertTrue(PasswordHasher.verify(password, encoded));
        assertFalse(PasswordHasher.verify("otra-clave".toCharArray(), encoded));
    }
}
