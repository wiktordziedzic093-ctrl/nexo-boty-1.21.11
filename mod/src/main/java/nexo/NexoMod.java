package nexo;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;

import java.net.URI;
import java.net.http.*;
import java.util.*;

public class NexoMod implements ClientModInitializer {
    static final List<BlockPos> GENS = new ArrayList<>();
    static BlockPos start;
    static String blok = "";
    static volatile String status = "Brak polaczenia z programem botow";
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private boolean ctrlWas, shiftWas;
    private int ticks;

    static void send(String json) {
        HttpRequest r = HttpRequest.newBuilder(URI.create("http://127.0.0.1:8765/"))
                .header("x-nexo", "1").POST(HttpRequest.BodyPublishers.ofString(json)).build();
        HTTP.sendAsync(r, HttpResponse.BodyHandlers.ofString())
                .thenAccept(res -> status = res.body())
                .exceptionally(e -> { status = "Uruchom program botow (node bot.js)"; return null; });
    }

    static String gensJson() {
        StringJoiner j = new StringJoiner(",", "[", "]");
        for (BlockPos p : GENS) j.add("[" + p.getX() + "," + p.getY() + "," + p.getZ() + "]");
        return "\"gens\":" + j + ",\"blok\":\"" + blok + "\"";
    }

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(MinecraftClient mc) {
        if (mc.world == null || mc.player == null) return;
        boolean ctrl = InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_LEFT_CONTROL);
        boolean shift = InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_RIGHT_SHIFT);
        if (mc.currentScreen == null) {
            if (ctrl && !ctrlWas) mark(mc);
            if (shift && !shiftWas) mc.setScreen(new NexoScreen());
        }
        ctrlWas = ctrl;
        shiftWas = shift;
        ticks++;
        if (ticks % 10 == 0) {
            List<BlockPos> show = GENS.isEmpty() && start != null ? List.of(start) : GENS;
            for (BlockPos p : show)
                mc.particleManager.addParticle(ParticleTypes.HAPPY_VILLAGER,
                        p.getX() + 0.5, p.getY() + 1.15, p.getZ() + 0.5, 0, 0, 0);
        }
        if (ticks % 20 == 0 && mc.currentScreen instanceof NexoScreen) send("{}");
    }

    private void mark(MinecraftClient mc) {
        if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos pos = hit.getBlockPos().toImmutable();
        if (start == null) {
            GENS.clear();
            start = pos;
            blok = Registries.BLOCK.getId(mc.world.getBlockState(pos).getBlock()).toString();
            mc.player.sendMessage(Text.literal("Poczatek. Wskaz koniec i nacisnij Ctrl."), true);
            return;
        }
        for (BlockPos p : BlockPos.iterate(start, pos)) {
            if (GENS.size() >= 64) break;
            if (Registries.BLOCK.getId(mc.world.getBlockState(p).getBlock()).toString().equals(blok))
                GENS.add(p.toImmutable());
        }
        start = null;
        mc.player.sendMessage(Text.literal("Zaznaczone generatory: " + GENS.size()), true);
        send("{" + gensJson() + "}");
    }
}
