from datetime import date, timedelta
from pathlib import Path

CATEGORY_ID = 9901
RESOURCE_ID = 9901
S2_COUNT = 50   # 如果场景 2 跑 100 线程，改成 100 即可
S4_COUNT = 20
OUT_FILE = Path("load_slots.sql")

lines = [
    "SET NAMES utf8mb4;",
    "",
    "-- 1. 压测分类（1 个）",
    f"INSERT INTO `category` (`category_id`, `name`, `description`, `status`) VALUES",
    f"({CATEGORY_ID}, '压测分类', '压力测试专用', 'ENABLED')",
    "ON DUPLICATE KEY UPDATE `status` = 'ENABLED';",
    "",
    "-- 2. 压测研修室（1 个）",
    f"INSERT INTO `resource` (`resource_id`, `category_id`, `name`, `location`, `capacity`, `description`, `status`) VALUES",
    f"({RESOURCE_ID}, {CATEGORY_ID}, '压测研修室-1', '压测楼101', 1, '压力测试专用', 'ENABLED')",
    "ON DUPLICATE KEY UPDATE `status` = 'ENABLED';",
    "",
    "-- 3. 压测时段（场景1/3: 1 个 + 场景2: 50 个 + 场景4: 20 个）",
    "INSERT IGNORE INTO `resource_slot`",
    "(`slot_id`, `resource_id`, `slot_date`, `start_time`, `end_time`, `booking_capacity`, `reserved_count`, `version`, `status`)",
    "VALUES",
]

slot_rows = []

# 场景 1 & 场景 3：1 个时段（99001）
slot_rows.append(
    f"(99001, {RESOURCE_ID}, '2027-01-10', '08:00:00', '10:00:00', 1, 0, 0, 'AVAILABLE')"
)

# 场景 2：50 个独立时段（99101 ~ 99150），每天 1 个
s2_start = date(2027, 2, 1)
for i in range(S2_COUNT):
    d = (s2_start + timedelta(days=i)).isoformat()
    slot_rows.append(
        f"({99101 + i}, {RESOURCE_ID}, '{d}', '09:00:00', '10:00:00', 1, 0, 0, 'AVAILABLE')"
    )

# 场景 4：20 个独立时段（99201 ~ 99220），每天 1 个
s4_start = date(2027, 6, 1)
for i in range(S4_COUNT):
    d = (s4_start + timedelta(days=i)).isoformat()
    slot_rows.append(
        f"({99201 + i}, {RESOURCE_ID}, '{d}', '14:00:00', '15:00:00', 1, 0, 0, 'AVAILABLE')"
    )

lines.append(",\n".join(slot_rows) + ";")

OUT_FILE.write_text("\n".join(lines) + "\n", encoding="utf-8")
print(f"Generated {OUT_FILE.resolve()} (1 category, 1 resource, {len(slot_rows)} slots)")