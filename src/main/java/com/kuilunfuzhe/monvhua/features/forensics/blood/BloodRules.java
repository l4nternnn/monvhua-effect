package com.kuilunfuzhe.monvhua.features.forensics.blood;

import com.kuilunfuzhe.monvhua.features.forensics.*;
import net.minecraft.nbt.*;
import java.util.List;

/** Integer game budgets, never physiological volume. The ledger lives only on the server. */
public final class BloodRules {
    public static final List<String> PARTS = List.of("head", "torso", "left_arm", "right_arm", "left_leg", "right_leg");
    private BloodRules() {}
    public static boolean enabled() { return ForensicConfig.current.enabled && ForensicConfig.current.blood.enabled; }
    public static boolean generating() { return enabled() && ForensicConfig.current.blood.generate; }
    public static double factor(WeaponProfiles.Selection selection, String kinds) {
        if (selection != null) return selection.definition().externalBleeding() ? selection.definition().bleedingFactor() : 0;
        return kinds.equals("cut") || kinds.equals("puncture") ? 1 : 0;
    }
    public static int impactCost(double damage, double factor, int remaining) {
        if (!Double.isFinite(damage) || !Double.isFinite(factor) || damage <= 0 || factor <= 0) return 0;
        return Math.max(0, Math.min(remaining, Math.min(24, (int) Math.ceil(Math.min(12, damage) * 2 * factor))));
    }
    public static CompoundTag ledger(CompoundTag life) {
        if (!life.contains("blood")) {
            CompoundTag blood = new CompoundTag();
            blood.putInt("version", 1);
            blood.putInt("impact_remaining", ForensicConfig.current.blood.impactBudget);
            blood.put("recent", new ListTag());
            life.put("blood", blood);
        }
        return life.getCompoundOrEmpty("blood");
    }
    public static void remember(CompoundTag ledger, CompoundTag hit, long now) {
        ListTag recent = ledger.getListOrEmpty("recent");
        recent.removeIf(e -> !(e instanceof CompoundTag c) || now - c.getLongOr("time", 0) >= ForensicConfig.current.blood.recentTicks);
        CompoundTag entry = new CompoundTag();
        entry.putString("id", hit.getStringOr("id", ""));
        entry.putString("part", hit.getStringOr("part", "unknown"));
        entry.putLong("time", now);
        entry.putDouble("weight", hit.getFloatOr("amount", 0) * hit.getDoubleOr("bleeding_factor", 0));
        recent.add(entry);
        while (recent.size() > 256) recent.remove(0);
        ledger.put("recent", recent);
    }
    public static void freeze(CompoundTag corpse, long now, boolean normalGravity) {
        // Missing ledger means a legacy corpse/life: never reconstruct from old wounds.
        if (!corpse.contains("blood")) return;
        CompoundTag ledger = corpse.getCompoundOrEmpty("blood");
        if (ledger.getBooleanOr("pool_initialized", false)) return;
        ledger.putBoolean("pool_initialized", true);
        ledger.putLong("pool_start", now);
        ledger.putBoolean("normal_gravity", normalGravity);
        double[] weights = new double[6];
        for (Tag element : ledger.getListOrEmpty("recent")) if (element instanceof CompoundTag hit) {
            double age = Math.max(0, now - hit.getLongOr("time", now));
            double contribution = Math.max(0, hit.getDoubleOr("weight", 0)) * Math.max(0, 1 - age / ForensicConfig.current.blood.recentTicks);
            if (!Double.isFinite(contribution)) continue;
            int part = PARTS.indexOf(hit.getStringOr("part", "unknown"));
            if (part >= 0) weights[part] += contribution;
            else for (int i = 0; i < 6; i++) weights[i] += contribution / 6;
        }
        double total = java.util.Arrays.stream(weights).sum();
        int budget = normalGravity ? (int) Math.ceil(Math.min(ForensicConfig.current.blood.poolBudget, total * 4)) : 0;
        CompoundTag balances = new CompoundTag();
        int assigned = 0;
        for (int i = 0; i < 6; i++) {
            int amount = total > 0 ? (int) Math.floor(budget * weights[i] / total) : 0;
            balances.putInt(PARTS.get(i), amount); assigned += amount;
        }
        for (int i = 0; assigned < budget; i = (i + 1) % 6) if (weights[i] > 0) {
            balances.putInt(PARTS.get(i), balances.getIntOr(PARTS.get(i), 0) + 1); assigned++;
        }
        ledger.putInt("pool_initial", budget);
        ledger.put("balances", balances);
    }
    public static int remaining(CompoundTag ledger, String part) {
        CompoundTag balances = ledger.getCompoundOrEmpty("balances");
        return part.equals("all") ? PARTS.stream().mapToInt(p -> Math.max(0, balances.getIntOr(p, 0))).sum()
                : PARTS.contains(part) ? Math.max(0, balances.getIntOr(part, 0)) : 0;
    }
    public static void consume(CompoundTag ledger, String part, int amount) {
        CompoundTag balances = ledger.getCompoundOrEmpty("balances");
        for (String p : part.equals("all") ? PARTS : List.of(part)) {
            int available = Math.max(0, balances.getIntOr(p, 0));
            int used = Math.min(available, Math.max(0, amount));
            balances.putInt(p, available - used); amount -= used;
        }
    }
    public static boolean active(CompoundTag ledger, long now) {
        return ledger.getBooleanOr("pool_initialized", false) && ledger.getBooleanOr("normal_gravity", false)
                && now >= ledger.getLongOr("pool_start", now) && now - ledger.getLongOr("pool_start", now) < ForensicConfig.current.blood.poolTicks;
    }
}
