package com.shadowslice.autotntcart;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

public class AutoTntCartMod implements ModInitializer {
    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playC2S().register(TriggerPayload.ID, TriggerPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TriggerPayload.ID, (payload, ctx) ->
            ctx.server().execute(() -> handle(ctx.player(), payload.pos())));
    }

    private static boolean take(ServerPlayerEntity p, net.minecraft.item.Item item) {
        if (p.isCreative()) return true;
        for (int i = 0; i < p.getInventory().size(); i++) {
            var s = p.getInventory().getStack(i);
            if (s.isOf(item)) { s.decrement(1); return true; }
        }
        return false;
    }

    private static boolean has(ServerPlayerEntity p, net.minecraft.item.Item item) {
        if (p.isCreative()) return true;
        for (int i = 0; i < p.getInventory().size(); i++)
            if (p.getInventory().getStack(i).isOf(item)) return true;
        return false;
    }

    private static void handle(ServerPlayerEntity p, BlockPos clicked) {
        ServerWorld world = p.getEntityWorld();
        if (p.squaredDistanceTo(Vec3d.ofCenter(clicked)) > 64) return;
        BlockPos at = clicked.up();
        if (!world.getBlockState(at).isAir()) { p.sendMessage(Text.literal("Немає місця"), true); return; }
        if (!has(p, Items.RAIL) || !has(p, Items.TNT_MINECART)) {
            p.sendMessage(Text.literal("Потрібні рейка і вагонетка з TNT"), true); return;
        }
        take(p, Items.RAIL);
        take(p, Items.TNT_MINECART);
        world.setBlockState(at, Blocks.RAIL.getDefaultState());

        TntMinecartEntity cart = new TntMinecartEntity(EntityType.TNT_MINECART, world);
        cart.setPosition(at.getX() + 0.5, at.getY() + 0.0625, at.getZ() + 0.5);
        world.spawnEntity(cart);

        Vec3d from = p.getEyePos();
        Vec3d dir = cart.getEntityPos().subtract(from).normalize();
        ArrowEntity arrow = new ArrowEntity(EntityType.ARROW, world);
        arrow.setPosition(from.x + dir.x, from.y + dir.y, from.z + dir.z);
        arrow.setVelocity(dir.x, dir.y, dir.z, 2.0f, 0.0f);
        arrow.setOnFireFor(100);
        arrow.setOwner(p);
        world.spawnEntity(arrow);
    }
}
