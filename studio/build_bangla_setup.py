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
from IPython.display import Audio, display

setup = setup_code.Setup(token=HF_TOKEN, work=WORK)
setup_code.check_token(setup)
setup_code.download(setup)
heard, release = setup_code.whisper_listener()
setup_code.make_samples(setup, heard)
release()

for path in setup_code.try_voice(setup):
    print(path.rsplit("/", 1)[-1])
    display(Audio(path))

repo = setup_code.upload(setup)
print()
print("Done. Your Bangla voice copy: https://huggingface.co/" + repo)
print("Tell Claude: done (" + repo + ")")
"""


APP_RUNNER = os.path.join(HERE, "..", "app", "src", "main", "assets", "studio", "bangla_setup_runner.py")

RUNNER = """

# ============================================================================================
# Automatic Kaggle job: the Vokal TTS app (owner's Settings) fills in the job and runs this script.
# ============================================================================================
import base64

JOB_BYTES = base64.b64decode("__VOKAL_JOB__")
KAGGLE_OUT = "/kaggle/working"
TEST_PREFIX = "vokal-test-"


def kaggle_setup_main() -> None:
    status: Dict[str, object] = {"ok": False}
    job: Dict[str, object] = {}
    token = ""
    try:
        job = json.loads(JOB_BYTES.decode("utf-8"))
        if job.get("kind") != "bangla-setup":
            raise ValueError("This is not a Bangla voice setup job.")
        token = str(job.get("hf_token") or "")
        setup = Setup(token=token, work="/tmp/vokal-setup")
        check_token(setup)
        download(setup)
        heard, release = whisper_listener()
        make_samples(setup, heard)
        release()
        tests = []
        for path in try_voice(setup):
            name = TEST_PREFIX + os.path.basename(path)
            shutil.copy(path, os.path.join(KAGGLE_OUT, name))
            tests.append(name)
        status = {"ok": True, "repo": upload(setup), "tests": tests}
    except BaseException as problem:  # noqa: BLE001 - the app shows the message
        status = {"ok": False, "error": scrub(str(problem) or problem.__class__.__name__, token)[:500]}
        say("Stopped: " + str(status["error"]))
    finally:
        status["job_id"] = job.get("job_id") if isinstance(job, dict) else None
        with open(os.path.join(KAGGLE_OUT, "vokal-setup-report.json"), "w", encoding="utf-8") as handle:
            json.dump(status, handle, ensure_ascii=False)


kaggle_setup_main()
"""


def runner() -> str:
    with open(os.path.join(HERE, SOURCE), encoding="utf-8") as handle:
        return handle.read() + RUNNER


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
    with open(APP_RUNNER, "w", encoding="utf-8") as handle:
        handle.write(runner())
    print("Wrote", TARGET, "and", APP_RUNNER)
