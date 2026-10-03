"""Erzeugt alle Ansagen von Bloom mit Chatterbox (GPU), für beide Stimmen, mit mehreren Takes.

Liest content/programs/*.yaml und content/app.yaml, sammelt jeden gesprochenen Satz,
und legt ab:
  content/audio/lines.json                     Katalog: Schlüssel -> Text, Stimmung, Fundstellen
  content/audio/raw/<stimme>/<schlüssel>_t<n>.wav
Schlüssel = sha1(stimmung|text)[:12]. Schon vorhandene Dateien werden übersprungen,
d. h. das Skript kann jederzeit abgebrochen und neu gestartet werden.

  --takes 3            Versionen pro Satz (Standard 3)
  --voices bella nicole
  --only morning       nur ein Programm
  --redo               Sätze neu erzeugen, die auf der Auswahlseite als "neu" markiert sind
  --dry-run            nur zählen
"""
import argparse
import hashlib
import json
import pathlib
import random
import time

import yaml

ROOT = pathlib.Path(__file__).resolve().parents[2]
CONTENT = ROOT / "content"
AUDIO = CONTENT / "audio"
VOICES_DIR = pathlib.Path(__file__).parent / "voices"
SHORT_TAKES = 6
MOODS = {"calm": (0.35, 0.3), "neutral": (0.5, 0.5), "warm": (0.7, 0.3)}
# Per-voice adjustments for single lines that keep coming out wrong. The key and the
# text stay the same, so selections and the review page are unaffected.
# (voice, key) -> (exaggeration, cfg_weight)
TWEAKS = {
    # "Breathe into your chest. ..." (warm): "breathe" was heavily over-stressed
    ("nicole", "27c8c2f900d7"): (0.35, 0.3),
    # "Your hips thank you." (warm): "thank you" came out as its own sentence
    ("nicole", "393f1866305f"): (0.5, 0.5),
}
# (voice, key) -> other wordings to speak instead of the line text. Takes cycle through
# the list, so each wording gets tried. The log prints which wording a take used.
SPEAK_AS = {
    # "Your hips thank you.": keep "thank you" from breaking off into its own sentence
    ("nicole", "393f1866305f"): [
        "Your hips thank-you.",
        "And your hips thank you.",
        "Your hips are thanking you.",
        "Your hips thank you,",
    ],
}


def key_for(text, mood):
    return hashlib.sha1(f"{mood}|{text}".encode()).hexdigest()[:12]


def collect():
    lines = {}

    def add(text, mood, where):
        text = " ".join(str(text).split())
        k = key_for(text, mood)
        e = lines.setdefault(k, {"text": text, "mood": mood, "where": []})
        e["where"].append(where)

    def cues(cs, dm, where):
        for c in cs or []:
            if "say" in c:
                add(c["say"], c.get("mood", dm), where)

    for f in sorted((CONTENT / "programs").glob("*.yaml")):
        d = yaml.safe_load(f.read_text(encoding="utf-8"))
        pid, dm = d["id"], d.get("default_mood", "calm")
        for pool, items in (d.get("pools") or {}).items():
            for i, t in enumerate(items):
                add(t, dm, f"{pid}.pool.{pool}.{i}")
        for name, t in (d.get("segments") or {}).items():
            add(t, dm, f"{pid}.segment.{name}")
        for sec in d.get("sections") or []:
            for st in sec.get("steps") or []:
                w = f"{pid}.{st['id']}"
                cues(st.get("cues"), dm, w)
                for fld in ("say", "name_say", "halfway_say"):
                    if st.get(fld):
                        add(st[fld], dm, f"{w}.{fld}")
        if d.get("warmup"):
            cues(d["warmup"].get("cues"), dm, f"{pid}.warmup")
        for k, t in (d.get("tests") or {}).items():
            add(t, dm, f"{pid}.tests.{k}")
        for grp, exs in (d.get("exercises") or {}).items():
            for ex in exs:
                add(ex["say"], dm, f"{pid}.exercise.{ex['id']}")
    app = CONTENT / "app.yaml"
    if app.exists():
        d = yaml.safe_load(app.read_text(encoding="utf-8"))
        for k, t in (d.get("lines") or {}).items():
            add(t, d.get("default_mood", "calm"), f"app.{k}")
    return lines


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--takes", type=int, default=3)
    ap.add_argument("--voices", nargs="*", default=["bella", "nicole"])
    ap.add_argument("--only", default=None)
    ap.add_argument("--redo", action="store_true")
    ap.add_argument("--dry-run", action="store_true")
    args = ap.parse_args()

    lines = collect()
    AUDIO.mkdir(parents=True, exist_ok=True)
    (AUDIO / "lines.json").write_text(json.dumps(lines, indent=1, ensure_ascii=False), encoding="utf-8")
    todo_keys = [k for k, e in lines.items() if not args.only or any(w.startswith(args.only + ".") for w in e["where"])]

    redo = set()
    sel_file = AUDIO / "selection.json"
    if args.redo and sel_file.exists():
        sel = json.loads(sel_file.read_text(encoding="utf-8"))
        for v, m in sel.items():
            for k, choice in m.items():
                if choice == "redo":
                    redo.add((v, k))

    jobs = []
    for v in args.voices:
        vdir = AUDIO / "raw" / v
        for k in todo_keys:
            existing = sorted(int(p.stem.split("_t")[1]) for p in vdir.glob(f"{k}_t*.wav")) if vdir.exists() else []
            if (v, k) in redo:
                start = (max(existing) if existing else 0) + 1
                nums = range(start, start + args.takes)   # neue Takes zusätzlich zu den alten
            else:
                # Sehr kurze Sätze (ein, zwei Wörter) geraten öfter daneben: mehr Takes, damit einer passt
                # with --redo, --takes only counts for the redo lines, missing lines get the default 3
                base = 3 if args.redo else args.takes
                n = max(base, SHORT_TAKES) if len(lines[k]["text"].split()) <= 2 else base
                nums = [t for t in range(1, n + 1) if t not in existing]
            for t in nums:
                jobs.append((v, k, t, vdir / f"{k}_t{t}.wav"))
    words = sum(len(lines[k]["text"].split()) for k in todo_keys)
    print(f"{len(lines)} Sätze gesamt, {len(todo_keys)} ausgewählt (~{words} Wörter), {len(jobs)} Dateien zu erzeugen.")
    if args.dry_run or not jobs:
        return

    import numpy as np
    import soundfile as sf
    import torch
    import perth
    if perth.PerthImplicitWatermarker is None:
        class _NoMark:
            def apply_watermark(self, wav, sample_rate=None, **kw):
                return wav
        perth.PerthImplicitWatermarker = getattr(perth, "DummyWatermarker", None) or _NoMark
    from chatterbox.tts import ChatterboxTTS

    device = "cuda" if torch.cuda.is_available() else "cpu"
    print(f"Rechne auf: {device}")
    model = ChatterboxTTS.from_pretrained(device=device)
    sr = model.sr
    t0 = time.time()
    for i, (v, k, t, out) in enumerate(jobs, 1):
        e = lines[k]
        ex, cfg = TWEAKS.get((v, k), MOODS[e["mood"]])
        seed = int(hashlib.sha1(f"{v}|{k}|{out.name}".encode()).hexdigest()[:8], 16)
        torch.manual_seed(seed); random.seed(seed); np.random.seed(seed % 2**32)
        alts = SPEAK_AS.get((v, k))
        text = alts[t % len(alts)] if alts else e["text"]
        wav = model.generate(text, audio_prompt_path=str(VOICES_DIR / f"kokoro_{v}.wav"),
                             exaggeration=ex, cfg_weight=cfg)
        out.parent.mkdir(parents=True, exist_ok=True)
        sf.write(out, wav.squeeze().float().cpu().numpy(), sr)
        el = time.time() - t0
        print(f"[{i}/{len(jobs)}] {v} {out.name}  ~{el / i * (len(jobs) - i) / 60:.0f} min übrig  {text[:50]}")
    print("Fertig. Auswahl treffen mit: tools/tts/review_takes.sh")


if __name__ == "__main__":
    main()
