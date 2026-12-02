package com.apex.fabric.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** Per-tick samples of eye/chest positions, used to draw light ribbons behind moving players. */
public final class TrailHistory {
    private TrailHistory() {}

    public static final int MAX = 16;
    /** Each sample: [eyeLx, eyeLy, eyeLz, eyeRx, eyeRy, eyeRz, chestX, chestY, chestZ] in world space. */
    private static final Map<UUID, ArrayDeque<double[]>> HISTORY = new HashMap<UUID, ArrayDeque<double[]>>();

    public static ArrayDeque<double[]> get(UUID id) { return HISTORY.get(id); }

    public static void tick(MinecraftClient mc) {
        if (mc.world == null) { HISTORY.clear(); return; }

        // forget players that left
        Iterator<UUID> it = HISTORY.keySet().iterator();
        while (it.hasNext()) {
            UUID id = it.next();
            if (mc.world.getPlayerByUuid(id) == null) it.remove();
        }
        Iterator<UUID> vit = ClientState.VISUALS.keySet().iterator();
        while (vit.hasNext()) {
            UUID id = vit.next();
            if (mc.world.getPlayerByUuid(id) == null) vit.remove();
        }

        for (AbstractClientPlayerEntity pl : mc.world.getPlayers()) {
            ClientState.Visual v = ClientState.VISUALS.get(pl.getUuid());
            ArrayDeque<double[]> dq = HISTORY.get(pl.getUuid());
            if (v == null || !v.trails) {
                if (dq != null) dq.clear();
                continue;
            }
            if (dq == null) { dq = new ArrayDeque<double[]>(); HISTORY.put(pl.getUuid(), dq); }

            double dx = pl.getX() - pl.prevX, dz = pl.getZ() - pl.prevZ;
            double speed = Math.sqrt(dx * dx + dz * dz);
            if (speed > 0.1) {
                dq.addFirst(ApexRender.bodyPoints(pl, 1.0F, v.cfg, true));
                while (dq.size() > MAX) dq.removeLast();
            } else if (!dq.isEmpty()) {
                dq.removeLast();
                if (!dq.isEmpty()) dq.removeLast();
            }
        }
    }
}
