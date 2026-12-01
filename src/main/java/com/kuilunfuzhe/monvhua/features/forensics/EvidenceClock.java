package com.kuilunfuzhe.monvhua.features.forensics;

import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.ScoreHolder;

/** Read-only snapshot of times:display's clock. Never reconstruct history from current world ticks. */
public final class EvidenceClock {
    private EvidenceClock() {}
    public static boolean master(ServerPlayer player){return player.getTags().contains("master");}
    public static String capture(ServerPlayer player){
        var board=player.getScoreboard();var time=board.getObjective("TimeRun");var days=board.getObjective("Days");
        if(time==null||days==null)return "";
        var holder=ScoreHolder.forNameOnly("GlobalTime");var t=board.getPlayerScoreInfo(holder,time);var d=board.getPlayerScoreInfo(holder,days);
        return t==null||d==null?"":format(t.value(),d.value());
    }
    public static String format(int time,int day){
        if(time<0||time>=43200||day<0)return "";
        int minute=(time/30+360)%1440;
        return String.format(Locale.ROOT,"第%d天 %02d:%02d",day,minute/60,minute%60);
    }
    public static void stamp(CompoundTag record,ServerPlayer player){
        String time=capture(player);if(!time.isEmpty())record.putString("event_time",time);
    }
    public static String describe(String event,String death){
        return (event.isEmpty()?"":"我确认发生时间："+event)+(death.isEmpty()?"":(event.isEmpty()?"":"\n")+"我确认死亡时间："+death);
    }
}
