
-- 登录限制
local limitKey = KEYS[1]
local timeWindowSeconds = tonumber(ARGV[1])
local count = redis.call('INCR', limitKey)
if count == 1 or redis.call('TTL', limitKey) == -1 then
    redis.call('EXPIRE', limitKey, timeWindowSeconds)
end
return count