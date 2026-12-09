package com.syaru.advancedquantumengineering.integration;

import java.math.BigInteger;
import java.util.Map;

/**
 * 量子コンピュータ用 Mixin の {@code @Unique} フィールドを、初期化子に頼らず使える値へ戻す。
 *
 * <p>Mixin が足したフィールドの初期化子は、対象クラスの生成経路によっては実行されない。
 * そのとき {@code long} は 0、{@code boolean} は false、参照は null のまま残る。
 * 実機では、この状態で {@code addBlockEntity} → {@code recalculateRemainingStorage} が呼ばれ、
 * 構造集計が「最新」と誤判定されて {@code physicalCapacity == null} のまま
 * {@code BigCraftingIntegration.createHost} へ渡り NPE になった。</p>
 *
 * <p>世代番号は 1 から始まり、0 は「初期化子が実行されていない」ことを表す
 * （{@code nextRevision} は Long.MAX_VALUE の次も 1 へ戻すので、0 にはならない）。</p>
 */
public final class AqeClusterFields {

    /** 初期化子が実行されていれば世代番号はこれ以上になる。 */
    public static final long FIRST_REVISION = 1L;

    private AqeClusterFields() {
    }

    /** null を 0 として扱う。 */
    public static BigInteger orZero(BigInteger value) {
        return value == null ? BigInteger.ZERO : value;
    }

    /** null を空の予約表として扱う。 */
    public static Map<java.util.UUID, BigInteger> orEmpty(Map<java.util.UUID, BigInteger> value) {
        return value == null ? Map.of() : value;
    }

    /** 未初期化（0）の世代番号を最初の世代へ戻す。 */
    public static long liveRevision(long revision) {
        return revision == 0L ? FIRST_REVISION : revision;
    }

    /** 次の世代番号。0 から始めても 1 になり、最大値の次も 1 に戻る。 */
    public static long nextRevision(long revision) {
        return revision <= 0L || revision == Long.MAX_VALUE ? FIRST_REVISION : revision + 1L;
    }

    /**
     * 構造集計の結果をそのまま使ってよいか。
     *
     * <p>一度も集計していない（集計世代が 0）か、集計結果のどれかが null なら、
     * 汚れ印が立っていなくても集計し直す。</p>
     */
    public static boolean aggregatesReusable(
            boolean structureDirty,
            long cachedStructureRevision,
            long structureRevision,
            BigInteger cachedPhysicalCapacity,
            BigInteger cachedStorageContributions,
            BigInteger cachedStorageMultipliers) {
        return !structureDirty
                && cachedStructureRevision != 0L
                && cachedStructureRevision == structureRevision
                && cachedPhysicalCapacity != null
                && cachedStorageContributions != null
                && cachedStorageMultipliers != null;
    }
}
