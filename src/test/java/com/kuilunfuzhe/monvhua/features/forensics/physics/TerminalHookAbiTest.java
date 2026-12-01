package com.kuilunfuzhe.monvhua.features.forensics.physics;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.*;
import net.minecraft.server.players.PlayerList;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.ClassNode;
import static org.junit.jupiter.api.Assertions.*;

/** Validate hooks against the installed Minecraft bytecode without starting a server or applying Mixins. */
class TerminalHookAbiTest {
    @Test void spectatorHookTargetsTheSuccessfulServerPlayerTransition()throws Exception{
        method(read(ServerPlayer.class),"setGameMode","(Lnet/minecraft/world/level/GameType;)Z");
    }
    @Test void disconnectAndCarpetRemovalHooksRunOnExistingAuthorityMethods()throws Exception{
        method(read(ServerGamePacketListenerImpl.class),"onDisconnect","(Lnet/minecraft/network/DisconnectionDetails;)V");
        method(read(PlayerList.class),"remove","(Lnet/minecraft/server/level/ServerPlayer;)V");
    }
    private static ClassNode read(Class<?> type)throws Exception{
        var node=new ClassNode();try(var input=type.getResourceAsStream("/"+type.getName().replace('.','/')+".class")){
            assertNotNull(input);new ClassReader(input).accept(node,ClassReader.SKIP_CODE);
        }return node;
    }
    private static void method(ClassNode node,String name,String descriptor){
        assertTrue(node.methods.stream().anyMatch(m->m.name.equals(name)&&m.desc.equals(descriptor)&&(m.access&Opcodes.ACC_STATIC)==0),node.name+"."+name+descriptor);
    }
}
