package com.syaru.advancedquantumengineering.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.syaru.ae2craftingoptimizer.unified.AcoV5;
import java.math.BigInteger;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class AcoUnifiedJobsTest {
    @Test
    void readsAcoUnifiedJobsOnlyThroughReflection() {
        Object cluster = new Object();
        Object other = new Object();
        AcoV5.JOBS.put(cluster, 1);

        assertTrue(AcoUnifiedJobs.available());
        assertEquals(5, AcoUnifiedJobs.apiVersion());
        assertEquals(1, AcoUnifiedJobs.jobsOn(cluster));
        assertEquals(0, AcoUnifiedJobs.jobsOn(other));
    }

    @Test
    void aFailingBackendCountsAsNoJobs() {
        Object cluster = new Object();
        AcoV5.JOBS.put(cluster, -1);

        assertEquals(0, AcoUnifiedJobs.jobsOn(cluster));
    }

    @Test
    void registersTheExactCapacityProviderWithAco() {
        BigInteger huge = BigInteger.TEN.pow(1000);
        Function<Object, BigInteger> provider = cpu -> cpu instanceof String ? huge : null;

        assertTrue(AcoUnifiedJobs.registerCapacityProvider(provider));
        assertTrue(AcoV5.CAPACITIES.contains(provider));
        assertEquals(huge, AcoV5.CAPACITIES.get(AcoV5.CAPACITIES.indexOf(provider)).apply("qc"));
    }

    @Test
    void readsAcoReservationsThroughReflection() {
        Object cluster = new Object();
        UUID job = UUID.randomUUID();
        AcoV5.RESERVATIONS.put(cluster, Map.of(job, BigInteger.TEN.pow(600)));

        assertEquals(Map.of(job, BigInteger.TEN.pow(600)), AcoUnifiedJobs.clusterReservations(cluster));
        assertTrue(AcoUnifiedJobs.clusterReservations(new Object()).isEmpty());
    }

    @Test
    void acoUnifiedJobsHaveNoExactPhysicalExecution() {
        assertTrue(!AqePhysicalExecution.available());
    }
}
