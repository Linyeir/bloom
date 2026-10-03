#!/usr/bin/env bash
# Chatterbox on the GPU (RTX 5070 Ti / Blackwell) in its own environment (.venv-chatterbox-gpu).
# Chatterbox pins torch 2.6, which does not know Blackwell. So: a current PyTorch with CUDA 12.8 and
# Chatterbox without its version pins, with the dependencies at the versions tested on this PC.
# Examples:
#   ./run_chatterbox_gpu.sh                          all moods, voices bella + nicole
#   ./run_chatterbox_gpu.sh --moods calm warm --takes 3
# If a large download breaks off, just start again: finished packages stay in the cache.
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
    raise SystemExit("CUDA not available, check the driver (nvidia-smi).")
cap = torch.cuda.get_device_capability(0)
arch = f"sm_{cap[0]}{cap[1]}"
print(f"GPU: {torch.cuda.get_device_name(0)} ({arch}), torch {torch.__version__}")
if arch not in torch.cuda.get_arch_list():
    raise SystemExit(f"This PyTorch does not support {arch}: {torch.cuda.get_arch_list()}")
PY
python chatterbox_samples.py --voices kokoro_bella kokoro_nicole "$@"
