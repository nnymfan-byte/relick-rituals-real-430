package com.relicsrituals.data;

/** Server-side registry record for one Relic item. Only items listed here are valid (anti-duplication). */
public class RelicEntry {
    public String uid;
    public String type;      // RelicType name
    public String owner;     // player UUID
    public boolean test;
    public long expiresAt;   // epoch millis, 0 = never
}
