package com.apex.fabric;

import com.apex.core.Attribute;
import com.apex.core.Flow;
import com.apex.core.LevelTask;
import com.apex.core.PlayerProgress;
import com.apex.core.VisualConfig;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.WitherSkeletonEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.LiteralText;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.registry.Registry;
import net.minecraft.world.LightType;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** All server-side gameplay: XP sources, level tasks, Flows, the Ego trial and client sync. */
public final class ServerLogic {
    private ServerLogic() {}

    private static final Map<UUID, PlayerRuntime> RT = new HashMap<UUID, PlayerRuntime>();
    private static final List<Delayed> DELAYED = new ArrayList<Delayed>();
    private static int minuteCounter = 0;

    private static final String[] REDSTONE_WORDS = {
        "redstone", "repeater", "comparator", "piston", "observer", "lever", "button", "dispenser",
        "dropper", "hopper", "pressure_plate", "tripwire", "target", "daylight_detector", "note_block", "rail"
    };

    private static final class Delayed {
        final int atTick; final UUID player; final UUID target; final float damage;
        Delayed(int atTick, UUID player, UUID target, float damage) {
            this.atTick = atTick; this.player = player; this.target = target; this.damage = damage;
        }
    }

    // ================================================================== helpers

    static PlayerRuntime rt(UUID id) {
        PlayerRuntime r = RT.get(id);
        if (r == null) { r = new PlayerRuntime(); RT.put(id, r); }
        return r;
    }

    static PlayerProgress prog(ServerPlayerEntity pl) {
        return ApexState.of(pl.getServer()).get(pl.getUuid());
    }

    static void msg(ServerPlayerEntity pl, String s) { pl.sendMessage(new LiteralText(s), false); }
    static void bar(ServerPlayerEntity pl, String s) { pl.sendMessage(new LiteralText(s), true); }

    static boolean armorEmpty(ServerPlayerEntity pl) {
        for (ItemStack s : pl.getArmorItems()) if (!s.isEmpty()) return false;
        return true;
    }

    static boolean isDark(ServerWorld w, BlockPos pos) {
        return w.getLightLevel(LightType.BLOCK, pos) <= 2 && w.getLightLevel(LightType.SKY, pos) <= 2;
    }

    static void report(ServerPlayerEntity pl, PlayerProgress p, LevelTask.Type t, double amount) {
        if (p.reportProgress(t, amount)) taskDone(pl, p);
    }

    static void reportAbs(ServerPlayerEntity pl, PlayerProgress p, LevelTask.Type t, double value) {
        if (p.reportAbsolute(t, value)) taskDone(pl, p);
    }

    static void taskDone(ServerPlayerEntity pl, PlayerProgress p) {
        msg(pl, "§aЗадание выполнено!");
        LevelTask next = p.currentTask();
        int target = p.passedUpTo();
        if (p.averageAttributeLevel() < target) {
            msg(pl, "§7Уровень " + target + " откроется, когда средний уровень атрибутов достигнет " + target
                + " (сейчас " + p.averageAttributeLevel() + ").");
        }
        if (next != null) msg(pl, "§eСледующее: " + next.name + " (уровень " + next.level + "), /apex покажет детали.");
    }

    static void addMeter(PlayerRuntime rt, PlayerProgress p, double amount) {
        if (p.hasFlow()) rt.flowMeter = Math.min(100.0, rt.flowMeter + amount);
    }

    // ================================================================== tick

    public static void tick(MinecraftServer server) {
        ApexState state = ApexState.of(server);
        int now = server.getTicks();
        boolean minute = ++minuteCounter >= 1200;
        if (minute) minuteCounter = 0;

        runDelayed(server, now);

        for (ServerPlayerEntity pl : new ArrayList<ServerPlayerEntity>(server.getPlayerManager().getPlayerList())) {
            if (pl.isSpectator()) continue;
            tickPlayer(server, state, pl, now, minute);
        }
        if (minute) state.markDirty();
    }

    private static void tickPlayer(MinecraftServer server, ApexState state, ServerPlayerEntity pl, int now, boolean minute) {
        UUID id = pl.getUuid();
        PlayerRuntime rt = rt(id);
        PlayerProgress p = state.get(id);
        ServerWorld world = pl.getServerWorld();
        LevelTask ct = p.currentTask();
        boolean sec = (now % 20) == 0;

        // ---- horizontal distance moved this tick (teleports ignored)
        Vec3d pos = pl.getPos();
        double d = 0.0;
        if (rt.lastPos != null) {
            double dx = pos.x - rt.lastPos.x, dz = pos.z - rt.lastPos.z;
            d = Math.sqrt(dx * dx + dz * dz);
            if (d > 5.0) d = 0.0;
        }
        rt.lastPos = pos;
        boolean onGround = pl.isOnGround();

        // ---- sprint
        if (pl.isSprinting() && d > 0.0 && onGround) {
            p.addXp(Attribute.SWIFTNESS, "sprint", d * 0.5);
            p.addXp(Attribute.ENDURANCE, "sprint_end", d * 0.15);
            report(pl, p, LevelTask.Type.SPRINT_DISTANCE, d);
            addMeter(rt, p, d * 0.1);
        }

        // ---- swimming
        if (d > 0.0 && (pl.isSwimming() || pl.isTouchingWater())) {
            p.addXp(Attribute.ENDURANCE, "swim", d * 0.4);
            report(pl, p, LevelTask.Type.SWIM_DISTANCE, d);
        }

        // ---- walking in the Nether
        if (d > 0.0 && onGround && world.getRegistryKey() == World.NETHER) {
            p.addXp(Attribute.ENDURANCE, "nether", d * 0.3);
            report(pl, p, LevelTask.Type.NETHER_TRAVEL, d);
        }

        // ---- meditation: sneak without moving, only counted when no hostile mobs are near
        if (pl.isSneaking() && d < 0.01 && onGround) {
            rt.stillTicks++;
            if (rt.stillTicks % 20 == 0) {
                Box box = pl.getBoundingBox().expand(12.0);
                if (world.getEntitiesByClass(HostileEntity.class, box, e -> true).isEmpty()) {
                    p.addXp(Attribute.WILL, "meditate", 3);
                    report(pl, p, LevelTask.Type.MEDITATE, 1);
                    addMeter(rt, p, 0.5);
                }
            }
        } else {
            rt.stillTicks = 0;
        }

        // ---- low health survival (any healing resets the streak)
        float hp = pl.getHealth();
        if (hp > rt.lastHealth + 0.001F) p.resetStreak(LevelTask.Type.SURVIVE_LOW_HP);
        if (hp <= 6.0F && pl.isAlive()) {
            rt.lowHpTicks++;
            if (rt.lowHpTicks % 20 == 0) {
                p.addXp(Attribute.WILL, "lowhp", 4);
                p.addXp(Attribute.ENDURANCE, "lowhp_end", 2);
                report(pl, p, LevelTask.Type.SURVIVE_LOW_HP, 1);
            }
        } else {
            rt.lowHpTicks = 0;
        }

        // ---- Ego trial upkeep (before lastHealth is refreshed)
        if (rt.shadowId != null) tickEgo(pl, rt, world, now, hp);
        rt.lastHealth = hp;

        // ---- parkour: chain of gap jumps (>= 2 blocks) without standing still for more than a second
        if (rt.wasOnGround && !onGround && pl.getVelocity().y > 0.0) {
            if (rt.lastGroundTick > 0 && now - rt.lastGroundTick > 20) p.resetStreak(LevelTask.Type.PARKOUR);
            rt.takeoffPos = pos;
        } else if (!rt.wasOnGround && onGround) {
            if (rt.takeoffPos != null && !pl.isTouchingWater()) {
                double dx = pos.x - rt.takeoffPos.x, dz = pos.z - rt.takeoffPos.z;
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist >= 2.0 && dist < 14.0) {
                    p.addXp(Attribute.SWIFTNESS, "parkour", 10);
                    report(pl, p, LevelTask.Type.PARKOUR, 1);
                }
            }
            rt.takeoffPos = null;
            rt.lastGroundTick = now;
        }
        rt.wasOnGround = onGround;

        // ---- surviving a big fall
        if (!onGround && !pl.isTouchingWater() && !pl.isFallFlying() && pl.fallDistance > 0.0F) {
            if (!rt.falling) { rt.falling = true; rt.fallStartHealth = hp; rt.maxFall = 0.0F; }
            rt.maxFall = Math.max(rt.maxFall, pl.fallDistance);
        } else if (rt.falling) {
            rt.falling = false;
            if (rt.maxFall >= 8.0F && hp >= rt.fallStartHealth) {
                p.addXp(Attribute.ENDURANCE, "fall", rt.maxFall * 3.0);
                reportAbs(pl, p, LevelTask.Type.FALL_SURVIVE, rt.maxFall);
            }
            rt.maxFall = 0.0F;
        }

        // ---- nights spent outdoors without sleeping
        if (world.getRegistryKey() == World.OVERWORLD) {
            long t = world.getTimeOfDay() % 24000L;
            boolean night = t >= 13000L && t < 23000L;
            if (night && !rt.inNight) {
                rt.inNight = true;
                rt.nightOk = t < 13400L;   // joined late into the night = does not count
            }
            if (night && sec && (pl.isSleeping() || !world.isSkyVisible(pl.getBlockPos()))) rt.nightOk = false;
            if (!night && rt.inNight) {
                rt.inNight = false;
                if (rt.nightOk) {
                    p.addXp(Attribute.WILL, "night", 300);
                    report(pl, p, LevelTask.Type.NIGHT_SURVIVE, 1);
                }
            }
        }

        // ---- exploration
        if (now % 20 == 5) {
            Identifier bid = world.getRegistryManager().get(Registry.BIOME_KEY).getId(world.getBiome(pl.getBlockPos()));
            if (bid != null && p.addBiome(bid.toString())) p.addXp(Attribute.PERCEPTION, "biome", 150);
            reportAbs(pl, p, LevelTask.Type.EXPLORE_BIOMES, p.biomeCount());
        }

        // ---- level 50 trial: dark walking
        if (ct != null && ct.type == LevelTask.Type.FLOW_TRIAL && d > 0.0 && onGround && isDark(world, pl.getBlockPos())) {
            if (p.addFlowDark(d)) taskDone(pl, p);
        }

        // ---- flows
        tickFlow(pl, p, rt, world, now, d);

        // ---- minute: recovery & decay
        if (minute) p.tickRecovery(pl.isSleeping());

        // ---- level-up messages
        int lvl = p.overallLevel();
        if (rt.lastLevel < 0) rt.lastLevel = lvl;
        if (lvl > rt.lastLevel) {
            msg(pl, "§6§lУровень " + lvl + "!");
            if (lvl >= 50 && rt.lastLevel < 50) msg(pl, "§bПотоки пробуждены! Клавиши: G включить, B сменить поток, K внешний вид.");
            if (lvl >= 100 && rt.lastLevel < 100) msg(pl, "§dАура Эго пробуждена! Настрой её в меню (клавиша K).");
        }
        rt.lastLevel = lvl;

        syncState(pl, p, rt, now);
        syncVisual(server, pl, p, rt);
    }

    // ================================================================== flows

    private static void tickFlow(ServerPlayerEntity pl, PlayerProgress p, PlayerRuntime rt, ServerWorld world, int now, double d) {
        if (!p.hasFlow()) { rt.flowActive = false; return; }
        if (!rt.flowActive) return;

        rt.flowMeter -= 100.0 / (20.0 * 12.0);
        if (rt.flowMeter <= 0.0) {
            rt.flowMeter = 0.0;
            rt.flowActive = false;
            rt.resonanceCharged = false;
            bar(pl, "§7Поток угас");
            return;
        }

        Flow f = Flow.byIndex(rt.selectedFlow);
        switch (f) {
            case TIDE:
                if (d > 0.1) rt.tideTicks++; else rt.tideTicks = Math.max(0, rt.tideTicks - 3);
                if (now % 10 == 0) {
                    int amp = Math.min(3, rt.tideTicks / 100);
                    pl.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 25, amp, false, false, true));
                    if (amp >= 2) pl.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, 25, 1, false, false, true));
                }
                break;
            case FORGE:
                if (now % 10 == 0) pl.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, 25, 2, false, false, true));
                if (now % 100 == 0) pl.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 260, 0, false, false, true));
                break;
            case SILENCE:
                if (now % 20 == 0) slowNearby(pl, world);
                break;
            default:
                break;
        }
    }

    private static void slowNearby(ServerPlayerEntity pl, ServerWorld world) {
        Box box = pl.getBoundingBox().expand(14.0);
        for (HostileEntity e : world.getEntitiesByClass(HostileEntity.class, box, x -> true)) {
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 3, false, false, false));
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 40, 0, false, false, false));
        }
    }

    // ================================================================== client actions

    public static void onAction(ServerPlayerEntity pl, int action, float forward, float side) {
        MinecraftServer server = pl.getServer();
        PlayerProgress p = prog(pl);
        PlayerRuntime rt = rt(pl.getUuid());
        int now = server.getTicks();

        switch (action) {
            case ApexNet.ACTION_DASH: {
                if (now - rt.dashTick < 30) { bar(pl, "§7Рывок перезаряжается"); return; }
                double yawRad = Math.toRadians(pl.yaw);
                double fx = -Math.sin(yawRad), fz = Math.cos(yawRad);   // forward
                double lx = Math.cos(yawRad), lz = Math.sin(yawRad);    // left
                double vx = fx * forward + lx * side;
                double vz = fz * forward + lz * side;
                double len = Math.sqrt(vx * vx + vz * vz);
                if (len < 1.0E-4) { vx = fx; vz = fz; len = 1.0; }
                pl.setVelocity(new Vec3d(vx / len * 1.15, onGroundBoost(pl), vz / len * 1.15));
                pl.velocityModified = true;
                rt.dashTick = now;
                p.addXp(Attribute.SWIFTNESS, "dash", 2);
                break;
            }
            case ApexNet.ACTION_FLOW:
                if (!p.hasFlow()) { bar(pl, "§7Потоки открываются на 50 уровне"); return; }
                if (rt.flowActive) {
                    rt.flowActive = false;
                    bar(pl, "§7Поток прерван");
                } else if (rt.flowMeter >= 40.0) {
                    rt.flowActive = true;
                    rt.tideTicks = 0;
                    Flow f = Flow.byIndex(rt.selectedFlow);
                    bar(pl, "§b" + f.title);
                    if (f == Flow.SILENCE) slowNearby(pl, pl.getServerWorld());
                } else {
                    bar(pl, "§7Шкала Потока: " + (int) rt.flowMeter + "/40. Парируй, уклоняйся, бей сериями.");
                }
                break;
            case ApexNet.ACTION_FLOW_NEXT:
                if (!p.hasFlow()) return;
                rt.selectedFlow = (rt.selectedFlow + 1) % Flow.values().length;
                bar(pl, "§bВыбран: " + Flow.byIndex(rt.selectedFlow).title + " — " + Flow.byIndex(rt.selectedFlow).text);
                break;
            case ApexNet.ACTION_AURA:
                if (!p.hasAura()) { bar(pl, "§7Аура открывается на 100 уровне"); return; }
                rt.auraToggle = !rt.auraToggle;
                bar(pl, rt.auraToggle ? "§dАура включена" : "§7Аура выключена");
                break;
            default:
                break;
        }
    }

    private static double onGroundBoost(ServerPlayerEntity pl) {
        return pl.isOnGround() ? 0.12 : pl.getVelocity().y;
    }

    public static void onConfig(ServerPlayerEntity pl, int[] arr) {
        PlayerProgress p = prog(pl);
        p.visual.fromArray(arr);
        ApexState.of(pl.getServer()).markDirty();
        rt(pl.getUuid()).visualSig = Integer.MIN_VALUE;   // force re-broadcast
    }

    // ================================================================== damage / combat hooks

    /** @return true to cancel the damage (a successful dodge). */
    public static boolean beforeDamage(ServerPlayerEntity pl, DamageSource src, float amount) {
        if (amount <= 0.0F) return false;
        MinecraftServer server = pl.getServer();
        if (server == null) return false;
        PlayerProgress p = prog(pl);
        PlayerRuntime rt = rt(pl.getUuid());
        int now = server.getTicks();
        boolean attacked = src.getAttacker() != null || src.isProjectile();
        if (!attacked) return false;
        rt.combatTick = now;

        // dash timing = dodge
        if (now - rt.dashTick <= 8) {
            rt.dashTick = -1000;
            p.addXp(Attribute.SWIFTNESS, "dodge", 15);
            p.addXp(Attribute.PERCEPTION, "dodge_per", 10);
            report(pl, p, LevelTask.Type.DODGE, 1);
            addMeter(rt, p, 15.0);
            bar(pl, "§bУклонение!");
            return true;
        }

        // shield raised just in time = perfect parry (vanilla shield still absorbs the hit)
        if (pl.isBlocking() && pl.getItemUseTime() <= 10) {
            p.addXp(Attribute.PERCEPTION, "parry", 20);
            p.addXp(Attribute.MIGHT, "parry_might", 6);
            report(pl, p, LevelTask.Type.PARRY_CHAIN, 1);
            addMeter(rt, p, 20.0);
            if (rt.flowActive && Flow.byIndex(rt.selectedFlow) == Flow.RESONANCE) rt.resonanceCharged = true;
            bar(pl, "§eИдеальное парирование!");
            return false;
        }

        p.resetStreak(LevelTask.Type.PARRY_CHAIN);
        return false;
    }

    public static void afterDamage(ServerPlayerEntity pl, DamageSource src, float amount) {
        PlayerProgress p = prog(pl);
        PlayerRuntime rt = rt(pl.getUuid());
        p.addXp(Attribute.ENDURANCE, "damage", amount * 4.0);
        p.resetStreak(LevelTask.Type.KILL_NO_DAMAGE);
        p.resetStreak(LevelTask.Type.COMBO);
        rt.comboTarget = null;
        rt.combatTick = pl.getServer().getTicks();
    }

    public static ActionResult onAttack(ServerPlayerEntity pl, Entity target) {
        if (!(target instanceof LivingEntity) || target instanceof ServerPlayerEntity) return ActionResult.PASS;
        MinecraftServer server = pl.getServer();
        PlayerProgress p = prog(pl);
        PlayerRuntime rt = rt(pl.getUuid());
        int now = server.getTicks();
        rt.combatTick = now;

        boolean same = target.getUuid().equals(rt.comboTarget) && now - rt.comboLastTick <= 30;
        if (!same) p.resetStreak(LevelTask.Type.COMBO);
        rt.comboTarget = target.getUuid();
        rt.comboLastTick = now;
        p.addXp(Attribute.MIGHT, "hit", 1.5);
        report(pl, p, LevelTask.Type.COMBO, 1);
        addMeter(rt, p, 3.0);

        if (rt.flowActive) {
            Flow f = Flow.byIndex(rt.selectedFlow);
            float might = p.attributeLevel(Attribute.MIGHT);
            if (f == Flow.RESONANCE && rt.resonanceCharged) {
                rt.resonanceCharged = false;
                float dmg = 6.0F + might * 0.1F;
                Box box = target.getBoundingBox().expand(4.0);
                for (HostileEntity e : pl.getServerWorld().getEntitiesByClass(HostileEntity.class, box, x -> x != target)) {
                    e.damage(DamageSource.player(pl), dmg);
                }
                bar(pl, "§eРезонанс!");
            } else if (f == Flow.ECHO) {
                DELAYED.add(new Delayed(now + 12, pl.getUuid(), target.getUuid(), 3.0F + might * 0.08F));
            }
        }
        return ActionResult.PASS;
    }

    private static void runDelayed(MinecraftServer server, int now) {
        Iterator<Delayed> it = DELAYED.iterator();
        List<Delayed> due = new ArrayList<Delayed>();
        while (it.hasNext()) {
            Delayed dl = it.next();
            if (dl.atTick <= now) { due.add(dl); it.remove(); }
        }
        for (Delayed dl : due) {
            ServerPlayerEntity pl = server.getPlayerManager().getPlayer(dl.player);
            if (pl == null) continue;
            Entity t = pl.getServerWorld().getEntity(dl.target);
            if (t instanceof LivingEntity && t.isAlive()) t.damage(DamageSource.player(pl), dl.damage);
        }
    }

    // ================================================================== deaths

    public static void onDeath(LivingEntity self, DamageSource source) {
        if (self instanceof ServerPlayerEntity) {
            ServerPlayerEntity dead = (ServerPlayerEntity) self;
            PlayerProgress p = prog(dead);
            PlayerRuntime rt = rt(dead.getUuid());
            p.applyDeathPenalty(0.10);
            p.resetAllStreaks();
            rt.flowActive = false;
            rt.flowMeter = 0.0;
            rt.resonanceCharged = false;
            if (rt.shadowId != null) failEgo(dead, rt, dead.getServerWorld(), dead.getServer().getTicks(), "§7Тень победила тебя.");
            ApexState.of(dead.getServer()).markDirty();
            return;
        }

        MinecraftServer server = self.getServer();
        if (server == null) return;

        // the player's own Shadow?
        for (String tag : self.getScoreboardTags()) {
            if (tag.startsWith("apex_owner_")) {
                try {
                    UUID owner = UUID.fromString(tag.substring("apex_owner_".length()));
                    ServerPlayerEntity op = server.getPlayerManager().getPlayer(owner);
                    if (op != null && source.getAttacker() == op) {
                        PlayerRuntime rt = rt(owner);
                        rt.shadowId = null;
                        PlayerProgress p = prog(op);
                        op.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 100, 1));
                        p.addXp(Attribute.WILL, "ego", 5000);
                        report(op, p, LevelTask.Type.EGO_TRIAL, 1);
                        msg(op, "§dТень пала. Ты победил самого себя.");
                    }
                } catch (IllegalArgumentException ignored) {
                    // malformed tag, nothing to do
                }
                return;
            }
        }

        Entity attacker = source.getAttacker();
        if (!(attacker instanceof ServerPlayerEntity) || !(self instanceof Monster)) return;
        ServerPlayerEntity pl = (ServerPlayerEntity) attacker;
        PlayerProgress p = prog(pl);
        PlayerRuntime rt = rt(pl.getUuid());
        ServerWorld world = pl.getServerWorld();

        p.addXp(Attribute.MIGHT, "kill", 12.0 + self.getMaxHealth() * 0.6);
        report(pl, p, LevelTask.Type.KILL_NO_DAMAGE, 1);
        if (armorEmpty(pl)) {
            p.addXp(Attribute.ENDURANCE, "kill_bare", 8.0);
            report(pl, p, LevelTask.Type.KILL_NO_ARMOR, 1);
        }
        if (isDark(world, pl.getBlockPos())) {
            if (p.addFlowKill()) taskDone(pl, p);
        }
        addMeter(rt, p, 5.0);

        String eid = Registry.ENTITY_TYPE.getId(self.getType()).toString();
        boolean boss = eid.equals("minecraft:wither") || eid.equals("minecraft:ender_dragon") || eid.equals("minecraft:elder_guardian");
        if (boss) {
            p.addXp(Attribute.WILL, "boss", 2500);
            p.addXp(Attribute.MIGHT, "boss_might", 1500);
            LevelTask t = p.currentTask();
            if (t != null && eid.equals(t.bossId)) {
                if (t.type == LevelTask.Type.BOSS_KILL) report(pl, p, LevelTask.Type.BOSS_KILL, 1);
                else if (t.type == LevelTask.Type.BOSS_NO_ARMOR && armorEmpty(pl)) report(pl, p, LevelTask.Type.BOSS_NO_ARMOR, 1);
            }
        }
    }

    // ================================================================== other event hooks

    public static void onBlockBreak(ServerPlayerEntity pl, BlockPos pos, BlockState state) {
        PlayerProgress p = prog(pl);
        if (pos.getY() < 40) {
            p.addXp(Attribute.MIGHT, "mine_deep", 1.5);
            report(pl, p, LevelTask.Type.MINE_DEEP, 1);
        } else {
            p.addXp(Attribute.MIGHT, "mine", 0.4);
        }
    }

    public static void onCraft(ServerPlayerEntity pl, ItemStack stack, int amount) {
        PlayerProgress p = prog(pl);
        p.addXp(Attribute.MASTERY, "craft", Math.min(30.0, 2.0 * amount));
        String path = Registry.ITEM.getId(stack.getItem()).getPath();
        if (path.contains("iron")) report(pl, p, LevelTask.Type.CRAFT, amount);
    }

    public static void onArrow(ServerPlayerEntity pl, boolean hit) {
        PlayerProgress p = prog(pl);
        if (hit) {
            p.addXp(Attribute.PERCEPTION, "arrow", 8);
            report(pl, p, LevelTask.Type.ARROW_HITS, 1);
            addMeter(rt(pl.getUuid()), p, 2.0);
        } else {
            p.resetStreak(LevelTask.Type.ARROW_HITS);
        }
    }

    public static void onFish(ServerPlayerEntity pl) {
        PlayerProgress p = prog(pl);
        p.addXp(Attribute.MASTERY, "fish", 20);
        report(pl, p, LevelTask.Type.FISH, 1);
    }

    public static void onEnchant(ServerPlayerEntity pl) {
        PlayerProgress p = prog(pl);
        p.addXp(Attribute.MASTERY, "enchant", 80);
        report(pl, p, LevelTask.Type.ENCHANT, 1);
    }

    public static void onPlace(ServerPlayerEntity pl, Block block) {
        String path = Registry.BLOCK.getId(block).getPath();
        for (String w : REDSTONE_WORDS) {
            if (path.contains(w)) {
                PlayerProgress p = prog(pl);
                p.addXp(Attribute.MASTERY, "redstone", 4);
                report(pl, p, LevelTask.Type.REDSTONE, 1);
                return;
            }
        }
    }

    // ================================================================== Ego trial

    public static void startEgo(ServerPlayerEntity pl) {
        MinecraftServer server = pl.getServer();
        PlayerProgress p = prog(pl);
        PlayerRuntime rt = rt(pl.getUuid());
        int now = server.getTicks();
        LevelTask ct = p.currentTask();
        if (ct == null || ct.type != LevelTask.Type.EGO_TRIAL) {
            msg(pl, "§7Испытание Эго доступно, когда твоё текущее задание — задание 100 уровня.");
            return;
        }
        if (p.averageAttributeLevel() < 99) {
            msg(pl, "§7Тень слишком слаба для тебя: нужны атрибуты примерно 99 уровня (сейчас " + p.averageAttributeLevel() + ").");
            return;
        }
        if (rt.shadowId != null) { msg(pl, "§7Тень уже призвана."); return; }
        if (now < rt.egoCooldownUntil) {
            msg(pl, "§7Тень восстанавливается: " + ((rt.egoCooldownUntil - now) / 20) + " с.");
            return;
        }

        ServerWorld world = pl.getServerWorld();
        WitherSkeletonEntity shadow = EntityType.WITHER_SKELETON.create(world);
        if (shadow == null) { msg(pl, "§cНе удалось призвать Тень."); return; }

        Vec3d look = pl.getRotationVector();
        double len = Math.max(1.0E-4, Math.sqrt(look.x * look.x + look.z * look.z));
        double x = pl.getX() + look.x / len * 4.0, z = pl.getZ() + look.z / len * 4.0;
        shadow.refreshPositionAndAngles(x, pl.getY(), z, pl.yaw + 180.0F, 0.0F);

        double sum = p.attributeSum();
        shadow.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(40.0 + sum * 0.5);
        shadow.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE).setBaseValue(6.0 + (sum / 6.0) * 0.14);
        shadow.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED).setBaseValue(0.32);
        shadow.setHealth(shadow.getMaxHealth());

        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack s = pl.getEquippedStack(slot);
            if (!s.isEmpty()) shadow.equipStack(slot, s.copy());
            shadow.setEquipmentDropChance(slot, 0.0F);
        }
        shadow.setCustomName(new LiteralText("Тень " + pl.getName().asString()));
        shadow.setCustomNameVisible(true);
        shadow.setPersistent();
        shadow.addScoreboardTag("apex_shadow");
        shadow.addScoreboardTag("apex_owner_" + pl.getUuid());
        shadow.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 1000000, 0, false, false));
        world.spawnEntity(shadow);
        shadow.setTarget(pl);

        rt.shadowId = shadow.getUuid();
        rt.egoCooldownUntil = now + 6000;
        msg(pl, "§dТень призвана. Лечение и естественная регенерация отключены до конца боя.");
    }

    private static void tickEgo(ServerPlayerEntity pl, PlayerRuntime rt, ServerWorld world, int now, float hp) {
        Entity e = world.getEntity(rt.shadowId);
        if (e == null || !e.isAlive()) {
            rt.shadowId = null;      // killed (handled in onDeath) or lost
            return;
        }
        pl.getHungerManager().setFoodLevel(Math.min(17, pl.getHungerManager().getFoodLevel()));
        if (hp > rt.lastHealth + 0.001F) {
            failEgo(pl, rt, world, now, "§7Ты исцелился, и Тень растворилась. Испытание провалено.");
        }
    }

    private static void failEgo(ServerPlayerEntity pl, PlayerRuntime rt, ServerWorld world, int now, String reason) {
        if (rt.shadowId != null) {
            Entity e = world.getEntity(rt.shadowId);
            if (e != null) e.remove();
        }
        rt.shadowId = null;
        rt.egoCooldownUntil = now + 6000;
        msg(pl, reason);
    }

    // ================================================================== join / leave / sync

    public static void onJoin(ServerPlayerEntity joiner, MinecraftServer server) {
        PlayerRuntime rt = rt(joiner.getUuid());
        rt.stateSig = Integer.MIN_VALUE;
        rt.visualSig = Integer.MIN_VALUE;
        rt.lastLevel = -1;
        rt.lastPos = null;
        ApexState state = ApexState.of(server);
        for (ServerPlayerEntity other : server.getPlayerManager().getPlayerList()) {
            if (other == joiner) continue;
            PlayerRuntime ort = rt(other.getUuid());
            sendVisual(joiner, other, state.get(other.getUuid()), ort.visEyes, ort.visTrails, ort.visAura);
        }
    }

    public static void onLeave(ServerPlayerEntity pl) {
        PlayerRuntime rt = RT.remove(pl.getUuid());
        if (rt != null && rt.shadowId != null) {
            Entity e = pl.getServerWorld().getEntity(rt.shadowId);
            if (e != null) e.remove();
        }
    }

    private static void syncState(ServerPlayerEntity pl, PlayerProgress p, PlayerRuntime rt, int now) {
        if (now - rt.lastStateSend < 10) return;
        LevelTask t = p.currentTask();
        int sig = 17;
        sig = sig * 31 + p.overallLevel();
        for (Attribute a : Attribute.values()) sig = sig * 31 + p.attributeLevel(a);
        sig = sig * 31 + (t == null ? 0 : t.level);
        sig = sig * 31 + (int) p.taskProgress();
        sig = sig * 31 + (int) rt.flowMeter;
        sig = sig * 31 + (rt.flowActive ? 1 : 0);
        sig = sig * 31 + rt.selectedFlow;
        sig = sig * 31 + (int) (p.fatigue() / 10.0);
        if (sig == rt.stateSig && now - rt.lastStateSend < 100) return;
        rt.stateSig = sig;
        rt.lastStateSend = now;

        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeInt(p.overallLevel());
        for (Attribute a : Attribute.values()) buf.writeInt(p.attributeLevel(a));
        buf.writeInt(t == null ? 0 : t.level);
        buf.writeInt(t == null ? 0 : t.target);
        buf.writeFloat((float) p.taskProgress());
        buf.writeInt((int) rt.flowMeter);
        buf.writeBoolean(rt.flowActive);
        buf.writeInt(rt.selectedFlow);
        buf.writeInt((int) p.fatigue());
        buf.writeBoolean(p.hasFlow());
        buf.writeBoolean(p.hasAura());
        buf.writeString(t == null ? "" : t.name);
        buf.writeString(t == null ? "" : t.description);
        ServerPlayNetworking.send(pl, ApexNet.STATE, buf);
    }

    private static boolean auraActive(VisualConfig v, PlayerRuntime rt, ServerPlayerEntity pl, int now) {
        switch (v.auraMode) {
            case 0: return true;
            case 1: return pl.isSprinting();
            case 2: return now - rt.combatTick < 100;
            default: return rt.auraToggle;
        }
    }

    private static void syncVisual(MinecraftServer server, ServerPlayerEntity pl, PlayerProgress p, PlayerRuntime rt) {
        VisualConfig v = p.visual;
        boolean hasFlow = p.hasFlow(), hasAura = p.hasAura();
        boolean eyes = hasFlow && v.eyesOn == 1 && (rt.flowActive || v.eyesAlways == 1);
        boolean trails = hasFlow && v.trailsOn == 1 && rt.flowActive;
        boolean aura = hasAura && v.auraOn == 1 && auraActive(v, rt, pl, server.getTicks());
        int sig = Arrays.hashCode(v.toArray()) * 31 + (eyes ? 1 : 0) + (trails ? 2 : 0) + (aura ? 4 : 0);
        if (sig == rt.visualSig) return;
        rt.visualSig = sig;
        rt.visEyes = eyes; rt.visTrails = trails; rt.visAura = aura;
        for (ServerPlayerEntity target : server.getPlayerManager().getPlayerList()) {
            sendVisual(target, pl, p, eyes, trails, aura);
        }
    }

    private static void sendVisual(ServerPlayerEntity target, ServerPlayerEntity subject, PlayerProgress p,
                                   boolean eyes, boolean trails, boolean aura) {
        boolean showAura = aura && (target == subject || p.visual.auraShowOthers == 1);
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeUuid(subject.getUuid());
        buf.writeIntArray(p.visual.toArray());
        buf.writeBoolean(eyes);
        buf.writeBoolean(trails);
        buf.writeBoolean(showAura);
        ServerPlayNetworking.send(target, ApexNet.VISUAL, buf);
    }
}
