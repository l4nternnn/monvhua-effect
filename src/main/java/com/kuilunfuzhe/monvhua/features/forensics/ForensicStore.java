package com.kuilunfuzhe.monvhua.features.forensics;

import com.mojang.serialization.Codec;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;

/** Server-only evidence. Items carry references, never this document. */
public final class ForensicStore extends SavedData {
    public static final Codec<ForensicStore> CODEC = CompoundTag.CODEC.xmap(ForensicStore::new, s -> s.root.copy());
    public static final SavedDataType<ForensicStore> TYPE = new SavedDataType<>(
            "monvhua_forensics", ForensicStore::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
    private final CompoundTag root;
    public ForensicStore() { this(new CompoundTag()); }
    private ForensicStore(CompoundTag root) {
        this.root = root;
        int version = root.getIntOr("schema_version", 1);
        if (version != 1) throw new IllegalStateException("Unsupported forensic store version " + version);
        root.putInt("schema_version", 1);
    }
    public static ForensicStore get(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(TYPE); }
    private CompoundTag section(String name) {
        if (!root.contains(name)) root.put(name, new CompoundTag());
        return root.getCompoundOrEmpty(name);
    }
    public CompoundTag life(UUID player) {
        CompoundTag lives = section("lives");
        if (!lives.contains(player.toString())) {
            CompoundTag life = new CompoundTag();
            life.putString("id", UUID.randomUUID().toString());
            life.putString("victim", player.toString());
            life.put("hits", new ListTag());
            lives.put(player.toString(), life);
            setDirty();
        }
        return lives.getCompoundOrEmpty(player.toString());
    }
    public void append(UUID player, CompoundTag hit) {
        CompoundTag life = life(player);
        ListTag hits = life.getListOrEmpty("hits");
        hits.add(hit);
        // Keep the strongest evidence even when the chronological detail buffer is compacted.
        ListTag candidates = life.contains("inspection_hits") ? life.getListOrEmpty("inspection_hits").copy() : hits.copy();
        if (life.contains("inspection_hits")) candidates.add(hit.copy());
        ListTag strongest = new ListTag();
        for (String part : Forensics.PARTS) for (CompoundTag entry : InspectionRecords.strongest(candidates, part, 3)) strongest.add(entry);
        life.put("inspection_hits", strongest);
        if (hits.size() > ForensicConfig.current.detailedHitLimit) {
            CompoundTag old = hits.getCompound(0).orElseThrow();
            hits.remove(0);
            CompoundTag summary = life.getCompoundOrEmpty("summary");
            String key = old.getStringOr("part", "unknown") + "/" + old.getStringOr("kinds", "unknown");
            summary.putInt(key, summary.getIntOr(key, 0) + 1);
            life.put("summary", summary);
        }
        life.put("hits", hits);
        setDirty();
    }
    public CompoundTag corpse(String id) { return section("corpses").getCompoundOrEmpty(id); }
    /** Append-only bounded post-death history; never rewrites original wounds, death, or blood balances. */
    public boolean appendPostmortem(String id, CompoundTag hit) {
        CompoundTag record = corpse(id);
        if (record.isEmpty() || hit.getStringOr("id", "").isEmpty() || !hit.contains("wound_surface")
                || !Float.isFinite(hit.getFloatOr("amount", 0)) || hit.getFloatOr("amount", 0) <= 0) return false;
        ListTag added = record.getListOrEmpty("postmortem_hits");
        if (added.size() >= PostmortemWounds.MAX_WOUNDS) return false;
        for (Tag e : added) if (e instanceof CompoundTag h && h.getStringOr("id", "").equals(hit.getStringOr("id", ""))) return false;
        CompoundTag copy = hit.copy();
        copy.putBoolean("postmortem", true); copy.remove("death_trigger"); copy.remove("potentially_lethal");
        added.add(copy); record.put("postmortem_hits", added);
        ListTag candidates = record.getListOrEmpty(record.contains("inspection_hits") ? "inspection_hits" : "hits").copy();
        candidates.add(copy.copy());
        ListTag strongest = new ListTag();
        for (String part : Forensics.PARTS) for (CompoundTag h : InspectionRecords.strongest(candidates, part, 3)) strongest.add(h.copy());
        record.put("inspection_hits", strongest); setDirty(); return true;
    }
    public void collect(UUID viewer, String corpseId, String part, List<CompoundTag> records) {
        CompoundTag viewers = section("collections");
        CompoundTag viewerRoot = viewers.getCompoundOrEmpty(viewer.toString());
        CompoundTag corpseRoot = viewerRoot.getCompoundOrEmpty(corpseId);
        ListTag list = new ListTag();
        for (CompoundTag record : records) list.add(record.copy());
        corpseRoot.put(part, list); viewerRoot.put(corpseId, corpseRoot); viewers.put(viewer.toString(), viewerRoot); setDirty();
    }
    public void disclose(UUID viewer, String corpseId, String part, String evidenceId) {
        if(evidenceId==null||evidenceId.isEmpty())return;
        CompoundTag corpse=corpse(corpseId);if(corpse.isEmpty())return;
        CompoundTag found=null;
        for(String bucket:List.of("hits","postmortem_hits")) for(Tag e:corpse.getListOrEmpty(bucket))
            if(e instanceof CompoundTag h&&evidenceId.equals(h.getStringOr("id",""))){found=h.copy();break;}
        if(found==null)return;
        found.putString("disclosed_source","showcase");
        CompoundTag root=section("disclosed");CompoundTag viewerRoot=root.getCompoundOrEmpty(viewer.toString());
        CompoundTag caseRoot=viewerRoot.getCompoundOrEmpty(corpseId);ListTag list=caseRoot.getListOrEmpty(part);
        for(Tag e:list)if(e instanceof CompoundTag h&&evidenceId.equals(h.getStringOr("id","")))return;
        list.add(found);caseRoot.put(part,list);viewerRoot.put(corpseId,caseRoot);root.put(viewer.toString(),viewerRoot);setDirty();
    }
    public List<CompoundTag> disclosed(UUID viewer,String corpseId,String part){
        ListTag list=section("disclosed").getCompoundOrEmpty(viewer.toString()).getCompoundOrEmpty(corpseId).getListOrEmpty(part);
        List<CompoundTag> out=new ArrayList<>();for(Tag e:list)if(e instanceof CompoundTag h)out.add(h.copy());return out;
    }

    public List<CompoundTag> collected(UUID viewer, String corpseId, String part) {
        ListTag list = section("collections").getCompoundOrEmpty(viewer.toString())
                .getCompoundOrEmpty(corpseId).getListOrEmpty(part);
        List<CompoundTag> result = new ArrayList<>();
        for (Tag element : list) if (element instanceof CompoundTag record) result.add(record.copy());
        return result;
    }
    public void observe(UUID viewer, String corpseId, CompoundTag snapshot) {
        CompoundTag viewers = section("observations"), entries = viewers.getCompoundOrEmpty(viewer.toString());
        entries.put(corpseId, snapshot.copy()); viewers.put(viewer.toString(), entries); setDirty();
    }
    public java.util.Set<String> collectedCaseIds(UUID viewer) {
        return java.util.Set.copyOf(section("collections").getCompoundOrEmpty(viewer.toString()).keySet());
    }
    public CompoundTag observations(UUID viewer) {
        return section("observations").getCompoundOrEmpty(viewer.toString()).copy();
    }
    public List<CompoundTag> corpseSnapshots() {
        List<CompoundTag> result = new ArrayList<>();
        CompoundTag corpses = section("corpses");
        for (String id : corpses.keySet()) {
            CompoundTag snapshot = corpses.getCompoundOrEmpty(id).copy();
            snapshot.putString("corpse_id", id);
            result.add(snapshot);
        }
        return result;
    }
    public boolean isCarrier(String id, String part, String token, String location) {
        CompoundTag slot = corpse(id).getCompoundOrEmpty("carriers").getCompoundOrEmpty(part);
        return !token.isEmpty() && !slot.isEmpty() && slot.getStringOr("token", "").equals(token)
                && slot.getStringOr("location", "").equals(location);
    }
    public boolean claimCarrier(String id, String part, String token, String location) {
        CompoundTag corpse = corpse(id);
        if (corpse.isEmpty() || token.isEmpty()) return false;
        CompoundTag carriers = corpse.getCompoundOrEmpty("carriers");
        CompoundTag slot = new CompoundTag(); slot.putString("token", token); slot.putString("location", location);
        carriers.put(part, slot); corpse.put("carriers", carriers); setDirty(); return true;
    }
    public void retireCarrier(String id, String part) {
        CompoundTag corpse = corpse(id);
        if (corpse.isEmpty()) return;
        corpse.getCompoundOrEmpty("carriers").remove(part); setDirty();
    }
    public String freeze(UUID player, String name, String dimension, long tick, double x, double y, double z, String cause) {
        CompoundTag life = life(player);
        String id = life.getStringOr("corpse", "");
        if (!id.isEmpty()) return id;
        id = UUID.randomUUID().toString();
        CompoundTag corpse = life.copy();
        corpse.putString("name", name);
        corpse.putString("dimension", dimension);
        corpse.putLong("death_tick", tick);
        corpse.putString("death_cause", cause);
        corpse.putDouble("x", x); corpse.putDouble("y", y); corpse.putDouble("z", z);
        section("corpses").put(id, corpse);
        life.putString("corpse", id);
        setDirty();
        return id;
    }
    /** Carpet recreates a living player with the same UUID without vanilla respawn. */
    public void ensureLivingLife(UUID player) {
        CompoundTag lives = section("lives");
        CompoundTag previous = lives.getCompoundOrEmpty(player.toString());
        if (previous.contains("corpse") || previous.getBooleanOr("spawn_started", false)) newLife(player);
    }
    public void newLife(UUID player) { section("lives").remove(player.toString()); setDirty(); }
}
