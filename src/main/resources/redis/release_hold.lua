-- Release a user's hold (SRS 8.3: DELETE /holds/:holdId, and after a booking commits).
--
-- KEYS[1] slot-hold:user:{userId}
-- ARGV[1] holdId to release, or '*' for whatever the user currently holds
--
-- Returns 1 if a hold was released, 0 if the user had none (or a different one).

local prev = redis.call('GET', KEYS[1])
if not prev then
  return 0
end
local sep = string.find(prev, '|', 1, true)
local doctorId = string.sub(prev, 1, sep - 1)
local member = string.sub(prev, sep + 1)
local holdId = string.sub(member, 1, string.find(member, '|', 1, true) - 1)
if ARGV[1] ~= '*' and ARGV[1] ~= holdId then
  return 0
end
redis.call('ZREM', 'slot-holds:' .. doctorId, member)
redis.call('DEL', KEYS[1])
return 1
