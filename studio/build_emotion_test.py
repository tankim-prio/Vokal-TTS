"""Builds Vokal_Bangla_Emotion_Test.ipynb. Run: python studio/build_emotion_test.py"""

import base64
import json
import os
import zlib

from build_notebook import code, markdown

HERE = os.path.dirname(os.path.abspath(__file__))
TARGET = os.path.join(HERE, "Vokal_Bangla_Emotion_Test.ipynb")
FILES = ("vokal_studio.py", "bangla_emotion_test.py")

INTRO = """
# Vokal Studio: Bangla emotion test

The same Bangla lines through several **free** models, side by side, so you can hear which one
sounds most human for each emotion. Everything runs on Google's free Colab GPU. No card needed.

**Steps**
1. **Runtime → Change runtime type → T4 GPU → Save** (on a phone: menu **☰** → Runtime).
2. **Runtime → Run all**. If Colab warns that the notebook is from GitHub, tap **Run anyway**.
3. At step ② paste your Hugging Face token when asked (or press Enter to skip those two models).
4. Wait about **30–40 minutes**. Then every result plays at the bottom, grouped by emotion,
   and a zip with all files downloads.
5. Listen, and tell Claude which model sounds best for each emotion.

**ধাপ**
1. **Runtime → Change runtime type → T4 GPU → Save** (ফোনে: **☰** মেনু → Runtime)।
2. **Runtime → Run all**। সতর্কবার্তা এলে **Run anyway** চাপুন।
3. ② ধাপে Hugging Face token চাইলে পেস্ট করুন (না থাকলে Enter চাপুন)।
4. প্রায় **৩০–৪০ মিনিট** অপেক্ষা করুন। নিচে প্রতিটি আবেগের ফলাফল বাজবে, আর একটি zip ডাউনলোড হবে।
5. শুনে বলুন কোন আবেগে কোন মডেল সবচেয়ে মানুষের মতো শোনায়।

| Folder | Model | Licence | Account |
|---|---|---|---|
| 1-svara | svara-TTS (the current Studio voice) | Apache-2.0 | none |
| 2-indic-parler | Indic Parler-TTS (emotion described in words) | Apache-2.0 | free Hugging Face token |
| 3-indicf5 | IndicF5 (copies the tone of an emotional sample) | MIT | free Hugging Face token |
| 4-omnivoice | OmniVoice (copies the tone, has [laughter]/[sigh]) | weights CC-BY-NC: **test only** | none |
| 5-sounds-… | Laugh, sigh, crying… made in the same voice, then the Bangla line | MIT (Chatterbox-Turbo) | none |

**Hugging Face token (free, once):** create an account at huggingface.co → open
huggingface.co/ai4bharat/indic-parler-tts and huggingface.co/ai4bharat/IndicF5 and tap **Agree** on
each → Settings → Access Tokens → **Create new token** → type **Read** → copy it. Never share it.
"""

SETTINGS = """
#@title ① Settings
VOICE = "Female"  #@param ["Female", "Male"]
TEST_INDIC_PARLER = True  #@param {type:"boolean"}
TEST_INDICF5 = True  #@param {type:"boolean"}
TEST_OMNIVOICE = True  #@param {type:"boolean"}
TEST_SOUND_LAYER = True  #@param {type:"boolean"}
DOWNLOAD_ZIP = True  #@param {type:"boolean"}
"""

TOKEN = """
#@title ② Hugging Face token (only for Indic Parler-TTS and IndicF5)
HF_TOKEN = ""
try:
    from google.colab import userdata  # a Colab secret named HF_TOKEN also works
    HF_TOKEN = userdata.get("HF_TOKEN") or ""
except Exception:
    pass
if not HF_TOKEN and (TEST_INDIC_PARLER or TEST_INDICF5):
    from getpass import getpass
    HF_TOKEN = getpass("Paste your Hugging Face token, or press Enter to skip those two models: ").strip()
print("Token: ready" if HF_TOKEN else "No token: Indic Parler-TTS and IndicF5 will be skipped.")
"""

ENGINE = """
#@title ③ Test engine (no need to open)
import base64, os, sys, zlib
WORK = "/content/vokal-test"
os.makedirs(WORK, exist_ok=True)
for _name, _data in FILES.items():
    with open(os.path.join(WORK, _name), "w", encoding="utf-8") as _handle:
        _handle.write(zlib.decompress(base64.b64decode(_data)).decode("utf-8"))
sys.path.insert(0, WORK)
import importlib, bangla_emotion_test as test
importlib.reload(test)
import torch
if not torch.cuda.is_available():
    raise SystemExit("No GPU. Runtime -> Change runtime type -> T4 GPU -> Save, then Run all again.")
print("Engine ready. GPU:", torch.cuda.get_device_name(0))
"""

RUN = """
#@title ④ Make and play all results
models = ["svara"]
models += ["parler"] if TEST_INDIC_PARLER else []
models += ["indicf5"] if TEST_INDICF5 else []
models += ["omnivoice"] if TEST_OMNIVOICE else []
models += ["sounds"] if TEST_SOUND_LAYER else []
settings = test.Settings(voice=VOICE, work=WORK, hf_token=HF_TOKEN, models=tuple(models))
outcomes = test.run_all(settings)
archive = test.show(settings.out, outcomes)
if DOWNLOAD_ZIP:
    try:
        from google.colab import files
        files.download(archive)
    except Exception as error:
        print("Download it from the Files panel on the left:", archive, error)
"""


def packed(name: str) -> str:
    with open(os.path.join(HERE, name), "rb") as handle:
        return base64.b64encode(zlib.compress(handle.read(), 9)).decode("ascii")


def build() -> dict:
    files = "FILES = " + json.dumps({name: packed(name) for name in FILES}, indent=1) + "\n"
    cells = [
        markdown(INTRO),
        code(SETTINGS, hidden=True),
        code(TOKEN, hidden=True),
        code(files + ENGINE, hidden=True),
        code(RUN, hidden=True),
    ]
    return {
        "nbformat": 4,
        "nbformat_minor": 0,
        "metadata": {
            "colab": {"provenance": [], "gpuType": "T4"},
            "accelerator": "GPU",
            "kernelspec": {"name": "python3", "display_name": "Python 3"},
            "language_info": {"name": "python"},
        },
        "cells": cells,
    }


def text() -> str:
    return json.dumps(build(), indent=1, ensure_ascii=False) + "\n"


if __name__ == "__main__":
    with open(TARGET, "w", encoding="utf-8") as handle:
        handle.write(text())
    print("Wrote", TARGET)
