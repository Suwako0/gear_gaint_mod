package cn.blockforge.generated.geargiant1211ngear.util;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** 只向附近玩家发送聊天或快捷栏提示。 */
public final class AnnounceUtil {

    public static void broadcastChat(ServerLevel level, Vec3 center, double radius, Component chat) {
        double radiusSq = radius * radius;
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceToSqr(center) <= radiusSq) {
                player.sendSystemMessage(chat);
            }
        }
    }

    public static void actionBar(ServerLevel level, Vec3 center, double radius, Component text) {
        double radiusSq = radius * radius;
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceToSqr(center) <= radiusSq) {
                player.displayClientMessage(text, true);
            }
        }
    }

    private AnnounceUtil() {
    }
}
