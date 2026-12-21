-- 接口约定：
--   KEYS[1] = 幂等键（如 reservation:idempotent:{userId}:{requestId}）
--   KEYS[2] = 已满键（如 slot:full:{slotId}）
--   KEYS[3] = 抢占锁键（如 slot:claim:{slotId}）
--   ARGV[1] = 持有者 token
--   ARGV[2] = 处理中幂等键 TTL（秒）
--   ARGV[3] = 抢占锁 TTL（秒）
--
-- 返回：
--   ACQUIRED    成功写入幂等键与抢占锁
--   DONE:xxx    幂等命中已完成，返回 DONE:reservationId
--   IN_PROGRESS 同一请求正在处理中
--   FULL        时段已满
--   BUSY        时段已被其他请求抢占
--   INVALID     参数无效（Java 侧按 DEGRADED 降级放行）

local idemKey  =  KEYS[1]
local fullKey  =  KEYS[2]
local claimKey =  KEYS[3]
local token    =  ARGV[1]
local processingTtl = tonumber(ARGV[2])
local claimTtl      = tonumber(ARGV[3])

if idemKey == nil or idemKey == '' or fullKey == nil or fullKey == '' or claimKey == nil or claimKey == '' or token == nil or token == '' then
    return 'INVALID'
end

if processingTtl == nil or claimTtl == nil or processingTtl <= 0 or claimTtl <= 0 then
    return 'INVALID'
end

local idemVal = redis.call('GET', idemKey)
if idemVal then
  if string.sub(idemVal, 1, 5) == 'DONE:' then
    return idemVal                  -- 原样返回，如 DONE:10086
  end
  return 'IN_PROGRESS'              -- 存在且非 DONE 前缀
end

if redis.call('EXISTS', fullKey) == 1 then
    return 'FULL'                   -- 已满
end

if redis.call('EXISTS', claimKey) == 1 then
    return 'BUSY'                   -- 已被占用
end

redis.call('SET', idemKey, 'PROCESSING:' .. token, 'EX', processingTtl)
redis.call('SET', claimKey, token, 'EX', claimTtl)
return 'ACQUIRED'