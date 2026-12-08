package com.syaru.advancedquantumengineering.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.syaru.ae2craftingoptimizer.big.BigOrders;
import org.junit.jupiter.api.Test;

class AcoBigOrdersTest {
    @Test
    void readsAco2BigOrdersOnlyThroughReflection() {
        Object cluster = new Object();
        Object other = new Object();
        BigOrders.ORDERS.put(cluster, new int[] {3, 1});

        assertTrue(AcoBigOrders.available());
        assertEquals(4, AcoBigOrders.apiVersion());
        assertEquals(3, AcoBigOrders.count(cluster));
        assertEquals(1, AcoBigOrders.windows(cluster));
        assertEquals(0, AcoBigOrders.count(other));
    }

    @Test
    void aFailingBackendCountsAsNoOrders() {
        Object cluster = new Object();
        BigOrders.ORDERS.put(cluster, new int[] {2, -1});

        assertEquals(0, AcoBigOrders.windows(cluster));
    }

    @Test
    void aco2HasNoExactPhysicalExecution() {
        assertTrue(!AqePhysicalExecution.available());
    }
}
