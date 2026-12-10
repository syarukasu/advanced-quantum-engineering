package com.syaru.advancedquantumengineering.mixin;

import com.syaru.advancedquantumengineering.AdvancedQuantumEngineering;
import com.syaru.advancedquantumengineering.config.AQEConfig;
import com.syaru.advancedquantumengineering.integration.AQEBigCraftingHost;
import com.syaru.advancedquantumengineering.integration.AQEBigIntegerCpuAccess;
import com.syaru.advancedquantumengineering.integration.AQEDisplayJobCounts;
import com.syaru.advancedquantumengineering.integration.BigCraftingIntegration;
import com.syaru.advancedquantumengineering.integration.BigIntegerCapacitySnapshot;
import com.syaru.advancedquantumengineering.integration.BigIntegerCapacityMath;
import com.syaru.advancedquantumengineering.integration.BigIntegerStorageProvider;
import com.syaru.advancedquantumengineering.integration.AQEHostSnapshot;
import com.syaru.advancedquantumengineering.integration.AQERevisionMetrics;
import com.syaru.advancedquantumengineering.integration.AQEHostOwnerToken;
import com.syaru.advancedquantumengineering.integration.AQEHostRegistration;
import com.syaru.advancedquantumengineering.integration.AqePhysicalExecution;
import com.syaru.advancedquantumengineering.integration.AcoUnifiedJobs;
import com.syaru.advancedquantumengineering.integration.BidirectionalClusterAccountant;
import com.syaru.advancedquantumengineering.integration.AqeExactCpuAccess;
import com.syaru.advancedquantumengineering.integration.AqeClusterFields;
import appeng.crafting.CraftingPlan;
import appeng.crafting.execution.CraftingSubmitResult;
import appeng.api.stacks.KeyCounter;
import net.pedroksl.advanced_ae.common.logic.AdvCraftingCPULogic;
import org.spongepowered.asm.mixin.injection.Redirect;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingSubmitResult;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.IGrid;
import java.math.BigInteger;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.pedroksl.advanced_ae.common.cluster.AdvCraftingCPU;
import net.pedroksl.advanced_ae.common.cluster.AdvCraftingCPUCluster;
import net.pedroksl.advanced_ae.common.entities.AdvCraftingBlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = AdvCraftingCPUCluster.class, remap = false)
public abstract class AdvCraftingCPUClusterMixin implements AQEBigIntegerCpuAccess {
    @Unique
    private static final String AQE_BIG_HOST_NBT = "aqeBigCraftingHost";

    @Shadow
    private int accelerator;

    @Shadow
    private int acceleratorMultiplier;

    @Shadow
    @Final
    private List<AdvCraftingBlockEntity> blockEntities;

    @Shadow
    private long storage;

    @Shadow
    private long storageMultiplier;

    @Shadow
    private long remainingStorage;

    @Shadow
    public abstract Level getLevel();

    @Shadow
    @Final
    private HashMap<UUID, AdvCraftingCPU> activeCpus;

    @Unique
    private AQEBigCraftingHost aqe$bigHost;

    @Unique
    private AQEHostRegistration aqe$hostRegistration;

    @Unique
    private long aqe$hostGeneration;

    @Unique
    private BigInteger aqe$physicalCapacity = BigInteger.ZERO;

    @Unique
    private BigInteger aqe$availableCapacity = BigInteger.ZERO;

    @Unique
    private BigInteger aqe$displayTotal = BigInteger.ZERO;

    @Unique
    private BigInteger aqe$displayUsed = BigInteger.ZERO;

    @Unique
    private int aqe$displayActiveJobs;

    @Unique
    private int aqe$displayBigJobs;

    @Unique
    private BigIntegerCapacitySnapshot aqe$displaySnapshot = BigIntegerCapacitySnapshot.zero();

    @Unique
    private long aqe$structureRevision = 1L;

    @Unique
    private long aqe$activeCpuRevision = 1L;

    @Unique
    private long aqe$hostRevision = 1L;

    @Unique
    private long aqe$cachedStructureRevision;

    @Unique
    private long aqe$reconciledStructureRevision;

    @Unique
    private long aqe$reconciledCpuRevision;

    @Unique
    private boolean aqe$structureDirty = true;

    @Unique
    private BigInteger aqe$cachedStorageContributions = BigInteger.ZERO;

    @Unique
    private BigInteger aqe$cachedStorageMultipliers = BigInteger.ZERO;

    @Unique
    private BigInteger aqe$cachedPhysicalCapacity = BigInteger.ZERO;

    @Unique
    private long aqe$cachedEffectiveCoprocessors;

    @Unique
    private boolean aqe$cachedHasBigCore;

    @Unique
    private AQEHostSnapshot aqe$latestHostSnapshot;

    @Unique
    private boolean aqe$reportedOverbookedDisplayLedger;

    @Unique
    private AqePhysicalExecution.Submission aqe$pendingSubmission;

    @Unique
    private int aqe$ownExactJobs;

    /** Merges the sub-CPU reservations with ACO's unified jobs (API v5), each job id once. */
    @Unique
    private BidirectionalClusterAccountant aqe$accountant;

    @Unique
    private BidirectionalClusterAccountant aqe$accountant() {
        if (aqe$accountant == null) {
            aqe$accountant = new BidirectionalClusterAccountant();
        }
        return aqe$accountant;
    }

    /** ACO's reservations at the last reconcile: a change (a job submitted or ended) reconciles again. */
    @Unique
    private Map<UUID, BigInteger> aqe$reconciledAcoReservations = Map.of();

    @Inject(method = "submitJob", at = @At("HEAD"), cancellable = true)
    private void aqe$prepareExactSubmission(IGrid grid, ICraftingPlan plan, IActionSource source,
            ICraftingRequester requester, CallbackInfoReturnable<ICraftingSubmitResult> cir) {
        aqe$pendingSubmission = null;
        if (!((AdvCraftingCPUCluster) (Object) this).isActive()) return;
        try {
            var prepared = AqePhysicalExecution.prepare(plan, UUID.randomUUID(), grid, getLevel(), source);
            if (prepared == null) return;
            if (requester != null && prepared.physical() != null) {
                throw new IllegalArgumentException("exact physical requests currently require a player order");
            }
            if (prepared.bytes().compareTo(aqe$getAvailableCraftingCapacity()) > 0) {
                cir.setReturnValue(CraftingSubmitResult.CPU_TOO_SMALL);
                return;
            }
            aqe$pendingSubmission = prepared;
        } catch (RuntimeException | LinkageError failure) {
            AdvancedQuantumEngineering.LOGGER.warn("AQE declined an exact job before input transfer: {}",
                    failure.toString());
            cir.setReturnValue(CraftingSubmitResult.INCOMPLETE_PLAN);
        }
    }

    @Redirect(method = "submitJob", at = @At(value = "INVOKE",
            target = "Lappeng/api/networking/crafting/ICraftingPlan;bytes()J"))
    private long aqe$useApprovedCapacityFacade(ICraftingPlan plan) {
        // Issue #33: only an exact-capacity-approved order bypasses the long gate.
        return aqe$pendingSubmission == null ? plan.bytes() : 1L;
    }

    @Redirect(method = "submitJob", at = @At(value = "INVOKE",
            target = "Lnet/pedroksl/advanced_ae/common/logic/AdvCraftingCPULogic;trySubmitJob(Lappeng/api/networking/IGrid;Lappeng/api/networking/crafting/ICraftingPlan;Lappeng/api/networking/security/IActionSource;Lappeng/api/networking/crafting/ICraftingRequester;)Lappeng/api/networking/crafting/ICraftingSubmitResult;"))
    private ICraftingSubmitResult aqe$submitApprovedJob(AdvCraftingCPULogic logic, IGrid grid,
            ICraftingPlan plan, IActionSource source, ICraftingRequester requester) {
        var prepared = aqe$pendingSubmission;
        if (prepared == null) return logic.trySubmitJob(grid, plan, source, requester);
        try {
            boolean physical = prepared.physical() != null;
            CraftingPlan facade = new CraftingPlan(plan.finalOutput(), 1L, false, plan.multiplePaths(),
                    physical ? new KeyCounter() : plan.usedItems(),
                    physical ? new KeyCounter() : plan.emittedItems(), new KeyCounter(),
                    physical ? Map.of() : plan.patternTimes());
            var result = logic.trySubmitJob(grid, facade, source, requester);
            if (result.successful()) {
                ((AqeExactCpuAccess) logic).aqe$installExactSubmission(prepared);
                advancedQuantumEngineering$markActiveCpuDirty();
            }
            return result;
        } finally {
            aqe$pendingSubmission = null;
        }
    }

    @ModifyConstant(method = "addBlockEntity", constant = @Constant(intValue = 16))
    private int advancedQuantumEngineering$raiseSingleUnitThreadLimit(int original) {
        return Math.max(original, AQEConfig.getMaxSingleUnitCoprocessors());
    }

    @Inject(method = "addBlockEntity", at = @At("TAIL"))
    private void advancedQuantumEngineering$repairOverflowedState(
            AdvCraftingBlockEntity blockEntity,
            CallbackInfo ci) {
        // 構造が変わった時だけ次回の読み取りで全ブロックを再走査する。
        advancedQuantumEngineering$markStructureDirty();
    }

    @Inject(method = "getCoProcessors", at = @At("HEAD"), cancellable = true)
    private void advancedQuantumEngineering$clampEffectiveCoprocessors(
            CallbackInfoReturnable<Integer> cir) {
        long effective = advancedQuantumEngineering$recalculateCoprocessorState();
        cir.setReturnValue((int) effective);
    }

    @Inject(method = "recalculateRemainingStorage", at = @At("HEAD"), cancellable = true)
    private void advancedQuantumEngineering$calculateBigIntegerStorage(CallbackInfo ci) {
        advancedQuantumEngineering$recalculateStorageState();
        ci.cancel();
    }

    @Inject(method = "writeToNBT", at = @At("RETURN"))
    private void advancedQuantumEngineering$saveBigIntegerHost(CompoundTag data, HolderLookup.Provider registries, CallbackInfo ci) {
        AQEBigCraftingHost host = aqe$bigHost;
        if (host != null && host.hasPersistentState()) {
            data.put(AQE_BIG_HOST_NBT, host.save());
        }
    }

    @Inject(method = "readFromNBT", at = @At("RETURN"))
    private void advancedQuantumEngineering$loadBigIntegerHost(CompoundTag data, HolderLookup.Provider registries, CallbackInfo ci) {
        // NBT復元後は構造値とCPU予約を同じ世代から再計算する。
        advancedQuantumEngineering$markStructureDirty();
        advancedQuantumEngineering$markActiveCpuDirty();
        CompoundTag saved = data.contains(AQE_BIG_HOST_NBT, Tag.TAG_COMPOUND)
                ? data.getCompound(AQE_BIG_HOST_NBT).copy()
                : new CompoundTag();
        advancedQuantumEngineering$replaceHost(saved, aqe$calculatePhysicalCapacity());
        advancedQuantumEngineering$recalculateStorageState();
    }

    @Inject(method = "destroy", at = @At("HEAD"))
    private void advancedQuantumEngineering$closeHostOnDestroy(CallbackInfo ci) {
        advancedQuantumEngineering$closeHost();
    }

    @Inject(method = "breakCluster", at = @At("HEAD"))
    private void advancedQuantumEngineering$closeHostOnBreak(CallbackInfo ci) {
        advancedQuantumEngineering$closeHost();
    }

    @Override
    public boolean aqe$hasBigIntegerQuantumCore() {
        advancedQuantumEngineering$ensureStructureAggregates();
        return aqe$cachedHasBigCore;
    }

    @Override
    public BigInteger aqe$getPhysicalCraftingCapacity() {
        advancedQuantumEngineering$ensureStructureAggregates();
        return aqe$cachedPhysicalCapacity;
    }

    @Override
    public BigInteger aqe$getReservedCraftingCapacity() {
        advancedQuantumEngineering$recalculateStorageState();
        return aqe$latestHostSnapshot == null
                ? BigInteger.ZERO
                : aqe$latestHostSnapshot.reserved();
    }

    @Override
    public BigInteger aqe$getAvailableCraftingCapacity() {
        advancedQuantumEngineering$recalculateStorageState();
        return aqe$latestHostSnapshot == null
                ? aqe$availableCapacity
                : aqe$latestHostSnapshot.available();
    }

    @Override
    public synchronized BigIntegerCapacitySnapshot aqe$getCapacityDisplaySnapshot() {
        advancedQuantumEngineering$recalculateStorageState();
        AQEHostSnapshot hostSnapshot = aqe$latestHostSnapshot;
        BigInteger total = hostSnapshot == null ? aqe$physicalCapacity : hostSnapshot.physicalCapacity();
        BigInteger reserved = hostSnapshot == null ? BigInteger.ZERO : hostSnapshot.reserved();
        BigInteger used = reserved;
        // 一度取得した使用中容量から空きを導出し、三値が別時点になる競合を避ける。
        BigInteger available = total.subtract(used);
        if (available.signum() < 0) {
            /*
             * Backendの過剰予約を負の空き容量として同期するとGUI側の三値が破損する。
             * 内部Ledgerには触れず、表示だけを物理上限へ固定し、一度だけ原因を記録する。
             */
            if (!aqe$reportedOverbookedDisplayLedger) {
                aqe$reportedOverbookedDisplayLedger = true;
                AdvancedQuantumEngineering.LOGGER.error(
                        "AQE capacity display detected reservations above physical capacity: total={}, reserved={}, backend={}",
                        total,
                        used,
                        hostSnapshot == null ? "aqe:uninitialized" : hostSnapshot.backendState());
            }
            used = total;
            available = BigInteger.ZERO;
        }
        // ACO's orders run beside the sub-CPUs, not on one: each is a big job and never part of the
        // ordinary count, which then is the sub-CPUs at work. A standard craft that ACO runs on its engine
        // keeps its sub-CPU (and that sub-CPU's storage), so it is counted here once, as ordinary.
        long standardJobsLong = AQEDisplayJobCounts.standard(hostSnapshot, activeCpus.size(),
                BigCraftingIntegration.isAcoUnifiedJobsActive(), aqe$ownExactJobs);
        long bigJobsLong = AQEDisplayJobCounts.big(hostSnapshot, aqe$ownExactJobs,
                Math.max(AcoUnifiedJobs.jobsOn(this), aqe$accountant().bigJobCount()));
        int bigJobs = clampDisplayCount(bigJobsLong);
        // ACO子WindowはBig親Jobの内部実装なので、通常Job件数との二重表示から除外する。
        long combinedJobs = safeDisplayAdd(Math.max(0L, standardJobsLong), bigJobsLong);
        // 異常な外部Backend件数でも表示用intをoverflowさせず、容量会計には影響させない。
        int activeJobs = combinedJobs >= Integer.MAX_VALUE
                ? Integer.MAX_VALUE
                : (int) combinedJobs;

        // 容量が変化した時だけ最大16,384桁の10進変換を行い、通常の画面更新を軽く保つ。
        if (!total.equals(aqe$displayTotal)
                || !reserved.equals(aqe$displayUsed)
                || activeJobs != aqe$displayActiveJobs
                || bigJobs != aqe$displayBigJobs) {
            aqe$displaySnapshot = BigIntegerCapacitySnapshot.capture(
                    total, used, available, activeJobs, bigJobs);
            aqe$displayTotal = total;
            // 比較用にはBackendの生予約値を保持し、同じ破損値で毎画面再変換しない。
            aqe$displayUsed = reserved;
            aqe$displayActiveJobs = activeJobs;
            aqe$displayBigJobs = bigJobs;
        } else {
            // 同じRevisionの表示値はBigIntegerの文字列化を繰り返さない。
            AQERevisionMetrics.recordPresentationReuse();
        }
        return aqe$displaySnapshot;
    }

    @Override
    public String aqe$getBigIntegerBackendId() {
        AQEBigCraftingHost host = aqe$bigHost;
        return host == null ? "aqe:uninitialized" : host.backendId();
    }

    @Unique
    private void advancedQuantumEngineering$recalculateStorageState() {
        aqe$repairUninitializedFields();
        advancedQuantumEngineering$ensureStructureAggregates();
        BigInteger physicalCapacity = AqeClusterFields.orZero(aqe$cachedPhysicalCapacity);

        if (aqe$bigHost == null) {
            advancedQuantumEngineering$replaceHost(new CompoundTag(), physicalCapacity);
        }
        Map<UUID, BigInteger> acoReservations = AcoUnifiedJobs.clusterReservations(this);
        if (aqe$reconciledStructureRevision != aqe$structureRevision
                || aqe$reconciledCpuRevision != aqe$activeCpuRevision
                || !acoReservations.equals(aqe$reconciledAcoReservations)) {
            Map<UUID, BigInteger> reservations = new LinkedHashMap<>();
            int exactJobs = 0;
            for (var entry : activeCpus.entrySet()) {
                AdvCraftingCPU cpu = entry.getValue();
                if (cpu != null && cpu.getAvailableStorage() > 0L) {
                    BigInteger exact = ((AqeExactCpuAccess) cpu.craftingLogic).aqe$exactReservation();
                    reservations.put(entry.getKey(), exact == null
                            ? BigInteger.valueOf(cpu.getAvailableStorage()) : exact);
                    if (exact != null) exactJobs++;
                }
            }
            // ACO's unified jobs run beside the sub-CPUs and reserve the same storage: one ledger, each
            // job id once, so used + free = physical on both sides.
            var accountant = aqe$accountant();
            accountant.reconcile(physicalCapacity, reservations, acoReservations);
            aqe$bigHost.reconcile(physicalCapacity, accountant.mergedReservations());
            aqe$reconciledAcoReservations = acoReservations;
            aqe$ownExactJobs = exactJobs;
            aqe$reconciledStructureRevision = aqe$structureRevision;
            aqe$reconciledCpuRevision = aqe$activeCpuRevision;
            aqe$hostRevision = nextRevision(aqe$hostRevision);
            AQERevisionMetrics.recordReservationRebuild();
            AQERevisionMetrics.recordHostReconcile();
        }
        this.storage = BigIntegerCapacityMath.saturatedLong(
                AqeClusterFields.orZero(aqe$cachedStorageContributions), AQEConfig.MAX_BIG_INTEGER_BITS);
        this.storageMultiplier = BigIntegerCapacityMath.saturatedLong(
                AqeClusterFields.orZero(aqe$cachedStorageMultipliers), AQEConfig.MAX_BIG_INTEGER_BITS);
        AQERevisionMetrics.recordHostSnapshotRead();
        aqe$latestHostSnapshot = aqe$bigHost.snapshot(aqe$hostRevision);
        this.remainingStorage = BigIntegerCapacityMath.saturatedLong(
                aqe$latestHostSnapshot.available(), AQEConfig.MAX_BIG_INTEGER_BITS);
        this.aqe$physicalCapacity = aqe$latestHostSnapshot.physicalCapacity();
        this.aqe$availableCapacity = aqe$latestHostSnapshot.available();
    }

    @Unique
    private synchronized void advancedQuantumEngineering$replaceHost(
            CompoundTag savedState,
            BigInteger physicalCapacity) {
        aqe$repairUninitializedFields();
        AQEHostOwnerToken owner = new AQEHostOwnerToken(
                ++aqe$hostGeneration,
                advancedQuantumEngineering$lifecycleOwner());
        AQEBigCraftingHost replacement = BigCraftingIntegration.createHost(
                owner,
                this,
                AqeClusterFields.orZero(physicalCapacity),
                savedState == null ? new CompoundTag() : savedState);
        AQEHostRegistration replacementRegistration = AQEHostRegistration.open(owner, replacement);
        AQEHostRegistration previousRegistration = aqe$hostRegistration;
        aqe$bigHost = replacement;
        aqe$hostRegistration = replacementRegistration;
        if (previousRegistration != null) {
            previousRegistration.closeForReplacement();
        }
    }

    @Unique
    private synchronized void advancedQuantumEngineering$closeHost() {
        AQEHostRegistration registration = aqe$hostRegistration;
        aqe$hostRegistration = null;
        aqe$bigHost = null;
        if (registration != null) {
            registration.close();
        }
    }

    @Unique
    private Level advancedQuantumEngineering$lifecycleOwner() {
        if (!blockEntities.isEmpty()) {
            Level level = blockEntities.get(0).getLevel();
            if (level != null) {
                return level;
            }
        }
        return getLevel();
    }

    @Unique
    private BigInteger aqe$calculatePhysicalCapacity() {
        advancedQuantumEngineering$ensureStructureAggregates();
        return aqe$cachedPhysicalCapacity;
    }

    @Unique
    private BigInteger aqe$sumStorageContributions() {
        BigInteger total = BigInteger.ZERO;
        for (AdvCraftingBlockEntity blockEntity : blockEntities) {
            BigInteger contribution = blockEntity instanceof BigIntegerStorageProvider provider
                    ? provider.getBigIntegerStorageBytes()
                    : BigInteger.valueOf(Math.max(0L, blockEntity.getStorageBytes()));
            total = BigIntegerCapacityMath.add(
                    total,
                    BigIntegerCapacityMath.checkedNonNegative(
                            contribution,
                            "AQE storage contribution",
                            AQEConfig.MAX_BIG_INTEGER_BITS),
                    "AQE summed storage",
                    AQEConfig.MAX_BIG_INTEGER_BITS);
        }
        return total;
    }

    @Unique
    private BigInteger aqe$sumStorageMultipliers() {
        BigInteger total = BigInteger.ZERO;
        for (AdvCraftingBlockEntity blockEntity : blockEntities) {
            int multiplier = Math.max(0, blockEntity.getStorageMultiplier());
            if (multiplier > 0) {
                total = BigIntegerCapacityMath.add(
                        total,
                        BigInteger.valueOf(multiplier),
                        "AQE summed storage multiplier",
                        AQEConfig.MAX_BIG_INTEGER_BITS);
            }
        }
        return total;
    }

    @Unique
    private long advancedQuantumEngineering$recalculateCoprocessorState() {
        advancedQuantumEngineering$ensureStructureAggregates();
        return aqe$cachedEffectiveCoprocessors;
    }

    @Unique
    private synchronized void advancedQuantumEngineering$markStructureDirty() {
        aqe$repairUninitializedFields();
        // 構造世代を進め、次の参照時だけ容量・加速器を再集計する。
        aqe$structureRevision = nextRevision(aqe$structureRevision);
        aqe$structureDirty = true;
    }

    @Unique
    private synchronized void advancedQuantumEngineering$markActiveCpuDirty() {
        aqe$repairUninitializedFields();
        // CPUの追加・取消後に予約Ledgerを再構築させる。
        aqe$activeCpuRevision = nextRevision(aqe$activeCpuRevision);
    }

    @Unique
    private synchronized void advancedQuantumEngineering$ensureStructureAggregates() {
        aqe$repairUninitializedFields();
        // 構造世代が同じなら、巨大マルチブロックを毎GUI更新で走査しない。
        // 一度も集計していない・集計結果が null の場合は、汚れ印が無くても集計し直す。
        if (AqeClusterFields.aggregatesReusable(
                aqe$structureDirty,
                aqe$cachedStructureRevision,
                aqe$structureRevision,
                aqe$cachedPhysicalCapacity,
                aqe$cachedStorageContributions,
                aqe$cachedStorageMultipliers)) {
            AQERevisionMetrics.recordCoprocessorHotPathReuse();
            return;
        }

        BigInteger storageTotal = BigInteger.ZERO;
        BigInteger multiplierTotal = BigInteger.ZERO;
        long summedAccelerators = 0L;
        long summedMultipliers = 0L;
        boolean hasBigCore = false;
        for (AdvCraftingBlockEntity blockEntity : this.blockEntities) {
            hasBigCore |= blockEntity instanceof BigIntegerStorageProvider;
            BigInteger contribution = blockEntity instanceof BigIntegerStorageProvider provider
                    ? provider.getBigIntegerStorageBytes()
                    : BigInteger.valueOf(Math.max(0L, blockEntity.getStorageBytes()));
            storageTotal = BigIntegerCapacityMath.add(
                    storageTotal,
                    BigIntegerCapacityMath.checkedNonNegative(
                            contribution,
                            "AQE storage contribution",
                            AQEConfig.MAX_BIG_INTEGER_BITS),
                    "AQE summed storage",
                    AQEConfig.MAX_BIG_INTEGER_BITS);
            int multiplier = Math.max(0, blockEntity.getStorageMultiplier());
            if (multiplier > 0) {
                multiplierTotal = BigIntegerCapacityMath.add(
                        multiplierTotal,
                        BigInteger.valueOf(multiplier),
                        "AQE summed storage multiplier",
                        AQEConfig.MAX_BIG_INTEGER_BITS);
            }
            summedAccelerators = safeAddCoprocessors(
                    summedAccelerators, Math.max(0L, blockEntity.getAcceleratorThreads()));
            summedMultipliers = safeAddCoprocessors(
                    summedMultipliers, Math.max(0L, blockEntity.getAccelerationMultiplier()));
        }
        BigInteger physical = multiplierTotal.signum() > 0
                ? BigIntegerCapacityMath.multiply(
                        storageTotal,
                        multiplierTotal,
                        "AQE effective storage",
                        AQEConfig.MAX_BIG_INTEGER_BITS)
                : storageTotal;
        long effective = summedMultipliers > 0L
                ? safeMultiplyCoprocessors(summedAccelerators, summedMultipliers)
                : summedAccelerators;
        this.accelerator = (int) summedAccelerators;
        this.acceleratorMultiplier = (int) summedMultipliers;
        aqe$cachedStorageContributions = storageTotal;
        aqe$cachedStorageMultipliers = multiplierTotal;
        aqe$cachedPhysicalCapacity = physical;
        aqe$cachedEffectiveCoprocessors = effective;
        aqe$cachedHasBigCore = hasBigCore;
        aqe$cachedStructureRevision = aqe$structureRevision;
        aqe$structureDirty = false;
        AQERevisionMetrics.recordStructureScan();
    }

    /**
     * Mixin のフィールド初期化子が実行されていない状態（数値 0・参照 null）を、使える値へ戻す。
     *
     * <p>世代番号 0 は「初期化子が実行されていない」印。構造世代が 0 なら汚れ印も立て、次の参照で必ず集計する。
     * 予約の世代も 1 へ進めるので、記録済み世代（0）と食い違い、最初の参照で必ず予約を突き合わせる。</p>
     */
    @Unique
    private void aqe$repairUninitializedFields() {
        if (aqe$structureRevision == 0L) {
            aqe$structureRevision = AqeClusterFields.FIRST_REVISION;
            aqe$structureDirty = true;
        }
        aqe$activeCpuRevision = AqeClusterFields.liveRevision(aqe$activeCpuRevision);
        aqe$hostRevision = AqeClusterFields.liveRevision(aqe$hostRevision);
        aqe$physicalCapacity = AqeClusterFields.orZero(aqe$physicalCapacity);
        aqe$availableCapacity = AqeClusterFields.orZero(aqe$availableCapacity);
        aqe$displayTotal = AqeClusterFields.orZero(aqe$displayTotal);
        aqe$displayUsed = AqeClusterFields.orZero(aqe$displayUsed);
        if (aqe$displaySnapshot == null) {
            aqe$displaySnapshot = BigIntegerCapacitySnapshot.zero();
        }
        aqe$reconciledAcoReservations = AqeClusterFields.orEmpty(aqe$reconciledAcoReservations);
    }

    @Unique
    private static long nextRevision(long revision) {
        // 最大値到達時も0を予約値にせず、1へ戻して世代の無効値を作らない。0から始めても1になる。
        return AqeClusterFields.nextRevision(revision);
    }

    @Unique
    private static int clampDisplayCount(long value) {
        // GUIの件数だけをintへ収め、BigInteger容量や予約Ledgerは変更しない。
        return value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) Math.max(0L, value);
    }

    @Unique
    private static long safeDisplayAdd(long left, long right) {
        // 表示用ジョブ件数の加算だけを飽和させ、実ジョブの会計は飽和させない。
        if (left > Long.MAX_VALUE - right) {
            return Long.MAX_VALUE;
        }
        return left + right;
    }

    @Inject(method = "submitJob", at = @At("TAIL"), require = 0)
    private void advancedQuantumEngineering$markCpuAdded(
            IGrid grid,
            ICraftingPlan plan,
            IActionSource source,
            ICraftingRequester requester,
            CallbackInfoReturnable<ICraftingSubmitResult> cir) {
        // 新しいCPU予約が追加されたため、次回の容量参照でだけReservationを再構築する。
        advancedQuantumEngineering$markActiveCpuDirty();
    }

    @Inject(method = "cancelJobs", at = @At("TAIL"), require = 0)
    private void advancedQuantumEngineering$markAllCpusChanged(CallbackInfo ci) {
        // 一括取消は複数CPUを変えるため、予約世代を一度だけ進める。
        advancedQuantumEngineering$markActiveCpuDirty();
    }

    @Inject(method = "cancelJob", at = @At("TAIL"), require = 0)
    private void advancedQuantumEngineering$markCpuCancelled(UUID jobId, CallbackInfo ci) {
        // 個別取消後の空き容量を次回参照へ反映する。
        advancedQuantumEngineering$markActiveCpuDirty();
    }

    @Inject(method = "deactivate", at = @At("TAIL"), require = 0)
    private void advancedQuantumEngineering$markCpuDeactivated(UUID jobId, CallbackInfo ci) {
        // 完了・停止でCPUが非アクティブになった場合もReservationを再計算する。
        advancedQuantumEngineering$markActiveCpuDirty();
    }

    @Unique
    private static long safeAddCoprocessors(long left, long right) {
        if (left >= AQEConfig.MAX_SAFE_EFFECTIVE_COPROCESSORS || right <= 0L) {
            return left;
        }
        if (AQEConfig.MAX_SAFE_EFFECTIVE_COPROCESSORS - left < right) {
            return AQEConfig.MAX_SAFE_EFFECTIVE_COPROCESSORS;
        }
        return left + right;
    }

    @Unique
    private static long safeMultiplyCoprocessors(long left, long right) {
        if (left <= 0L || right <= 0L) {
            return 0L;
        }
        if (left >= AQEConfig.MAX_SAFE_EFFECTIVE_COPROCESSORS) {
            return AQEConfig.MAX_SAFE_EFFECTIVE_COPROCESSORS;
        }
        if (left > AQEConfig.MAX_SAFE_EFFECTIVE_COPROCESSORS / right) {
            return AQEConfig.MAX_SAFE_EFFECTIVE_COPROCESSORS;
        }
        return left * right;
    }
}
