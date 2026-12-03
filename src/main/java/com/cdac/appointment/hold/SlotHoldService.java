package com.cdac.appointment.hold;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Slot holds in Redis (SRS 8.3, FR-APT-4): a short reservation while a patient confirms. Advisory only;
 * Postgres re-validates every booking. The Lua scripts in {@code resources/redis/} do the work atomically
 * and were tested against Redis 7.4.
 *
 * <ul>
 *   <li>{@link #hold}: Redis down → {@link HoldUnavailableException} (the endpoint answers 503 and the
 *       client books directly).</li>
 *   <li>{@link #heldByOther}: Redis down → empty, i.e. booking step 8 is skipped (fail open).</li>
 *   <li>{@link #release}: Redis down → logged and ignored; the hold expires with its TTL.</li>
 * </ul>
 */
@Service
public class SlotHoldService {

    private static final Logger log = LoggerFactory.getLogger(SlotHoldService.class);

    private static final RedisScript<List> HOLD =
            RedisScript.of(new ClassPathResource("redis/hold_slot.lua"), List.class);
    private static final RedisScript<Long> RELEASE =
            RedisScript.of(new ClassPathResource("redis/release_hold.lua"), Long.class);

    private final StringRedisTemplate redis;
    private final long ttlMs;

    public SlotHoldService(StringRedisTemplate redis, @Value("${app.slots.hold-ttl-seconds:300}") long ttlSeconds) {
        this.redis = redis;
        this.ttlMs = Math.clamp(ttlSeconds, 30, 900) * 1000L;   // allowed 30-900 s
    }

    static String doctorKey(UUID doctorId) {
        return "slot-holds:" + doctorId;
    }

    static String userKey(UUID userId) {
        return "slot-hold:user:" + userId;
    }

    /**
     * Hold {@code [start, end)} for {@code holderId}. The caller must already have resolved the slot with
     * clinic-doctor-service and checked it isn't booked (SRS 8.3: "the same checks as a booking").
     */
    public HoldResult hold(UUID doctorId, UUID clinicId, Instant start, Instant end, UUID holderId) {
        String holdId = UUID.randomUUID().toString();
        try {
            List<?> result = redis.execute(HOLD, List.of(doctorKey(doctorId), userKey(holderId)),
                    holdId, String.valueOf(start.toEpochMilli()), String.valueOf(end.toEpochMilli()),
                    holderId.toString(), clinicId.toString(), String.valueOf(ttlMs), doctorId.toString());
            boolean held = ((Number) result.get(0)).longValue() == 1;
            Instant until = Instant.ofEpochMilli(((Number) result.get(1)).longValue());
            return held ? HoldResult.held(UUID.fromString(holdId), until) : HoldResult.conflict(until);
        } catch (RuntimeException e) {
            log.warn("Redis unavailable creating a slot hold: {}", e.getMessage());
            throw new HoldUnavailableException();
        }
    }

    /**
     * Booking step 8: does another user hold a range overlapping {@code [start, end)} on this doctor?
     * Returns their hold's expiry, or empty if none or if Redis is down.
     */
    public Optional<Instant> heldByOther(UUID doctorId, Instant start, Instant end, UUID userId) {
        try {
            long now = System.currentTimeMillis();
            var members = redis.opsForZSet().rangeByScoreWithScores(doctorKey(doctorId), now, Double.MAX_VALUE);
            if (members == null) {
                return Optional.empty();
            }
            for (var m : members) {
                String[] p = m.getValue().split("\\|");     // holdId|startMs|endMs|holderId|clinicId
                boolean overlaps = Long.parseLong(p[1]) < end.toEpochMilli() && start.toEpochMilli() < Long.parseLong(p[2]);
                if (overlaps && !p[3].equals(userId.toString())) {
                    return Optional.of(Instant.ofEpochMilli(m.getScore().longValue()));
                }
            }
            return Optional.empty();
        } catch (RuntimeException e) {
            log.warn("Redis unavailable checking slot holds, skipping: {}", e.getMessage());
            return Optional.empty();
        }
    }

    /** The user's current hold, if any ({@code GET /api/appointments/holds/me}). */
    public Optional<CurrentHold> current(UUID userId) {
        try {
            String v = redis.opsForValue().get(userKey(userId));     // doctorId|holdId|startMs|endMs|holderId|clinicId
            if (v == null) {
                return Optional.empty();
            }
            String[] p = v.split("\\|");
            Long ttl = redis.getExpire(userKey(userId), java.util.concurrent.TimeUnit.MILLISECONDS);
            return Optional.of(new CurrentHold(UUID.fromString(p[1]), UUID.fromString(p[0]), UUID.fromString(p[5]),
                    Instant.ofEpochMilli(Long.parseLong(p[2])), Instant.ofEpochMilli(Long.parseLong(p[3])),
                    Instant.now().plusMillis(ttl == null || ttl < 0 ? 0 : ttl)));
        } catch (RuntimeException e) {
            log.warn("Redis unavailable reading a hold: {}", e.getMessage());
            return Optional.empty();
        }
    }

    /** Release {@code holdId}, or any hold of the user when {@code holdId} is null. True if one was released. */
    public boolean release(UUID userId, UUID holdId) {
        try {
            Long n = redis.execute(RELEASE, List.of(userKey(userId)), holdId == null ? "*" : holdId.toString());
            return n != null && n == 1;
        } catch (RuntimeException e) {
            log.warn("Redis unavailable releasing a hold: {}", e.getMessage());
            return false;
        }
    }

    public record HoldResult(boolean held, UUID holdId, Instant until) {
        static HoldResult held(UUID holdId, Instant until) {
            return new HoldResult(true, holdId, until);
        }

        static HoldResult conflict(Instant heldUntil) {
            return new HoldResult(false, null, heldUntil);
        }
    }

    public record CurrentHold(UUID holdId, UUID doctorId, UUID clinicId, Instant startAt, Instant endAt,
                              Instant expiresAt) {
    }

    /** Redis is down: the hold endpoint answers 503 and the client books directly. */
    public static class HoldUnavailableException extends RuntimeException {
        public HoldUnavailableException() {
            super("Slot holds are temporarily unavailable");
        }
    }
}
