package com.syaru.advancedquantumengineering.mixin;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.syaru.advancedquantumengineering.integration.AqeClusterFields;
import com.syaru.advancedquantumengineering.integration.BigCraftingIntegration;
import com.syaru.advancedquantumengineering.integration.BigIntegerCapacitySnapshot;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 実機のクラッシュ（量子コア形成時の {@code NullPointerException: physicalCapacity}）の回帰テスト。
 *
 * <p>Mixin の {@code @Unique} フィールド初期化子が実行されていない状態を、コンストラクタを通さない
 * {@code Unsafe.allocateInstance} で作る。数値は 0、真偽値は false、参照は null のままになる。
 * 対象クラス（Advanced AE）自身のフィールドである {@code blockEntities} と {@code activeCpus} だけは、
 * 実機と同じく Advanced AE のコンストラクタが作った空の入れ物を入れる。</p>
 */
class UninitializedClusterFieldsTest {

    @BeforeAll
    static void useTheLocalBackend() throws ReflectiveOperationException {
        // Forge の ModList は JUnit には無い。初期化済みにして、ACO 非導入時の内蔵ホストを使う。
        Field initialized = BigCraftingIntegration.class.getDeclaredField("initialized");
        initialized.setAccessible(true);
        initialized.setBoolean(null, true);
    }

    @Test
    void recalculateRemainingStorageFromUninitializedFieldsDoesNotThrow() throws Exception {
        UninitializedCluster cluster = allocateWithoutConstructor();
        assertEquals(0L, (long) get(cluster, "aqe$structureRevision"));
        assertEquals(0L, (long) get(cluster, "aqe$activeCpuRevision"));
        assertEquals(0L, (long) get(cluster, "aqe$hostRevision"));
        assertFalse((boolean) get(cluster, "aqe$structureDirty"));
        assertNull(get(cluster, "aqe$cachedPhysicalCapacity"));
        assertNull(get(cluster, "aqe$physicalCapacity"));
        assertNull(get(cluster, "aqe$displaySnapshot"));

        // addBlockEntity が呼ぶ recalculateRemainingStorage() の HEAD に注入したハンドラー。
        Method handler = AdvCraftingCPUClusterMixin.class.getDeclaredMethod(
                "advancedQuantumEngineering$calculateBigIntegerStorage", CallbackInfo.class);
        handler.setAccessible(true);
        CallbackInfo callback = new CallbackInfo("recalculateRemainingStorage", true);
        assertDoesNotThrow(() -> handler.invoke(cluster, callback));
        assertTrue(callback.isCancelled());

        assertNotNull(get(cluster, "aqe$bigHost"));
        assertEquals(BigInteger.ZERO, get(cluster, "aqe$cachedPhysicalCapacity"));
        assertEquals(BigInteger.ZERO, get(cluster, "aqe$physicalCapacity"));
        assertEquals(BigInteger.ZERO, get(cluster, "aqe$availableCapacity"));
        assertTrue((long) get(cluster, "aqe$structureRevision") >= AqeClusterFields.FIRST_REVISION);
        assertEquals(0L, (long) get(cluster, "remainingStorage"));

        // 2 回目は集計済みの値を使い、そのまま落ちない。GUI 表示も null を返さない。
        assertDoesNotThrow(() -> handler.invoke(cluster, new CallbackInfo("recalculateRemainingStorage", true)));
        BigIntegerCapacitySnapshot snapshot = cluster.aqe$getCapacityDisplaySnapshot();
        assertNotNull(snapshot);
    }

    @Test
    void displayAndCapacityReadsFromUninitializedFieldsDoNotThrow() throws Exception {
        UninitializedCluster display = allocateWithoutConstructor();
        assertNotNull(assertDoesNotThrow(display::aqe$getCapacityDisplaySnapshot));
        UninitializedCluster capacity = allocateWithoutConstructor();
        assertEquals(BigInteger.ZERO, assertDoesNotThrow(capacity::aqe$getPhysicalCraftingCapacity));
        assertEquals(BigInteger.ZERO, assertDoesNotThrow(capacity::aqe$getAvailableCraftingCapacity));
    }

    @Test
    void uninitializedAggregatesAreNeverReused() {
        // 実機の状態：汚れ印なし・世代 0・集計結果 null。
        assertFalse(AqeClusterFields.aggregatesReusable(false, 0L, 0L, null, null, null));
        // 世代 0 は一度も集計していない印なので、値が揃っていても使わない。
        assertFalse(AqeClusterFields.aggregatesReusable(
                false, 0L, 0L, BigInteger.ONE, BigInteger.ONE, BigInteger.ONE));
        assertFalse(AqeClusterFields.aggregatesReusable(
                false, 3L, 3L, null, BigInteger.ONE, BigInteger.ONE));
        assertTrue(AqeClusterFields.aggregatesReusable(
                false, 3L, 3L, BigInteger.ONE, BigInteger.ONE, BigInteger.ONE));
        assertEquals(1L, AqeClusterFields.nextRevision(0L));
        assertEquals(1L, AqeClusterFields.nextRevision(Long.MAX_VALUE));
        assertEquals(1L, AqeClusterFields.liveRevision(0L));
        assertEquals(7L, AqeClusterFields.liveRevision(7L));
    }

    private static UninitializedCluster allocateWithoutConstructor() throws ReflectiveOperationException {
        Field theUnsafe = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        Object unsafe = theUnsafe.get(null);
        Method allocate = unsafe.getClass().getMethod("allocateInstance", Class.class);
        UninitializedCluster cluster = (UninitializedCluster) allocate.invoke(unsafe, UninitializedCluster.class);
        set(cluster, "blockEntities", new ArrayList<>());
        set(cluster, "activeCpus", new HashMap<>());
        return cluster;
    }

    private static Object get(Object target, String name) throws ReflectiveOperationException {
        Field field = AdvCraftingCPUClusterMixin.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static void set(Object target, String name, Object value) throws ReflectiveOperationException {
        Field field = AdvCraftingCPUClusterMixin.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    /** Mixin の本体をそのまま動かすための最小の具象クラス。 */
    static class UninitializedCluster extends AdvCraftingCPUClusterMixin {
        @Override
        public Level getLevel() {
            return null;
        }
    }
}
