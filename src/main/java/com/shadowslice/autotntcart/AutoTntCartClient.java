package com.shadowslice.autotntcart;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.block.Blocks;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.util.math.Box;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

public class AutoTntCartClient implements ClientModInitializer {
    private static final int DELAY = 1;
    private static final int MIN_CHARGE = 3;
    private static final int MAX_CHARGE = 22;
    private static final double FULL_RANGE = 60.0;

    private static KeyBinding trigger;
    private static KeyBinding anchorKey;
    private static int anchorSlot, glowSlot;
    private static BlockPos anchorBase, anchorPos;
    private static Direction anchorSide;
    private static KeyBinding crystalKey;
    private static int obsidianSlot, crystalSlot, tries;
    private static BlockPos crystalClicked, crystalBase;
    private static Direction crystalSide;
    private static boolean needObsidian;
    private static int stage = -1;
    private static int wait = 0;
    private static BlockPos clicked;
    private static BlockPos rail;
    private static int railSlot, cartSlot, bowSlot, oldSlot;
    private static int charge;

    @Override
    public void onInitializeClient() {
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("autotntcart", "main"));
        trigger = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.autotntcart.trigger", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, category));
        anchorKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.autotntcart.anchor", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, category));
        crystalKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.autotntcart.crystal", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_B, category));
        ClientTickEvents.END_CLIENT_TICK.register(AutoTntCartClient::tick);
    }

    private static int findSlot(ClientPlayerEntity p, Item item) {
        for (int i = 0; i < 9; i++)
            if (p.getInventory().getStack(i).isOf(item)) return i;
        return -1;
    }

    private static void msg(ClientPlayerEntity p, String s) {
        p.sendMessage(Text.literal(s), true);
    }

    private static double distance(ClientPlayerEntity p) {
        return p.getEyePos().distanceTo(Vec3d.ofCenter(rail));
    }

    private static int chargeFor(double dist) {
        double k = MathHelper.clamp(dist / FULL_RANGE, 0.0, 1.0);
        return MIN_CHARGE + (int) Math.round(k * (MAX_CHARGE - MIN_CHARGE));
    }

    private static void aim(ClientPlayerEntity p) {
        Vec3d t = new Vec3d(rail.getX() + 0.5, rail.getY() + 0.4, rail.getZ() + 0.5);
        Vec3d e = p.getEyePos().add(0, -0.1, 0);
        double dx = t.x - e.x, dy = t.y - e.y, dz = t.z - e.z;
        double flat = Math.sqrt(dx * dx + dz * dz);
        double power = Math.min(charge / 20.0, 1.0);
        power = (power * power + power * 2.0) / 3.0;
        double speed = Math.max(power, 0.1) * 3.0;
        double g = 0.05;
        double lift = 0.5 * g * (flat / speed) * (flat / speed);
        p.setYaw((float) (MathHelper.atan2(dz, dx) * 180.0 / Math.PI) - 90.0f);
        p.setPitch((float) (-(MathHelper.atan2(dy + lift, flat) * 180.0 / Math.PI)));
    }

    private static void start(MinecraftClient client) {
        ClientPlayerEntity p = client.player;
        if (!(client.crosshairTarget instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) {
            msg(p, "Дивись на блок");
            return;
        }
        clicked = hit.getBlockPos();
        rail = clicked.up();
        if (!client.world.getBlockState(rail).isAir()) { msg(p, "Зверху немає місця"); return; }
        railSlot = findSlot(p, Items.RAIL);
        cartSlot = findSlot(p, Items.TNT_MINECART);
        bowSlot = findSlot(p, Items.BOW);
        if (railSlot < 0 || cartSlot < 0 || bowSlot < 0) {
            msg(p, "У панелі потрібні рейка, вагонетка з TNT і лук");
            return;
        }
        charge = chargeFor(distance(p));
        oldSlot = p.getInventory().getSelectedSlot();
        stage = 0;
        wait = 0;
    }

    private static void startAnchor(MinecraftClient client) {
        ClientPlayerEntity p = client.player;
        if (!(client.crosshairTarget instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) {
            msg(p, "Дивись на блок");
            return;
        }
        anchorBase = hit.getBlockPos();
        anchorSide = hit.getSide();
        anchorPos = client.world.getBlockState(anchorBase).isReplaceable()
            ? anchorBase : anchorBase.offset(anchorSide);
        if (!client.world.getBlockState(anchorPos).isReplaceable()) { msg(p, "Немає місця"); return; }
        anchorSlot = findSlot(p, Items.RESPAWN_ANCHOR);
        glowSlot = findSlot(p, Items.GLOWSTONE);
        if (anchorSlot < 0 || glowSlot < 0) {
            msg(p, "У панелі потрібні якір відродження і світокамінь");
            return;
        }
        oldSlot = p.getInventory().getSelectedSlot();
        stage = 10;
        wait = 0;
    }

    private static void use(MinecraftClient client, int slot, BlockPos pos, Direction dir) {
        client.player.getInventory().setSelectedSlot(slot);
        client.interactionManager.interactBlock(client.player, Hand.MAIN_HAND,
            new BlockHitResult(Vec3d.ofCenter(pos), dir, pos, false));
    }

    private static void startCrystal(MinecraftClient client) {
        ClientPlayerEntity p = client.player;
        if (!(client.crosshairTarget instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) {
            msg(p, "Дивись на блок");
            return;
        }
        crystalClicked = hit.getBlockPos();
        crystalSide = hit.getSide();
        var state = client.world.getBlockState(crystalClicked);
        needObsidian = !state.isOf(Blocks.OBSIDIAN) && !state.isOf(Blocks.BEDROCK);
        crystalBase = !needObsidian || state.isReplaceable()
            ? crystalClicked : crystalClicked.offset(crystalSide);
        if (needObsidian && !client.world.getBlockState(crystalBase).isReplaceable()) { msg(p, "Немає місця"); return; }
        if (!client.world.getBlockState(crystalBase.up()).isAir()) { msg(p, "Зверху немає місця"); return; }
        obsidianSlot = findSlot(p, Items.OBSIDIAN);
        crystalSlot = findSlot(p, Items.END_CRYSTAL);
        if (crystalSlot < 0 || (needObsidian && obsidianSlot < 0)) {
            msg(p, "У панелі потрібні обсидіан і кристал Краю");
            return;
        }
        oldSlot = p.getInventory().getSelectedSlot();
        stage = needObsidian ? 20 : 21;
        wait = 0;
    }

    private static void tick(MinecraftClient client) {
        ClientPlayerEntity p = client.player;
        if (p == null || client.interactionManager == null || client.world == null) {
            stage = -1;
            return;
        }
        while (trigger.wasPressed()) {
            if (stage == -1) start(client);
        }
        while (anchorKey.wasPressed()) {
            if (stage == -1) startAnchor(client);
        }
        while (crystalKey.wasPressed()) {
            if (stage == -1) startCrystal(client);
        }
        if (stage == -1) return;
        if (wait > 0) { wait--; return; }

        switch (stage) {
            case 0 -> {
                p.getInventory().setSelectedSlot(railSlot);
                BlockHitResult h = new BlockHitResult(
                    Vec3d.ofCenter(clicked).add(0, 0.5, 0), Direction.UP, clicked, false);
                client.interactionManager.interactBlock(p, Hand.MAIN_HAND, h);
                stage = 1;
                wait = DELAY;
            }
            case 1 -> {
                p.getInventory().setSelectedSlot(cartSlot);
                BlockHitResult h = new BlockHitResult(
                    Vec3d.ofCenter(rail), Direction.UP, rail, false);
                client.interactionManager.interactBlock(p, Hand.MAIN_HAND, h);
                stage = 2;
                wait = DELAY;
            }
            case 2 -> {
                p.getInventory().setSelectedSlot(bowSlot);
                aim(p);
                client.options.useKey.setPressed(true);
                stage = 3;
                wait = charge;
            }
            case 3 -> {
                aim(p);
                client.options.useKey.setPressed(false);
                stage = 4;
                wait = 3;
            }
            case 4 -> {
                p.getInventory().setSelectedSlot(oldSlot);
                stage = -1;
            }
            case 10 -> {
                use(client, anchorSlot, anchorBase, anchorSide);
                stage = 11;
                wait = DELAY;
            }
            case 11 -> {
                use(client, glowSlot, anchorPos, Direction.UP);
                stage = 12;
                wait = DELAY;
            }
            case 12 -> {
                use(client, anchorSlot, anchorPos, Direction.UP);
                stage = 4;
                wait = DELAY;
            }
            case 20 -> {
                use(client, obsidianSlot, crystalClicked, crystalSide);
                stage = 21;
                wait = DELAY;
            }
            case 21 -> {
                use(client, crystalSlot, crystalBase, Direction.UP);
                stage = 22;
                wait = DELAY;
                tries = 10;
            }
            case 22 -> {
                var found = client.world.getEntitiesByClass(
                    EndCrystalEntity.class, new Box(crystalBase.up()), c -> true);
                if (!found.isEmpty()) {
                    client.interactionManager.attackEntity(p, found.get(0));
                    p.swingHand(Hand.MAIN_HAND);
                    stage = 4;
                } else if (--tries <= 0) {
                    stage = 4;
                }
            }
            default -> stage = -1;
        }
    }
}
