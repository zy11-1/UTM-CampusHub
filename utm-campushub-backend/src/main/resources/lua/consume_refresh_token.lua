-- KEYS[1]: refresh token state key, e.g. campushub:jwt:refresh:{jti}
-- Atomically verifies the refresh token is ACTIVE and marks it USED (keeping TTL).
-- Return codes:
--  1 = CONSUMED (valid once, now rotated/revoked)
--  0 = INVALID_OR_ALREADY_USED

local status = redis.call('GET', KEYS[1])
if status == 'ACTIVE' then
    redis.call('SET', KEYS[1], 'USED', 'KEEPTTL')
    return 1
end
return 0
