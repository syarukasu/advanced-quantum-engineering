package com.syaru.advancedquantumengineering.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.syaru.ae2craftingoptimizer.unified.AcoV5;
import java.math.BigInteger;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

/** Issue #262: ordinary jobs must not show as 0 next to an ACO unified job (API v5). */
class AQEDisplayJobCountsTest {
    @Test
    void twoStandardJobsAndOneAcoUnifiedJobStayVisible() {
        BigInteger capacity = BigInteger.TEN.pow(40);
        LocalBigCraftingHost host = new LocalBigCraftingHost(capacity, new CompoundTag());
        host.reconcile(capacity, Map.of(
                UUID.randomUUID(), BigInteger.valueOf(1_000),
                UUID.randomUUID(), BigInteger.valueOf(2_000)));
        AQEHostSnapshot snapshot = host.snapshot(1L);
        Object cluster = new Object();
        AcoV5.JOBS.put(cluster, 1);

        assertEquals(2L, host.standardJobCount());
        assertEquals(2L, snapshot.standardJobCount(), "the snapshot carries the reconciled count, not 0");
        assertEquals(2L, AQEDisplayJobCounts.standard(snapshot, 2, true, 0L), "API v5: the busy sub-CPUs");
        assertEquals(2L, AQEDisplayJobCounts.standard(snapshot, 2, false, 0L), "without v5: the host's count");
        assertEquals(1L, AQEDisplayJobCounts.big(snapshot, 0L, AcoUnifiedJobs.jobsOn(cluster)),
                "the ACO unified job is the one big job");
    }

    @Test
    void ownExactJobsCountAsBigNotStandard() {
        BigInteger capacity = BigInteger.TEN.pow(40);
        LocalBigCraftingHost host = new LocalBigCraftingHost(capacity, new CompoundTag());
        host.reconcile(capacity, Map.of(
                UUID.randomUUID(), BigInteger.ONE,
                UUID.randomUUID(), BigInteger.TEN.pow(30)));
        AQEHostSnapshot snapshot = host.snapshot(2L);

        assertEquals(1L, AQEDisplayJobCounts.standard(snapshot, 2, true, 1L));
        assertEquals(1L, AQEDisplayJobCounts.big(snapshot, 1L, 0L));
        assertEquals(3L, AQEDisplayJobCounts.standard(null, 3, false, 0L), "no snapshot: the sub-CPUs");
    }
}
