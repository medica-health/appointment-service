package com.cdac.appointment.hold;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.UUID;

/**
 * Bumps clinic-doctor-service's free-slot cache version {@code slots:v:{doctorId}} after a booking,
 * cancel, reschedule or no-show commits (SRS 8.4). Same key and TTL as {@code SlotCache} there.
 * Inside a transaction it runs after commit; Redis errors are logged and ignored.
 */
@Component
public class SlotCacheVersion {

    private static final Logger log = LoggerFactory.getLogger(SlotCacheVersion.class);

    private final StringRedisTemplate redis;

    public SlotCacheVersion(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public void bumpAfterCommit(UUID doctorId) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    bump(doctorId);
                }
            });
        } else {
            bump(doctorId);
        }
    }

    private void bump(UUID doctorId) {
        try {
            String key = "slots:v:" + doctorId;
            redis.opsForValue().increment(key);
            redis.expire(key, Duration.ofHours(24));
        } catch (RuntimeException e) {
            log.warn("Redis unavailable bumping slot cache version for {}: {}", doctorId, e.getMessage());
        }
    }
}
