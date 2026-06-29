package com.example.IMS.service;

import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.stereotype.Service;

import com.example.IMS.entity.User;
import com.example.IMS.form.LoginForm;
import com.example.IMS.repository.UserRepository;

@Service
public class AuthService {
    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_USER = "USER";
    private static final int MAX_FAILURE_COUNT = 3;
    private static final long LOCK_DURATION_MILLIS = 10 * 60 * 1000L;

    private final UserRepository userRepository;
    private final ConcurrentMap<String, LoginFailure> loginFailures = new ConcurrentHashMap<>();

    public AuthService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public Optional<String> authenticate(LoginForm form) {
        String userCode = form.getUserCode();
        if (isLocked(userCode)) {
            return Optional.empty();
        }

        Optional<String> role = userRepository.findByUserCodeAndActiveTrue(userCode)
                .filter(user -> user.getPasswordHash().equals(form.getPassword()))
                .map(User::getRole)
                .map(value -> value.toUpperCase(Locale.ROOT));

        if (role.isPresent()) {
            loginFailures.remove(userCode);
            return role;
        }

        registerFailure(userCode);
        return Optional.empty();
    }

    public boolean isLocked(String userCode) {
        LoginFailure failure = loginFailures.get(userCode);
        if (failure == null) {
            return false;
        }
        if (failure.lockUntilMillis <= System.currentTimeMillis()) {
            loginFailures.remove(userCode);
            return false;
        }
        return true;
    }

    public long getRemainingLockSeconds(String userCode) {
        LoginFailure failure = loginFailures.get(userCode);
        if (failure == null) {
            return 0L;
        }
        long remaining = (failure.lockUntilMillis - System.currentTimeMillis()) / 1000L;
        return Math.max(remaining, 0L);
    }

    public void logout() {
    }

    private void registerFailure(String userCode) {
        loginFailures.compute(userCode, (key, current) -> {
            long now = System.currentTimeMillis();
            LoginFailure state = current == null || current.lockUntilMillis <= now ? new LoginFailure(0, 0L) : current;
            int failures = state.failureCount + 1;
            if (failures >= MAX_FAILURE_COUNT) {
                return new LoginFailure(0, now + LOCK_DURATION_MILLIS);
            }
            return new LoginFailure(failures, 0L);
        });
    }

    private static class LoginFailure {
        private final int failureCount;
        private final long lockUntilMillis;

        private LoginFailure(int failureCount, long lockUntilMillis) {
            this.failureCount = failureCount;
            this.lockUntilMillis = lockUntilMillis;
        }
    }
}
