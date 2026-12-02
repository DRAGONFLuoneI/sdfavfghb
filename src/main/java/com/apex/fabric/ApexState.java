package com.apex.fabric;

import com.apex.core.PlayerProgress;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** World-save storage of every player's progress (server side, survives restarts). */
public class ApexState extends PersistentState {
    public static final String KEY = "apex_progress";

    private final Map<UUID, PlayerProgress> data = new HashMap<UUID, PlayerProgress>();

    public ApexState() {
        super(KEY);
    }

    public PlayerProgress get(UUID id) {
        PlayerProgress p = data.get(id);
        if (p == null) {
            p = new PlayerProgress();
            data.put(id, p);
        }
        return p;
    }

    @Override
    public void fromTag(CompoundTag tag) {
        data.clear();
        for (String key : tag.getKeys()) {
            CompoundTag t = tag.getCompound(key);
            PlayerProgress p = new PlayerProgress();
            p.load(t.getLongArray("xp"), t.getInt("passed"), t.getDouble("fatigue"),
                   t.getDouble("task"), t.getDouble("dark"), t.getInt("darkKills"));
            ListTag biomes = t.getList("biomes", 8);
            for (int i = 0; i < biomes.size(); i++) p.addBiome(biomes.getString(i));
            if (t.contains("visual")) p.visual.fromArray(t.getIntArray("visual"));
            data.put(UUID.fromString(key), p);
        }
    }

    @Override
    public CompoundTag toTag(CompoundTag tag) {
        for (Map.Entry<UUID, PlayerProgress> e : data.entrySet()) {
            PlayerProgress p = e.getValue();
            CompoundTag t = new CompoundTag();
            t.putLongArray("xp", p.xpSnapshot());
            t.putInt("passed", p.passedUpTo());
            t.putDouble("fatigue", p.fatigue());
            t.putDouble("task", p.taskProgress());
            t.putDouble("dark", p.flowDark());
            t.putInt("darkKills", p.flowKills());
            ListTag biomes = new ListTag();
            for (String b : p.biomes()) biomes.add(StringTag.of(b));
            t.put("biomes", biomes);
            t.putIntArray("visual", p.visual.toArray());
            tag.put(e.getKey().toString(), t);
        }
        return tag;
    }

    public static ApexState of(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(ApexState::new, KEY);
    }
}
