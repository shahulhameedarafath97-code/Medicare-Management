package com.mednexus.healthcare.common;

import java.security.SecureRandom;
import java.util.concurrent.atomic.AtomicLong;

public final class CodeGenerator {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final AtomicLong SEQ = new AtomicLong(System.currentTimeMillis() % 100000);

    private CodeGenerator() {
    }

    public static String nextCode(String prefix) {
        long seqPart = SEQ.incrementAndGet() % 1000000;
        int randPart = 100 + RANDOM.nextInt(900);
        return "%s-%06d%d".formatted(prefix, seqPart, randPart);
    }
}
