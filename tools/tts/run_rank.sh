#!/usr/bin/env bash
# Ranks every take with Whisper (GPU) and writes suggestions to content/audio/ranking.json.
# Uses the Chatterbox GPU environment, which already has torch, transformers and librosa.
# The first run downloads the Whisper model (~500 MB) from Hugging Face.
set -euo pipefail
cd "$(dirname "$0")"
. .venv-chatterbox-gpu/bin/activate
python rank_takes.py "$@"
