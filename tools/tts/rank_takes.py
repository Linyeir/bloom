"""Listens to every take with Whisper and suggests the best one per line.

For each take: what did Whisper hear, how close is that to the text (0..1), how long is it,
does it clip? A score comes from that. The result goes to content/audio/ranking.json. The review page
then shows ★ at the suggestion and what was heard under each take, and can accept all clear cases at once.

Whisper tells whether the text is right and whether there is noise or garbled speech. It does not judge
how nice a take sounds, so listening to a sample of them stays worthwhile.

  python rank_takes.py              all takes not ranked yet
  python rank_takes.py --model openai/whisper-small.en
"""
import argparse
import difflib
import json
import pathlib
import re
import statistics
import time

ROOT = pathlib.Path(__file__).resolve().parents[2]
AUDIO = ROOT / "content" / "audio"
RANK = AUDIO / "ranking.json"

NUMS = {str(i): w for i, w in enumerate(
    "zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen "
    "sixteen seventeen eighteen nineteen twenty".split())}
# From this similarity on a take counts as "text is right", below it is suspicious
CLEAR = 0.92
BROKEN = 0.6


def words(s):
    s = s.lower().replace("-", " ").replace("’", "'")
    s = re.sub(r"[^a-z0-9' ]", " ", s)
    return [NUMS.get(w, w) for w in s.split()]


def similarity(expected, heard):
    # Character by character without spaces, so "push-ups" and "pushups" count the same
    a, b = "".join(words(expected)), "".join(words(heard))
    if not a:
        return 0.0
    return difflib.SequenceMatcher(None, a, b).ratio()


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--model", default="openai/whisper-small.en")
    args = ap.parse_args()

    import librosa
    import numpy as np
    import torch
    from transformers import pipeline

    lines = json.loads((AUDIO / "lines.json").read_text(encoding="utf-8"))
    rank = json.loads(RANK.read_text(encoding="utf-8")) if RANK.exists() else {}
    voices = sorted(p.name for p in (AUDIO / "raw").iterdir() if p.is_dir())

    todo = []
    for v in voices:
        for f in sorted((AUDIO / "raw" / v).glob("*_t*.wav")):
            k, t = f.stem.split("_t")
            if k not in lines:
                continue
            old = rank.get(v, {}).get(k, {}).get("takes", {}).get(t)
            if old and old.get("mtime") == int(f.stat().st_mtime):
                continue
            todo.append((v, k, t, f))
    print(f"{len(todo)} takes to rank.")

    if todo:
        device = 0 if torch.cuda.is_available() else -1
        asr = pipeline("automatic-speech-recognition", model=args.model, device=device,
                       dtype=torch.float16 if device == 0 else torch.float32)
        t0 = time.time()
        for i, (v, k, t, f) in enumerate(todo, 1):
            y, sr = librosa.load(f, sr=16_000, mono=True)
            heard = asr({"raw": y, "sampling_rate": 16_000})["text"].strip()
            peak = float(np.max(np.abs(y))) if len(y) else 0.0
            entry = rank.setdefault(v, {}).setdefault(k, {"takes": {}})
            entry["takes"][t] = {
                "heard": heard,
                "sim": round(similarity(lines[k]["text"], heard), 3),
                "dur": round(len(y) / 16_000, 2),
                "peak": round(peak, 3),
                "mtime": int(f.stat().st_mtime),
            }
            if i % 20 == 0 or i == len(todo):
                print(f"[{i}/{len(todo)}] ~{(time.time() - t0) / i * (len(todo) - i) / 60:.0f} min left")
                RANK.write_text(json.dumps(rank, indent=1, ensure_ascii=False), encoding="utf-8")

    # Speaking rate per voice (characters per second), to spot takes that are too fast or too long
    for v, per_key in rank.items():
        rates = [len(lines[k]["text"]) / tk["dur"] for k, e in per_key.items() if k in lines
                 for tk in e["takes"].values() if tk["dur"] > 0 and tk["sim"] >= CLEAR]
        typical = statistics.median(rates) if rates else 14.0
        for k, e in per_key.items():
            if k not in lines:
                continue
            for tk in e["takes"].values():
                rate = len(lines[k]["text"]) / tk["dur"] if tk["dur"] else typical
                off = abs(rate / typical - 1)                       # 0 = typisches Tempo
                tk["score"] = round(tk["sim"] - 0.4 * max(0.0, off - 0.25) - (0.15 if tk["peak"] > 0.98 else 0), 3)
            best = max(e["takes"], key=lambda t: e["takes"][t]["score"])
            e["best"] = best
            top = e["takes"][best]
            e["verdict"] = "clear" if top["sim"] >= CLEAR else ("broken" if top["sim"] < BROKEN else "unsure")

    RANK.write_text(json.dumps(rank, indent=1, ensure_ascii=False), encoding="utf-8")
    for v, per_key in rank.items():
        c = {"clear": 0, "unsure": 0, "broken": 0}
        for k, e in per_key.items():
            if k in lines and "verdict" in e:
                c[e["verdict"]] += 1
        print(f"{v}: {c['clear']} eindeutig, {c['unsure']} unsicher, {c['broken']} vermutlich kaputt")
    print("Go on on the review page: tools/tts/review_takes.sh")


if __name__ == "__main__":
    main()
