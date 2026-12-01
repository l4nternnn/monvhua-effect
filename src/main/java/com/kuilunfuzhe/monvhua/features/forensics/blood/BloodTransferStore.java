package com.kuilunfuzhe.monvhua.features.forensics.blood;

import com.kuilunfuzhe.monvhua.features.forensics.ForensicConfig;
import com.mojang.serialization.Codec;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import java.util.*;

/** Authoritative finite transfer batches. Public items contain opaque references only. */
public final class BloodTransferStore extends SavedData {
    public static final Codec<BloodTransferStore> CODEC = CompoundTag.CODEC.xmap(BloodTransferStore::new, s -> s.root.copy());
    public static final SavedDataType<BloodTransferStore> TYPE = new SavedDataType<>(
            "monvhua_blood_transfers", BloodTransferStore::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
    private final CompoundTag root;
    public BloodTransferStore() { this(new CompoundTag()); }
    private BloodTransferStore(CompoundTag root) {
        int version = root.getIntOr("version", 1);
        if (version != 1 && version != 2) throw new IllegalStateException("Unsupported transfer version");
        if (root.contains("records") && !(root.get("records") instanceof CompoundTag))
            throw new IllegalStateException("Invalid transfer records");
        this.root = root.copy();
        if (!this.root.contains("records")) this.root.put("records", new CompoundTag());
        for (String id : records().keySet()) {
            if (!(records().get(id) instanceof CompoundTag))
                throw new IllegalStateException("Invalid transfer record");
        }
        // v1 retained only wet balances, so its complete visible-source history is unknowable.
        if (version == 1) {
            for (String id : records().keySet()) {
                CompoundTag n = records().getCompoundOrEmpty(id);
                n.put("residue_sources", summary(n.getIntOr("visible", 0) > 0 ? "unknown" : null));
                n.putLong("revision", 0);
            }
            this.root.putInt("version", 2);
            setDirty();
        }
    }
    public static BloodTransferStore get(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(TYPE); }
    private CompoundTag records() { return root.getCompoundOrEmpty("records"); }
    public CompoundTag record(String id) { return records().getCompoundOrEmpty(id); }
    public boolean reserve(String id) {
        if (id.isEmpty()) return false;
        if (records().contains(id)) return true;
        if (records().keySet().size() >= ForensicConfig.current.transfer.maxTransferRecords) return false;
        CompoundTag n = new CompoundTag(); n.put("batches", new ListTag());
        n.put("residue_sources", new ListTag()); n.putLong("revision", 0);
        records().put(id, n); setDirty(); return true;
    }
    /**
     * Removes a source event and all transferable residue copied from that event.
     * The latter is essential when a player has already stepped away from the
     * blood patch: clearing the patch must not leave stale sole residue behind.
     */
    public void discard(String id) {
        if(id.isEmpty())return;
        CompoundTag sourceRecord=records().getCompoundOrEmpty(id);
        Set<String> legacySources=new HashSet<>();
        for(Tag e:sourceRecord.getListOrEmpty("batches"))
            if(e instanceof CompoundTag b&&!b.contains("origin_event"))legacySources.add(b.getStringOr("source",""));
        boolean dirty=records().contains(id);
        records().remove(id);
        for(String holder:List.copyOf(records().keySet())){
            CompoundTag record=records().getCompoundOrEmpty(holder);
            ListTag batches=record.getListOrEmpty("batches");
            int before=batches.size();int removed=0;
            for(Tag e:batches)if(e instanceof CompoundTag b
                    &&(id.equals(b.getStringOr("origin_event",""))
                    ||(!b.contains("origin_event")&&!b.getStringOr("source","").isEmpty()&&legacySources.contains(b.getStringOr("source","")))))
                removed+=Math.max(0,b.getIntOr("amount",0));
            batches.removeIf(e->e instanceof CompoundTag b
                    &&(id.equals(b.getStringOr("origin_event",""))
                    ||(!b.contains("origin_event")&&!b.getStringOr("source","").isEmpty()&&legacySources.contains(b.getStringOr("source","")))));
            if(batches.size()!=before){
                record.put("batches",batches);
                int visible=Math.max(0,record.getIntOr("visible",0)-removed);
                record.putInt("visible",visible);
                record.put("residue_sources",visible==0?new ListTag():summary("unknown"));
                changed(record);dirty=true;
            }
        }
        if(dirty)setDirty();
    }
    public int visible(String id) { return record(id).getIntOr("visible", 0); }
    /** State revision, not a clock or an evidence-event identifier. */
    public long revision(String id) { return record(id).getLongOr("revision", 0); }
    /** Server-only conservative summary of current visible residue, including dried stains. */
    public String residueSummary(String id) {
        CompoundTag n = record(id);
        if (n.getIntOr("visible", 0) <= 0) return "none";
        ListTag sources = n.getListOrEmpty("residue_sources");
        if (sources.isEmpty()) return "unknown";
        Set<String> found = new HashSet<>();
        for (Tag e : sources) {
            if (!(e instanceof StringTag s) || s.value().isEmpty() || s.value().equals("unknown")) return "unknown";
            found.add(s.value());
        }
        return found.size() == 1 ? found.iterator().next() : "mixed";
    }
    private static ListTag summary(String source) {
        ListTag list = new ListTag();
        if (source != null) list.add(StringTag.valueOf(source));
        return list;
    }
    private void addResidueSource(CompoundTag n, String source) {
        String previous = residueSummaryFor(n);
        if (source.isEmpty()) source = "unknown";
        if (previous.equals("unknown") || source.equals("unknown")) {
            n.put("residue_sources", summary("unknown")); return;
        }
        if (previous.equals("mixed") || source.equals("mixed")) {
            n.put("residue_sources", summary("mixed")); return;
        }
        ListTag sources = n.getListOrEmpty("residue_sources").copy();
        if (!sources.contains(StringTag.valueOf(source))) sources.add(StringTag.valueOf(source));
        n.put("residue_sources", sources.size() > Math.max(1, ForensicConfig.current.transfer.maxSourcesPerHolder)
                ? summary("mixed") : sources);
    }
    private static String residueSummaryFor(CompoundTag n) {
        if (n.getIntOr("visible", 0) <= 0) return "none";
        ListTag sources = n.getListOrEmpty("residue_sources");
        if (sources.isEmpty()) return "unknown";
        for (Tag e : sources) {
            if (!(e instanceof StringTag s) || s.value().isEmpty() || s.value().equals("unknown")) return "unknown";
            if (s.value().equals("mixed")) return "mixed";
        }
        return "known";
    }
    private void changed(CompoundTag n) {
        long revision = n.getLongOr("revision", 0);
        n.putLong("revision", revision < 0 ? 1 : revision == Long.MAX_VALUE ? Long.MAX_VALUE : revision + 1);
        setDirty();
    }
    public int available(String id, long now) {
        return record(id).getListOrEmpty("batches").stream().filter(e -> e instanceof CompoundTag)
                .map(e -> (CompoundTag)e).filter(n -> n.getLongOr("until", 0) > now)
                .mapToInt(n -> Math.max(0, n.getIntOr("amount", 0))).sum();
    }
    public boolean add(String id, String source, int amount, long until, long now) {
        return add(id,source,amount,until,now,"");
    }
    public boolean add(String id, String source, int amount, long until, long now, String originEvent) {
        if (amount <= 0 || until <= now || !reserve(id)) return false;
        String residueSource = source;
        CompoundTag n = record(id); ListTag batches = n.getListOrEmpty("batches");
        batches.removeIf(e -> !(e instanceof CompoundTag b) || b.getLongOr("until", 0) <= now || b.getIntOr("amount", 0) <= 0);
        // Never collapse different event identities to satisfy the bounded batch count.
        // Reject a new identity at capacity; callers retain the untransferred amount.
        if(batches.size()>=ForensicConfig.current.transfer.maxBatchesPerHolder
                &&batches.stream().noneMatch(e->e instanceof CompoundTag b&&originEvent.equals(b.getStringOr("origin_event",""))))return false;
        Set<String> sources = new HashSet<>();
        for (Tag e : batches) if (e instanceof CompoundTag b) sources.add(b.getStringOr("source", "mixed"));
        if (!sources.contains(source) && sources.size() >= ForensicConfig.current.transfer.maxSourcesPerHolder) {
            source = "mixed";
            for (Tag e : batches) if (e instanceof CompoundTag b) b.putString("source", "mixed");
        }
        CompoundTag batch = new CompoundTag(); batch.putString("source", source); batch.putInt("amount", amount); batch.putLong("until", until);
        if(!originEvent.isEmpty())batch.putString("origin_event",originEvent);
        batches.add(batch);
        while (batches.size() > ForensicConfig.current.transfer.maxBatchesPerHolder) {
            int first=-1,second=-1;
            for(int i=0;i<batches.size()&&first<0;i++)for(int j=i+1;j<batches.size();j++)
                if(batches.getCompound(i).orElseThrow().getStringOr("origin_event","").equals(batches.getCompound(j).orElseThrow().getStringOr("origin_event",""))){first=i;second=j;break;}
            if(first<0)throw new IllegalStateException("Transfer batch identity limit exceeded");
            CompoundTag a = batches.getCompound(first).orElseThrow(), b = batches.getCompound(second).orElseThrow();
            a.putString("source", a.getStringOr("source", "").equals(b.getStringOr("source", "")) ? a.getStringOr("source", "mixed") : "mixed");
            a.putInt("amount", a.getIntOr("amount", 0) + b.getIntOr("amount", 0));
            a.putLong("until", Math.min(a.getLongOr("until", 0), b.getLongOr("until", 0))); batches.remove(second);
        }
        addResidueSource(n, residueSource);
        n.put("batches", batches); n.putInt("visible", (int)Math.min(16L, (long)n.getIntOr("visible", 0) + amount)); changed(n); return true;
    }
    public int transfer(String from, String to, int max, int capacity, long now) {
        if (from.equals(to) || max <= 0 || available(from, now) <= 0 || !reserve(to)) return 0;
        int wanted = Math.min(max, Math.max(0, capacity - available(to, now))), moved = 0;
        for (Tag e : record(from).getListOrEmpty("batches")) if (e instanceof CompoundTag b && b.getLongOr("until", 0) > now) {
            int take = Math.min(wanted - moved, Math.max(0, b.getIntOr("amount", 0)));
            if (take > 0 && add(to, b.getStringOr("source", "mixed"), take, b.getLongOr("until", 0), now, b.getStringOr("origin_event", ""))) {
                b.putInt("amount", b.getIntOr("amount", 0) - take); moved += take;
            }
        }
        if (moved > 0) changed(record(from)); return moved;
    }
    /** Terminal traces retain a compact source summary, never a new transferable balance. */
    public String sourceSummary(String id, long now) {
        Set<String> found = new HashSet<>();
        for (Tag e : record(id).getListOrEmpty("batches")) if (e instanceof CompoundTag b
                && b.getLongOr("until", 0) > now && b.getIntOr("amount", 0) > 0) found.add(b.getStringOr("source", "mixed"));
        return found.size() == 1 ? found.iterator().next() : "mixed";
    }
    /** Fractional carry prevents tiny repeated cleans from rounding up whole units. */
    public record Cleaned(int visible, int transferable) {}
    public Cleaned clean(String id, double fraction, long now, boolean apply) {
        if(!Double.isFinite(fraction)||fraction<0||fraction>1)throw new IllegalArgumentException("Invalid fraction");
        CompoundTag original=record(id); if(original.isEmpty()||fraction==0)return new Cleaned(0,0);
        CompoundTag n=original.copy();
        double v=n.getIntOr("visible",0)*fraction+n.getDoubleOr("clean_visible_remainder",0);
        int removed=Math.min(n.getIntOr("visible",0),(int)Math.floor(v+1e-9));
        n.putInt("visible",n.getIntOr("visible",0)-removed);n.putDouble("clean_visible_remainder",n.getIntOr("visible",0)==0?0:v-removed);
        int consumed=0;
        for(Tag e:n.getListOrEmpty("batches"))if(e instanceof CompoundTag b){
            int amount=Math.max(0,b.getIntOr("amount",0));
            double value=amount*fraction+b.getDoubleOr("clean_remainder",0);
            int take=Math.min(amount,(int)Math.floor(value+1e-9));
            b.putInt("amount",amount-take);b.putDouble("clean_remainder",amount==take?0:value-take);
            if(b.getLongOr("until",0)>now)consumed+=take;
        }
        if (n.getIntOr("visible", 0) == 0) n.put("residue_sources", new ListTag());
        else if (removed > 0) n.put("residue_sources", summary("unknown"));
        if(apply && !original.equals(n)){records().put(id,n);changed(n);}
        return new Cleaned(removed,consumed);
    }
    public int consume(String id, int count, long now) {
        int used = 0;
        for (Tag e : record(id).getListOrEmpty("batches")) if (e instanceof CompoundTag b && b.getLongOr("until", 0) > now) {
            int take = Math.min(Math.max(0, count - used), Math.max(0, b.getIntOr("amount", 0)));
            b.putInt("amount", b.getIntOr("amount", 0) - take); used += take;
        }
        if (used > 0) changed(record(id)); return used;
    }
}
