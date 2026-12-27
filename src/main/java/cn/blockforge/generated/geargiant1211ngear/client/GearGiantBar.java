package cn.blockforge.generated.geargiant1211ngear.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;

/** Brass pressure gauge. Only replace the bar owned by this encounter, even with multiple bosses. */
public final class GearGiantBar {
    private static final int FRAME = 0xff271f25, BRASS = 0xffb97a3e, RIM = 0xffffd489;
    private static final String PREFIX = "gear_giant.bar.";

    public static void render(CustomizeGuiOverlayEvent.BossEventProgress event) {
        var boss = event.getBossEvent();
        if (!(boss.getName().getContents() instanceof TranslatableContents title)
                || !title.getKey().startsWith(PREFIX)) return;
        event.setCanceled(true);
        event.setIncrement(24);
        GuiGraphics g = event.getGuiGraphics();
        int x = event.getX() + 1;
        int y = event.getY() + 2;
        int color = switch (title.getKey().substring(PREFIX.length())) {
            case "exposed" -> 0xff57f5d9;
            case "shift", "start" -> 0xffeee7d5;
            case "linked", "shield" -> 0xff6ad16e;
            case "phase2" -> 0xfff18443;
            case "phase3" -> 0xffe94530;
            default -> 0xffedb644;
        };
        g.drawCenteredString(Minecraft.getInstance().font, boss.getName(), x + 90, y - 11, 0xfffbe8c6);
        g.fill(x - 4, y - 2, x + 184, y + 8, FRAME);
        g.fill(x - 3, y - 1, x + 183, y + 7, BRASS);
        g.fill(x - 3, y - 1, x + 183, y, RIM);
        g.fill(x - 1, y, x + 181, y + 6, 0xff322d35);
        int amount = Mth.ceil(Mth.clamp(boss.getProgress(), 0, 1) * 180);
        g.fill(x, y + 1, x + amount, y + 5, color);
        g.fill(x, y + 1, x + amount, y + 2, 0x78ffffff);
        for (int i = 9; i < 180; i += 9) g.fill(x + i, y + 4, x + i + 1, y + 6, FRAME);
        for (int at : new int[]{x + 45, x + 90}) {
            g.fill(at - 1, y - 1, at + 2, y + 7, FRAME);
            g.fill(at, y - 1, at + 1, y + 7, RIM);
        }
        cap(g, x - 6, y + 3, color);
        cap(g, x + 186, y + 3, color);
    }

    private static void cap(GuiGraphics g, int x, int y, int color) {
        g.fill(x - 4, y - 6, x + 4, y + 6, FRAME);
        g.fill(x - 6, y - 4, x + 6, y + 4, FRAME);
        g.fill(x - 3, y - 5, x + 3, y + 5, BRASS);
        g.fill(x - 5, y - 3, x + 5, y + 3, BRASS);
        g.fill(x - 3, y - 5, x + 3, y - 4, RIM);
        g.fill(x - 3, y - 3, x + 3, y + 3, FRAME);
        g.fill(x - 2, y - 2, x + 2, y + 2, color);
        g.fill(x - 2, y - 2, x, y - 1, 0xfffefee6);
    }

    private GearGiantBar() {}
}
