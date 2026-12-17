#!/usr/bin/env python3
"""Builds data/prices.json for the Thrissur Gold app. Standard library only, all sources free.

Sources
  spot gold USD/oz : https://api.gold-api.com/price/XAU  (no key)
  USD->INR         : https://open.er-api.com/v6/latest/USD (no key)
  backfill history : Yahoo Finance chart endpoint (GC=F, INR=X), first run only

Rate model (per gram, INR)
  24k = spot_usd_oz / 31.1035 * usd_inr * factor
  916 = 24k * 0.916
  factor = import duty + local premium. Calibrated from data/calibration.json.
"""
import json, os, sys, urllib.request
from datetime import datetime, timezone, timedelta

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DATA = os.path.join(ROOT, "data")
OZ = 31.1034768
DEFAULT_FACTOR = 1.14
KEEP_DAYS = 800


def get(url, ua=False):
    req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0" if ua else "ThrissurGoldPipeline/1.0"})
    with urllib.request.urlopen(req, timeout=30) as r:
        return json.load(r)


def load(name, default):
    p = os.path.join(DATA, name)
    if os.path.exists(p):
        with open(p, encoding="utf-8") as f:
            return json.load(f)
    return default


def save(name, obj):
    with open(os.path.join(DATA, name), "w", encoding="utf-8") as f:
        json.dump(obj, f, separators=(",", ":"), ensure_ascii=False)


def yahoo_series(symbol):
    """Returns {date: (open, high, low, close)}."""
    j = get(f"https://query1.finance.yahoo.com/v8/finance/chart/{symbol}?range=2y&interval=1d", ua=True)
    res = j["chart"]["result"][0]
    q = res["indicators"]["quote"][0]
    out = {}
    for ts, o, h, l, c in zip(res["timestamp"], q["open"], q["high"], q["low"], q["close"]):
        if c and o and h and l:
            out[datetime.fromtimestamp(ts, timezone.utc).strftime("%Y-%m-%d")] = (float(o), float(h), float(l), float(c))
    return out


def backfill():
    gold, fx = yahoo_series("GC=F"), yahoo_series("INR=X")
    rows, last_fx = [], None
    for d in sorted(gold):
        last_fx = fx[d][3] if d in fx else last_fx
        if last_fx:
            o, h, l, c = gold[d]
            rows.append({"d": d, "usd": round(c, 2), "fx": round(last_fx, 4),
                         "o": round(o, 2), "h": round(h, 2), "l": round(l, 2)})
    return rows


def main():
    raw = load("raw_history.json", [])
    if len(raw) < 30 or any("h" not in r for r in raw[:5]):
        print("Backfilling history from Yahoo...")
        try:
            raw = backfill()
        except Exception as e:
            print("Backfill failed:", e)

    usd = float(get("https://api.gold-api.com/price/XAU")["price"])
    fx = float(get("https://open.er-api.com/v6/latest/USD")["rates"]["INR"])
    now = datetime.now(timezone.utc)
    ist = now + timedelta(hours=5, minutes=30)
    today = ist.strftime("%Y-%m-%d")

    # today's point (overwritten through the day, last value = latest)
    old = next((r for r in raw if r["d"] == today), {})
    o = old.get("o", usd)
    h = max(old.get("h", usd), usd)
    l = min(old.get("l", usd), usd)
    raw = [r for r in raw if r["d"] != today] + [
        {"d": today, "usd": round(usd, 2), "fx": round(fx, 4), "o": round(o, 2), "h": round(h, 2), "l": round(l, 2)}]
    raw = sorted(raw, key=lambda r: r["d"])[-KEEP_DAYS:]

    # calibration: user types today's posted 916 rate once; factor is solved from it
    state = load("state.json", {"factor": DEFAULT_FACTOR, "calibrated_on": None})
    cal = load("calibration.json", {})
    rate = cal.get("rate_916_per_gram")
    if rate and cal.get("date") and cal["date"] != state.get("calibrated_on"):
        f = float(rate) / (0.916 * usd / OZ * fx)
        if 0.95 <= f <= 1.25:
            state = {"factor": round(f, 5), "calibrated_on": cal["date"]}
            print("New factor", state["factor"])
        else:
            print("Calibration ignored, implausible factor", f)
    save("state.json", state)
    factor = state["factor"]

    hist = []
    for r in raw:
        k = r["fx"] * factor / OZ
        c24 = r["usd"] * k
        hist.append({
            "d": r["d"], "usd": r["usd"], "fx": r["fx"], "r24": round(c24, 2), "r916": round(c24 * 0.916, 2),
            "o": round(r.get("o", r["usd"]) * k, 2), "h": round(r.get("h", r["usd"]) * k, 2),
            "l": round(r.get("l", r["usd"]) * k, 2),
        })

    save("raw_history.json", raw)
    save("prices.json", {
        "updated": now.strftime("%Y-%m-%dT%H:%M:%SZ"),
        "usd_oz": round(usd, 2), "usd_inr": round(fx, 4),
        "factor": factor, "calibrated_on": state["calibrated_on"],
        "history": hist,
    })
    print("OK", today, "24k/g", hist[-1]["r24"], "916/g", hist[-1]["r916"], "points", len(hist))


if __name__ == "__main__":
    try:
        main()
    except Exception as e:
        print("ERROR", e)
        sys.exit(1)
