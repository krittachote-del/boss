package com.example.godboss.client;

/** What the server last told this client about the local player's God Power. */
public final class ClientGodState {
    private static boolean enabled;
    private static int form;

    private ClientGodState() {}

    public static void set(boolean enabled, int form) { ClientGodState.enabled = enabled; ClientGodState.form = form; }
    public static boolean isEnabled() { return enabled; }
    public static int getForm() { return form; }
}
