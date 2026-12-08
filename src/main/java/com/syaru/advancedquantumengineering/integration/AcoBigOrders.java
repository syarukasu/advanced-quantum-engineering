package com.syaru.advancedquantumengineering.integration;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * ACO 2's big orders (API version 4 and later), reached only by reflection. ACO 2 runs orders of any
 * size on a quantum computer itself, as a series of ordinary jobs that each fit a long; AQE only shows
 * how many there are. Absent with ACO 1.x or without ACO.
 */
public final class AcoBigOrders {
    static final String API = "com.syaru.ae2craftingoptimizer.big.BigOrders";
    static final int MIN_API_VERSION = 4;
    private static volatile Lookup lookup;

    private AcoBigOrders() {
    }

    private record Lookup(Method count, Method windows, int version) {
    }

    /** Whether ACO 2's big order API is installed. */
    public static boolean available() {
        return resolve() != null;
    }

    public static int apiVersion() {
        Lookup found = resolve();
        return found == null ? 0 : found.version();
    }

    /** How many big orders the quantum computer carries (staged ones included); 0 if unavailable. */
    public static int count(Object cluster) {
        Lookup found = resolve();
        return found == null ? 0 : call(found.count(), cluster);
    }

    /** How many of the quantum computer's jobs are big order windows; 0 if unavailable. */
    public static int windows(Object cluster) {
        Lookup found = resolve();
        return found == null ? 0 : call(found.windows(), cluster);
    }

    private static Lookup resolve() {
        Lookup found = lookup;
        if (found == null) {
            found = load();
            lookup = found;
        }
        return found.count() == null ? null : found;
    }

    private static Lookup load() {
        try {
            Class<?> api = Class.forName(API, true, AcoBigOrders.class.getClassLoader());
            int version = api.getField("API_VERSION").getInt(null);
            if (version < MIN_API_VERSION) {
                return new Lookup(null, null, version);
            }
            return new Lookup(api.getMethod("count", Object.class), api.getMethod("windows", Object.class), version);
        } catch (ReflectiveOperationException | LinkageError absent) {
            return new Lookup(null, null, 0);
        }
    }

    private static int call(Method method, Object cluster) {
        try {
            return Math.max(0, (int) method.invoke(null, cluster));
        } catch (InvocationTargetException | IllegalAccessException | RuntimeException failure) {
            return 0;
        }
    }
}
