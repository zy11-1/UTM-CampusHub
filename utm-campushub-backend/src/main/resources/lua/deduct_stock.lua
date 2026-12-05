-- KEYS[1]: slot stock key, e.g. campushub:stock:{slotId}
-- KEYS[2]: user booked hash key, e.g. campushub:user_booked:{slotId}
-- ARGV[1]: userId
-- ARGV[2]: maxPerUser
-- Return codes:
--  1 = SUCCESS
-- -1 = STOCK_DEPLETED
-- -2 = USER_LIMIT_EXCEEDED

local stock = tonumber(redis.call('GET', KEYS[1]) or '-1')
if stock <= 0 then
    return -1
end

local userCount = tonumber(redis.call('HGET', KEYS[2], ARGV[1]) or '0')
local maxAllowed = tonumber(ARGV[2])
if userCount >= maxAllowed then
    return -2
end

redis.call('DECR', KEYS[1])
redis.call('HINCRBY', KEYS[2], ARGV[1], 1)
return 1
