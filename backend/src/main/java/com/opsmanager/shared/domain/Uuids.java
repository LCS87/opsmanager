package com.opsmanager.shared.domain;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Geração de identificadores UUID versão 7 (ordenados por tempo), usados pelas entidades. */
public final class Uuids {

    private Uuids() {}

    public static UUID timeOrdered() {
        long timestamp = System.currentTimeMillis() & 0xFFFF_FFFF_FFFFL;
        long randomA = ThreadLocalRandom.current().nextLong() & 0xFFFL;
        long randomB = ThreadLocalRandom.current().nextLong();
        long msb = (timestamp << 16) | 0x7000L | randomA;
        long lsb = (randomB & 0x3FFF_FFFF_FFFF_FFFFL) | 0x8000_0000_0000_0000L;
        return new UUID(msb, lsb);
    }
}
