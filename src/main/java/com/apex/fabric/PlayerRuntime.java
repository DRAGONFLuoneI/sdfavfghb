package com.apex.fabric;

import net.minecraft.util.math.Vec3d;

import java.util.UUID;

/** Per-player data that is NOT saved (timers, flow state, movement tracking). */
public class PlayerRuntime {
    // movement tracking
    Vec3d lastPos;
    int stillTicks;
    float lastHealth = 20.0F;

    // dash / dodge
    int dashTick = -1000;

    // combo
    UUID comboTarget;
    int comboLastTick = -1000;

    // flow
    double flowMeter;
    boolean flowActive;
    int selectedFlow;
    boolean resonanceCharged;
    int tideTicks;
    int lastLevel = -1;

    // aura
    boolean auraToggle;
    int combatTick = -1000;

    // parkour
    boolean wasOnGround = true;
    Vec3d takeoffPos;
    int lastGroundTick;
    boolean airborne;

    // fall tracking
    float maxFall;
    float fallStartHealth;
    boolean falling;

    // night survival
    boolean inNight;
    boolean nightOk;

    // low hp
    int lowHpTicks;

    // Ego trial
    UUID shadowId;
    int egoCooldownUntil = 0;

    // sync signatures
    int stateSig = Integer.MIN_VALUE;
    int visualSig = Integer.MIN_VALUE;
    int lastStateSend = -1000;
    boolean visEyes, visTrails, visAura;
}
