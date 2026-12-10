package com.syaru.advancedquantumengineering.integration;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.crafting.CraftingLink;
import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Set;
import java.util.function.Consumer;
import net.pedroksl.advanced_ae.common.cluster.AdvCraftingCPU;
import net.pedroksl.advanced_ae.common.cluster.AdvCraftingCPUCluster;
import net.pedroksl.advanced_ae.common.entities.AdvCraftingBlockEntity;

/**
 * Advanced AE が見落とす量子コンピュータのクラスターを、ネットワークの CPU 一覧へ加える。
 *
 * <p>Advanced AE は {@code CraftingService.updateCPUClusters} の末尾で
 * {@code grid.getMachines(AdvCraftingBlockEntity.class)} からクラスターを集める。AE2 の
 * {@code getMachines} はノード所有者の<strong>クラスの完全一致</strong>で引くため、
 * {@link AdvCraftingBlockEntity} を継承した AQE のブロックエンティティ（3 種のコアなど）は対象外になる。
 * 本家の構造体ブロックで囲めば、その構造体ブロック（完全一致のクラス）経由でクラスターが拾われるが、
 * AQE のコアを 1 個だけ置いた 1×1×1 の量子コンピュータは、形成されても CPU として登録されなかった。</p>
 *
 * <p>ここでは、ネットワークに載っている {@link AdvCraftingBlockEntity} の<strong>サブクラス</strong>を
 * すべて調べ、Advanced AE と同じ手順（クラスターを集合へ加え、実行中 CPU のリンクを登録する）で補う。
 * 既に Advanced AE が加えたクラスターは集合が重複を弾くので、リンクも二重には登録しない。</p>
 */
public final class AqeCpuClusterDiscovery {
    /** Advanced AE の {@code MixinCraftingService} が CraftingService へ足す集合の名前。 */
    static final String ADVANCED_AE_CLUSTER_FIELD = "advancedAE$advCraftingCPUClusters";

    private static volatile Field clusterField;

    private AqeCpuClusterDiscovery() {
    }

    /**
     * CraftingService（Advanced AE の Mixin 適用後）が持つ量子コンピュータのクラスター集合を返す。
     *
     * <p>名前で見つからなければ、{@code Set<AdvCraftingCPUCluster>} 型のフィールドを探す
     * （Mixin が {@code @Unique} の衝突回避で改名した場合）。見つからなければ例外にする:
     * 黙って登録を飛ばすと、AQE のコア単体の量子コンピュータが CPU に現れない原因が隠れるため。</p>
     */
    @SuppressWarnings("unchecked")
    public static Set<AdvCraftingCPUCluster> clusterSet(Object craftingService) {
        Field field = clusterField;
        if (field == null || field.getDeclaringClass() != craftingService.getClass()) {
            field = findClusterField(craftingService.getClass());
            clusterField = field;
        }
        try {
            return (Set<AdvCraftingCPUCluster>) field.get(craftingService);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Cannot read Advanced AE's quantum computer set", e);
        }
    }

    static Field findClusterField(Class<?> owner) {
        Field byType = null;
        for (Field field : owner.getDeclaredFields()) {
            if (ADVANCED_AE_CLUSTER_FIELD.equals(field.getName())) {
                return accessible(field);
            }
            if (byType == null && isClusterSetType(field.getGenericType())) {
                byType = field;
            }
        }
        if (byType == null) {
            throw new IllegalStateException(owner.getName() + " has no Advanced AE quantum computer set");
        }
        return accessible(byType);
    }

    private static boolean isClusterSetType(Type type) {
        return type instanceof ParameterizedType parameterized
                && parameterized.getRawType() == Set.class
                && parameterized.getActualTypeArguments()[0] == AdvCraftingCPUCluster.class;
    }

    private static Field accessible(Field field) {
        field.setAccessible(true);
        return field;
    }

    /**
     * {@code clusters} へ、サブクラスのブロックエンティティが属するクラスターを加える。
     *
     * @param grid     クラスターを探すネットワーク
     * @param clusters Advanced AE がネットワークの量子コンピュータとして扱うクラスターの集合
     * @param links    実行中 CPU のクラフトリンクの登録先（{@code CraftingService.addLink}）
     * @return 新しく加えたクラスターの数
     */
    public static int collect(IGrid grid, Set<AdvCraftingCPUCluster> clusters, Consumer<CraftingLink> links) {
        int added = 0;
        for (Class<?> machineClass : grid.getMachineClasses()) {
            if (!isSubclassMachine(machineClass)) {
                continue;
            }
            for (Object machine : grid.getMachines(machineClass)) {
                AdvCraftingCPUCluster cluster = ((AdvCraftingBlockEntity) machine).getCluster();
                if (cluster != null && clusters.add(cluster)) {
                    added++;
                    registerLinks(cluster, links);
                }
            }
        }
        return added;
    }

    /** 完全一致の {@link AdvCraftingBlockEntity} は Advanced AE 自身が集めるので、サブクラスだけを対象にする。 */
    static boolean isSubclassMachine(Class<?> machineClass) {
        return machineClass != AdvCraftingBlockEntity.class
                && AdvCraftingBlockEntity.class.isAssignableFrom(machineClass);
    }

    private static void registerLinks(AdvCraftingCPUCluster cluster, Consumer<CraftingLink> links) {
        for (AdvCraftingCPU cpu : cluster.getActiveCPUs()) {
            ICraftingLink link = cpu.craftingLogic.getLastLink();
            if (link instanceof CraftingLink craftingLink) {
                links.accept(craftingLink);
            }
        }
    }
}
