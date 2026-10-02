"""Auswahlseite für die erzeugten Takes: http://127.0.0.1:8765

Ein Satz nach dem anderen, alle Takes mit Wellenform, Tastatursteuerung. Jede Wahl landet sofort
in content/audio/selection.json, du kannst also jederzeit aufhören (Strg+C) und später weitermachen.
"neu" markiert einen Satz für `run_generate.sh --redo`.
Hat `run_rank.sh` die Takes vorher mit Whisper bewertet, zeigt die Seite ★ am Vorschlag und kann
alle eindeutigen Sätze auf einmal übernehmen.
"""
import http.server
import json
import pathlib
import urllib.parse

ROOT = pathlib.Path(__file__).resolve().parents[2]
AUDIO = ROOT / "content" / "audio"
SEL = AUDIO / "selection.json"
RANK = AUDIO / "ranking.json"
AUTO = AUDIO / "auto_picks.json"
TRIMS = AUDIO / "trims.json"   # Schnitt am Anfang/Ende eines gewählten Takes, in Sekunden
NOTES = AUDIO / "notes.json"   # was an einem Satz nicht gut war (für die Neufassung)
FONTS = ROOT / "app" / "src" / "main" / "res" / "font"
PAGE = pathlib.Path(__file__).with_name("review_takes.html")
PORT = 8765
PARTS = ["morning", "move", "grow", "autogenic", "app"]


def load(p):
    return json.loads(p.read_text(encoding="utf-8")) if p.exists() else {}


def load_sel():
    return load(SEL)


def save(p, data):
    tmp = p.with_suffix(".tmp")
    tmp.write_text(json.dumps(data, indent=1, ensure_ascii=False), encoding="utf-8")
    tmp.replace(p)  # atomar, damit ein Abbruch nie eine halbe Datei hinterlässt


def state():
    lines = json.loads((AUDIO / "lines.json").read_text(encoding="utf-8"))
    voices = sorted(p.name for p in (AUDIO / "raw").iterdir() if p.is_dir())
    out = []
    # Reihenfolge wie in lines.json, also wie in der Session (Pools zuerst, dann die Schritte)
    for k, e in lines.items():
        takes = {}
        for v in voices:
            files = sorted((AUDIO / "raw" / v).glob(f"{k}_t*.wav"), key=lambda p: int(p.stem.split("_t")[1]))
            takes[v] = [p.stem.split("_t")[1] for p in files]
        out.append({"key": k, "text": e["text"], "mood": e["mood"], "where": e["where"],
                    "part": e["where"][0].split(".")[0], "takes": takes})
    parts = [p for p in PARTS if any(l["part"] == p for l in out)]
    return {"voices": voices, "parts": parts, "lines": out, "sel": load_sel(), "rank": load(RANK), "auto": load(AUTO), "notes": load(NOTES), "trims": load(TRIMS)}


class H(http.server.BaseHTTPRequestHandler):
    def log_message(self, *a):
        pass

    def send(self, body, ctype, cache=False):
        self.send_response(200)
        self.send_header("Content-Type", ctype)
        if cache:
            self.send_header("Cache-Control", "max-age=3600")
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        path = urllib.parse.urlparse(self.path).path
        if path.startswith("/a/"):
            f = AUDIO / "raw" / urllib.parse.unquote(path[3:])
            if f.resolve().is_relative_to(AUDIO.resolve()) and f.exists():
                return self.send(f.read_bytes(), "audio/wav")
            return self.send_error(404)
        if path.startswith("/font/"):
            f = FONTS / pathlib.Path(urllib.parse.unquote(path[6:])).name
            return self.send(f.read_bytes(), "font/ttf", cache=True) if f.exists() else self.send_error(404)
        if path == "/api/state":
            return self.send(json.dumps(state()).encode(), "application/json")
        return self.send(PAGE.read_bytes(), "text/html; charset=utf-8")

    def do_POST(self):
        path = urllib.parse.urlparse(self.path).path
        d = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
        if path == "/trim":
            trims = load(TRIMS)
            if d.get("start") is None and d.get("end") is None:
                trims.get(d["v"], {}).pop(d["k"], None)
            else:
                trims.setdefault(d["v"], {})[d["k"]] = {"take": d["t"], "start": d.get("start"), "end": d.get("end")}
            save(TRIMS, trims)
            self.send_response(204)
            self.end_headers()
            return
        if path == "/note":
            notes = load(NOTES)
            text = (d.get("note") or "").strip()
            if text:
                notes.setdefault(d["v"], {})[d["k"]] = text
            else:
                notes.get(d["v"], {}).pop(d["k"], None)
            save(NOTES, notes)
            self.send_response(204)
            self.end_headers()
            return
        sel, auto = load_sel(), load(AUTO)
        if path == "/accept":
            # Vorschläge übernehmen, wo Whisper den Text eindeutig erkannt hat
            rank = load(RANK).get(d["v"], {})
            keys = set(d.get("keys") or [])
            n = 0
            for k, e in rank.items():
                if k in keys and e.get("verdict") == "clear" and sel.get(d["v"], {}).get(k) in (None, "redo"):
                    sel.setdefault(d["v"], {})[k] = e["best"]
                    auto.setdefault(d["v"], [])
                    if k not in auto[d["v"]]:
                        auto[d["v"]].append(k)
                    n += 1
            save(SEL, sel)
            save(AUTO, auto)
            return self.send(json.dumps({"accepted": n}).encode(), "application/json")
        if d.get("t") is None:
            sel.get(d["v"], {}).pop(d["k"], None)
        else:
            sel.setdefault(d["v"], {})[d["k"]] = d["t"]
        # Eine Wahl von Hand macht aus einem automatischen Vorschlag eine geprüfte Wahl
        if d["k"] in auto.get(d["v"], []):
            auto[d["v"]].remove(d["k"])
            save(AUTO, auto)
        save(SEL, sel)
        self.send_response(204)
        self.end_headers()


if __name__ == "__main__":
    print(f"Auswahlseite: http://127.0.0.1:{PORT}  (Strg+C beendet, der Stand bleibt gespeichert)")
    http.server.ThreadingHTTPServer(("127.0.0.1", PORT), H).serve_forever()
