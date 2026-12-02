package com.apex.core;

/** Six core attributes. Each one levels from its own kinds of actions. */
public enum Attribute {
    MIGHT,       // Мощь: melee damage, heavy mining
    SWIFTNESS,   // Резкость: sprint, parkour, dodges
    ENDURANCE,   // Стойкость: damage taken, long runs, hunger
    PERCEPTION,  // Восприятие: parries, ranged hits, exploration
    WILL,        // Воля: meditation, low-health survival, bosses
    MASTERY;     // Мастерство: crafting, enchanting, redstone, fishing, farming

    public static final int COUNT = values().length;
}
