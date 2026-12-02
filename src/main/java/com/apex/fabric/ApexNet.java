package com.apex.fabric;

import net.minecraft.util.Identifier;

public final class ApexNet {
    private ApexNet() {}

    /** S2C: HUD state for the owner. */
    public static final Identifier STATE = new Identifier("apex", "state");
    /** S2C: look + flags of one player (sent to everyone who should see them). */
    public static final Identifier VISUAL = new Identifier("apex", "visual");
    /** C2S: the player's look configuration. */
    public static final Identifier CONFIG = new Identifier("apex", "config");
    /** C2S: an action key was pressed (see ACTION_* below). */
    public static final Identifier ACTION = new Identifier("apex", "action");

    public static final int ACTION_DASH = 0;
    public static final int ACTION_FLOW = 1;
    public static final int ACTION_FLOW_NEXT = 2;
    public static final int ACTION_AURA = 3;
}
