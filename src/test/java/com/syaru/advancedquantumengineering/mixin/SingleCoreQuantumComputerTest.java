package com.syaru.advancedquantumengineering.mixin;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.syaru.advancedquantumengineering.integration.NeoConfigDefaults;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import appeng.api.stacks.GenericStack;
import appeng.crafting.CraftingLink;
import appeng.crafting.inv.ListCraftingInventory;
import com.electronwill.nightconfig.core.CommentedConfig;
import com.syaru.advancedquantumengineering.block.BigIntegerQuantumCoreBlock;
import com.syaru.advancedquantumengineering.block.ExperimentalQuantumCoreBlock;
import com.syaru.advancedquantumengineering.block.ModifiedDataEntanglerBlock;
import com.syaru.advancedquantumengineering.block.ModifiedQuantumAcceleratorBlock;
import com.syaru.advancedquantumengineering.block.ModifiedQuantumCoreBlock;
import com.syaru.advancedquantumengineering.block.ModifiedQuantumMultiThreaderBlock;
import com.syaru.advancedquantumengineering.block.ModifiedQuantumStorageBlock;
import com.syaru.advancedquantumengineering.blockentity.BigIntegerQuantumCoreBlockEntity;
import com.syaru.advancedquantumengineering.blockentity.ExperimentalQuantumCoreBlockEntity;
import com.syaru.advancedquantumengineering.blockentity.ModifiedDataEntanglerBlockEntity;
import com.syaru.advancedquantumengineering.blockentity.ModifiedQuantumAcceleratorBlockEntity;
import com.syaru.advancedquantumengineering.blockentity.ModifiedQuantumCoreBlockEntity;
import com.syaru.advancedquantumengineering.blockentity.ModifiedQuantumMultiThreaderBlockEntity;
import com.syaru.advancedquantumengineering.blockentity.ModifiedQuantumStorageBlockEntity;
import com.syaru.advancedquantumengineering.config.AQEConfig;
import com.syaru.advancedquantumengineering.integration.AQEHostRegistrationRegistry;
import com.syaru.advancedquantumengineering.integration.AqeCpuClusterDiscovery;
import com.syaru.advancedquantumengineering.integration.BigCraftingIntegration;
import com.syaru.advancedquantumengineering.integration.BigIntegerStorageProvider;
import it.unimi.dsi.fastutil.objects.Reference2LongOpenHashMap;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateHolder;
import net.pedroksl.advanced_ae.common.blocks.AAEAbstractCraftingUnitBlock;
import net.pedroksl.advanced_ae.common.blocks.AAECraftingUnitBlock;
import net.pedroksl.advanced_ae.common.blocks.AAECraftingUnitType;
import net.pedroksl.advanced_ae.common.cluster.AdvCraftingCPU;
import net.pedroksl.advanced_ae.common.cluster.AdvCraftingCPUCalculator;
import net.pedroksl.advanced_ae.common.cluster.AdvCraftingCPUCluster;
import net.pedroksl.advanced_ae.common.definitions.AAEConfig;
import net.pedroksl.advanced_ae.common.entities.AdvCraftingBlockEntity;
import net.pedroksl.advanced_ae.common.logic.AdvCraftingCPULogic;
import net.pedroksl.advanced_ae.common.logic.ElapsedTimeTracker;
import net.pedroksl.advanced_ae.common.logic.ExecutingCraftingJob;
import net.pedroksl.advanced_ae.mixins.cpu.MixinCraftingService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * AQE の量子コンピュータコア 3 種が、本家 Quantum Core と同じく 1×1×1 の単体設置で CPU になることの回帰テスト。
 *
 * <p>形成判定は Advanced AE 本物の {@link AdvCraftingCPUCalculator#verifyInternalStructure} を、
 * ブロックとブロックエンティティだけを返す代役のワールドで動かす。容量・並列数・台帳（ホスト登録）は
 * AQE のクラスター Mixin 本体を、CPU 登録は {@link AqeCpuClusterDiscovery}（{@code CraftingService} の
 * {@code updateCPUClusters} 末尾から呼ぶ処理）を、AE2 の {@code getMachines} と同じ「クラス完全一致」の
 * 代役ネットワークで動かす。Mixin はテストでは適用されないため、実機の配線そのものは別途
 * {@link #mixinIsRegisteredAfterAdvancedAe()} で設定と注釈を確かめる。</p>
 */
class SingleCoreQuantumComputerTest {
    private static final BlockPos ORIGIN = new BlockPos(10, 64, -3);

    enum Core {
        MODIFIED(ModifiedQuantumCoreBlockEntity.class, ModifiedQuantumCoreBlock.class,
                BigInteger.valueOf(268_435_456L), 4_096),
        EXPERIMENTAL(ExperimentalQuantumCoreBlockEntity.class, ExperimentalQuantumCoreBlock.class,
                BigInteger.valueOf(Long.MAX_VALUE - 1L), Integer.MAX_VALUE - 1),
        BIG_INTEGER(BigIntegerQuantumCoreBlockEntity.class, BigIntegerQuantumCoreBlock.class,
                BigInteger.TEN.pow(1_024).subtract(BigInteger.ONE), Integer.MAX_VALUE - 1);

        final Class<? extends AdvCraftingBlockEntity> blockEntity;
        final Class<? extends AAEAbstractCraftingUnitBlock<?>> block;
        final BigInteger capacity;
        final int coprocessors;

        Core(Class<? extends AdvCraftingBlockEntity> blockEntity,
                Class<? extends AAEAbstractCraftingUnitBlock<?>> block,
                BigInteger capacity,
                int coprocessors) {
            this.blockEntity = blockEntity;
            this.block = block;
            this.capacity = capacity;
            this.coprocessors = coprocessors;
        }
    }

    @BeforeAll
    static void loadDefaultConfigs() throws ReflectiveOperationException {
        // Level / BlockState の静的初期化はレジストリ起動済みの印を確かめる。Forge 込みの完全な起動は
        // Mod ローダーの外では動かないため、印だけを立てる（レジストリの中身はこのテストでは使わない）。
        net.minecraft.SharedConstants.tryDetectVersion();
        Field bootstrapped = net.minecraft.server.Bootstrap.class.getDeclaredField("isBootstrapped");
        bootstrapped.setAccessible(true);
        bootstrapped.setBoolean(null, true);
        // 本来の起動と同じく、BuiltInRegistries を Registries より先に初期化する（循環初期化の順序）。
        Class.forName("net.minecraft.core.registries.BuiltInRegistries");
        // Forge の設定ファイルは JUnit には無い。既定値だけの設定を読み込ませる。
        Field aqeSpec = AQEConfig.class.getDeclaredField("SPEC");
        aqeSpec.setAccessible(true);
        NeoConfigDefaults.load((ModConfigSpec) aqeSpec.get(null), CommentedConfig.inMemory());

        AAEConfig aaeConfig = allocate(AAEConfig.class);
        Class<?> commonType = Class.forName(AAEConfig.class.getName() + "$CommonConfig");
        java.lang.reflect.Constructor<?> constructor = commonType.getDeclaredConstructor();
        constructor.setAccessible(true);
        Object common = constructor.newInstance();
        Field commonSpec = commonType.getDeclaredField("spec");
        commonSpec.setAccessible(true);
        NeoConfigDefaults.load((ModConfigSpec) commonSpec.get(common), CommentedConfig.inMemory());
        setField(AAEConfig.class, aaeConfig, "common", common);
        setField(AAEConfig.class, null, "INSTANCE", aaeConfig);

        // Forge の ModList は JUnit には無い。初期化済みにして、ACO 非導入時の内蔵ホストを使う。
        setField(BigCraftingIntegration.class, null, "initialized", true);
    }

    // ---- 1×1×1 単体形成 -------------------------------------------------------------------------

    @ParameterizedTest
    @EnumSource(Core.class)
    void singleCoreFormsAloneLikeTheOriginalQuantumCore(Core core) throws Exception {
        assertEquals(AAECraftingUnitType.QUANTUM_CORE, unitTypeOf(core.block),
                "the AQE core block must declare Advanced AE's QUANTUM_CORE type");

        World world = World.create();
        AdvCraftingBlockEntity coreEntity = world.place(ORIGIN, core.blockEntity, core.block);
        AdvCraftingCPUCalculator calculator = new AdvCraftingCPUCalculator(coreEntity);

        assertTrue(calculator.checkMultiblockScale(ORIGIN, ORIGIN));
        assertTrue(calculator.verifyInternalStructure(world, ORIGIN, ORIGIN),
                "a lone AQE core is a complete quantum computer, as the original core is");

        // 形成後のクラスターの容量と並列数（ACO の API v5 台帳へ載る値）は、コアの仕様そのもの。
        SpecCluster cluster = SpecCluster.of(List.of(coreEntity));
        int before = AQEHostRegistrationRegistry.activeCount();
        cluster.recalculate();
        assertEquals(core.capacity, cluster.aqe$getPhysicalCraftingCapacity());
        assertEquals(core.capacity, cluster.aqe$getAvailableCraftingCapacity());
        assertEquals(core.coprocessors, cluster.coprocessors());
        assertEquals(coreEntity instanceof BigIntegerStorageProvider, cluster.aqe$hasBigIntegerQuantumCore());
        assertEquals(before + 1, AQEHostRegistrationRegistry.activeCount(), "one ledger host per formed CPU");
        cluster.destroy();
        assertEquals(before, AQEHostRegistrationRegistry.activeCount());

        // ネットワークの CPU 一覧へ登録される（AE2 の getMachines はクラス完全一致で引く）。
        AdvCraftingCPUCluster formed = formedCluster();
        setField(AdvCraftingBlockEntity.class, coreEntity, "cluster", formed);
        assertTrue(coreEntity.isFormed());
        Network network = new Network().add(coreEntity);
        Set<AdvCraftingCPUCluster> advancedAeSet = network.advancedAeOwnPass();
        assertTrue(advancedAeSet.isEmpty(), "Advanced AE alone misses the subclass block entity");
        assertEquals(1, network.aqePass(advancedAeSet));
        assertEquals(Set.of(formed), advancedAeSet);
        assertSame(formed, coreEntity.getCluster());
    }

    @ParameterizedTest
    @EnumSource(Core.class)
    void insertIntoCpusReturnsOutputToStandaloneAqeCore(Core core) throws Exception {
        AdvCraftingBlockEntity entity = World.create().place(ORIGIN, core.blockEntity, core.block);
        AdvCraftingCPUCluster cluster = new DeliveryCluster();
        setField(AdvCraftingBlockEntity.class, entity, "cluster", cluster);
        AEKey output = new FixtureOutput();
        AdvCraftingCPU cpu = activeDeliveryCpu(cluster, output);

        MixinCraftingService service = new MixinCraftingService();
        Set<AdvCraftingCPUCluster> clusters = AqeCpuClusterDiscovery.clusterSet(service);
        assertEquals(0L, deliver(service, output, 3L, Actionable.MODULATE));
        List<CraftingLink> links = new ArrayList<>();
        assertEquals(1, AqeCpuClusterDiscovery.collect(new Network().add(entity).grid(), clusters, links::add));
        assertEquals(List.of(cpu.craftingLogic.getLastLink()), links);

        assertEquals(3L, deliver(service, output, 3L, Actionable.SIMULATE));
        assertEquals(5L, cpu.craftingLogic.getWaitingFor(output));
        assertEquals(3L, deliver(service, output, 3L, Actionable.MODULATE));
        assertEquals(2L, cpu.craftingLogic.getWaitingFor(output));
        assertEquals(2L, cpu.finalOutput.amount());
    }

    private static final class FixtureOutput extends AEKey {
        private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("aqe_test", "output");
        private static final AEKeyType TYPE = new AEKeyType(ID, FixtureOutput.class, Component.literal("Output")) {
            @Override
            public MapCodec<? extends AEKey> codec() {
                throw new UnsupportedOperationException();
            }
            @Override
            public AEKey readFromPacket(RegistryFriendlyByteBuf buffer) {
                throw new UnsupportedOperationException();
            }
        };

        @Override public AEKeyType getType() { return TYPE; }
        @Override public Object getPrimaryKey() { return this; }
        @Override public AEKey dropSecondary() { return this; }
        @Override public boolean hasComponents() { return false; }
        @Override public ResourceLocation getId() { return ID; }
        @Override protected Component computeDisplayName() { return Component.literal("Output"); }
        @Override public CompoundTag toTag(HolderLookup.Provider registries) { throw new UnsupportedOperationException(); }
        @Override public void writeToPacket(RegistryFriendlyByteBuf buffer) { throw new UnsupportedOperationException(); }
        @Override public void addDrops(long amount, List<ItemStack> drops, Level level, BlockPos pos) {
            throw new UnsupportedOperationException();
        }
    }

    private static long deliver(MixinCraftingService service, AEKey key, long amount, Actionable mode)
            throws ReflectiveOperationException {
        var method = MixinCraftingService.class.getDeclaredMethod("onInsertIntoCpus",
                AEKey.class, long.class, Actionable.class, CallbackInfoReturnable.class, long.class);
        method.setAccessible(true);
        var result = new CallbackInfoReturnable<Long>("insertIntoCpus", true, 0L);
        method.invoke(service, key, amount, mode, result, 0L);
        return result.getReturnValue();
    }

    private static AdvCraftingCPU activeDeliveryCpu(AdvCraftingCPUCluster cluster, AEKey output) throws Exception {
        UUID id = UUID.randomUUID();
        AdvCraftingCPU cpu = new AdvCraftingCPU(cluster, id, 1024L);
        ExecutingCraftingJob job = allocate(ExecutingCraftingJob.class);
        ListCraftingInventory waiting = new ListCraftingInventory(key -> { });
        waiting.insert(output, 5L, Actionable.MODULATE);
        CompoundTag tag = new CompoundTag();
        tag.putUUID("craftId", id);
        tag.putBoolean("req", false);
        CraftingLink link = new CraftingLink(tag, cpu) {
            @Override
            public long insert(AEKey what, long amount, Actionable action) {
                assertEquals(output, what);
                return amount;
            }
        };
        setField(ExecutingCraftingJob.class, job, "link", link);
        setField(ExecutingCraftingJob.class, job, "waitingFor", waiting);
        setField(ExecutingCraftingJob.class, job, "finalOutput", new GenericStack(output, 5L));
        setField(ExecutingCraftingJob.class, job, "remainingAmount", 5L);
        // Seed the tracker without Forge's AEKeyType registry.
        ElapsedTimeTracker tracker = allocate(ElapsedTimeTracker.class);
        setField(ElapsedTimeTracker.class, tracker, "completedWorkByType", new Reference2LongOpenHashMap<>());
        setField(ExecutingCraftingJob.class, job, "timeTracker", tracker);
        setField(AdvCraftingCPULogic.class, cpu.craftingLogic, "job", job);
        setField(AdvCraftingCPUCluster.class, cluster, "activeCpus", new HashMap<>(Map.of(id, cpu)));
        return cpu;
    }

    private static final class DeliveryCluster extends AdvCraftingCPUCluster {
        DeliveryCluster() {
            super(ORIGIN, ORIGIN);
        }

        @Override
        public void markDirty() {
            // No chunk storage in the fixture.
        }
    }

    @ParameterizedTest
    @EnumSource(Core.class)
    void twoCoresInOneBlockAreNotACpu(Core core) throws Exception {
        World world = World.create();
        BlockPos second = ORIGIN.east();
        AdvCraftingBlockEntity first = world.place(ORIGIN, core.blockEntity, core.block);
        world.place(second, core.blockEntity, core.block);
        assertFalse(new AdvCraftingCPUCalculator(first).verifyInternalStructure(world, ORIGIN, second));
    }

    // ---- 構造体ありマルチブロック形成 ----------------------------------------------------------

    @ParameterizedTest
    @EnumSource(Core.class)
    void structuredMultiblockStillFormsAndMultiplies(Core core) throws Exception {
        // 7×3×3（Advanced AE の既定最大辺 7）：外殻は本家の Quantum Structure、内側 5 個が AQE の部品。
        BlockPos max = ORIGIN.offset(6, 2, 2);
        World world = World.create();
        List<AdvCraftingBlockEntity> all = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(ORIGIN, max)) {
            BlockPos at = pos.immutable();
            boolean inside = at.getY() == ORIGIN.getY() + 1 && at.getZ() == ORIGIN.getZ() + 1
                    && at.getX() > ORIGIN.getX() && at.getX() < max.getX();
            if (!inside) {
                all.add(world.place(at, AdvCraftingBlockEntity.class, AAECraftingUnitBlock.class,
                        AAECraftingUnitType.STRUCTURE));
            }
        }
        BlockPos inner = ORIGIN.offset(1, 1, 1);
        AdvCraftingBlockEntity coreEntity = world.place(inner, core.blockEntity, core.block);
        all.add(coreEntity);
        all.add(world.place(inner.east(1), ModifiedQuantumStorageBlockEntity.class, ModifiedQuantumStorageBlock.class));
        all.add(world.place(inner.east(2), ModifiedQuantumAcceleratorBlockEntity.class,
                ModifiedQuantumAcceleratorBlock.class));
        all.add(world.place(inner.east(3), ModifiedQuantumMultiThreaderBlockEntity.class,
                ModifiedQuantumMultiThreaderBlock.class));
        all.add(world.place(inner.east(4), ModifiedDataEntanglerBlockEntity.class, ModifiedDataEntanglerBlock.class));
        assertEquals(7 * 3 * 3, all.size());

        AdvCraftingCPUCalculator calculator = new AdvCraftingCPUCalculator(coreEntity);
        assertTrue(calculator.checkMultiblockScale(ORIGIN, max));
        assertTrue(calculator.verifyInternalStructure(world, ORIGIN, max));

        // 倍率：容量 = Σ容量 × ΣData Entangler 倍率、並列数 = Σスレッド × ΣMulti-Threader 倍率。
        BigInteger storage = BigInteger.ZERO;
        long storageMultiplier = 0;
        long threads = 0;
        long threadMultiplier = 0;
        for (AdvCraftingBlockEntity entity : all) {
            storage = storage.add(entity instanceof BigIntegerStorageProvider provider
                    ? provider.getBigIntegerStorageBytes()
                    : BigInteger.valueOf(entity.getStorageBytes()));
            storageMultiplier += entity.getStorageMultiplier();
            threads += entity.getAcceleratorThreads();
            threadMultiplier += entity.getAccelerationMultiplier();
        }
        assertEquals(AQEConfig.getDataEntanglerMultiplier(), storageMultiplier, "only the AQE entangler multiplies");
        assertTrue(threadMultiplier >= AQEConfig.getMultiThreaderMultiplier());

        SpecCluster cluster = SpecCluster.of(all);
        cluster.recalculate();
        BigInteger physical = cluster.aqe$getPhysicalCraftingCapacity();
        assertEquals(storage.multiply(BigInteger.valueOf(storageMultiplier)), physical);
        assertTrue(physical.compareTo(core.capacity) > 0, "the structure adds to the lone core");
        assertEquals((int) Math.min(AQEConfig.MAX_SAFE_EFFECTIVE_COPROCESSORS, threads * threadMultiplier),
                cluster.coprocessors());
        assertTrue(cluster.coprocessors() >= core.coprocessors);
        cluster.destroy();

        // 構造体ありでも、コアのクラスターは 1 回だけ登録される（本家の構造体ブロック経由とも重複しない）。
        AdvCraftingCPUCluster formed = formedCluster();
        Network network = new Network();
        for (AdvCraftingBlockEntity entity : all) {
            setField(AdvCraftingBlockEntity.class, entity, "cluster", formed);
            network.add(entity);
        }
        Set<AdvCraftingCPUCluster> clusters = network.advancedAeOwnPass();
        assertEquals(Set.of(formed), clusters, "the original structure blocks already carry the cluster");
        assertEquals(0, network.aqePass(clusters));
        assertEquals(Set.of(formed), clusters);
    }

    @ParameterizedTest
    @EnumSource(Core.class)
    void coreOnTheShellOfABiggerBlockIsRejected(Core core) throws Exception {
        BlockPos max = ORIGIN.offset(2, 2, 2);
        World world = World.create();
        AdvCraftingBlockEntity coreEntity = null;
        for (BlockPos pos : BlockPos.betweenClosed(ORIGIN, max)) {
            BlockPos at = pos.immutable();
            if (at.equals(ORIGIN)) {
                coreEntity = world.place(at, core.blockEntity, core.block);
            } else if (at.equals(ORIGIN.offset(1, 1, 1))) {
                world.place(at, ModifiedQuantumStorageBlockEntity.class, ModifiedQuantumStorageBlock.class);
            } else {
                world.place(at, AdvCraftingBlockEntity.class, AAECraftingUnitBlock.class,
                        AAECraftingUnitType.STRUCTURE);
            }
        }
        assertFalse(new AdvCraftingCPUCalculator(coreEntity).verifyInternalStructure(world, ORIGIN, max));
    }

    // ---- 破壊・再設置・再読込 ------------------------------------------------------------------

    @ParameterizedTest
    @EnumSource(Core.class)
    void breakingReplacingAndReloadingLeavesNoLeak(Core core) throws Exception {
        World world = World.create();
        AdvCraftingBlockEntity coreEntity = world.place(ORIGIN, core.blockEntity, core.block);
        int baseline = AQEHostRegistrationRegistry.activeCount();

        // 形成：台帳ホスト 1 個、CPU 一覧に 1 個。
        SpecCluster cluster = SpecCluster.of(List.of(coreEntity));
        cluster.recalculate();
        assertEquals(baseline + 1, AQEHostRegistrationRegistry.activeCount());
        AdvCraftingCPUCluster formed = formedCluster();
        setField(AdvCraftingBlockEntity.class, coreEntity, "cluster", formed);
        Network network = new Network().add(coreEntity);
        Set<AdvCraftingCPUCluster> clusters = network.advancedAeOwnPass();
        network.aqePass(clusters);
        assertEquals(Set.of(formed), clusters);
        // 一覧の作り直しを繰り返しても重複しない。
        assertEquals(0, network.aqePass(clusters));
        assertEquals(1, clusters.size());

        // チャンク保存と同じ書き出し。
        CompoundTag saved = new CompoundTag();
        cluster.save(saved);

        // 破壊：Advanced AE は breakCluster→destroy でホストを閉じ、BE のクラスターを外して一覧を作り直す。
        cluster.breakCluster();
        cluster.destroy();
        assertEquals(baseline, AQEHostRegistrationRegistry.activeCount(), "breaking must not leak the host");
        setField(AdvCraftingBlockEntity.class, coreEntity, "cluster", null);
        assertNull(coreEntity.getCluster());
        network.remove(coreEntity);
        clusters = network.advancedAeOwnPass();
        assertEquals(0, network.aqePass(clusters));
        assertTrue(clusters.isEmpty(), "a broken core is no longer a CPU");

        // 再設置 + チャンク再読込：新しいクラスターが保存内容から同じ容量で戻り、1 個だけ登録される。
        World reloaded = World.create();
        AdvCraftingBlockEntity again = reloaded.place(ORIGIN, core.blockEntity, core.block);
        assertTrue(new AdvCraftingCPUCalculator(again).verifyInternalStructure(reloaded, ORIGIN, ORIGIN));
        SpecCluster restored = SpecCluster.of(List.of(again));
        restored.load(saved);
        assertEquals(baseline + 1, AQEHostRegistrationRegistry.activeCount());
        assertEquals(core.capacity, restored.aqe$getPhysicalCraftingCapacity());
        assertEquals(core.capacity, restored.aqe$getAvailableCraftingCapacity());
        assertEquals(core.coprocessors, restored.coprocessors());

        AdvCraftingCPUCluster reformed = formedCluster();
        setField(AdvCraftingBlockEntity.class, again, "cluster", reformed);
        Network reloadedNetwork = new Network().add(again);
        Set<AdvCraftingCPUCluster> reloadedClusters = reloadedNetwork.advancedAeOwnPass();
        assertEquals(1, reloadedNetwork.aqePass(reloadedClusters));
        assertEquals(Set.of(reformed), reloadedClusters);

        restored.destroy();
        assertEquals(baseline, AQEHostRegistrationRegistry.activeCount());
    }

    // ---- 実機の配線 --------------------------------------------------------------------------

    @Test
    void mixinIsRegisteredAfterAdvancedAe() throws IOException {
        String config;
        try (InputStream in = SingleCoreQuantumComputerTest.class
                .getResourceAsStream("/advanced_quantum_engineering.mixins.json")) {
            assertNotNull(in);
            config = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertTrue(config.contains("\"CraftingServiceAqeClustersMixin\""));

        // @Mixin / @Inject は実行時に見えない（CLASS 保持）ため、クラスファイルから読む。
        Map<String, Object> mixin = new HashMap<>();
        List<String> injectTargets = new ArrayList<>();
        String resource = "/" + CraftingServiceAqeClustersMixin.class.getName().replace('.', '/') + ".class";
        try (InputStream in = SingleCoreQuantumComputerTest.class.getResourceAsStream(resource)) {
            assertNotNull(in);
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public org.objectweb.asm.AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
                    if (!"Lorg/spongepowered/asm/mixin/Mixin;".equals(descriptor)) {
                        return null;
                    }
                    return new org.objectweb.asm.AnnotationVisitor(Opcodes.ASM9) {
                        @Override
                        public void visit(String name, Object value) {
                            mixin.put(name, value);
                        }

                        @Override
                        public org.objectweb.asm.AnnotationVisitor visitArray(String name) {
                            return new org.objectweb.asm.AnnotationVisitor(Opcodes.ASM9) {
                                @Override
                                public void visit(String ignored, Object value) {
                                    mixin.put(name, value);
                                }
                            };
                        }
                    };
                }

                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature,
                        String[] exceptions) {
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public org.objectweb.asm.AnnotationVisitor visitAnnotation(String annotation, boolean visible) {
                            if (!"Lorg/spongepowered/asm/mixin/injection/Inject;".equals(annotation)) {
                                return null;
                            }
                            return new org.objectweb.asm.AnnotationVisitor(Opcodes.ASM9) {
                                @Override
                                public org.objectweb.asm.AnnotationVisitor visitArray(String key) {
                                    return new org.objectweb.asm.AnnotationVisitor(Opcodes.ASM9) {
                                        @Override
                                        public void visit(String ignored, Object value) {
                                            injectTargets.add(key + "=" + value);
                                        }

                                        @Override
                                        public org.objectweb.asm.AnnotationVisitor visitAnnotation(String n, String d) {
                                            return new org.objectweb.asm.AnnotationVisitor(Opcodes.ASM9) {
                                                @Override
                                                public void visit(String atKey, Object value) {
                                                    injectTargets.add(key + "." + atKey + "=" + value);
                                                }
                                            };
                                        }
                                    };
                                }
                            };
                        }
                    };
                }
            }, 0);
        }
        assertEquals(org.objectweb.asm.Type.getType(appeng.me.service.CraftingService.class), mixin.get("value"));
        assertEquals(Boolean.FALSE, mixin.get("remap"));
        assertTrue((Integer) mixin.get("priority") < 1000, "must insert after Advanced AE at the same RETURN");
        assertEquals(List.of("method=updateCPUClusters", "at.value=TAIL"), injectTargets);
    }

    @Test
    void advancedAeStillLooksUpTheExactBlockEntityClass() throws IOException {
        // 原因の前提：Advanced AE は updateCPUClusters の末尾で getMachines(AdvCraftingBlockEntity.class) を
        // 引き、クラスター集合を advancedAE$advCraftingCPUClusters に持つ。変わったらこの補完も見直す。
        List<String> calls = new ArrayList<>();
        List<String> machineLookupMethods = new ArrayList<>();
        Map<String, String> fields = new HashMap<>();
        String resource = "/net/pedroksl/advanced_ae/mixins/cpu/MixinCraftingService.class";
        try (InputStream in = SingleCoreQuantumComputerTest.class.getResourceAsStream(resource)) {
            assertNotNull(in, resource);
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public org.objectweb.asm.FieldVisitor visitField(int access, String name, String descriptor,
                        String signature, Object value) {
                    fields.put(name, signature);
                    return null;
                }

                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature,
                        String[] exceptions) {
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitLdcInsn(Object value) {
                            if ("onUpdateCPUClusters".equals(name)) {
                                calls.add("ldc " + value);
                            }
                        }

                        @Override
                        public void visitMethodInsn(int opcode, String owner, String method, String descriptor,
                                boolean isInterface) {
                            if ("appeng/api/networking/IGrid".equals(owner) && "getMachines".equals(method)) {
                                machineLookupMethods.add(name);
                            }
                            if ("onUpdateCPUClusters".equals(name)) {
                                calls.add(owner + "." + method);
                            }
                        }
                    };
                }
            }, 0);
        }
        assertEquals("Ljava/util/Set<Lnet/pedroksl/advanced_ae/common/cluster/AdvCraftingCPUCluster;>;",
                fields.get(AqeCpuClusterDiscoveryNames.FIELD));
        assertEquals(List.of("onUpdateCPUClusters"), machineLookupMethods);
        int lookup = calls.indexOf("appeng/api/networking/IGrid.getMachines");
        assertTrue(lookup > 0, calls::toString);
        assertEquals("ldc Lnet/pedroksl/advanced_ae/common/entities/AdvCraftingBlockEntity;", calls.get(lookup - 1));
        assertTrue(calls.stream().anyMatch(call -> call.endsWith(".addLink")), calls::toString);
    }

    /** {@link AqeCpuClusterDiscovery} が名前で引くフィールド。 */
    private static final class AqeCpuClusterDiscoveryNames {
        static final String FIELD = "advancedAE$advCraftingCPUClusters";
    }

    @Test
    void clusterSetIsFoundByNameOrByType() {
        Set<AdvCraftingCPUCluster> named = AqeCpuClusterDiscovery.clusterSet(new NamedService());
        assertNotNull(named);
        Set<AdvCraftingCPUCluster> renamed = AqeCpuClusterDiscovery.clusterSet(new RenamedService());
        assertNotNull(renamed);
        assertThrows(IllegalStateException.class, () -> AqeCpuClusterDiscovery.clusterSet(new NoSetService()));
    }

    @Test
    void exactAdvancedAeBlockEntitiesAreLeftToAdvancedAe() throws Exception {
        World world = World.create();
        AdvCraftingBlockEntity structure = world.place(ORIGIN, AdvCraftingBlockEntity.class,
                AAECraftingUnitBlock.class, AAECraftingUnitType.STRUCTURE);
        setField(AdvCraftingBlockEntity.class, structure, "cluster", formedCluster());
        Network network = new Network().add(structure);
        Set<AdvCraftingCPUCluster> clusters = new HashSet<>();
        assertEquals(0, AqeCpuClusterDiscovery.collect(network.grid(), clusters, link -> { }));
        assertTrue(clusters.isEmpty());
    }

    // ---- 代役 -------------------------------------------------------------------------------

    @SuppressWarnings("unused")
    static final class NamedService {
        private final Set<AdvCraftingCPUCluster> advancedAE$advCraftingCPUClusters = new HashSet<>();
        private final Set<String> other = new HashSet<>();
    }

    @SuppressWarnings("unused")
    static final class RenamedService {
        private final Set<String> other = new HashSet<>();
        private final Set<AdvCraftingCPUCluster> advancedAE$advCraftingCPUClusters$renamed = new HashSet<>();
    }

    @SuppressWarnings("unused")
    static final class NoSetService {
        private final Set<String> other = new HashSet<>();
    }

    /** AE2 の {@code Grid.getMachines} と同じく、所有者クラスの完全一致で機械を引くネットワーク。 */
    static final class Network {
        private final Map<Class<?>, Set<Object>> machines = new LinkedHashMap<>();

        Network add(AdvCraftingBlockEntity entity) {
            machines.computeIfAbsent(entity.getClass(), key -> new LinkedHashSet<>()).add(entity);
            return this;
        }

        void remove(AdvCraftingBlockEntity entity) {
            Set<Object> set = machines.get(entity.getClass());
            if (set != null) {
                set.remove(entity);
                if (set.isEmpty()) {
                    machines.remove(entity.getClass());
                }
            }
        }

        IGrid grid() {
            return (IGrid) Proxy.newProxyInstance(IGrid.class.getClassLoader(), new Class<?>[] {IGrid.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "getMachineClasses" -> Set.copyOf(machines.keySet());
                        case "getMachines" -> Set.copyOf(machines.getOrDefault((Class<?>) args[0], Set.of()));
                        case "hashCode" -> System.identityHashCode(proxy);
                        case "equals" -> proxy == args[0];
                        case "toString" -> "Network" + machines.keySet();
                        default -> throw new UnsupportedOperationException(method.getName());
                    });
        }

        /** Advanced AE の {@code onUpdateCPUClusters}：集合を作り直し、完全一致のクラスだけを見る。 */
        Set<AdvCraftingCPUCluster> advancedAeOwnPass() {
            Set<AdvCraftingCPUCluster> clusters = new HashSet<>();
            for (Object machine : grid().getMachines(AdvCraftingBlockEntity.class)) {
                AdvCraftingCPUCluster cluster = ((AdvCraftingBlockEntity) machine).getCluster();
                if (cluster != null) {
                    clusters.add(cluster);
                }
            }
            return clusters;
        }

        /** AQE の Mixin が同じ末尾で続けて行う補完。 */
        int aqePass(Set<AdvCraftingCPUCluster> clusters) {
            return AqeCpuClusterDiscovery.collect(grid(), clusters, link -> { });
        }
    }

    /** ブロックとブロックエンティティだけを返す代役のサーバーワールド（コンストラクタは通さない）。 */
    static final class World extends ServerLevel {
        private Map<BlockPos, BlockEntity> entities;
        private Map<BlockPos, BlockState> states;

        @SuppressWarnings("DataFlowIssue")
        private World() {
            super(null, null, null, null, null, null, null, false, 0L, null, false, null);
        }

        static World create() throws ReflectiveOperationException {
            World world = allocate(World.class);
            world.entities = new HashMap<>();
            world.states = new HashMap<>();
            return world;
        }

        <T extends AdvCraftingBlockEntity> T place(BlockPos pos, Class<T> entityType,
                Class<? extends AAEAbstractCraftingUnitBlock<?>> blockType) throws Exception {
            return place(pos, entityType, blockType, unitTypeOf(blockType));
        }

        <T extends AdvCraftingBlockEntity> T place(BlockPos pos, Class<T> entityType,
                Class<? extends AAEAbstractCraftingUnitBlock<?>> blockType,
                AAECraftingUnitType unitType) throws Exception {
            AAEAbstractCraftingUnitBlock<?> block = allocate(blockType);
            setField(AAEAbstractCraftingUnitBlock.class, block, "type", unitType);
            BlockState state = allocate(BlockState.class);
            setField(StateHolder.class, state, "owner", (Block) block);
            T entity = allocate(entityType);
            setField(BlockEntity.class, entity, "worldPosition", pos.immutable());
            setField(BlockEntity.class, entity, "level", this);
            states.put(pos.immutable(), state);
            entities.put(pos.immutable(), entity);
            return entity;
        }

        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return entities.get(pos);
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            return states.get(pos);
        }

        @Override
        public boolean hasChunkAt(BlockPos pos) {
            return true;
        }

        @Override
        public void blockEntityChanged(BlockPos pos) {
        }
    }

    /** AQE のクラスター Mixin 本体を、指定したブロックエンティティの集まりで動かす。 */
    static class SpecCluster extends AdvCraftingCPUClusterMixin {
        static SpecCluster of(List<AdvCraftingBlockEntity> blockEntities) throws ReflectiveOperationException {
            SpecCluster cluster = allocate(SpecCluster.class);
            setField(AdvCraftingCPUClusterMixin.class, cluster, "blockEntities", new ArrayList<>(blockEntities));
            setField(AdvCraftingCPUClusterMixin.class, cluster, "activeCpus", new HashMap<>());
            return cluster;
        }

        @Override
        public Level getLevel() {
            return null;
        }

        void recalculate() throws ReflectiveOperationException {
            invoke("advancedQuantumEngineering$calculateBigIntegerStorage",
                    new CallbackInfo("recalculateRemainingStorage", true));
        }

        int coprocessors() throws ReflectiveOperationException {
            CallbackInfoReturnable<Integer> cir = new CallbackInfoReturnable<>("getCoProcessors", true);
            Method handler = AdvCraftingCPUClusterMixin.class.getDeclaredMethod(
                    "advancedQuantumEngineering$clampEffectiveCoprocessors", CallbackInfoReturnable.class);
            handler.setAccessible(true);
            handler.invoke(this, cir);
            return cir.getReturnValue();
        }

        void save(CompoundTag data) throws ReflectiveOperationException {
            invoke("advancedQuantumEngineering$saveBigIntegerHost", data, null, new CallbackInfo("writeToNBT", false));
        }

        void load(CompoundTag data) throws ReflectiveOperationException {
            invoke("advancedQuantumEngineering$loadBigIntegerHost", data, null, new CallbackInfo("readFromNBT", false));
        }

        void breakCluster() throws ReflectiveOperationException {
            invoke("advancedQuantumEngineering$closeHostOnBreak", new CallbackInfo("breakCluster", false));
        }

        void destroy() throws ReflectiveOperationException {
            invoke("advancedQuantumEngineering$closeHostOnDestroy", new CallbackInfo("destroy", false));
        }

        private void invoke(String name, Object... args) throws ReflectiveOperationException {
            Class<?>[] types = new Class<?>[args.length];
            for (int i = 0; i < args.length; i++) {
                types[i] = switch (args[i]) {
                    case null -> HolderLookup.Provider.class;
                    case CompoundTag ignored -> CompoundTag.class;
                    default -> CallbackInfo.class;
                };
            }
            Method handler = AdvCraftingCPUClusterMixin.class.getDeclaredMethod(name, types);
            handler.setAccessible(true);
            handler.invoke(this, args);
        }
    }

    /** 形成済みのクラスター（Advanced AE のコンストラクタが作る入れ物だけを持つ）。 */
    private static AdvCraftingCPUCluster formedCluster() throws ReflectiveOperationException {
        AdvCraftingCPUCluster cluster = allocate(AdvCraftingCPUCluster.class);
        setField(AdvCraftingCPUCluster.class, cluster, "activeCpus", new HashMap<>());
        setField(AdvCraftingCPUCluster.class, cluster, "blockEntities", new ArrayList<>());
        return cluster;
    }

    /** ブロックのコンストラクタが {@code super(..., AAECraftingUnitType.X)} へ渡す種類を、バイトコードから読む。 */
    static AAECraftingUnitType unitTypeOf(Class<?> blockType) {
        String resource = "/" + blockType.getName().replace('.', '/') + ".class";
        Set<String> types = new LinkedHashSet<>();
        try (InputStream in = blockType.getResourceAsStream(resource)) {
            assertNotNull(in, resource);
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature,
                        String[] exceptions) {
                    if (!"<init>".equals(name)) {
                        return null;
                    }
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitFieldInsn(int opcode, String owner, String field, String fieldDescriptor) {
                            if (opcode == Opcodes.GETSTATIC
                                    && "net/pedroksl/advanced_ae/common/blocks/AAECraftingUnitType".equals(owner)) {
                                types.add(field);
                            }
                        }
                    };
                }
            }, 0);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        assertEquals(1, types.size(), blockType + " passes one unit type: " + types);
        return AAECraftingUnitType.valueOf(types.iterator().next());
    }

    private static <T> T allocate(Class<T> type) throws ReflectiveOperationException {
        Field theUnsafe = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        Object unsafe = theUnsafe.get(null);
        Method allocate = unsafe.getClass().getMethod("allocateInstance", Class.class);
        return type.cast(allocate.invoke(unsafe, type));
    }

    private static void setField(Class<?> owner, Object target, String name, Object value)
            throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        if (java.lang.reflect.Modifier.isFinal(field.getModifiers())
                && java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
            throw new IllegalStateException("cannot replace static final " + name);
        }
        if (java.lang.reflect.Modifier.isFinal(field.getModifiers())) {
            putFinal(field, target, value);
            return;
        }
        field.set(target, value);
    }

    /** {@code BlockEntity.worldPosition} など final の実体フィールドを、コンストラクタを通さない代役へ入れる。 */
    private static void putFinal(Field field, Object target, Object value) throws ReflectiveOperationException {
        Field theUnsafe = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        Object unsafe = theUnsafe.get(null);
        long offset = (long) unsafe.getClass().getMethod("objectFieldOffset", Field.class).invoke(unsafe, field);
        unsafe.getClass().getMethod("putObject", Object.class, long.class, Object.class)
                .invoke(unsafe, target, offset, value);
    }
}
