package nexo;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.lwjgl.glfw.GLFW;

import java.util.*;

public class NexoMod implements ClientModInitializer {
    static final List<BlockPos> GENS = new ArrayList<>();
    static BlockPos start;
    static String blok = "";
    static String status = "Wylaczone";
    static boolean auto = false;
    static String payNick = "Nexo_341", payKwota = "1m";
    static int fleeDystans = 6;
    static int payMinuty = 10;

    private boolean ctrlWas, guiWas;
    private int cel = -1;
    private long nastPay;
    private int fazaUcieczki = 0; // 0 brak, 1 skok, 2 szybowanie, 3 lot
    private int fleeTicker = 0;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    static String gensJson() {
        StringJoiner j = new StringJoiner(",", "[", "]");
        for (BlockPos p : GENS) j.add("[" + p.getX() + "," + p.getY() + "," + p.getZ() + "]");
        return j.toString();
    }

    private void tick(MinecraftClient mc) {
        if (mc.world == null || mc.player == null) return;
        boolean ctrl = InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_LEFT_CONTROL);
        boolean guiKey = InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_G);
        if (mc.currentScreen == null) {
            if (ctrl && !ctrlWas) mark(mc);
            if (guiKey && !guiWas) mc.setScreen(new NexoScreen());
        }
        ctrlWas = ctrl;
        guiWas = guiKey;

        if (mc.world.getTime() % 10 == 0) {
            List<BlockPos> show = GENS.isEmpty() && start != null ? List.of(start) : GENS;
            for (BlockPos p : show)
                mc.particleManager.addParticle(ParticleTypes.HAPPY_VILLAGER,
                        p.getX() + 0.5, p.getY() + 1.15, p.getZ() + 0.5, 0, 0, 0);
        }

        if (!auto || mc.currentScreen != null) return;
        autoTick(mc);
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
    }

    private PlayerEntity wrog(MinecraftClient mc) {
        PlayerEntity best = null;
        double bestD = fleeDystans;
        for (var e : mc.world.getPlayers()) {
            if (e == mc.player) continue;
            double d = e.getLerpedPos(1.0F).distanceTo(mc.player.getLerpedPos(1.0F));
            if (d <= bestD) { best = e; bestD = d; }
        }
        return best;
    }

    private void autoTick(MinecraftClient mc) {
        var p = mc.player;
        var opts = mc.options;

        if (mc.world.getTime() >= nastPay) {
            nastPay = mc.world.getTime() + payMinuty * 60L * 20L;
            mc.getNetworkHandler().sendChatCommand("pay " + payNick + " " + payKwota);
        }

        PlayerEntity w = wrog(mc);
        if (w != null) fazaUcieczki = Math.max(fazaUcieczki, 1);

        if (fazaUcieczki > 0) {
            status = "Ucieczka";
            opts.forwardKey.setPressed(true);
            opts.sprintKey.setPressed(true);
            if (w != null) {
                double dx = p.getX() - w.getX(), dz = p.getZ() - w.getZ();
                float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                p.setYaw(yaw);
                p.setPitch(-15f);
            }
            if (fazaUcieczki == 1 && p.isOnGround()) {
                opts.jumpKey.setPressed(true);
                fazaUcieczki = 2;
            } else if (fazaUcieczki == 2 && !p.isOnGround()) {
                opts.jumpKey.setPressed(true);
                fazaUcieczki = 3;
            } else if (fazaUcieczki == 3) {
                opts.jumpKey.setPressed(false);
                equipOfType(mc, s -> s.getItem() == Items.FIREWORK_ROCKET, Hand.MAIN_HAND);
                if (p.isGliding()) mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
            }
            fleeTicker++;
            if (fleeTicker > 20 * 5 && w == null) {
                fazaUcieczki = 0; fleeTicker = 0;
                opts.forwardKey.setPressed(false);
                opts.sprintKey.setPressed(false);
                opts.jumpKey.setPressed(false);
            }
            return;
        }

        if (GENS.isEmpty()) { status = "Brak zaznaczonych generatorow"; return; }
        if (cel < 0 || cel >= GENS.size() || !pasuje(mc, GENS.get(cel))) {
            cel = najblizszy(mc);
            if (cel < 0) { status = "Wszystkie generatory puste"; return; }
        }
        BlockPos target = GENS.get(cel);
        double dist = p.getLerpedPos(1.0F).distanceTo(target.toCenterPos());

        if (dist > 3.8) {
            status = "Idzie do generatora " + (cel + 1);
            float yaw = (float) Math.toDegrees(Math.atan2(target.getZ() + 0.5 - p.getZ(), 0)) ;
            double dx = target.getX() + 0.5 - p.getX(), dz = target.getZ() + 0.5 - p.getZ();
            p.setYaw((float) Math.toDegrees(Math.atan2(-dx, dz)));
            p.setPitch(0);
            opts.forwardKey.setPressed(true);
            opts.sprintKey.setPressed(true);
            opts.jumpKey.setPressed(p.horizontalCollision);
            return;
        }
        opts.forwardKey.setPressed(false);
        opts.sprintKey.setPressed(false);
        opts.jumpKey.setPressed(false);

        status = "Kopie generator " + (cel + 1);
        equipOfType(mc, s -> s.getItem().toString().toLowerCase().contains("axe"), Hand.MAIN_HAND);
        double dx = target.getX() + 0.5 - p.getX(), dz = target.getZ() + 0.5 - p.getZ();
        p.setYaw((float) Math.toDegrees(Math.atan2(-dx, dz)));
        p.setPitch(30);
        mc.interactionManager.updateBlockBreakingProgress(target, Direction.UP);
        p.swingHand(Hand.MAIN_HAND);
    }

    private boolean pasuje(MinecraftClient mc, BlockPos p) {
        return Registries.BLOCK.getId(mc.world.getBlockState(p).getBlock()).toString().equals(blok);
    }

    private int najblizszy(MinecraftClient mc) {
        double best = Double.MAX_VALUE; int idx = -1;
        for (int i = 0; i < GENS.size(); i++) {
            if (!pasuje(mc, GENS.get(i))) continue;
            double d = mc.player.getLerpedPos(1.0F).distanceTo(GENS.get(i).toCenterPos());
            if (d < best) { best = d; idx = i; }
        }
        return idx;
    }

    private void equipOfType(MinecraftClient mc, java.util.function.Predicate<ItemStack> test, Hand hand) {
        var inv = mc.player.getInventory();
        if (test.test(mc.player.getStackInHand(hand))) return;
        for (int i = 0; i < 9; i++) {
            if (test.test(inv.getStack(i))) { inv.setSelectedSlot(i); return; }
        }
    }
}
