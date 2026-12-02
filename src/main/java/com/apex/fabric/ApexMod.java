package com.apex.fabric;

import com.apex.core.Attribute;
import com.apex.core.Flow;
import com.apex.core.LevelTask;
import com.apex.core.PlayerProgress;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v1.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.LiteralText;
import net.minecraft.util.ActionResult;

public class ApexMod implements ModInitializer {

    @Override
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(ServerLogic::tick);

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (!world.isClient && player instanceof ServerPlayerEntity) {
                return ServerLogic.onAttack((ServerPlayerEntity) player, entity);
            }
            return ActionResult.PASS;
        });

        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (!world.isClient && player instanceof ServerPlayerEntity) {
                ServerLogic.onBlockBreak((ServerPlayerEntity) player, pos, state);
            }
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
            ServerLogic.onJoin(handler.player, server));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
            ServerLogic.onLeave(handler.player));

        ServerPlayNetworking.registerGlobalReceiver(ApexNet.CONFIG, (server, player, handler, buf, responseSender) -> {
            int[] arr = buf.readIntArray();
            server.execute(() -> ServerLogic.onConfig(player, arr));
        });
        ServerPlayNetworking.registerGlobalReceiver(ApexNet.ACTION, (server, player, handler, buf, responseSender) -> {
            int action = buf.readInt();
            float forward = buf.readFloat();
            float side = buf.readFloat();
            server.execute(() -> ServerLogic.onAction(player, action, forward, side));
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, dedicated) ->
            dispatcher.register(CommandManager.literal("apex")
                .executes(ctx -> {
                    ServerPlayerEntity player = ctx.getSource().getPlayer();
                    PlayerProgress p = ServerLogic.prog(player);
                    ctx.getSource().sendFeedback(new LiteralText(describe(p)), false);
                    return 1;
                })
                .then(CommandManager.literal("ego").executes(ctx -> {
                    ServerLogic.startEgo(ctx.getSource().getPlayer());
                    return 1;
                }))
                .then(CommandManager.literal("admin")
                    .requires(src -> src.hasPermissionLevel(2))
                    .then(CommandManager.literal("level")
                        .then(CommandManager.argument("n", IntegerArgumentType.integer(1, 100)).executes(ctx -> {
                            ServerPlayerEntity player = ctx.getSource().getPlayer();
                            int n = IntegerArgumentType.getInteger(ctx, "n");
                            ServerLogic.prog(player).debugSetLevel(n);
                            ApexState.of(player.getServer()).markDirty();
                            ctx.getSource().sendFeedback(new LiteralText("Уровень установлен: " + n), false);
                            return 1;
                        }))))));
    }

    private static String describe(PlayerProgress p) {
        StringBuilder sb = new StringBuilder();
        sb.append("§6Уровень: ").append(p.overallLevel()).append("§r (средний атрибут ")
          .append(p.averageAttributeLevel()).append(")\n");
        for (Attribute a : Attribute.values()) {
            sb.append("§7").append(a.name()).append(": §f").append(p.attributeLevel(a)).append('\n');
        }
        LevelTask t = p.currentTask();
        if (t == null) {
            sb.append("§dМаксимальный уровень достигнут.");
        } else {
            sb.append("§eЗадание ").append(t.level).append(" уровня: ").append(t.name).append("§r\n")
              .append(t.description).append('\n')
              .append("§aПрогресс: ").append((int) p.taskProgress()).append(" / ").append(t.target);
        }
        if (p.hasFlow()) {
            sb.append("\n§bПотоки: ");
            for (Flow f : Flow.values()) sb.append(f.title).append("; ");
        }
        return sb.toString();
    }
}
