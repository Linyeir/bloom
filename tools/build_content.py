"""Übersetzt content/programs/*.yaml in das kompakte JSON der App und kopiert die ausgewählten Audios.

  app/src/main/assets/content/<programm>.json
  app/src/main/assets/audio/<stimme>/<schlüssel>.ogg   (Opus, mono, 32 kbit/s; braucht ffmpeg)

Aufruf:  python3 tools/build_content.py            JSON + Audio
         python3 tools/build_content.py --no-audio nur JSON
Audio-Auswahl: content/audio/selection.json (von review_takes.py). Ohne Auswahl wird Take 1 genommen.
Schnitt: content/audio/trims.json (Anfang/Ende in Sekunden, gilt nur für den dort genannten Take).

Segmente: Sehr kurze Ansagen wie ein Countdown klingen einzeln erzeugt oft nur nach Geräusch.
Deshalb steht der ganze Countdown als ein Satz unter `segments:` im YAML, und Cues verweisen mit
`part: [name, index]` auf ein Stück daraus. Beim Bauen wird der gewählte Take an seinen längsten
Pausen in so viele Stücke geschnitten, wie der Text durch „...“ getrennte Teile hat.
"""
import re
import argparse
import json
import pathlib
import shutil
import subprocess
import sys

import yaml

ROOT = pathlib.Path(__file__).resolve().parents[1]
CONTENT = ROOT / "content"
ASSETS = ROOT / "app" / "src" / "main" / "assets"
sys.path.insert(0, str(ROOT / "tools" / "tts"))
from generate_audio import key_for  # noqa: E402  (gleiche Schlüssel wie bei der Erzeugung)


def ms(v):
    if isinstance(v, (int, float)):
        return int(v * 1000)
    m, s = str(v).split(":")
    return (int(m) * 60 + int(s)) * 1000


def split_parts(text):
    """„Ten... nine... eight.“ -> ["Ten", "nine", "eight"]"""
    return [p for p in (x.strip(" .") for x in re.split(r"\.\.\.", text)) if p]


class Compiler:
    def __init__(self, d):
        self.d = d
        self.dm = d.get("default_mood", "calm")
        self.texts = {}
        self.segments = {}   # Schlüssel des ganzen Satzes -> Anzahl Stücke

    def key(self, text, mood=None):
        text = " ".join(str(text).split())
        k = key_for(text, mood or self.dm)
        self.texts[k] = text
        return k

    def cue(self, c):
        out = {"atMs": ms(c["at"])}
        if "say" in c:
            out["say"] = self.key(c["say"], c.get("mood"))
        elif "part" in c:
            name, i = c["part"]
            full = self.d["segments"][name]
            n = len(split_parts(full))
            if not 0 <= i < n:
                raise SystemExit(f"part [{name}, {i}]: der Satz hat nur {n} Teile")
            k = self.key(full, c.get("mood"))
            self.segments[k] = n
            out["say"] = f"{k}_s{i}"
        elif "pool" in c:
            out["pool"] = c["pool"]
        elif "sound" in c:
            out["sound"] = c["sound"]
        return out

    def step(self, st):
        sides = st.get("sides", 1)
        dur = ms(st["duration_per_side"]) * sides if "duration_per_side" in st else ms(st["duration"])
        return {
            "id": st["id"], "type": st["type"], "title": st.get("title", st["id"]),
            "hint": st.get("hint", ""), "pose": st.get("pose"), "durationMs": dur, "sides": sides,
            "showTimer": st["type"] not in ("stillness",),
            "cues": sorted((self.cue(c) for c in st.get("cues") or []), key=lambda c: c["atMs"]),
        }

    def interval_steps(self, sec):
        iv = self.d["interval"]
        work, rest, half = ms(iv["work"]), ms(iv["rest"]), ms(iv["halfway_at"])
        n_tones = iv.get("countdown_tones", 3)
        raw = sec["steps"]
        steps = [{"id": "start", "type": "transition", "title": "Get ready", "hint": raw[0]["title"],
                  "pose": None, "durationMs": 5000, "sides": 1, "showTimer": True,
                  "cues": [{"atMs": 0, "pool": "start"}]}]
        for i, st in enumerate(raw):
            cues = [{"atMs": 0, "say": self.key(st["say"])}]
            cues.append({"atMs": half, "say": self.key(st["halfway_say"])} if st.get("halfway_say")
                        else {"atMs": half, "pool": "halfway"})
            cues += [{"atMs": work - 1000 * j, "sound": "tick"} for j in range(n_tones, 0, -1)]
            steps.append({"id": st["id"], "type": "guided", "title": st["title"], "hint": st.get("hint", ""),
                          "pose": st.get("pose"), "durationMs": work, "sides": 1, "showTimer": True, "cues": cues})
            if i + 1 < len(raw):
                nxt = raw[i + 1]
                steps.append({"id": f"rest_{i + 1}", "type": "rest", "title": "Breathe", "hint": nxt["title"],
                              "pose": nxt.get("pose"), "durationMs": rest, "sides": 1, "showTimer": True,
                              "cues": [{"atMs": 0, "say": self.key(nxt["name_say"])}]})
        steps.append({"id": "closing", "type": "transition", "title": "Done", "hint": "", "pose": None,
                      "durationMs": 5000, "sides": 1, "showTimer": False, "cues": [{"atMs": 0, "pool": "closing"}]})
        return steps

    def compile(self):
        d = self.d
        sections = []
        for sec in d.get("sections") or []:
            steps = self.interval_steps(sec) if d.get("interval") else [self.step(s) for s in sec["steps"]]
            sections.append({"id": sec["id"], "title": sec.get("title", sec["id"]), "steps": steps})
        by_id = {s["id"]: s for s in sections}
        variants = []
        for v in d.get("variants") or []:
            total = sum(st["durationMs"] for sid in v["sections"] for st in by_id[sid]["steps"])
            variants.append({"id": v["id"], "title": v["title"], "sectionIds": v["sections"],
                             "durationMin": round(total / 60000)})
        out = {
            "id": d["id"], "title": d["title"], "subtitle": d.get("subtitle", ""),
            "variants": variants, "sections": sections,
            "pools": {p: [self.key(t) for t in items] for p, items in (d.get("pools") or {}).items()},
        }
        if d.get("warmup"):
            out["warmup"] = self.step(d["warmup"])
        if d.get("exercises"):
            out["exercises"] = {g: [dict(e, say=self.key(e["say"])) for e in exs] for g, exs in d["exercises"].items()}
            for g in out["exercises"].values():
                for e in g:
                    e.setdefault("timed", False)
        for k in ("schedule", "progression", "adaptation", "feedback"):
            if d.get(k) is not None:
                out[k] = d[k]
        if d.get("tests"):
            out["tests"] = {k: self.key(t) for k, t in d["tests"].items()}
        out["texts"] = self.texts
        out["segments"] = self.segments
        return out


def silences(ffmpeg, src):
    """Pausen im Take als Liste (anfang, ende) in Sekunden, über ffmpeg silencedetect."""
    res = subprocess.run([ffmpeg, "-hide_banner", "-i", str(src), "-af", "silencedetect=noise=-38dB:d=0.12", "-f", "null", "-"],
                         capture_output=True, text=True)
    starts = [float(x) for x in re.findall(r"silence_start: ([\d.]+)", res.stderr)]
    ends = [float(x) for x in re.findall(r"silence_end: ([\d.]+)", res.stderr)]
    return list(zip(starts, ends))


def duration(src):
    ffprobe = shutil.which("ffprobe") or "ffprobe"
    out = subprocess.run([ffprobe, "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", str(src)],
                         capture_output=True, text=True).stdout
    return float(out.strip() or 0)


def encode(ffmpeg, src, dst, start=None, end=None):
    """Take nach Opus, optional nur der Ausschnitt start..end (Sekunden)."""
    cmd = [ffmpeg, "-loglevel", "error", "-y"]
    if start:
        cmd += ["-ss", f"{start:.3f}"]
    if end:
        cmd += ["-t", f"{end - (start or 0):.3f}"]
    # kurzes Ein- und Ausblenden, damit ein Schnitt nicht knackt
    cmd += ["-i", str(src), "-af", "afade=t=in:d=0.015,areverse,afade=t=in:d=0.03,areverse",
            "-ac", "1", "-ar", "24000", "-c:a", "libopus", "-b:a", "32k", "-application", "voip", str(dst)]
    subprocess.run(cmd, check=True)


def build_audio(all_keys, segments):
    ffmpeg = shutil.which("ffmpeg")
    if not ffmpeg:
        print("ffmpeg nicht gefunden: Audio wird übersprungen (z. B. sudo apt install ffmpeg).")
        return
    audio = CONTENT / "audio"
    raw = audio / "raw"
    sel_file, trim_file = audio / "selection.json", audio / "trims.json"
    sel = json.loads(sel_file.read_text(encoding="utf-8")) if sel_file.exists() else {}
    trims = json.loads(trim_file.read_text(encoding="utf-8")) if trim_file.exists() else {}
    newest_meta = max((p.stat().st_mtime for p in (sel_file, trim_file) if p.exists()), default=0)
    if not raw.exists():
        print("Noch keine Audios in content/audio/raw.")
        return
    for vdir in sorted(p for p in raw.iterdir() if p.is_dir()):
        v = vdir.name
        dst_dir = ASSETS / "audio" / v
        dst_dir.mkdir(parents=True, exist_ok=True)
        done = missing = 0
        problems = []
        for k in sorted(all_keys | set(segments)):
            choice = sel.get(v, {}).get(k, "1")
            if choice == "redo":
                choice = "1"
            src = vdir / f"{k}_t{choice}.wav"
            if not src.exists():
                missing += 1
                continue
            tr = trims.get(v, {}).get(k)
            start, end = (tr.get("start"), tr.get("end")) if tr and tr.get("take") == choice else (None, None)
            n = segments.get(k)
            outs = [dst_dir / f"{k}_s{i}.ogg" for i in range(n)] if n else [dst_dir / f"{k}.ogg"]
            if all(o.exists() and o.stat().st_mtime >= max(src.stat().st_mtime, newest_meta) for o in outs):
                done += 1
                continue
            if not n:
                encode(ffmpeg, src, outs[0], start, end)
                done += 1
                continue
            # Segmente: an den n-1 längsten Pausen schneiden (innerhalb des gewählten Ausschnitts)
            lo, hi = (start or 0.0) + 0.05, (end or duration(src)) - 0.05
            gaps = sorted(((e - a, (a + e) / 2) for a, e in silences(ffmpeg, src) if a > lo and e < hi), reverse=True)
            inner = gaps[: n - 1]
            if len(inner) < n - 1:
                problems.append(f"{k} ({v}): nur {len(inner) + 1} von {n} Stücken erkannt, anderen Take wählen")
                continue
            if len(gaps) >= n and gaps[n - 1][0] > inner[-1][0] - 0.04:
                problems.append(f"{k} ({v}): Schnitt knapp, in der App einmal anhören (oder anderen Take)")
            cuts = sorted(mid for _, mid in inner)
            bounds = [start or 0.0] + cuts + [end]
            for i, o in enumerate(outs):
                encode(ffmpeg, src, o, bounds[i], bounds[i + 1])
            done += 1
        print(f"Audio {v}: {done} Dateien, {missing} fehlen noch")
        for p in problems:
            print("  ! " + p)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--no-audio", action="store_true")
    args = ap.parse_args()
    out_dir = ASSETS / "content"
    out_dir.mkdir(parents=True, exist_ok=True)
    keys, segments = set(), {}
    for f in sorted((CONTENT / "programs").glob("*.yaml")):
        prog = Compiler(yaml.safe_load(f.read_text(encoding="utf-8"))).compile()
        segments.update(prog.pop("segments"))
        keys |= set(prog["texts"]) - set(segments)
        (out_dir / f"{prog['id']}.json").write_text(json.dumps(prog, ensure_ascii=False), encoding="utf-8")
        print(f"{prog['id']}: {len(prog['texts'])} Sätze, Varianten: " +
              ", ".join(f"{v['id']} ~{v['durationMin']} min" for v in prog["variants"]))
    app = yaml.safe_load((CONTENT / "app.yaml").read_text(encoding="utf-8"))
    app_keys = {}
    for k, t in app.get("lines", {}).items():
        kk = key_for(" ".join(t.split()), app.get("default_mood", "calm"))
        app_keys[k] = kk
        keys.add(kk)
    (out_dir / "app.json").write_text(json.dumps({"lines": app_keys}), encoding="utf-8")
    if not args.no_audio:
        build_audio(keys, segments)


if __name__ == "__main__":
    main()
