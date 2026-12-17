package com.fishbowl.app;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Remembers a password typed into the Jellyfin web page, but only once Jellyfin has accepted it.
 * The page hands it over before the request is sent, so it is compared with the account's hash in
 * the database for a little while: a mistyped or refused password never matches and is dropped.
 */
final class WebPasswordCapture {

    private static final long[] DELAYS_SECONDS = {1, 3, 8};
    private static final ScheduledExecutorService WORKER = Executors.newSingleThreadScheduledExecutor();

    private WebPasswordCapture() {}

    static void remember(Context context, String username, String password) {
        check(context.getApplicationContext(), username, password, 0);
    }

    private static void check(Context app, String username, String password, int attempt) {
        WORKER.schedule(() -> {
            String owner = owner(JellyfinAccountManager.getRegisteredUsers(app), username, password);
            if (owner != null) {
                JellyfinAccountManager.storeKnownPassword(app, owner, password);
            } else if (attempt + 1 < DELAYS_SECONDS.length) {
                check(app, username, password, attempt + 1);
            }
        }, DELAYS_SECONDS[attempt], TimeUnit.SECONDS);
    }

    /**
     * The account this password belongs to, or null. A request that carries no name (a password
     * change) is matched by the password alone, and only when exactly one account has it.
     */
    static String owner(List<JellyfinAccountManager.JellyfinUser> users, String username, String password) {
        String wanted = username == null ? "" : username.trim();
        List<String> matches = new ArrayList<>();
        for (JellyfinAccountManager.JellyfinUser user : users) {
            if ((wanted.isEmpty() || user.username.equalsIgnoreCase(wanted))
                    && JellyfinAccountManager.verifyPasswordHash(password, user.passwordHash)) {
                matches.add(user.username);
            }
        }
        return matches.size() == 1 ? matches.get(0) : null;
    }
}
