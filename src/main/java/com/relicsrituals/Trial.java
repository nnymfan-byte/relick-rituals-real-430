package com.relicsrituals.trial;

import java.util.UUID;

/** One player's objective during a Ritual Hunt. */
public class Trial {
    public enum Status { ACTIVE, COMPLETED, FAILED }

    public final UUID owner;
    public TrialType type;
    public UUID target;      // KILL_PLAYER / KILL_INITIATOR
    public String targetName;
    public int required;     // KILL_MULTIPLE
    public int progress;
    public Status status = Status.ACTIVE;

    public Trial(UUID owner, TrialType type) {
        this.owner = owner;
        this.type = type;
    }
}
