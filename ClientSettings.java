package com.relicsrituals.client;

/** Copy of this player's settings (the server stores the real ones and syncs them on join). */
public final class ClientSettings {
    private ClientSettings() {}

    public static boolean particles = true;
    public static boolean sounds = true;
    public static boolean cooldownNotifications = true;
}
