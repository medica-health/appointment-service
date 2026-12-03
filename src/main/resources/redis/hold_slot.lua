-- Create a slot hold atomically (SRS 8.3). One hold per user; holds on one doctor may not overlap.
--
-- KEYS[1] slot-holds:{doctorId}     sorted set, score = expiry (ms), member = holdId|startMs|endMs|holderId|clinicId
-- KEYS[2] slot-hold:user:{userId}   string "doctorId|member", TTL = hold TTL: the user's single current hold
-- ARGV    holdId, startMs, endMs, holderId, clinicId, ttlMs, doctorId
--
-- Returns {1, expiryMs} when held, or {0, heldUntilMs} when another user holds an overlapping range.
--
-- The previous hold may be on another doctor, so this touches a key outside KEYS: Redis must be a
-- single node (ElastiCache cluster mode off).

-- 1. Use Redis' clock so app servers with skewed clocks agree, and drop expired holds.
local t = redis.call('TIME')
local now = tonumber(t[1]) * 1000 + math.floor(tonumber(t[2]) / 1000)
redis.call('ZREMRANGEBYSCORE', KEYS[1], '-inf', now)

local startMs = tonumber(ARGV[2])
local endMs = tonumber(ARGV[3])
local holder = ARGV[4]
local ttlMs = tonumber(ARGV[6])

-- 2. Another user holding an overlapping range on this doctor -> conflict with heldUntil.
local members = redis.call('ZRANGE', KEYS[1], 0, -1, 'WITHSCORES')
for i = 1, #members, 2 do
  local _, _, s, e, h = string.find(members[i], '^[^|]+|(%d+)|(%d+)|([^|]+)|')
  if h ~= holder and tonumber(s) < endMs and startMs < tonumber(e) then
    return {0, tonumber(members[i + 1])}
  end
end

-- 3. Release the caller's previous hold, if any (one hold per user).
local prev = redis.call('GET', KEYS[2])
if prev then
  local sep = string.find(prev, '|', 1, true)
  redis.call('ZREM', 'slot-holds:' .. string.sub(prev, 1, sep - 1), string.sub(prev, sep + 1))
end

-- 4. Store the hold for ttlMs.
local member = ARGV[1] .. '|' .. ARGV[2] .. '|' .. ARGV[3] .. '|' .. holder .. '|' .. ARGV[5]
local expiry = now + ttlMs
redis.call('ZADD', KEYS[1], expiry, member)
if redis.call('PTTL', KEYS[1]) < ttlMs then
  redis.call('PEXPIRE', KEYS[1], ttlMs)
end
redis.call('SET', KEYS[2], ARGV[7] .. '|' .. member, 'PX', ttlMs)
return {1, expiry}
