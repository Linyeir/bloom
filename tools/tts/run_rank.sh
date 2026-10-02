#!/usr/bin/env bash
# Bewertet alle Takes mit Whisper (GPU) und schreibt Vorschläge nach content/audio/ranking.json.
# Nutzt die Chatterbox-GPU-Umgebung, dort sind torch, transformers und librosa schon drin.
# Beim ersten Lauf lädt es das Whisper-Modell (~500 MB) von Hugging Face.
set -euo pipefail
cd "$(dirname "$0")"
. .venv-chatterbox-gpu/bin/activate
python rank_takes.py "$@"
