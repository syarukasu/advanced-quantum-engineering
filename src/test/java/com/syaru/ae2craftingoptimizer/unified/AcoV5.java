package com.syaru.ae2craftingoptimizer.unified;

import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

/** Test-only stand-in for ACO's unified job API holder (version 5), reached by AQE through reflection only. */
public final class AcoV5 {
    public static final int API_VERSION = 5;
    public static final Map<Object, Integer> JOBS = new WeakHashMap<>();
    public static final List<Function<Object, BigInteger>> CAPACITIES = new CopyOnWriteArrayList<>();
    public static final Map<Object, Map<UUID, BigInteger>> RESERVATIONS = new WeakHashMap<>();

    private AcoV5() {
    }

    public static int jobsOn(Object cpu) {
        Integer jobs = JOBS.get(cpu);
        if (jobs != null && jobs < 0) {
            throw new IllegalStateException("broken backend");
        }
        return jobs == null ? 0 : jobs;
    }

    public static Map<UUID, BigInteger> clusterReservations(Object cpu) {
        Map<UUID, BigInteger> reserved = RESERVATIONS.get(cpu);
        return reserved == null ? Map.of() : reserved;
    }

    public static void registerCapacityProvider(Function<Object, BigInteger> provider) {
        CAPACITIES.add(provider);
    }
}
