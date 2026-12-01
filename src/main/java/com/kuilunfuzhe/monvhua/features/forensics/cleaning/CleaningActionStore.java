package com.kuilunfuzhe.monvhua.features.forensics.cleaning;

import com.mojang.serialization.Codec;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Server-only bounded receipt journal, persisted across normal restarts. */
public final class CleaningActionStore extends SavedData {
    public static final Codec<CleaningActionStore> CODEC=CompoundTag.CODEC.xmap(CleaningActionStore::new,s->s.root.copy());
    public static final SavedDataType<CleaningActionStore> TYPE=new SavedDataType<>("monvhua_cleaning_actions",CleaningActionStore::new,CODEC,DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
    private final CompoundTag root;
    public CleaningActionStore(){this(new CompoundTag());}
    private CleaningActionStore(CompoundTag n){root=n;}
    public static CleaningActionStore get(MinecraftServer s){return s.overworld().getDataStorage().computeIfAbsent(TYPE);}
    public CompoundTag get(String id){return root.getCompoundOrEmpty(id);}
    public int size(){return root.keySet().size();}
    public void prune(long now){for(String key:java.util.Set.copyOf(root.keySet()))if(root.getCompoundOrEmpty(key).getLongOr("until",0)<=now){root.remove(key);setDirty();}}
    public void put(String id,String fingerprint,long now,int changed,int visible,int transferred){put(id,fingerprint,now,changed,visible,transferred,0);}
    public void put(String id,String fingerprint,long now,int changed,int visible,int transferred,int skipped){
        var n=new CompoundTag();n.putString("fingerprint",fingerprint);n.putLong("until",now+72000);
        n.putInt("skipped",skipped);n.putInt("changed",changed);n.putInt("visible",visible);n.putInt("transferred",transferred);root.put(id,n);setDirty();
    }
}
