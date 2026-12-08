package com.syaru.advancedquantumengineering.integration;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.util.function.Function;

/**
 * ACO's unified job API (version 5 and later), reached only by reflection through its service holder.
 * ACO runs an order of any size as one job that takes a whole CPU or quantum computer; AQE shows how
 * many run on a quantum computer and gives ACO the exact free storage of its BigInteger cores. Absent
 * with older ACO releases or without ACO.
 */
public final class AcoUnifiedJobs {
    static final String API = "com.syaru.ae2craftingoptimizer.unified.AcoV5";
    static final int MIN_API_VERSION = 5;
    private static volatile Lookup lookup;

    private AcoUnifiedJobs() {
    }

    private record Lookup(Method jobsOn, Method registerCapacity, int version) {
    }

    /** Whether ACO's unified job API is installed. */
    public static boolean available() {
        return resolve() != null;
    }

    public static int apiVersion() {
        Lookup found = lookup();
        return found.version();
    }

    /** How many ACO unified jobs run on the CPU or quantum computer (0 or 1); 0 if unavailable. */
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

    private static Lookup load() {
        try {
            Class<?> api = Class.forName(API, true, AcoUnifiedJobs.class.getClassLoader());
            int version = api.getField("API_VERSION").getInt(null);
            if (version < MIN_API_VERSION) {
                return new Lookup(null, null, version);
            }
            return new Lookup(api.getMethod("jobsOn", Object.class),
                    api.getMethod("registerCapacityProvider", Function.class), version);
        } catch (ReflectiveOperationException | LinkageError absent) {
            return new Lookup(null, null, 0);
        }
    }
}
