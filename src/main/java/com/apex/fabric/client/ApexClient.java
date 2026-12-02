package com.apex.fabric.client;

import com.apex.core.Attribute;
import com.apex.fabric.ApexNet;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.options.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.network.PacketByteBuf;
import org.lwjgl.glfw.GLFW;

import java.util.UUID;

public class ApexClient implements ClientModInitializer {
    private static KeyBinding dash, flow, flowNext, aura, config;

    @Override
    public void onInitializeClient() {
        ClientConfigIO.load();

        dash = key("key.apex.dash", GLFW.GLFW_KEY_V);
        flow = key("key.apex.flow", GLFW.GLFW_KEY_G);
        flowNext = key("key.apex.flow_next", GLFW.GLFW_KEY_B);
        aura = key("key.apex.aura", GLFW.GLFW_KEY_H);
        config = key("key.apex.config", GLFW.GLFW_KEY_K);

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        HudRenderCallback.EVENT.register(ApexHud::render);

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> sendConfig());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientState.VISUALS.clear();
            ClientState.received = false;
        });

        ClientPlayNetworking.registerGlobalReceiver(ApexNet.STATE, (client, handler, buf, sender) -> {
            ClientState.Snapshot s = new ClientState.Snapshot();
            s.level = buf.readInt();
            for (int i = 0; i < Attribute.COUNT; i++) s.attr[i] = buf.readInt();
            s.taskLevel = buf.readInt();
            s.taskTarget = buf.readInt();
            s.taskProgress = buf.readFloat();
            s.flowMeter = buf.readInt();
            s.flowActive = buf.readBoolean();
            s.selectedFlow = buf.readInt();
            s.fatigue = buf.readInt();
            s.hasFlow = buf.readBoolean();
            s.hasAura = buf.readBoolean();
            s.taskName = buf.readString(256);
            s.taskDesc = buf.readString(1024);
            client.execute(() -> ClientState.apply(s));
        });

        ClientPlayNetworking.registerGlobalReceiver(ApexNet.VISUAL, (client, handler, buf, sender) -> {
            UUID id = buf.readUuid();
            int[] cfg = buf.readIntArray();
            boolean eyes = buf.readBoolean();
            boolean trails = buf.readBoolean();
            boolean aura = buf.readBoolean();
            client.execute(() -> {
                ClientState.Visual v = ClientState.VISUALS.get(id);
                if (v == null) { v = new ClientState.Visual(); ClientState.VISUALS.put(id, v); }
                v.cfg.fromArray(cfg);
                v.eyes = eyes;
                v.trails = trails;
                v.aura = aura;
            });
        });
    }

    private static KeyBinding key(String name, int code) {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding(name, InputUtil.Type.KEYSYM, code, "key.categories.apex"));
    }

    private void tick(MinecraftClient client) {
        TrailHistory.tick(client);
        if (client.player == null) return;

        while (dash.wasPressed()) sendAction(client, ApexNet.ACTION_DASH);
        while (flow.wasPressed()) sendAction(client, ApexNet.ACTION_FLOW);
        while (flowNext.wasPressed()) sendAction(client, ApexNet.ACTION_FLOW_NEXT);
        while (aura.wasPressed()) sendAction(client, ApexNet.ACTION_AURA);
        while (config.wasPressed()) client.openScreen(new ConfigScreen());
    }

    private static void sendAction(MinecraftClient client, int action) {
        if (!ClientPlayNetworking.canSend(ApexNet.ACTION)) return;
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeInt(action);
        buf.writeFloat(client.player.input.movementForward);
        buf.writeFloat(client.player.input.movementSideways);
        ClientPlayNetworking.send(ApexNet.ACTION, buf);
    }

    /** Sends the local look settings to the server (on join and when the settings screen closes). */
    public static void sendConfig() {
        if (!ClientPlayNetworking.canSend(ApexNet.CONFIG)) return;
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeIntArray(ClientState.LOCAL.toArray());
        ClientPlayNetworking.send(ApexNet.CONFIG, buf);
    }
}
