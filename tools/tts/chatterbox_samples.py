"""Chatterbox-Hörproben für Bloom.

Erzeugt dieselben Probesätze in drei Stimmungen:
  calm    ruhig, langsamer (exaggeration 0.35, cfg 0.3)
  neutral Standard        (exaggeration 0.5,  cfg 0.5)
  warm    ausdrucksvoller (exaggeration 0.7,  cfg 0.3)
Stimmen: die eingebaute Standardstimme und jede WAV-Datei in tools/tts/voices/
(10–20 s saubere, ruhige Sprache; nur Stimmen, deren Sprecher:in einverstanden ist).
"""
import argparse
import html
import pathlib

import numpy as np
import soundfile as sf
import torch

HERE = pathlib.Path(__file__).parent
OUT = HERE / "samples_chatterbox"

LINES = [
    "Good morning. Open your palms, and breathe in... and slowly breathe out. That's wonderful.",
    "Hands on your lower back. Gently lean back, and look up at the sky. One more time.",
    "Thirty seconds on this side. Breathe into the stretch. And... switch sides.",
    "Now we're still. Notice the itch. Notice the urge to move. Don't follow it. No smiling.",
    "Lovely. You showed up for yourself this morning.",
]
MOODS = {"calm": (0.35, 0.3), "neutral": (0.5, 0.5), "warm": (0.7, 0.3)}


def soften(audio, sr):
    """Leichte Nachbearbeitung (nur numpy/scipy): Höhen etwas dämpfen, sanfter Raumklang."""
    from scipy.signal import butter, sosfilt, fftconvolve
    x = audio.astype(np.float32)
    # Höhen: oberhalb ~6 kHz um ca. 3 dB absenken (Mischung mit Tiefpass), dann Tiefpass bei 11 kHz
    lp6 = sosfilt(butter(2, 6000, "low", fs=sr, output="sos"), x)
    x = 0.7 * x + 0.3 * lp6
    x = sosfilt(butter(4, min(11000, sr / 2 - 100), "low", fs=sr, output="sos"), x)
    # Kleiner Raum: kurze, abklingende Impulsantwort (ca. 0,35 s), 8 % Anteil
    rng = np.random.default_rng(7)
    n = int(0.35 * sr)
    ir = rng.standard_normal(n) * np.exp(-np.linspace(0, 7, n))
    ir = sosfilt(butter(2, 4000, "low", fs=sr, output="sos"), ir)
    ir /= np.sqrt((ir ** 2).sum())
    wet = fftconvolve(x, ir)[: len(x)]
    y = 0.95 * x + 0.08 * wet
    peak = np.abs(y).max()
    return (y / peak * 0.8 if peak > 0.8 else y).astype(np.float32)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--moods", nargs="*", default=list(MOODS))
    ap.add_argument("--takes", type=int, default=1)
    ap.add_argument("--temperature", type=float, default=0.8)
    ap.add_argument("--voices", nargs="*", default=None,
                    help="Namen aus tools/tts/voices/ (ohne .wav), 'default' = eingebaute Stimme")
    args = ap.parse_args()

    import perth
    if perth.PerthImplicitWatermarker is None:  # Import-Problem der Wasserzeichen-Bibliothek
        print("Hinweis: Wasserzeichen-Modul nicht verfügbar, nutze Platzhalter.")
        class _NoMark:
            def apply_watermark(self, wav, sample_rate=None, **kw):
                return wav
        perth.PerthImplicitWatermarker = getattr(perth, "DummyWatermarker", None) or _NoMark
    from chatterbox.tts import ChatterboxTTS
    device = "cuda" if torch.cuda.is_available() else "cpu"
    print(f"Rechne auf: {device} (CPU ist langsamer, reicht aber für Proben)")
    model = ChatterboxTTS.from_pretrained(device=device)
    sr = model.sr

    voices = [("default", None)] + [(p.stem, str(p)) for p in sorted((HERE / "voices").glob("*.wav"))]
    if args.voices:
        voices = [v for v in voices if v[0] in args.voices]
    print("Stimmen:", [v for v, _ in voices])
    OUT.mkdir(exist_ok=True)
    gap = np.zeros(int(sr * 0.9), dtype=np.float32)
    rows = []
    for vname, prompt in voices:
        for mood in args.moods:
            ex, cfg = MOODS[mood]
            for take in range(1, args.takes + 1):
                parts = []
                for line in LINES:
                    kw = dict(exaggeration=ex, cfg_weight=cfg, temperature=args.temperature)
                    if prompt:
                        kw["audio_prompt_path"] = prompt
                    wav = model.generate(line, **kw)
                    parts += [wav.squeeze().float().cpu().numpy(), gap]
                raw = np.concatenate(parts)
                name = f"{vname}_{mood}_{take}"
                sf.write(OUT / f"{name}_raw.wav", raw, sr)
                sf.write(OUT / f"{name}_soft.wav", soften(raw, sr), sr)
                rows.append(name)
                print(f"  {name}")

    items = "\n".join(
        f"<li><b>{html.escape(n)}</b><br>raw <audio controls preload='none' src='{n}_raw.wav'></audio>"
        f"<br>soft <audio controls preload='none' src='{n}_soft.wav'></audio></li>" for n in rows)
    (OUT / "index.html").write_text(
        "<!doctype html><meta charset=utf-8><title>Bloom · Chatterbox</title>"
        "<body style='font-family:sans-serif;background:#FBF5EE;color:#3E3550;padding:24px'>"
        f"<h1>Bloom · Chatterbox samples</h1><ul style='line-height:2.4'>{items}</ul>", encoding="utf-8")
    print(f"Fertig. Öffne {OUT / 'index.html'}")


if __name__ == "__main__":
    main()
