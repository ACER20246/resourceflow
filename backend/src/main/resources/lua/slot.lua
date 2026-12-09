-- resources/lua/slot.lua
--
-- 接口约定：
--   KEYS[1] = 待删除的 key（如 slot:claim:{slotId} 或 reservation:idempotent:{userId}:{requestId}）
--   ARGV[1] = 期望匹配的完整 value（如 token 或 "PROCESSING:" .. token）
--
-- 返回：
--   1 命中且已删除 / 0 参数无效、key 不存在或值不匹配

local key      = KEYS[1]
local expected = ARGV[1]

if key == nil or key == '' or expected == nil or expected == '' then
    return 0
end

local current = redis.call('GET', key)
if current == expected then
    return redis.call('DEL', key)
end

return 0