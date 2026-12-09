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
# Vokal TTS · Bangla voice setup

1. Tap **▶** on the box below.
2. If a warning appears, tap **Run anyway**.
3. When it asks for the token, paste it (the app already copied it) and press **Enter**.

Then wait about **25 minutes** with this page open. The Vokal TTS app shows **Ready** by itself.
Never share the token with anyone.

---

১. নিচের ঘরে **▶** চাপুন। ২. সতর্কবার্তা এলে **Run anyway** চাপুন। ৩. টোকেন চাইলে **Paste** করে **Enter** চাপুন
(অ্যাপ আগেই কপি করে রেখেছে)। তারপর এই পাতা খোলা রেখে প্রায় **২৫ মিনিট** অপেক্ষা করুন। অ্যাপ নিজেই **Ready** দেখাবে।
"""

# One cell, one play button: unpack the setup code, check the GPU, ask for the token, then do everything.
TITLE = "#@title ▶ Tap play to set up the Bangla voice\n"

ENGINE = """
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
    raise SystemExit("No GPU. Runtime -> Change runtime type -> T4 GPU -> Save, then tap play again.")
print("GPU:", torch.cuda.get_device_name(0))
"""

TOKEN = """
from getpass import getpass
HF_TOKEN = getpass("Paste your Hugging Face token (Write) and press Enter: ").strip()
if not HF_TOKEN:
    raise SystemExit("No token. Tap play again and paste the token.")
print("Token received. This takes about 25 minutes; keep this page open.")
"""

RUN = """
from IPython.display import Audio, display

setup = setup_code.Setup(token=HF_TOKEN, work=WORK)
setup_code.check_token(setup)
setup_code.prepare_workers(setup)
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
print("Go back to the Vokal TTS app: it shows Ready by itself. / অ্যাপে ফিরে যান: নিজেই Ready দেখাবে।")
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
    stage = "start"  # where it stopped, for the app: start, check, prepare, copy, listener, samples, test, upload
    try:
        job = json.loads(JOB_BYTES.decode("utf-8"))
        if job.get("kind") != "bangla-setup":
            raise ValueError("This is not a Bangla voice setup job.")
        token = str(job.get("hf_token") or "")
        setup = Setup(token=token, work="/tmp/vokal-setup")
        stage = "check"
        check_token(setup)
        stage = "prepare"
        prepare_workers(setup)
        stage = "copy"
        download(setup)
        stage = "listener"
        heard, release = whisper_listener()
        stage = "samples"
        make_samples(setup, heard)
        release()
        stage = "test"
        tests = []
        for path in try_voice(setup):
            name = TEST_PREFIX + os.path.basename(path)
            shutil.copy(path, os.path.join(KAGGLE_OUT, name))
            tests.append(name)
        stage = "upload"
        status = {"ok": True, "repo": upload(setup), "tests": tests}
    except BaseException as problem:  # noqa: BLE001 - the app shows the message
        status = {"ok": False, "stage": stage,
                  "error": scrub(str(problem) or problem.__class__.__name__, token)[-2000:]}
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
            code(TITLE + f'SOURCE = "{packed()}"\n' + ENGINE + TOKEN + RUN, hidden=True),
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
