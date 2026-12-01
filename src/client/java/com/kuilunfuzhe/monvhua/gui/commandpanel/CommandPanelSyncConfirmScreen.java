package com.kuilunfuzhe.monvhua.gui.commandpanel;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
public final class CommandPanelSyncConfirmScreen extends Screen {
    public CommandPanelSyncConfirmScreen(){super(Component.literal("同步命令面板"));}
    @Override protected void init(){
        CommandPanelSyncManager.Pending p=CommandPanelSyncManager.pending();
        int y=height/2+10;
        addRenderableWidget(Button.builder(Component.literal("同步配置"),b->CommandPanelSyncManager.accept()).bounds(width/2-105,y,100,20).build());
        addRenderableWidget(Button.builder(Component.literal("保留我的配置"),b->CommandPanelSyncManager.reject()).bounds(width/2+5,y,100,20).build());
    }
    @Override public void render(GuiGraphics c,int mx,int my,float d){c.fill(0,0,width,height,0xCC101014); CommandPanelSyncManager.Pending p=CommandPanelSyncManager.pending(); if(p!=null)c.drawCenteredString(font,Component.literal(p.source()+" 请求同步命令面板"),width/2,height/2-25,0xFFFFFFFF); super.render(c,mx,my,d);}
}
