package com.syaru.advancedquantumengineering.integration;

import com.syaru.advancedquantumengineering.AdvancedQuantumEngineering;
import com.syaru.advancedquantumengineering.config.AQEConfig;
import java.lang.reflect.InvocationTargetException;
import java.math.BigInteger;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.fml.ModList;

/** Optional ACO integration loader with no eager reference to ACO classes. */
public final class BigCraftingIntegration {
    public static final String ACO_MODID = "ae2_crafting_optimizer";
    public static final String SUPPORTED_ACO_VERSION_RANGE = "[1.3.0,4.0.0)";
    private static final String ADAPTER_CLASS =
            "com.syaru.advancedquantumengineering.integration.AcoBigCraftingBackend";

    private static volatile boolean initialized;
    private static volatile boolean acoBackendSelected;
    private static volatile boolean acoUnifiedJobs;
    private static volatile AQEBigCraftingBackend backend = new LocalBackend();

    private BigCraftingIntegration() {
    }

    public static synchronized void initialize() {
        if (initialized) {
            return;
        }
        initialized = true;
        if (!ModList.get().isLoaded(ACO_MODID)) {
            AdvancedQuantumEngineering.LOGGER.info(
                    "ACO is not installed; AQE BigInteger cores use the saturated-long fallback");
            return;
        }

        String installed = ModList.get().getModContainerById(ACO_MODID)
                .map(container -> container.getModInfo().getVersion().toString())
                .orElse("unknown");
        if (AcoUnifiedJobs.available()) {
            // ACO runs an order of any size itself as one job on a whole quantum computer; the
            // BigInteger API v3 of ACO 1.x is gone and AQE keeps its local capacity host, whose
            // exact free storage ACO reads to place its jobs.
            acoUnifiedJobs = true;
            boolean capacity = AcoUnifiedJobs.registerCapacityProvider(BigCraftingIntegration::exactFreeStorage);
            AdvancedQuantumEngineering.LOGGER.info(
                    "Detected ACO {} with unified job API v{}; AQE uses its local capacity host, "
                            + "shows ACO's jobs on the quantum computer (exact capacity shared: {})",
                    installed,
                    AcoUnifiedJobs.apiVersion(),
                    capacity);
            return;
        }

        // Forge enforces the optional dependency range from mods.toml when ACO is present.
        // The adapter additionally verifies API_VERSION and every reflected method below.
        AdvancedQuantumEngineering.LOGGER.info(
                "Detected optional ACO {} in supported range {}; validating BigInteger API v3",
                installed,
                SUPPORTED_ACO_VERSION_RANGE);

        try {
            Class<?> adapterType = Class.forName(
                    ADAPTER_CLASS, true, BigCraftingIntegration.class.getClassLoader());
            AQEBigCraftingBackend candidate = (AQEBigCraftingBackend)
                    adapterType.getDeclaredConstructor().newInstance();
            backend = candidate;
            acoBackendSelected = true;
            if (candidate.isAvailable()) {
                AdvancedQuantumEngineering.LOGGER.info(
                        "AQE optional BigInteger backend selected and enabled: {}", candidate.id());
            } else {
                AdvancedQuantumEngineering.LOGGER.warn(
                        "ACO {} is installed, but its BigInteger backend is currently disabled; "
                                + "AQE will use the local fallback until it is enabled",
                        installed);
            }
        } catch (LinkageError | ReflectiveOperationException failure) {
            backend = new LocalBackend();
            acoBackendSelected = false;
            Throwable cause = failure instanceof InvocationTargetException invocation
                    && invocation.getCause() != null
                            ? invocation.getCause()
                            : failure;
            failOrFallback(
                    "Failed to initialize optional ACO BigInteger integration for " + installed,
                    cause);
        } catch (RuntimeException failure) {
            backend = new LocalBackend();
            acoBackendSelected = false;
            failOrFallback(
                    "Failed to initialize optional ACO BigInteger integration for " + installed,
                    failure);
        }
    }

    public static AQEBigCraftingHost createHost(
            Object lifecycleOwner,
            Object backendRegistryOwner,
            BigInteger physicalCapacity,
            CompoundTag savedState) {
        Objects.requireNonNull(lifecycleOwner, "lifecycleOwner");
        Objects.requireNonNull(backendRegistryOwner, "backendRegistryOwner");
        Objects.requireNonNull(physicalCapacity, "physicalCapacity");
        CompoundTag safeSaved = savedState == null ? new CompoundTag() : savedState.copy();
        try {
            // Keep fail-fast initialization inside the restore boundary so a
            // bad optional API cannot abort a block entity carrying opaque NBT.
            initialize();
            if (acoUnifiedJobs && !safeSaved.isEmpty()) {
                // State of the ACO 1.x backend is not migrated to ACO 2: drop it so the cluster's
                // capacity is free again instead of being held by a paused host.
                AdvancedQuantumEngineering.LOGGER.warn(
                        "Dropping saved ACO 1.x big crafting state (backend={}); ACO's unified jobs do not migrate it",
                        AQEBigCraftingHostState.safeBackendHint(safeSaved));
                return backend.create(lifecycleOwner, backendRegistryOwner, physicalCapacity, new CompoundTag());
            }
            if (!safeSaved.isEmpty() && (!acoBackendSelected || !backend.isAvailable())) {
                return pausedHost(
                        physicalCapacity,
                        safeSaved,
                        acoBackendSelected
                                ? PausedOpaqueBigCraftingHost.FailureCategory.BACKEND_DISABLED
                                : PausedOpaqueBigCraftingHost.FailureCategory.ACO_ABSENT);
            }
            return backend.create(
                    lifecycleOwner,
                    backendRegistryOwner,
                    physicalCapacity,
                    safeSaved);
        } catch (RuntimeException | LinkageError failure) {
            AdvancedQuantumEngineering.LOGGER.error(
                    "Optional BigInteger backend failed; preserving its state in PAUSED opaque host",
                    failure);
            return pausedHost(
                    physicalCapacity,
                    safeSaved,
                    failure instanceof LinkageError
                            ? PausedOpaqueBigCraftingHost.FailureCategory.LINKAGE_ERROR
                            : PausedOpaqueBigCraftingHost.FailureCategory.RUNTIME_RESTORE_FAILURE);
        }
    }

    public static boolean isAcoBackendActive() {
        initialize();
        try {
            return acoBackendSelected && backend.isAvailable();
        } catch (RuntimeException | LinkageError failure) {
            return false;
        }
    }

    /** Whether ACO runs unified jobs (API v5 and later) on quantum computers. */
    public static boolean isAcoUnifiedJobsActive() {
        initialize();
        return acoUnifiedJobs;
    }

    /** The exact free storage of a quantum computer with a BigInteger core, for ACO; null otherwise. */
    static BigInteger exactFreeStorage(Object cpu) {
        return cpu instanceof AQEBigIntegerCpuAccess access && access.aqe$hasBigIntegerQuantumCore()
                ? access.aqe$getAvailableCraftingCapacity()
                : null;
    }

    public static String backendId() {
        initialize();
        return backend.id();
    }

    private static void failOrFallback(String message, Throwable failure) {
        if (AQEConfig.failFastOnIntegrationMismatch()) {
            throw new IllegalStateException(message, failure);
        }
        if (failure == null) {
            AdvancedQuantumEngineering.LOGGER.error(message);
        } else {
            AdvancedQuantumEngineering.LOGGER.error(message, failure);
        }
    }

    private static AQEBigCraftingHost pausedHost(
            BigInteger physicalCapacity,
            CompoundTag payload,
            PausedOpaqueBigCraftingHost.FailureCategory category) {
        AdvancedQuantumEngineering.LOGGER.error(
                "AQE host paused as {} while preserving opaque backend payload (backend={})",
                category,
                AQEBigCraftingHostState.safeBackendHint(payload));
        return new PausedOpaqueBigCraftingHost(physicalCapacity, payload, category);
    }

    private static final class LocalBackend implements AQEBigCraftingBackend {
        @Override
        public boolean isAvailable() {
            return true;
        }

        @Override
        public String id() {
            return "aqe:long_fallback";
        }

        @Override
        public AQEBigCraftingHost create(
                Object lifecycleOwner,
                Object backendRegistryOwner,
                BigInteger physicalCapacity,
                CompoundTag savedState) {
            return new LocalBigCraftingHost(physicalCapacity, savedState);
        }
    }
}
