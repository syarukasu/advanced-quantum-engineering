package com.syaru.advancedquantumengineering.integration;

/**
 * 量子コンピュータの表示用Job件数。通常Job（サブCPUで動くAE2/AAEのJob）と巨大Job（ACOのBigInteger親Job、
 * AQE独自の厳密Job、ACO API v5の統合Job）を二重に数えずに分ける。
 */
public final class AQEDisplayJobCounts {
    private AQEDisplayJobCounts() {
    }

    /**
     * 通常Job件数。Host Snapshotが無い時、またはACO統合Job（API v5）が有効な時はサブCPUの稼働数を数える。
     * 統合JobはサブCPUの外で量子コンピュータ全体を使うため、サブCPU数に混ざらない。
     * AQE独自の厳密Jobは巨大Job側で数えるため差し引く。
     */
    public static long standard(AQEHostSnapshot snapshot, long activeSubCpus, boolean acoUnifiedJobs,
            long ownExactJobs) {
        long standard = snapshot == null || acoUnifiedJobs ? activeSubCpus : snapshot.standardJobCount();
        return Math.max(0L, standard - ownExactJobs);
    }

    /** 巨大Job件数：Backendの親Job、AQE独自の厳密Job、このクラスタで動くACO統合Job。 */
    public static long big(AQEHostSnapshot snapshot, long ownExactJobs, long acoUnifiedJobsOnCluster) {
        long backend = snapshot == null ? 0L : snapshot.bigJobCount();
        return Math.max(0L, backend) + Math.max(0L, ownExactJobs) + Math.max(0L, acoUnifiedJobsOnCluster);
    }
}
