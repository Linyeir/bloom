"""Shortens long pauses inside a take and saves the result as a new take.

Chatterbox sometimes leaves a long gap in the middle of a short line, so it sounds
like two sentences ("Your hips ... thank you."). This keeps the take but caps every
inner pause at --keep seconds. The new file gets the next free take number, so it
shows up on the review page like any other take.

  python squeeze_pauses.py nicole 393f1866305f 1 4 9      # one new take per listed take
  --keep 0.15      longest pause left inside the line (seconds)
  --threshold -38  what counts as silence (dB)
"""
import argparse
import pathlib
import re
import subprocess

RAW = pathlib.Path(__file__).resolve().parents[2] / "content" / "audio" / "raw"


def pauses(path, threshold, min_len):
    out = subprocess.run(["ffmpeg", "-hide_banner", "-i", str(path), "-af",
                          f"silencedetect=noise={threshold}dB:d={min_len}", "-f", "null", "-"],
                         capture_output=True, text=True).stderr
    starts = [float(x) for x in re.findall(r"silence_start: ([0-9.]+)", out)]
    ends = [float(x) for x in re.findall(r"silence_end: ([0-9.]+)", out)]
    dur = float(re.search(r"Duration: (\d+):(\d+):([0-9.]+)", out).group(3))
    return list(zip(starts, ends)), dur


def squeeze(src, dst, keep, threshold):
    gaps, dur = pauses(src, threshold, keep)
    inner = [(a, b) for a, b in gaps if a > 0.05 and b < dur - 0.05]
    if not inner:
        return 0
    cuts, pos = [], 0.0
    for a, b in inner:
        cuts.append((pos, a + keep / 2))
        pos = b - keep / 2
    cuts.append((pos, dur))
    f, labels = [], []
    for i, (a, b) in enumerate(cuts):
        f.append(f"[0]atrim={a:.3f}:{b:.3f},asetpts=N/SR/TB,afade=t=in:d=0.01,"
                 f"afade=t=out:st={max(b - a - 0.01, 0):.3f}:d=0.01[s{i}]")
        labels.append(f"[s{i}]")
    f.append("".join(labels) + f"concat=n={len(cuts)}:v=0:a=1[o]")
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", str(src), "-filter_complex", ";".join(f),
                    "-map", "[o]", str(dst)], check=True)
    return len(inner)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("voice")
    ap.add_argument("key")
    ap.add_argument("takes", nargs="+")
    ap.add_argument("--keep", type=float, default=0.15)
    ap.add_argument("--threshold", type=float, default=-38)
    args = ap.parse_args()
    vdir = RAW / args.voice
    for t in args.takes:
        src = vdir / f"{args.key}_t{t}.wav"
        nxt = max(int(p.stem.split("_t")[1]) for p in vdir.glob(f"{args.key}_t*.wav")) + 1
        dst = vdir / f"{args.key}_t{nxt}.wav"
        n = squeeze(src, dst, args.keep, args.threshold)
        print(f"take {t} -> take {nxt}: {n} pause(s) shortened" if n else f"take {t}: no long inner pause, skipped")


if __name__ == "__main__":
    main()
