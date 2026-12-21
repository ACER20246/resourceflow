import csv
import math
from collections import Counter, defaultdict
from pathlib import Path

BASE = Path(__file__).resolve().parent


def load_jtl(rel_path: str):
    rows = []
    with (BASE / rel_path).open("r", encoding="utf-8", errors="replace", newline="") as f:
        for r in csv.DictReader(f):
            # 跳过异常截断行
            if not r.get("timeStamp") or not r.get("elapsed"):
                continue
            rows.append({
                "ts": int(r["timeStamp"]),
                "el": int(r["elapsed"]),
                "label": r["label"],
                "code": r["responseCode"],
                "ok": r["success"].lower() == "true",
                "err_msg": r.get("failureMessage", ""),
            })
    return rows


def pct(sorted_vals, p):
    if not sorted_vals:
        return 0
    idx = math.ceil(p / 100.0 * len(sorted_vals)) - 1
    return sorted_vals[max(0, min(idx, len(sorted_vals) - 1))]


def summarize(title, rel_path, skip_head_sec=0, skip_tail_sec=0, by_label=False):
    rows = load_jtl(rel_path)
    if not rows:
        print(f"=== {title} ({rel_path}): 空文件 ===")
        return None

    t_start = min(x["ts"] for x in rows)
    t_end = max(x["ts"] + x["el"] for x in rows)
    lo = t_start + skip_head_sec * 1000
    hi = t_end - skip_tail_sec * 1000
    window = [x for x in rows if lo <= x["ts"] <= hi]
    if not window:
        print(f"=== {title} ({rel_path}): 裁剪后为空 ===")
        return None

    dur_sec = (max(x["ts"] + x["el"] for x in window) - min(x["ts"] for x in window)) / 1000.0
    print(f"\n=== {title} | {rel_path} ===")
    print(f"全量样本={len(rows)}, 统计窗口样本={len(window)}, 剔除头={skip_head_sec}s/尾={skip_tail_sec}s, 有效时长={dur_sec:.2f}s")

    groups = defaultdict(list)
    if by_label:
        for x in window:
            groups[x["label"]].append(x)
    else:
        groups["ALL"] = window

    result = {}
    for label, items in sorted(groups.items()):
        els = sorted(x["el"] for x in items)
        codes = Counter(x["code"] for x in items)
        errs = sum(1 for x in items if not x["ok"])
        c5xx = sum(cnt for code, cnt in codes.items() if code.startswith("5"))
        qps = len(items) / dur_sec if dur_sec > 0 else 0
        avg = sum(els) / len(els)
        p50, p95, p99 = pct(els, 50), pct(els, 95), pct(els, 99)

        print(f"  [{label}] count={len(items)} | QPS/TPS={qps:.2f} | "
              f"min={els[0]}ms avg={avg:.2f}ms P50={p50}ms P95={p95}ms P99={p99}ms max={els[-1]}ms")
        print(f"          err={errs} ({errs/len(items)*100:.3f}%) | 5xx={c5xx} | responseCode={dict(codes)}")

        if errs:
            top_msgs = Counter(x["err_msg"] for x in items if not x["ok"]).most_common(3)
            print(f"          failureMessage Top3={top_msgs}")

        result[label] = {"qps": qps, "avg": avg, "p95": p95, "p99": p99, "codes": dict(codes), "5xx": c5xx, "errs": errs}
    return result


# 场景 1A：瞬时抢约（30 线程）
summarize("场景1A-关闸门", "test1/s1a_off.jtl")
summarize("场景1A-开闸门", "test1/s1a_on.jtl")

# 场景 1B：满员持续冲刷（60 秒，先不剔除；如前几秒波动明显可改 skip_head_sec=5）
s1b_off = summarize("场景1B-关闸门", "test2/s1b_off.jtl", skip_head_sec=0)
s1b_on = summarize("场景1B-开闸门", "test2/s1b_on.jtl", skip_head_sec=0)
if s1b_off and s1b_on:
    a, b = s1b_off["ALL"], s1b_on["ALL"]
    print("\n--- 场景1B 对比（开闸门 vs 关闸门）---")
    print(f"  QPS 变化: {a['qps']:.2f} -> {b['qps']:.2f} ({(b['qps']-a['qps'])/a['qps']*100:+.2f}%)")
    print(f"  Avg 变化: {a['avg']:.2f}ms -> {b['avg']:.2f}ms ({(b['avg']-a['avg'])/a['avg']*100:+.2f}%)")
    print(f"  P95 变化: {a['p95']}ms -> {b['p95']}ms ({(b['p95']-a['p95'])/a['p95']*100:+.2f}%)")
    print(f"  P99 变化: {a['p99']}ms -> {b['p99']}ms ({(b['p99']-a['p99'])/a['p99']*100:+.2f}%)")

# 场景 2：创建 -> 取消稳态吞吐（39.5 万行，剔除前 15s ramp-up，按 label 拆开算）
summarize("场景2-开闸门(稳态)", "test3/s2_on.jtl", skip_head_sec=15, by_label=True)

# 场景 3：Redis 故障注入 & 恢复
summarize("场景3-Redis宕机态", "test4/s3_down.jtl")
summarize("场景3-Redis恢复态", "test4/s3_recovered.jtl")

# 场景 4：候补递补并发取消
summarize("场景4-并发取消", "test5/s4.jtl")