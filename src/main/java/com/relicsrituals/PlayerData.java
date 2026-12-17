package com.relicsrituals.data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Everything we persist per player (saved in the world folder: relics_state.json). */
public class PlayerData {
    public String ownedRelic;      // RelicType name, or null
    public String ownedUid;        // unique id of the real Relic item
    public String lostRelic;       // RelicType name if the Relic was lost (needs a recovery Ritual)
    public boolean pendingRelic;   // the Relic must be re-given when inventory has room

    public boolean particles = true;
    public boolean sounds = true;
    public boolean cooldownNotifications = true;

    public Map<String, Long> cooldowns = new HashMap<>();   // ability -> epoch millis when ready
    public List<String> pendingItems = new ArrayList<>();   // refunds "namespace:item:count"

    public int kills, deaths, abilityUses, ritualsCompleted, ritualsFailed, trialsCompleted, trialsFailed;
}
