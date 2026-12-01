package com.kuilunfuzhe.monvhua.features.forensics;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Fullscreen host; world panels share the same presentation and evidence state. */
public final class EvidenceSummaryScreen extends Screen {
    private final EvidencePanel panel;
    public EvidenceSummaryScreen(){this("");}
    public EvidenceSummaryScreen(String corpse){super(Component.literal("案件线索总结"));panel=new EvidencePanel(false,this::onClose,corpse);}
    @Override protected void init(){EvidenceSessionRouter.register(panel);panel.resize(width,height);panel.children().forEach(this::addWidget);}
    @Override public boolean isPauseScreen(){return false;}
    @Override public boolean keyPressed(int key,int scan,int modifiers){return ClueChat.open(this,key,scan)||super.keyPressed(key,scan,modifiers);}
    @Override public void removed(){panel.dispose();}
    @Override public void render(GuiGraphics c,int x,int y,float delta){panel.render(c,x,y,delta);}
    @Override public boolean mouseClicked(double x,double y,int b){return panel.mouseClicked(x,y,b);}
    @Override public boolean mouseReleased(double x,double y,int b){return panel.mouseReleased(x,y,b);}
    @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy){return panel.mouseDragged(x,y,b,dx,dy);}
    @Override public boolean mouseScrolled(double x,double y,double h,double v){return panel.mouseScrolled(x,y,h,v);}
}
