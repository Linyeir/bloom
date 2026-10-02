#!/usr/bin/env bash
# Erzeugt alle Ansagen auf der GPU (nutzt .venv-chatterbox-gpu aus run_chatterbox_gpu.sh).
#   ./run_generate.sh --dry-run          zählen, was zu tun ist
#   ./run_generate.sh                    alles, 3 Takes pro Satz, bella + nicole
#   ./run_generate.sh --only morning     nur ein Programm
#   ./run_generate.sh --redo             als "neu" markierte Sätze neu erzeugen
# Abbrechen und neu starten ist jederzeit möglich, fertige Dateien werden übersprungen.
set -euo pipefail
cd "$(dirname "$0")"
export UV_HTTP_TIMEOUT=900 UV_HTTP_RETRIES=8
VENV=.venv-chatterbox-gpu
if [ ! -f $VENV/.installed ]; then
  echo "GPU-Umgebung fehlt noch, richte sie über run_chatterbox_gpu.sh ein ..."
  ./run_chatterbox_gpu.sh --moods calm --voices kokoro_bella >/dev/null || true
fi
. $VENV/bin/activate
python -c "import yaml" 2>/dev/null || uv pip install pyyaml
python generate_audio.py "$@"
