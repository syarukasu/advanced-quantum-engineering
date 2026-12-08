package com.syaru.ae2craftingoptimizer.big;

import java.util.Map;
import java.util.WeakHashMap;

/** Test-only stand-in for ACO 2's big order API (version 4), reached by AQE through reflection only. */
public final class BigOrders {
    public static final int API_VERSION = 4;
    public static final Map<Object, int[]> ORDERS = new WeakHashMap<>();

    private BigOrders() {
    }

    public static int count(Object cpu) {
        int[] state = ORDERS.get(cpu);
        return state == null ? 0 : state[0];
    }

    public static int windows(Object cpu) {
        int[] state = ORDERS.get(cpu);
        if (state != null && state[1] < 0) {
            throw new IllegalStateException("broken backend");
        }
        return state == null ? 0 : state[1];
    }
}
