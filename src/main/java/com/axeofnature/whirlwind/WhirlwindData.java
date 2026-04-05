package com.axeofnature.whirlwind;

import net.minecraft.world.entity.LivingEntity;

public class WhirlwindData {
    private boolean active = false;
    private int charge = 0;
    private int remainingTicks = 0;
    private long lastChargeTick = 0;

    // ── Захват ────────────────────────────────────────────────────────────────
    /**
     * Фаза захвата:
     *  0 = нет захвата / не начат
     *  1 = стягивание (20 тиков)
     *  2 = финальный удар выполнен, ждём деактивации
     */
    private int grabPhase = 0;
    private LivingEntity grabbedTarget = null;
    private int grabStartTick = 0;

    // ── Пассивный урон ────────────────────────────────────────────────────────
    private long lastPassiveDamageTick = 0;

    // ── Частицы: угол вращения полукольца ────────────────────────────────────
    private double ringRotationDeg = 0.0;

    // Getters / Setters

    public boolean isActive()                            { return active; }
    public void    setActive(boolean v)                  { active = v; }

    public int  getCharge()                              { return charge; }
    public void setCharge(int v)                         { charge = Math.min(100, Math.max(0, v)); }

    public int  getRemainingTicks()                      { return remainingTicks; }
    public void setRemainingTicks(int v)                 { remainingTicks = v; }

    public long getLastChargeTick()                      { return lastChargeTick; }
    public void setLastChargeTick(long v)                { lastChargeTick = v; }

    public int  getGrabPhase()                           { return grabPhase; }
    public void setGrabPhase(int v)                      { grabPhase = v; }

    public LivingEntity getGrabbedTarget()               { return grabbedTarget; }
    public void         setGrabbedTarget(LivingEntity v) { grabbedTarget = v; }

    public int  getGrabStartTick()                       { return grabStartTick; }
    public void setGrabStartTick(int v)                  { grabStartTick = v; }

    public long getLastPassiveDamageTick()               { return lastPassiveDamageTick; }
    public void setLastPassiveDamageTick(long v)         { lastPassiveDamageTick = v; }

    public double getRingRotationDeg()                   { return ringRotationDeg; }
    public void   setRingRotationDeg(double v)           { ringRotationDeg = v; }
}