package com.syaru.advancedquantumengineering.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BidirectionalClusterAccountantTest {
    @Test
    void mergesSubCpusAndAcoJobsOncePerJobId() {
        BidirectionalClusterAccountant accountant = new BidirectionalClusterAccountant();
        BigInteger physical = BigInteger.TEN.pow(500);
        UUID std1 = UUID.randomUUID();
        UUID std2 = UUID.randomUUID();
        UUID big1 = UUID.randomUUID();
        Map<UUID, BigInteger> standard = new LinkedHashMap<>();
        standard.put(std1, BigInteger.valueOf(1_000L));
        standard.put(std2, BigInteger.valueOf(2_000L));
        Map<UUID, BigInteger> aco = new LinkedHashMap<>();
        aco.put(std2, BigInteger.valueOf(2_000L));
        aco.put(big1, BigInteger.TEN.pow(400));

        BidirectionalClusterAccountant.Summary summary = accountant.reconcile(physical, standard, aco);

        BigInteger reserved = BigInteger.TEN.pow(400).add(BigInteger.valueOf(3_000L));
        assertEquals(reserved, summary.reserved());
        assertEquals(physical.subtract(reserved), summary.available());
        assertEquals(2, summary.standardJobCount());
        assertEquals(1, summary.bigJobCount());
        assertFalse(summary.overbooked());
        assertEquals(3, accountant.mergedReservations().size());
        BigInteger merged = BigInteger.ZERO;
        for (BigInteger bytes : accountant.mergedReservations().values()) {
            merged = merged.add(bytes);
        }
        assertEquals(reserved, merged, "the host ledger gets exactly the merged reservations");
    }

    @Test
    void aSharedJobIdKeepsItsLargerReservation() {
        BidirectionalClusterAccountant accountant = new BidirectionalClusterAccountant();
        UUID shared = UUID.randomUUID();
        BidirectionalClusterAccountant.Summary summary = accountant.reconcile(BigInteger.valueOf(100),
                Map.of(shared, BigInteger.valueOf(10)), Map.of(shared, BigInteger.valueOf(40)));

        assertEquals(BigInteger.valueOf(40), summary.reserved());
        assertEquals(1, summary.standardJobCount());
        assertEquals(0, summary.bigJobCount());
    }

    @Test
    void overbookingShowsAndFreeStorageNeverGoesNegative() {
        BidirectionalClusterAccountant accountant = new BidirectionalClusterAccountant();
        BidirectionalClusterAccountant.Summary summary = accountant.reconcile(BigInteger.valueOf(100),
                Map.of(), Map.of(UUID.randomUUID(), BigInteger.valueOf(150)));

        assertTrue(summary.overbooked());
        assertEquals(BigInteger.ZERO, summary.available());
        assertEquals(BigInteger.ZERO, accountant.available());
    }

    @Test
    void endedAcoJobsFreeTheirStorageOnTheNextReconcile() {
        BidirectionalClusterAccountant accountant = new BidirectionalClusterAccountant();
        UUID big = UUID.randomUUID();
        accountant.reconcile(BigInteger.TEN.pow(100), Map.of(), Map.of(big, BigInteger.TEN.pow(99)));
        BidirectionalClusterAccountant.Summary summary = accountant.reconcile(BigInteger.TEN.pow(100), Map.of(),
                Map.of());

        assertEquals(BigInteger.ZERO, summary.reserved());
        assertEquals(BigInteger.TEN.pow(100), summary.available());
        assertEquals(0, summary.bigJobCount());
        assertTrue(accountant.mergedReservations().isEmpty());
    }
}
