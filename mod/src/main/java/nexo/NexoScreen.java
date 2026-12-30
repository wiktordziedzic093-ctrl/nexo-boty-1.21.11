package nexo;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public class NexoScreen extends Screen {
    private static String nick = "nexo_341", kwota = "1m";

    public NexoScreen() {
        super(Text.literal("Nexo Boty"));
    }

    @Override
    protected void init() {
        int x = width / 2 - 100;
        TextFieldWidget n = new TextFieldWidget(textRenderer, x, 30, 130, 20, Text.literal("nick"));
        TextFieldWidget k = new TextFieldWidget(textRenderer, x + 135, 30, 65, 20, Text.literal("kwota"));
        n.setText(nick);
        k.setText(kwota);
        n.setChangedListener(s -> nick = s.replaceAll("[^A-Za-z0-9_]", ""));
        k.setChangedListener(s -> kwota = s.replaceAll("[^0-9.kmb]", ""));
        addDrawableChild(n);
        addDrawableChild(k);
        button("Start botow", x, 55, () -> NexoMod.send(payload("start")));
        button("Stop botow", x + 102, 55, () -> NexoMod.send(payload("stop")));
        button("Zapisz ustawienia", x, 78, () -> NexoMod.send(payload("zapisz")));
        button("Wyczysc generatory", x + 102, 78, () -> {
            NexoMod.GENS.clear();
            NexoMod.start = null;
            NexoMod.send(payload("zapisz"));
        });
    }

    private String payload(String akcja) {
        return "{\"akcja\":\"" + akcja + "\",\"payNick\":\"" + nick + "\",\"payKwota\":\"" + kwota + "\","
                + NexoMod.gensJson() + "}";
    }

    private void button(String label, int x, int y, Runnable run) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> run.run()).dimensions(x, y, 98, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xFFFFFFFF);
        int y = 108;
        for (String line : NexoMod.status.split("\n")) {
            ctx.drawCenteredTextWithShadow(textRenderer, line, width / 2, y, 0xFF55FF55);
            y += 12;
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
