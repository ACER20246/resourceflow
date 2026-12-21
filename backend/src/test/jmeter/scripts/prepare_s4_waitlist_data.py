import csv, uuid, requests

BASE = "http://localhost:8080"
with open("tokens_100.csv", encoding="utf-8") as f:
    users = list(csv.reader(f))[:80]  # [userId, token]

cancels = []
for i in range(20):
    slot_id = 99201 + i
    group = users[i * 4 : (i + 1) * 4]
    owner_token = group[0][1]

    # 1) 占满该时段
    r = requests.post(
        f"{BASE}/api/reservations",
        headers={"Authorization": f"Bearer {owner_token}"},
        json={"resourceId": 9901, "slotId": slot_id, "requestId": str(uuid.uuid4()), "remark": "s4-owner"},
    )
    r.raise_for_status()
    res_id = r.json()["data"]["reservationId"]
    cancels.append([res_id, owner_token])

    # 2) 3 名用户依次入队候补（queue_no = 1, 2, 3）
    for q, (_, w_token) in enumerate(group[1:], start=1):
        rw = requests.post(
            f"{BASE}/api/waitlists",
            headers={"Authorization": f"Bearer {w_token}"},
            json={"slotId": slot_id, "requestId": str(uuid.uuid4())},
        )
        rw.raise_for_status()
        assert rw.json()["data"]["queueNo"] == q, f"slot {slot_id} unexpected queueNo"

with open("s4_cancels.csv", "w", newline="", encoding="utf-8") as f:
    csv.writer(f).writerows(cancels)
print("done: 20 reservations + 60 waitlists -> s4_cancels.csv")