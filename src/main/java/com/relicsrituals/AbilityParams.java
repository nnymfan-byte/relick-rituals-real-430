package com.relicsrituals.ability;

/** Configurable numbers of one ability (from abilities.json). Duration is in seconds. */
public record AbilityParams(double range, double duration, double power, double damage) {
    public long durationTicks() {
        return Math.round(duration * 20.0);
    }
}
