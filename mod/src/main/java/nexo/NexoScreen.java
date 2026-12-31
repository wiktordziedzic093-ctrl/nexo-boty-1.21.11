package nexo;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public class NexoScreen extends Screen {
    public NexoScreen() {
        super(Text.literal("Nexo Farma"));
    }

    @Override
    protected void init() {
        int x = width / 2 - 100;
        TextFieldWidget n = new TextFieldWidget(textRenderer, x, 30, 130, 20, Text.literal("nick"));
        TextFieldWidget k = new TextFieldWidget(textRenderer, x + 135, 30, 65, 20, Text.literal("kwota"));
        TextFieldWidget d = new TextFieldWidget(textRenderer, x, 55, 95, 20, Text.literal("dystans"));
        TextFieldWidget mnt = new TextFieldWidget(textRenderer, x + 105, 55, 95, 20, Text.literal("co ile min"));
        n.setText(NexoMod.payNick);
        k.setText(NexoMod.payKwota);
        d.setText(String.valueOf(NexoMod.fleeDystans));
        mnt.setText(String.valueOf(NexoMod.payMinuty));
        n.setChangedListener(s -> NexoMod.payNick = s.replaceAll("[^A-Za-z0-9_]", ""));
        k.setChangedListener(s -> NexoMod.payKwota = s.replaceAll("[^0-9.kmb]", ""));
        d.setChangedListener(s -> NexoMod.fleeDystans = parse(s, NexoMod.fleeDystans));
        mnt.setChangedListener(s -> NexoMod.payMinuty = parse(s, NexoMod.payMinuty));
        addDrawableChild(n); addDrawableChild(k); addDrawableChild(d); addDrawableChild(mnt);

        addDrawableChild(ButtonWidget.builder(Text.literal(NexoMod.auto ? "Zatrzymaj farme" : "Start farmy"),
                b -> { NexoMod.auto = !NexoMod.auto; NexoMod.status = NexoMod.auto ? "Wlaczone" : "Wylaczone"; close(); })
                .dimensions(x, 80, 200, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Wyczysc generatory"), b -> {
            NexoMod.GENS.clear(); NexoMod.start = null;
        }).dimensions(x, 103, 200, 20).build());
    }

    private int parse(String s, int def) { try { return Integer.parseInt(s); } catch (Exception e) { return def; } }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "Generatorow: " + NexoMod.GENS.size() + "  Status: " + NexoMod.status,
                width / 2, 132, 0xFF55FF55);
        ctx.drawCenteredTextWithShadow(textRenderer, "Ctrl: zaznacz poczatek/koniec   G: to okno",
                width / 2, 146, 0xFFAAAAAA);
    }

    @Override
    public boolean shouldPause() { return false; }
}
