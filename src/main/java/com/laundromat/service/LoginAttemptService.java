package com.laundromat.service;

import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Service
public class LoginAttemptService {

    private static final int MAX_FAILURES = 5;
    private static final Duration LOCK_TIME = Duration.ofMinutes(15);

    private final Map<String, Integer> failures = new HashMap<>();
    private final Map<String, Instant> lockedUntil = new HashMap<>();

    public synchronized boolean isLocked(String email) {
        Instant until = lockedUntil.get(email);
        if (until == null) {
            return false;
        }
        if (Instant.now().isAfter(until)) {
            lockedUntil.remove(email);
            failures.remove(email);
            return false;
        }
        return true;
    }

    public synchronized void loginFailed(String email) {
        int count = failures.getOrDefault(email, 0) + 1;
        failures.put(email, count);
        if (count >= MAX_FAILURES) {
            lockedUntil.put(email, Instant.now().plus(LOCK_TIME));
        }
    }

    public synchronized void loginSucceeded(String email) {
        failures.remove(email);
        lockedUntil.remove(email);
    }
}
