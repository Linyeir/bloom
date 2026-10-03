#!/usr/bin/env bash
# Makes every spoken line on the GPU (uses .venv-chatterbox-gpu from run_chatterbox_gpu.sh).
#   ./run_generate.sh --dry-run          count what there is to do
#   ./run_generate.sh                    everything, 3 takes per line, bella + nicole
#   ./run_generate.sh --only morning     one program only
#   ./run_generate.sh --redo             new takes for lines marked "redo"
# Stopping and starting again is fine at any time, finished files are skipped.
set -euo pipefail
cd "$(dirname "$0")"
export UV_HTTP_TIMEOUT=900 UV_HTTP_RETRIES=8
VENV=.venv-chatterbox-gpu
if [ ! -f $VENV/.installed ]; then
  echo "The GPU environment is missing, setting it up through run_chatterbox_gpu.sh ..."
  ./run_chatterbox_gpu.sh --moods calm --voices kokoro_bella >/dev/null || true
fi
. $VENV/bin/activate
python -c "import yaml" 2>/dev/null || uv pip install pyyaml
python generate_audio.py "$@"
