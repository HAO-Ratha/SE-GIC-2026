package edu.itc.shop.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;

@Service
public class LoginRateLimiter {

    private static final int LIMIT = 5;
    private static final int WINDOW_SECONDS = 60;

    private final Clock clock;
    private final Map<String, Window> byAddress = new HashMap<>();
    private final Map<String, Window> byUsername = new HashMap<>();
    private Instant nextCleanup = Instant.MIN;

    public LoginRateLimiter(Clock clock) {
        this.clock = clock;
    }

    public synchronized long retryAfter(String address, String suppliedUsername) {
        Instant now = clock.instant();
        if (!now.isBefore(nextCleanup)) {
            byAddress.values().removeIf(window -> !now.isBefore(window.until()));
            byUsername.values().removeIf(window -> !now.isBefore(window.until()));
            nextCleanup = now.plusSeconds(WINDOW_SECONDS);
        }
        String username = suppliedUsername == null || suppliedUsername.length() > 40
                ? "" : suppliedUsername.toLowerCase(Locale.ROOT);
        Window addressWindow = window(byAddress.get(address), now);
        Window usernameWindow = window(byUsername.get(username), now);
        long delay = Math.max(delaySeconds(addressWindow, now), delaySeconds(usernameWindow, now));
        if (delay == 0) {
            byAddress.put(address, addressWindow.increment());
            byUsername.put(username, usernameWindow.increment());
        }
        return delay;
    }

    private static Window window(Window current, Instant now) {
        return current == null || !now.isBefore(current.until())
                ? new Window(now.plusSeconds(WINDOW_SECONDS), 0) : current;
    }

    private static long delaySeconds(Window window, Instant now) {
        if (window.count() < LIMIT) return 0;
        Duration delay = Duration.between(now, window.until());
        return delay.getSeconds() + (delay.getNano() == 0 ? 0 : 1);
    }

    private record Window(Instant until, int count) {
        Window increment() { return new Window(until, count + 1); }
    }
}
