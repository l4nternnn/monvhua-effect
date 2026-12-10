package com.kuilunfuzhe.monvhua.features.forensics.cards;

import java.util.*;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.selector.EntitySelectorParser;
import net.minecraft.client.gui.components.Tooltip;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** List left, selected case and actions right. Distribution has its own tab to preserve legibility. */
final class ClueCaseManagerScreen extends ClueFolioScreen {
    private ClueCaseAdmin.State state;private String selected="",notice="",idDraft="",playersDraft="",bagsDraft="",cardsDraft="",previousDraft="",newMembersDraft="",newPlayerDraft="",recipientsDraft="";
    private EditBox idField,playersField,bagsField,cardsField,previousField,newPlayerField;
    private int page,lw,rows;private boolean distribution,membership,pending;
    private EditBox suggestionField;
    private List<Suggestion> choices=List.of();
    private int suggestionX,suggestionY,suggestionWidth;
    ClueCaseManagerScreen(ClueCaseAdmin.State state){super("案件管理册");this.state=state;bagsDraft=""+state.bags();cardsDraft=""+state.cards();}
    private void remember(){if(idField!=null)idDraft=idField.getValue();if(playersField!=null){if(membership)newMembersDraft=playersField.getValue();else if(distribution)recipientsDraft=playersField.getValue();else playersDraft=playersField.getValue();}if(newPlayerField!=null)newPlayerDraft=newPlayerField.getValue();if(bagsField!=null)bagsDraft=bagsField.getValue();if(cardsField!=null)cardsDraft=cardsField.getValue();if(previousField!=null)previousDraft=previousField.getValue();}
    void receive(ClueCaseAdmin.State next){remember();state=next;pending=false;notice=next.notice();if(!selected.isEmpty()&&entry()==null)selected="";rebuild();}
    private ClueCardStore.CaseEntry entry(){return state.cases().stream().filter(e->e.id().equals(selected)).findFirst().orElse(null);}
    @Override protected void init(){rebuild();}
    private EditBox field(String value,int x,int y,int w,int max){var f=new EditBox(font,x,y,Math.max(30,w),18,Component.empty());f.setMaxLength(max);f.setValue(value);f.setEditable(!pending);addRenderableWidget(f);return f;}
    private void select(String id){remember();selected=id;idDraft=id;if(idField!=null)idField.setValue(id);notice="";rebuild();}
    private void switchTab(boolean members,boolean supplies){
        remember();
        playersField=null;
        membership=members;
        distribution=supplies;
        rebuild();
    }
    private void submit(String op){
        if(pending)return;remember();int bags=state.bags(),cards=state.cards();
        if(distribution&&!op.equals("list"))try{bags=Integer.parseInt(bagsDraft);cards=Integer.parseInt(cardsDraft);if(bags<1||bags>64||cards<1||cards>64)throw new NumberFormatException();}catch(NumberFormatException e){notice="数量须为 1 至 64 的整数";return;}
        String id=op.equals("add")||op.equals("open")||op.equals("close")?idDraft.strip():selected;
        String target = switch(op) {
            case "members" -> newMembersDraft;
            case "rebind" -> newPlayerDraft;
            case "give_bags", "give_cards" -> recipientsDraft;
            default -> playersDraft;
        };
        if ((op.equals("members") || op.equals("rebind")) && target.isBlank()) {
            notice = "请指定新参与者或新玩家";
            return;
        }
        pending=true;ClueCaseManagerClient.request(new ClueCaseAdmin.Request(op,id,target.strip(),bags,cards,state.revision(),previousDraft.strip()));rebuild();
    }
    private void remove(){remember();String id=selected;if(id.isEmpty())return;minecraft.setScreen(new ClueCardConfirmScreen(this,"删除案件","确认删除","删除后无法恢复", "删除案件 "+id+" 及其全部线索卡和比较记录？此操作不可恢复。",()->{selected=id;submit("delete");}));}
    private void rebuild(){
        remember();idField=playersField=bagsField=cardsField=previousField=newPlayerField=null;clearWidgets();layout(740,410);lw=Math.max(108,fw*30/100);rows=Math.max(1,(fh-114)/23);int x=fx+lw+14,w=fw-lw-28;
        suggestionField=null;choices=List.of();
        button("刷新",fx+fw-122,fy+6,52,()->submit("list")).active=!pending;button("关闭",fx+fw-64,fy+6,52,this::onClose).active=!pending;
        int max=Math.max(0,(state.cases().size()-1)/rows);page=Math.min(page,max);
        for(int i=0;i<rows&&page*rows+i<state.cases().size();i++){var e=state.cases().get(page*rows+i);button((e.id().equals(selected)?"· ":"")+(e.open()?"[开] ":"[关] ")+e.id(),fx+10,fy+60+i*23,lw-20,()->select(e.id())).active=!pending;}
        button("‹",fx+10,fy+fh-43,24,()->{page=Math.max(0,page-1);rebuild();}).active=!pending;button("›",fx+40,fy+fh-43,24,()->{page=Math.min(max,page+1);rebuild();}).active=!pending;
        int tabW=(w-12)/3;
        button(!distribution&&!membership?"· 案件":"案件",x,fy+48,tabW,()->switchTab(false,false)).active=!pending;
        button(membership?"· 参与者":"参与者",x+tabW+6,fy+48,tabW,()->switchTab(true,false)).active=!pending;
        button(distribution?"· 发放":"发放",x+2*(tabW+6),fy+48,tabW,()->switchTab(false,true)).active=!pending;
        if(membership){
            previousField=field(previousDraft,x+60,fy+76,w-60,40);
            playersField=selector(newMembersDraft,x+60,fy+99,w-60,false);
            newPlayerField=selector(newPlayerDraft,x+60,fy+122,w-60,false);
            button("添加参与者",x,fy+145,(w-6)/2,()->submit("members")).active=!pending&&entry()!=null;
            button("接续原身份",x+(w+6)/2,fy+145,(w-6)/2,()->{remember();minecraft.setScreen(new ClueCardConfirmScreen(this,"接续参与者身份","确认接续","将原参与者的线索和权限转交给指定玩家","将案件 "+selected+" 中的 "+previousDraft+" 接续给 "+newPlayerDraft+"？",()->submit("rebind")));}).active=!pending&&entry()!=null;
        }else if(!distribution){
            idField=field(idDraft,x+48,fy+78,w-48,40);playersField=selector(playersDraft,x+48,fy+106,w-48,true);
            int bw=(w-18)/4,y=fy+137;var e=entry();
            button("添加",x,y,bw,()->submit("add")).active=!pending;
            button("开启",x+bw+6,y,bw,()->submit("open")).active=!pending;
            button("关闭",x+2*(bw+6),y,bw,()->submit("close")).active=!pending&&state.cases().stream().anyMatch(ClueCardStore.CaseEntry::open);
            button("删除",x+3*(bw+6),y,bw,this::remove).active=!pending&&e!=null;
        }else{
            playersField=selector(recipientsDraft,x+48,fy+78,w-48,true);bagsField=field(bagsDraft,x+80,fy+106,w-80,2);cardsField=field(cardsDraft,x+80,fy+134,w-80,2);
            int bw=(w-12)/3;boolean open=state.cases().stream().anyMatch(ClueCardStore.CaseEntry::open);
            button("保存默认",x,fy+166,bw,()->submit("defaults")).active=!pending;
            button("发放卡袋",x+bw+6,fy+166,bw,()->submit("give_bags")).active=!pending&&open;
            button("发放空白卡",x+2*(bw+6),fy+166,bw,()->submit("give_cards")).active=!pending&&open;
        }
        var current = entry();
        if (current != null && !distribution) {
            int listY = Math.min(fy+181, fy+fh-37);
            button("参与者名单 ("+current.players().size()+"/"+ClueCardStore.MAX_PARTICIPANTS+")",x,listY,w,
                ()->minecraft.setScreen(new ParticipantList(current.players(),membership))).active=!pending;
        }
    }

    private EditBox selector(String value,int x,int y,int w,boolean defaultAll) {
        var box = field(value,x,y,w,256);
        box.setTooltip(Tooltip.create(Component.literal("玩家名或选择器，Tab 补全")));
        if (defaultAll) box.setHint(Component.literal("@a"));
        return box;
    }

    private List<Suggestion> suggestions(EditBox field) {
        if (field == null || minecraft.getConnection() == null || pending) return List.of();
        String text = field.getValue().substring(0,field.getCursorPosition());
        var reader = new StringReader(text);
        var parser = new EntitySelectorParser(reader,true);
        try { parser.parse(); } catch (CommandSyntaxException ignored) {}
        var result = parser.fillSuggestions(new SuggestionsBuilder(text,0),builder ->
            SharedSuggestionProvider.suggest(minecraft.getConnection().getOnlinePlayers().stream()
                .map(info -> info.getProfile().getName()),builder)).join();
        return result.getList().stream().filter(s -> !s.apply(text).equals(text)).limit(5).toList();
    }

    private void applySuggestion(EditBox field,Suggestion suggestion) {
        String value=field.getValue();
        int cursor=field.getCursorPosition();
        String completed=suggestion.apply(value.substring(0,cursor));
        field.setValue(completed+value.substring(cursor));
        field.setCursorPosition(completed.length());
        choices=List.of();
    }

    @Override public boolean mouseClicked(double x,double y,int button) {
        int row=(int)((y-suggestionY)/13);
        if(button==0 && suggestionField!=null && getFocused()==suggestionField
                && x>=suggestionX && x<suggestionX+suggestionWidth
                && y>=suggestionY && row<choices.size()) {
            applySuggestion(suggestionField,choices.get(row));
            return true;
        }
        return super.mouseClicked(x,y,button);
    }

    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if (key == GLFW.GLFW_KEY_TAB && getFocused() instanceof EditBox field
                && (field == playersField || field == newPlayerField)) {
            var suggestions = suggestions(field);
            if (!suggestions.isEmpty()) {
                applySuggestion(field,suggestions.getFirst());
                return true;
            }
        }
        return super.keyPressed(key,scan,modifiers);
    }

    private void renderSuggestions(GuiGraphics graphics,int mx,int my) {
        suggestionField=null;
        choices=List.of();
        if (!(getFocused() instanceof EditBox field) || (field!=playersField && field!=newPlayerField)
                || field.getValue().isBlank()) return;
        var found=suggestions(field);
        if(found.isEmpty())return;
        suggestionField=field;
        choices=found;
        suggestionX=field.getX();
        suggestionWidth=field.getWidth();
        int panelHeight=choices.size()*13;
        suggestionY=Math.min(field.getY()+field.getHeight(),height-panelHeight);
        String prefix=field.getValue().substring(0,field.getCursorPosition());
        for(int i=0;i<choices.size();i++){
            int y=suggestionY+i*13;
            boolean hovered=mx>=suggestionX && mx<suggestionX+suggestionWidth && my>=y && my<y+13;
            graphics.fill(suggestionX,y,suggestionX+suggestionWidth,y+13,hovered?0xffd2c4a3:0xffbaaa86);
            line(graphics,choices.get(i).apply(prefix),suggestionX+3,y+2,suggestionWidth-6,INK);
        }
    }

    private final class ParticipantList extends ClueFolioScreen {
        private final List<String> names;
        private final boolean pickPrevious;
        private int listPage,pageSize;

        ParticipantList(List<String> names,boolean pickPrevious) {
            super("参与者名单");
            this.names=List.copyOf(names);
            this.pickPrevious=pickPrevious;
        }

        @Override protected void init() {
            clearWidgets();
            layout(480,360);
            pageSize=Math.max(1,(fh-80)/20);
            int last=(names.size()-1)/pageSize;
            listPage=Math.clamp(listPage,0,Math.max(0,last));
            int start=listPage*pageSize;
            for(int i=0;i<pageSize&&start+i<names.size();i++){
                String name=names.get(start+i);
                if(pickPrevious)button(name,fx+12,fy+36+i*20,fw-24,()->{
                    previousDraft=name;
                    if(previousField!=null)previousField.setValue(name);
                    onClose();
                });
            }
            button("‹",fx+12,fy+fh-27,24,()->{listPage--;init();}).active=listPage>0;
            button("›",fx+42,fy+fh-27,24,()->{listPage++;init();}).active=listPage<last;
            button("返回",fx+fw-56,fy+fh-27,44,this::onClose);
        }

        @Override public void onClose(){minecraft.setScreen(ClueCaseManagerScreen.this);}

        @Override public void render(GuiGraphics graphics,int mx,int my,float delta) {
            background(graphics,"");
            int start=listPage*pageSize;
            if(!pickPrevious)for(int i=0;i<pageSize&&start+i<names.size();i++){
                line(graphics,names.get(start+i),fx+16,fy+40+i*20,fw-32,INK);
            }
            line(graphics,(listPage+1)+" / "+Math.max(1,(names.size()+pageSize-1)/pageSize),fx+74,fy+fh-22,60,INK);
            super.render(graphics,mx,my,delta);
        }
    }

    @Override public void onClose(){if(!pending)super.onClose();}
    @Override public void render(GuiGraphics c,int mx,int my,float delta){
        background(c,"关闭收回物资 · 开启归还在线老玩家");int x=fx+lw+14,w=fw-lw-28;
        line(c,"案件目录",fx+12,fy+48,lw-24,INK);c.fill(fx+lw,fy+48,fx+lw+1,fy+fh-25,BRASS);
        if(membership){
            line(c,"原参与者",x,fy+81,58,INK);
            line(c,"新参与者",x,fy+104,58,INK);
            line(c,"新玩家",x,fy+127,58,INK);
        }
        else if(distribution){line(c,"接收者",x,fy+83,46,INK);line(c,"卡袋 / 每人",x,fy+111,78,INK);line(c,"空白卡 / 每人",x,fy+139,78,INK);}
        else{line(c,"编号",x,fy+83,46,INK);line(c,"参与者",x,fy+111,46,INK);
            if(fh>=215)line(c,"编号留空：自动命名或关闭当前案件",x,fy+164,w,INK);

        }
        super.render(c,mx,my,delta);status(c,pending?"正在处理……":!notice.isEmpty()?notice:membership?"身份改变时接续原身份；新增玩家使用添加参与者":distribution?"接收者支持玩家名或选择器；数量为每人 1–64 个":"开启已有案件不改写参与者；切换将关闭上一案件的记录");
        renderSuggestions(c,mx,my);
    }
}
