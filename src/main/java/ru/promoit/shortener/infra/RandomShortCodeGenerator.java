package ru.promoit.shortener.infra;

import java.security.SecureRandom;
import java.util.Objects;
import java.util.random.RandomGenerator;
import ru.promoit.shortener.core.port.ShortCodeGenerator;

public final class RandomShortCodeGenerator implements ShortCodeGenerator {

    static final String ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";

    private final RandomGenerator random;

    public RandomShortCodeGenerator() {
        this(new SecureRandom());
    }

    public RandomShortCodeGenerator(RandomGenerator random) {
        this.random = Objects.requireNonNull(random, "random");
    }

    @Override
    public String generate(int length) {
        if (length <= 0) {
            throw new IllegalArgumentException("length must be positive");
        }
        StringBuilder builder = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            builder.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return builder.toString();
    }
}
