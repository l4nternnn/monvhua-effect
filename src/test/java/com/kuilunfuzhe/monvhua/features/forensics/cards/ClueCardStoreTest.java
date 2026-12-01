package com.kuilunfuzhe.monvhua.features.forensics.cards;

import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ClueCardStoreTest {
    private final UUID a=UUID.randomUUID(),b=UUID.randomUUID(),outsider=UUID.randomUUID();
    private ClueCardStore store(){var s=new ClueCardStore();s.start("trial_1",Map.of(a,"甲",b,"乙"));return s;}
    private static ClueCardStore.Fields fields(String text){return new ClueCardStore.Fields("标题","约 12:00","走廊",text,"");}
    private String create(ClueCardStore s,UUID who){var snapshot=new CompoundTag();snapshot.putIntArray("pixels",new int[]{17,22});var audit=new CompoundTag();audit.putString("hidden_actor","killer");return s.create(who,fields("原始说法"),snapshot,audit);}
    @Test void privateCardsAndAuditNeverLeakThroughSummaries(){var s=store();String id=create(s,a);
        assertFalse(s.readable(b,id));assertTrue(s.summaries(b).isEmpty());assertTrue(s.summaries(outsider).isEmpty());
        assertThrows(IllegalArgumentException.class,()->s.snapshot(b,id));assertThrows(IllegalArgumentException.class,()->s.edit(b,id,0,fields("窜改")));
        assertEquals("原始说法",s.summaries(a).getFirst().fields().event());
    }
    @Test void displayMetadataDistinguishesPrivateLockedPublicAndCopiedCards(){
        var s=store();String original=create(s,a);
        assertFalse(s.summaries(a).getFirst().published());assertFalse(s.summaries(a).getFirst().copy());
        String copy=s.duplicate(a,original);
        s.lock(a,original);s.rememberShare("targeted",b,original);s.openShare(b,"targeted");
        assertTrue(s.summaries(b).getFirst().locked());assertFalse(s.summaries(b).getFirst().published());
        var duplicate=s.summaries(a).stream().filter(c->c.id().equals(copy)).findFirst().orElseThrow();
        assertTrue(duplicate.copy());assertFalse(duplicate.published());
        s.publish(a,copy);assertTrue(s.summaries(b).stream().filter(c->c.id().equals(copy)).findFirst().orElseThrow().published());
        var restored=ClueCardStore.CODEC.parse(NbtOps.INSTANCE,ClueCardStore.CODEC.encodeStart(NbtOps.INSTANCE,s).getOrThrow()).getOrThrow();
        assertEquals(s.summaries(a),restored.summaries(a));
    }
    @Test void copyRetainsOriginalAndPublicVersionCannotBeRewritten(){var s=store();String original=create(s,a),copy=s.duplicate(a,original);
        s.edit(a,copy,0,fields("另一个说法"));assertEquals("原始说法",s.summaries(a).stream().filter(c->c.id().equals(original)).findFirst().orElseThrow().fields().event());
        s.publish(a,copy);assertTrue(s.readable(b,copy));assertFalse(s.readable(b,original));
        assertThrows(IllegalArgumentException.class,()->s.edit(a,copy,1,fields("事后替换")));
        var pixels=s.snapshot(a,copy);pixels.putIntArray("pixels",new int[]{999});assertArrayEquals(new int[]{17,22},s.snapshot(b,copy).getIntArray("pixels").orElseThrow());
        assertTrue(s.collect(b,copy));assertFalse(s.collect(b,copy));
    }
    @Test void comparisonValidatesBothCardsBeforePublishingAnything(){var s=store();String mine=create(s,a),theirs=create(s,b);
        assertThrows(IllegalArgumentException.class,()->s.compare(a,mine,theirs));assertFalse(s.summaries(a).getFirst().locked());
        String other=s.duplicate(a,mine);s.compare(a,mine,other);assertArrayEquals(new String[]{mine,other},s.latest(b));
        assertTrue(s.summaries(b).stream().filter(c->!c.owned()).allMatch(ClueCardStore.Summary::locked));
    }
    @Test void serializationRestoresLocksCopiesAudienceAndLatestComparison(){var s=store();String first=create(s,a),second=s.duplicate(a,first);s.compare(a,first,second);s.collect(b,first);s.setInBag(a,first,false);
        var encoded=ClueCardStore.CODEC.encodeStart(NbtOps.INSTANCE,s).getOrThrow();var restored=ClueCardStore.CODEC.parse(NbtOps.INSTANCE,encoded).getOrThrow();
        assertArrayEquals(s.latest(b),restored.latest(b));assertEquals(s.summaries(a),restored.summaries(a));assertFalse(restored.inBag(a,first));
        assertThrows(IllegalArgumentException.class,()->restored.edit(a,first,0,fields("重启绕过")));
        assertFalse(restored.collect(b,first));assertThrows(IllegalArgumentException.class,()->restored.start("trial_1",Map.of(a,"甲")));
    }
    @Test void stageAndRevisionAreAuthoritativeAndNewSessionDoesNotExposeOldCards(){var s=store();String id=create(s,a);s.edit(a,id,0,fields("更新"));
        assertThrows(IllegalArgumentException.class,()->s.edit(a,id,0,fields("旧窗口")));s.closeRecording();
        assertThrows(IllegalArgumentException.class,()->create(s,a));assertThrows(IllegalArgumentException.class,()->s.duplicate(a,id));s.edit(a,id,1,fields("已有草稿仍可编辑"));
        s.start("trial_2",Map.of(b,"乙"));assertFalse(s.readable(a,id));assertTrue(s.summaries(b).isEmpty());
    }
    @Test void targetedShowcaseUnlocksOnlyRecipientAndDoesNotExposePrivateSourceOrCopies(){var s=store();String id=create(s,a);s.lock(a,id);s.rememberShare("share1",b,id);
        assertFalse(s.readable(b,id));assertEquals("",s.openShare(outsider,"share1"));assertEquals(id,s.openShare(b,"share1"));assertTrue(s.readable(b,id));assertTrue(s.latest(b)[0].isEmpty());
        assertThrows(IllegalArgumentException.class,()->s.edit(a,id,0,fields("锁后修改")));
        assertThrows(IllegalArgumentException.class,()->s.duplicate(a,id));
        s.publish(b,id);assertTrue(s.summaries(a).stream().filter(c->c.id().equals(id)).findFirst().orElseThrow().locked());
    }
    @Test void importingKnownWoundIsIdempotentAndPublishingOneChildDoesNotExposeSiblings(){var s=store();var snapshot=new CompoundTag();
        String child=s.importWound(a,"corpse/wound1","corpse","遗体甲",fields("伤口一"),snapshot);
        assertEquals(child,s.importWound(a,"corpse/wound1","corpse","遗体甲",fields("重复导入"),snapshot));
        String sibling=s.importWound(a,"corpse/wound2","corpse","遗体甲",fields("伤口二"),snapshot);
        s.publish(a,child);assertEquals(1,s.summaries(b).size());assertEquals("遗体甲",s.summaries(b).getFirst().groupLabel());assertFalse(s.readable(b,sibling));
        assertEquals("伤口一",s.summaries(b).getFirst().fields().event());
        assertThrows(IllegalArgumentException.class,()->s.duplicate(a,child));
        String copy=s.duplicate(a,sibling);assertNotEquals(sibling,copy);assertFalse(s.readable(b,copy));
    }
    @Test void fieldsCannotInjectControlCodesAndCapacityIsEnforced(){var s=store();var sanitized=new ClueCardStore.Fields("A\u0000B§c","x".repeat(60),null,"event","");assertEquals("ABc",sanitized.title());assertEquals(32,sanitized.time().length());assertEquals("",sanitized.place());
        for(int i=0;i<64;i++)create(s,a);assertThrows(IllegalArgumentException.class,()->create(s,a));
    }
    @Test void comparisonHistoryIsOrderedBoundedPersistedAndSessionScoped(){var s=store();String first=create(s,a),second=s.duplicate(a,first);
        assertTrue(s.history(b).isEmpty());
        for(int i=0;i<70;i++)s.compare(a,i%2==0?first:second,i%2==0?second:first);
        var history=s.history(b);assertEquals(64,history.size());assertEquals(7,history.getFirst().number());assertEquals(70,history.getLast().number());
        assertEquals(second,history.getLast().a());assertEquals("甲",history.getLast().presenter());assertTrue(s.history(outsider).isEmpty());
        var restored=ClueCardStore.CODEC.parse(NbtOps.INSTANCE,ClueCardStore.CODEC.encodeStart(NbtOps.INSTANCE,s).getOrThrow()).getOrThrow();
        assertEquals(history,restored.history(b));s.start("trial_2",Map.of(b,"乙"));assertTrue(s.history(b).isEmpty());
    }
    @Test void woundDirectoryUsesImmutableSnapshotPartAfterRenamingAndCopying(){var s=store();var wound=new CompoundTag();wound.putString("part","left_arm");
        var wounds=new ListTag();wounds.add(wound);var body=new CompoundTag();body.put("wounds",wounds);var snapshot=new CompoundTag();snapshot.put("body",body);
        String id=s.importWound(a,"corpse/hit","corpse","遗体",fields("观察"),snapshot);s.edit(a,id,0,new ClueCardStore.Fields("完全改名","","","记录",""));
        String copy=s.duplicate(a,id);s.publish(a,copy);assertEquals("left_arm",s.summaries(b).getFirst().part());
        assertTrue(s.summaries(a).stream().allMatch(c->c.part().equals("left_arm")));assertFalse(s.readable(b,id));
    }

    @Test void constructedSceneIsFrozenPrivateAndRestoredWithoutSpatialAuditLeak(){
        var s=store();var block=new CompoundTag();block.putDouble("x",-.5);var state=new CompoundTag();state.putString("Name","minecraft:grass_block");block.put("state",state);
        var blocks=new ListTag();blocks.add(block);var scene=new CompoundTag();scene.put("blocks",blocks);scene.putBoolean("locked_view",true);scene.putDouble("eye_y",1.5);scene.putDouble("tangent",1.2);
        var snapshot=new CompoundTag();snapshot.put("scene",scene);snapshot.putString("kind","constructed_scene_v2");
        var audit=new CompoundTag();audit.putDouble("camera_x",234);audit.putString("dimension","minecraft:overworld");
        String id=s.create(a,fields("现场"),snapshot,audit);scene.putDouble("eye_y",999);assertThrows(IllegalArgumentException.class,()->s.snapshot(b,id));
        assertEquals(1.5,s.snapshot(a,id).getCompoundOrEmpty("scene").getDoubleOr("eye_y",0));
        String copy=s.duplicate(a,id);s.publish(a,copy);assertFalse(s.readable(b,id));assertEquals(s.snapshot(a,id),s.snapshot(b,copy));assertFalse(s.snapshot(b,copy).contains("camera_x"));
        var restored=ClueCardStore.CODEC.parse(NbtOps.INSTANCE,ClueCardStore.CODEC.encodeStart(NbtOps.INSTANCE,s).getOrThrow()).getOrThrow();
        assertEquals(s.snapshot(b,copy),restored.snapshot(b,copy));assertFalse(restored.readable(outsider,copy));
    }

}
