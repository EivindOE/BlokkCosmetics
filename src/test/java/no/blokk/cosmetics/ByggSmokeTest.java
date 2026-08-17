package no.blokk.cosmetics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ByggSmokeTest {

    @Test
    void testoppsettetKjoerer() {
        assertEquals(25, Runtime.version().feature(),
                "Testene skal kjøre på JDK 25 via toolchain");
    }
}
