package com.kuilunfuzhe.monvhua.features.forensics.blood;

import com.kuilunfuzhe.monvhua.features.forensics.ForensicConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import java.util.*;

public final class BloodInspection {
    private BloodInspection() {}
    public static List<String> inspect(ServerPlayer player) {
        if (!BloodRules.enabled() || !player.isAlive() || player.isSpectator()) return List.of();
        ServerLevel world = (ServerLevel) player.level();
        Vec3 eye = player.getEyePosition();
        var hit = BloodSurfaceProjection.cast(world, eye, eye.add(player.getViewVector(1).scale(ForensicConfig.current.inspectionDistance)), player);
        if (hit == null) return List.of("此处没有可检查的血迹，请靠近并保持视线无遮挡");
        BloodTraceService.validate(world, hit.getBlockPos());
        var store = BloodTraceStore.get(world);
        var covering = store.at(hit.getBlockPos()).stream().filter(e -> e.patch().face() == hit.getDirection() && e.patch().covers(hit.getLocation())).toList();
        if (!covering.isEmpty() && BloodVisibility.painted(world, covering.getFirst().patch(), hit.getLocation())) return List.of("此处有颜料覆盖，无法直接判断下层痕迹");
        if (covering.isEmpty()) return List.of("此处未发现可检查的血迹");
        if (covering.stream().map(BloodTraceStore.Entry::event).distinct().count() > 1)
            return List.of("多处痕迹重叠，形态与方向难以判断");
        var chosen = covering.getFirst();
        if(BloodVisibility.density(chosen.patch(),hit.getLocation())<255)return List.of("此处存在淡化的血液残留，表面可能经过清洗", "不能据此确定处理者或处理时间");
        if(chosen.patch().kind()==4)return List.of("此处存在条带状接触血痕", "可能由沾血身体移动形成，仅能判断延伸轴向，不能确认搬运者");
        if (chosen.patch().kind() == 3) return List.of("我看到此处存在带血鞋印", "我判断有人接触过血液；我不能仅凭鞋印确认身份");
        if (chosen.patch().kind() == 1) return List.of("此处存在积聚血迹，边缘呈不规则扩展", "仅凭血泊无法确定死亡地点或精确停留时间");
        if (chosen.patch().kind() == 2) return List.of("此处存在断续滴落状血迹", "痕迹可能来自受伤者或被搬运的尸体，单独不能确定搬运者");
        // Only infer an axis from nearby, coplanar, observable dots. No hidden attack vector is exposed.
        List<Vec3> points = new ArrayList<>();
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
            BlockPos pos = hit.getBlockPos().offset(x, y, z);
            if (!world.hasChunkAt(pos)) continue;
            for (var e : store.at(pos)) if (e.event().equals(chosen.event()) && e.patch().face() == hit.getDirection()) {
                if(BloodVisibility.painted(world,e.patch(),e.patch().center())||BloodVisibility.density(e.patch(),e.patch().center())<255)continue;
                Vec3 point = e.patch().center().add(Vec3.atLowerCornerOf(hit.getDirection().getUnitVec3i()).scale(.003));
                if (eye.distanceToSqr(point) <= ForensicConfig.current.inspectionDistance * ForensicConfig.current.inspectionDistance
                        && world.clip(new net.minecraft.world.level.ClipContext(eye, point, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                        net.minecraft.world.level.ClipContext.Fluid.ANY, player)).getType() == net.minecraft.world.phys.HitResult.Type.MISS) points.add(point);
            }
        }
        String direction = "落点不足以判断分布方向";
        if (chosen.directional() && points.size() >= 3) {
            double dx = points.stream().mapToDouble(p -> p.x).max().orElse(0) - points.stream().mapToDouble(p -> p.x).min().orElse(0);
            double dz = points.stream().mapToDouble(p -> p.z).max().orElse(0) - points.stream().mapToDouble(p -> p.z).min().orElse(0);
            if (dx > .3 && dx > dz * 1.8) direction = "落点主要沿东西向展开";
            else if (dz > .3 && dz > dx * 1.8) direction = "落点主要沿南北向展开";
        }
        return List.of("血迹呈散点喷溅状；" + direction, "分布只支持粗略判断，无法据此确定攻击者位置或精确力度");
    }
}
