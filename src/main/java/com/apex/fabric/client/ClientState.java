package com.apex.fabric.client;

import com.apex.core.VisualConfig;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Everything the client knows (filled by server packets, read by HUD and renderer). */
public final class ClientState {
    private ClientState() {}

    /** Snapshot of the owner's HUD data (read on the network thread, applied on the client thread). */
    public static final class Snapshot {
        public int level;
        public int[] attr = new int[6];
        public int taskLevel, taskTarget;
        public float taskProgress;
        public int flowMeter;
        public boolean flowActive;
        public int selectedFlow, fatigue;
        public boolean hasFlow, hasAura;
        public String taskName = "", taskDesc = "";
    }

    public static final class Visual {
        public final VisualConfig cfg = new VisualConfig();
        public boolean eyes, trails, aura;
    }

    public static Snapshot S = new Snapshot();
    public static boolean received = false;

    /** The local player's own look settings (saved to a file, sent to the server). */
    public static final VisualConfig LOCAL = new VisualConfig();

    public static final Map<UUID, Visual> VISUALS = new HashMap<UUID, Visual>();

    public static void apply(Snapshot s) {
        S = s;
        received = true;
    }
}
