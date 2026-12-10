package com.syaru.advancedquantumengineering.mixin;

import appeng.api.networking.IGrid;
import appeng.me.service.CraftingService;
import com.syaru.advancedquantumengineering.integration.AqeCpuClusterDiscovery;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * AQE のコアだけで形成した量子コンピュータ（本家コアと同じ 1×1×1 単体を含む）を、ネットワークの CPU として登録する。
 *
 * <p>Advanced AE 自身の {@code MixinCraftingService} が {@code updateCPUClusters} の末尾でクラスター集合を
 * 作り直した直後に、取りこぼしたサブクラスのクラスターを加える。優先度を Advanced AE の既定値（1000）より
 * 小さくして同じ RETURN の手前へ後から挿入する。集合は Advanced AE の tick・搬入・ジョブ投入と
 * CPU 一覧（ACO の API v5 も含む）がそのまま使う。</p>
 *
 * <p>集合は Advanced AE の Mixin が足した {@code @Unique} フィールドなので、{@code @Shadow} では参照せず
 * {@link AqeCpuClusterDiscovery#clusterSet(Object)} が型で引く（衝突で改名された場合も追える）。</p>
 */
@Mixin(value = CraftingService.class, remap = false, priority = 900)
public abstract class CraftingServiceAqeClustersMixin {
    @Shadow
    @Final
    private IGrid grid;

    @Inject(method = "updateCPUClusters", at = @At("TAIL"))
    private void aqe$addSubclassClusters(CallbackInfo ci) {
        CraftingService self = (CraftingService) (Object) this;
        AqeCpuClusterDiscovery.collect(grid, AqeCpuClusterDiscovery.clusterSet(self), self::addLink);
    }
}
