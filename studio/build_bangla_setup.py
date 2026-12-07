"""Builds Vokal_Bangla_Voice_Setup.ipynb (run once by the owner). Run: python studio/build_bangla_setup.py"""

import base64
import json
import os
import zlib

from build_notebook import code, markdown

HERE = os.path.dirname(os.path.abspath(__file__))
TARGET = os.path.join(HERE, "Vokal_Bangla_Voice_Setup.ipynb")
SOURCE = "bangla_voice_setup.py"

INTRO = """
# Vokal TTS: Bangla voice setup (owner, once)

This puts a free copy of the best Bangla voice model (**IndicF5**, by AI4Bharat) and its emotional voice
samples into **your** Hugging Face account. After this, the app's Studio uses it automatically and your
users never need Hugging Face. Free, no card. Takes about **20–25 minutes**.

**Before you start (once):**
1. Sign in at **huggingface.co**.
2. Open **huggingface.co/ai4bharat/IndicF5** → tap **Agree and access repository**.
3. Open **huggingface.co/ai4bharat/indic-parler-tts** → tap **Agree and access repository**.
4. Profile picture → **Settings → Access Tokens → Create new token** → choose **Write** → name it
   **vokal** → **Create** → copy the token.

**Then here:**
1. (☰ →) **Runtime → Change runtime type → T4 GPU → Save**.
2. (☰ →) **Runtime → Run all** → **Run anyway**.
3. Paste the token when asked and press **Enter**. Never share the token with anyone.
4. Wait. At the end you hear 4 test lines and see **Done**. Tell Claude: **done**.

---

**শুরুর আগে (একবার):** huggingface.co-তে সাইন ইন → দুটি পাতায় **Agree** চাপুন (উপরের লিংক) →
Settings → Access Tokens → **Write** token বানিয়ে কপি করুন।
**তারপর:** T4 GPU বেছে **Run all** → token পেস্ট করে **Enter** → শেষে **Done** এলে Claude-কে বলুন: **done**।
"""

TOKEN = """
#@title ① Your Hugging Face token (Write)
from getpass import getpass
HF_TOKEN = getpass("Paste your Hugging Face token (Write) and press Enter: ").strip()
if not HF_TOKEN:
    raise SystemExit("No token. Run this cell again and paste your token.")
print("Token received.")
"""

ENGINE = """
#@title ② Setup engine (no need to open)
import base64, os, sys, zlib
WORK = "/content/vokal-setup"
os.makedirs(WORK, exist_ok=True)
with open(os.path.join(WORK, "bangla_voice_setup.py"), "w", encoding="utf-8") as _handle:
    _handle.write(zlib.decompress(base64.b64decode(SOURCE)).decode("utf-8"))
sys.path.insert(0, WORK)
import importlib, bangla_voice_setup as setup_code
importlib.reload(setup_code)
import torch
if not torch.cuda.is_available():
    raise SystemExit("No GPU. Runtime -> Change runtime type -> T4 GPU -> Save, then Run all again.")
print("Ready. GPU:", torch.cuda.get_device_name(0))
"""

RUN = """
#@title ③ Copy, make the emotional samples, test, upload
import librosa, torch
from IPython.display import Audio, display
from transformers import pipeline

setup = setup_code.Setup(token=HF_TOKEN, work=WORK)
setup_code.check_token(setup)
setup_code.download(setup)

print("Loading the listening check (Whisper)...")
_whisper = pipeline("automatic-speech-recognition", model="openai/whisper-large-v3-turbo",
                    device=0, torch_dtype=torch.float16)

def heard(audio):
    sample = librosa.resample(audio, orig_sr=setup_code.RATE, target_sr=16000)
    return _whisper({"raw": sample, "sampling_rate": 16000},
                    generate_kwargs={"language": "bengali", "task": "transcribe"})["text"]

setup_code.make_samples(setup, heard)
del _whisper
torch.cuda.empty_cache()

for path in setup_code.try_voice(setup):
    print(path.rsplit("/", 1)[-1])
    display(Audio(path))

repo = setup_code.upload(setup)
print()
print("Done. Your Bangla voice copy: https://huggingface.co/" + repo)
print("Tell Claude: done (" + repo + ")")
"""


def packed() -> str:
    with open(os.path.join(HERE, SOURCE), "rb") as handle:
        return base64.b64encode(zlib.compress(handle.read(), 9)).decode("ascii")


def build() -> dict:
    return {
        "nbformat": 4,
        "nbformat_minor": 0,
        "metadata": {
            "colab": {"provenance": [], "gpuType": "T4"},
            "accelerator": "GPU",
            "kernelspec": {"name": "python3", "display_name": "Python 3"},
            "language_info": {"name": "python"},
        },
        "cells": [
            markdown(INTRO),
            code(TOKEN, hidden=True),
            code(f'SOURCE = "{packed()}"\n' + ENGINE, hidden=True),
            code(RUN, hidden=True),
        ],
    }


def text() -> str:
    return json.dumps(build(), indent=1, ensure_ascii=False) + "\n"


if __name__ == "__main__":
    with open(TARGET, "w", encoding="utf-8") as handle:
        handle.write(text())
    print("Wrote", TARGET)
