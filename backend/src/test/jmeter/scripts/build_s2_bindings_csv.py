import csv

with open("tokens_100.csv", encoding="utf-8") as f:
    tokens = list(csv.reader(f))[:50] 

with open("s2_binding.csv", "w", newline="", encoding="utf-8") as f:
    w = csv.writer(f)
    for i, (_, tok) in enumerate(tokens):
        w.writerow([9901, 99101 + i, tok])  # resourceId,slotId,token
print("generated s2_binding.csv:", len(tokens))