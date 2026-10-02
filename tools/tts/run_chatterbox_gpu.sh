#!/usr/bin/env bash
# Chatterbox auf der GPU (RTX 5070 Ti / Blackwell) in eigener Umgebung (.venv-chatterbox-gpu).
# Chatterbox pinnt torch 2.6 (kennt Blackwell nicht). Deshalb: aktuelles PyTorch mit CUDA 12.8
# und Chatterbox ohne dessen Versions-Pins, Abhängigkeiten in den bei dir getesteten Versionen.
# Beispiele:
#   ./run_chatterbox_gpu.sh                          alle Stimmungen, Stimmen bella + nicole
#   ./run_chatterbox_gpu.sh --moods calm warm --takes 3
# Bricht ein großer Download ab: einfach erneut starten, fertige Pakete bleiben im Cache.
set -euo pipefail
cd "$(dirname "$0")"
export UV_HTTP_TIMEOUT=900 UV_HTTP_RETRIES=8
VENV=.venv-chatterbox-gpu

[ -d $VENV ] || uv venv --python 3.11 $VENV
. $VENV/bin/activate
if [ ! -f $VENV/.installed ]; then
  uv pip install torch torchaudio --index-url https://download.pytorch.org/whl/cu128
  uv pip install --no-deps chatterbox-tts==0.1.7
  uv pip install "numpy==1.26.4" "librosa==0.11.0" "s3tokenizer==0.3.0" "transformers==5.2.0" \
    "huggingface-hub==1.33.0" "tokenizers==0.22.2" "diffusers==0.29.0" "resemble-perth==1.0.1" \
    "conformer==0.3.2" "safetensors==0.5.3" "omegaconf==2.3.1" "pyloudnorm==0.2.0" \
    "spacy-pkuseg==1.0.1" "pykakasi==2.3.0" "einops==0.8.2" soundfile scipy "setuptools<81"
  touch $VENV/.installed
fi
python - <<'PY'
import torch
if not torch.cuda.is_available():
    raise SystemExit("CUDA nicht verfügbar – Treiber prüfen (nvidia-smi).")
cap = torch.cuda.get_device_capability(0)
arch = f"sm_{cap[0]}{cap[1]}"
print(f"GPU: {torch.cuda.get_device_name(0)} ({arch}), torch {torch.__version__}")
if arch not in torch.cuda.get_arch_list():
    raise SystemExit(f"Dieses PyTorch unterstützt {arch} nicht: {torch.cuda.get_arch_list()}")
PY
python chatterbox_samples.py --voices kokoro_bella kokoro_nicole "$@"
