import csv, requests

BASE = "http://localhost:8080"
users = [f"load_u{i}" for i in range(1, 101)]  
with open("tokens_100.csv", "w", newline="", encoding="utf-8") as f:
    w = csv.writer(f)
    for u in users:
        r = requests.post(f"{BASE}/api/auth/login", json={"username": u, "password": "123456"})
        r.raise_for_status()
        d = r.json()["data"]
        w.writerow([d["userId"], d["token"]])
print("done:", len(users))