package com.worldtraveler.explorerstools.afk;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A player's AFK state, held as a data attachment with no serializer: it never
 * reaches disk, so every player logs in normal. Only the logical server writes it.
 */
public final class AfkState {

    /** In the lock. */
    boolean afk;

    /** Ticks left on the entry countdown, or -1 when none is running. */
    int countdown = -1;
    Vec3 countdownStart = Vec3.ZERO;

    Vec3 anchor = Vec3.ZERO;
    ResourceKey<Level> anchorDimension = Level.OVERWORLD;

    int foodLevel;
    float saturation;
    float exhaustion;

    /** Game time of the last "You are AFK" line, for the once-a-second throttle. */
    long lastBlockedMessage = -1000;

    /** Put AFK by inactivity rather than /afk: ends on any activity. */
    boolean autoEntered;

    // Activity tracking, for automatic AFK.
    Vec3 lastPos = Vec3.ZERO;
    float lastYaw;
    float lastPitch;
    long lastActionTime;
    long lastActiveTick;
    long lastDamageTick = -100_000;

    public boolean isAfk() {
        return afk;
    }

    public boolean isCountingDown() {
        return countdown >= 0;
    }

    public int countdown() {
        return countdown;
    }

    public Vec3 anchor() {
        return anchor;
    }

    public boolean isAutoEntered() {
        return autoEntered;
    }
}
