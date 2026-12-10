package com.syaru.advancedquantumengineering.integration;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * ACO's unified job API (version 5 and later), reached only by reflection through its service holder.
 * ACO runs an order of any size as one job; a quantum computer runs any number of them beside its
 * sub-CPUs. AQE shows how many run on a quantum computer, merges their exact reservations into its
 * capacity ledger, and gives ACO the exact free storage of its BigInteger cores. Absent
 * with older ACO releases or without ACO.
 */
public final class AcoUnifiedJobs {
    static final String API = "com.syaru.ae2craftingoptimizer.unified.AcoV5";
    static final int MIN_API_VERSION = 5;
    private static volatile Lookup lookup;

    private AcoUnifiedJobs() {
    }

    private record Lookup(Method jobsOn, Method registerCapacity, Method reservations, int version) {
    }

    /** Whether ACO's unified job API is installed. */
    public static boolean available() {
        return resolve() != null;
    }

    public static int apiVersion() {
        Lookup found = lookup();
        return found.version();
    }

    /**
     * The exact bytes each ACO unified job on the quantum computer reserves, by job id; empty if
     * unavailable (also with an ACO without multi-job quantum computers, whose single job is counted by
     * {@link #jobsOn} and kept out of the free storage by ACO itself).
     */
    public static Map<UUID, BigInteger> clusterReservations(Object cluster) {
        Lookup found = resolve();
        if (found == null || found.reservations() == null) {
            return Map.of();
        }
        try {
            return copy(found.reservations().invoke(null, cluster));
        } catch (InvocationTargetException | IllegalAccessException | RuntimeException failure) {
            return Map.of();
        }
    }

    private static Map<UUID, BigInteger> copy(Object reserved) {
        if (!(reserved instanceof Map<?, ?> map) || map.isEmpty()) {
            return Map.of();
        }
        Map<UUID, BigInteger> copy = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (entry.getKey() instanceof UUID id && entry.getValue() instanceof BigInteger bytes) {
                copy.put(id, bytes);
            }
        }
        return copy;
    }

    /** How many ACO unified jobs run on the CPU or quantum computer; 0 if unavailable. */
    public static int jobsOn(Object cluster) {
        Lookup found = resolve();
        if (found == null) {
            return 0;
        }
        try {
            return Math.max(0, (int) found.jobsOn().invoke(null, cluster));
        } catch (InvocationTargetException | IllegalAccessException | RuntimeException failure) {
            return 0;
        }
    }

    /**
     * Gives ACO the exact free crafting storage of the CPUs {@code provider} knows (null for others).
     * Returns whether ACO took it.
     */
    public static boolean registerCapacityProvider(Function<Object, BigInteger> provider) {
        Lookup found = resolve();
        if (found == null) {
            return false;
        }
        try {
            found.registerCapacity().invoke(null, provider);
            return true;
        } catch (InvocationTargetException | IllegalAccessException | RuntimeException failure) {
            return false;
        }
    }

    private static Lookup resolve() {
        Lookup found = lookup();
        return found.jobsOn() == null ? null : found;
    }

    private static Lookup lookup() {
        Lookup found = lookup;
        if (found == null) {
            found = load();
            lookup = found;
        }
        return found;
    }

    /** {@code name(Object)} of the API holder, or null with an ACO release that has none. */
    private static Method optional(Class<?> api, String name) {
        try {
            return api.getMethod(name, Object.class);
        } catch (NoSuchMethodException absent) {
            return null;
        }
    }

    private static Lookup load() {
        try {
            Class<?> api = Class.forName(API, true, AcoUnifiedJobs.class.getClassLoader());
            int version = api.getField("API_VERSION").getInt(null);
            if (version < MIN_API_VERSION) {
                return new Lookup(null, null, null, version);
            }
            return new Lookup(api.getMethod("jobsOn", Object.class),
                    api.getMethod("registerCapacityProvider", Function.class), optional(api, "clusterReservations"),
                    version);
        } catch (ReflectiveOperationException | LinkageError absent) {
            return new Lookup(null, null, null, 0);
        }
    }
}
