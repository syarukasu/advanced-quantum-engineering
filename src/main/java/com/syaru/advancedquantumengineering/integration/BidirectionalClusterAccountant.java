package com.syaru.advancedquantumengineering.integration;

import java.math.BigInteger;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Deduplicated bidirectional capacity accountant for AQE Quantum Computers running alongside ACO 3.x.
 *
 * <p>Reconciles physical capacity against both:
 * <ul>
 *   <li>Standard sub-CPU reservations tracked by AdvancedAE ({@code activeCpus})</li>
 *   <li>Unified ACO reservations reported via API v5 ({@code AcoV5.clusterReservations(cluster)})</li>
 * </ul>
 * Merging by {@link UUID} guarantees that when ACO drives standard crafts directly on the unified
 * engine, a job is never double-counted in reserved bytes or job counts, while BigInteger orders
 * always appear in AQE's used capacity, free capacity, and big-job counter.
 */
public final class BidirectionalClusterAccountant {

    private BigInteger physicalCapacity = BigInteger.ZERO;
    private BigInteger reservedTotal = BigInteger.ZERO;
    private int standardJobCount;
    private int bigJobCount;
    private long revision = 1L;
    private Map<UUID, BigInteger> merged = Map.of();

    /**
     * Reconciles exact physical capacity, AdvancedAE standard sub-CPU reservations, and ACO unified
     * reservations in one atomic generation.
     *
     * @param physical physical capacity of the cluster (including BigInteger Quantum Cores)
     * @param standardSubCpus map of standard sub-CPU job UUID -&gt; reserved bytes
     * @param acoBigOrders map of ACO big-order job UUID -&gt; reserved bytes
     * @return immutable unified accounting summary
     */
    public Summary reconcile(
            final BigInteger physical,
            final Map<UUID, BigInteger> standardSubCpus,
            final Map<UUID, BigInteger> acoBigOrders) {
        final BigInteger safePhysical = nonNegative(physical);
        final Map<UUID, BigInteger> combined = new LinkedHashMap<>();

        int stdCount = 0;
        if (standardSubCpus != null) {
            for (final Map.Entry<UUID, BigInteger> entry : standardSubCpus.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    combined.put(entry.getKey(), nonNegative(entry.getValue()));
                    stdCount++;
                }
            }
        }

        int bigCount = 0;
        if (acoBigOrders != null) {
            for (final Map.Entry<UUID, BigInteger> entry : acoBigOrders.entrySet()) {
                final UUID id = entry.getKey();
                if (id == null || entry.getValue() == null) {
                    continue;
                }
                final BigInteger bytes = nonNegative(entry.getValue());
                // If the same job UUID is already tracked in standardSubCpus, keep max exact bytes
                // without double-counting either bytes or job count.
                final BigInteger existing = combined.get(id);
                if (existing != null) {
                    if (bytes.compareTo(existing) > 0) {
                        combined.put(id, bytes);
                    }
                } else {
                    combined.put(id, bytes);
                    bigCount++;
                }
            }
        }

        BigInteger used = BigInteger.ZERO;
        for (final BigInteger bytes : combined.values()) {
            used = used.add(bytes);
        }

        this.merged = Collections.unmodifiableMap(combined);
        this.physicalCapacity = safePhysical;
        this.reservedTotal = used;
        this.standardJobCount = stdCount;
        this.bigJobCount = bigCount;
        this.revision++;

        final BigInteger free = safePhysical.subtract(used);
        final BigInteger available = free.signum() > 0 ? free : BigInteger.ZERO;
        return new Summary(
                this.revision,
                safePhysical,
                used,
                available,
                stdCount,
                bigCount);
    }

    public BigInteger physicalCapacity() {
        return this.physicalCapacity;
    }

    /** 最後の reconcile で合算した予約（UUID ごとに 1 件、通常サブ CPU が先、ACO が後）。 */
    public Map<UUID, BigInteger> mergedReservations() {
        return this.merged;
    }

    public BigInteger reservedTotal() {
        return this.reservedTotal;
    }

    public BigInteger available() {
        final BigInteger free = this.physicalCapacity.subtract(this.reservedTotal);
        return free.signum() > 0 ? free : BigInteger.ZERO;
    }

    public int standardJobCount() {
        return this.standardJobCount;
    }

    public int bigJobCount() {
        return this.bigJobCount;
    }

    private static BigInteger nonNegative(final BigInteger value) {
        Objects.requireNonNull(value, "value");
        return value.signum() < 0 ? BigInteger.ZERO : value;
    }

    /** Atomic reconciled output for {@code AQEHostSnapshot}. */
    public static final class Summary {
        private final long revision;
        private final BigInteger physicalCapacity;
        private final BigInteger reserved;
        private final BigInteger available;
        private final int standardJobCount;
        private final int bigJobCount;

        public Summary(
                final long revision,
                final BigInteger physicalCapacity,
                final BigInteger reserved,
                final BigInteger available,
                final int standardJobCount,
                final int bigJobCount) {
            this.revision = revision;
            this.physicalCapacity = physicalCapacity;
            this.reserved = reserved;
            this.available = available;
            this.standardJobCount = standardJobCount;
            this.bigJobCount = bigJobCount;
        }

        public long revision() {
            return this.revision;
        }

        public BigInteger physicalCapacity() {
            return this.physicalCapacity;
        }

        public BigInteger reserved() {
            return this.reserved;
        }

        public BigInteger available() {
            return this.available;
        }

        public int standardJobCount() {
            return this.standardJobCount;
        }

        public int bigJobCount() {
            return this.bigJobCount;
        }

        public boolean overbooked() {
            return this.reserved.compareTo(this.physicalCapacity) > 0;
        }
    }
}
