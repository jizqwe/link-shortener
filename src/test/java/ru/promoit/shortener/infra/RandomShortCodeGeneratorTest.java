package ru.promoit.shortener.infra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RandomShortCodeGeneratorTest {

    private final RandomShortCodeGenerator generator = new RandomShortCodeGenerator();

    @Test
    void generatesCodeOfRequestedLengthFromBase62() {
        String code = generator.generate(8);
        assertEquals(8, code.length());
        assertTrue(code.chars().allMatch(c -> RandomShortCodeGenerator.ALPHABET.indexOf(c) >= 0));
    }

    @Test
    void generatesMostlyDistinctCodes() {
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 10_000; i++) {
            codes.add(generator.generate(6));
        }
        assertTrue(codes.size() > 9_990);
    }

    @Test
    void rejectsNonPositiveLength() {
        assertThrows(IllegalArgumentException.class, () -> generator.generate(0));
    }
}
