package com.relicsrituals.trial;

/** Trial kinds. To add a new one: add it here and handle it in TrialManager. */
public enum TrialType {
    KILL_PLAYER,     // initiator: kill one assigned player
    KILL_MULTIPLE,   // initiator: kill N of the hunters
    SURVIVE,         // initiator: stay alive until the Hunt ends
    KILL_INITIATOR   // everybody else: kill the initiator
}
