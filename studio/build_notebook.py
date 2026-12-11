"""Builds Vokal_Studio.ipynb from vokal_studio.py. Run: python studio/build_notebook.py"""

import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))


def lines(text: str):
    parts = text.strip("\n").split("\n")
    return [p + "\n" for p in parts[:-1]] + [parts[-1]]


def markdown(text: str) -> dict:
    return {"cell_type": "markdown", "metadata": {}, "source": lines(text)}


def code(text: str, hidden: bool = False) -> dict:
    metadata = {"cellView": "form"} if hidden else {}
    return {"cell_type": "code", "execution_count": None, "metadata": metadata, "outputs": [],
            "source": lines(text)}


INTRO = """
# Vokal Studio

Natural, expressive speech for the **Vokal TTS** app, made on Google's **free** Colab GPU.
No payment and no card are needed. Your text stays in your own Colab session.

**How to use**
1. In the Vokal TTS app: **Generate → Studio**, write your text, choose a voice, tap **Start in Colab**.
2. Here: **Runtime → Run all** (on a phone: menu **☰** at the top left → **Runtime → Run all**). If Colab warns that the notebook is from GitHub, tap **Run anyway**.
3. Below step ③ tap **Choose files** and pick **vokal-studio-file.json** (usually in **Downloads**).
4. Wait. The first run takes about 5–6 minutes. The audio plays below step ③ and downloads.
5. Go back to the app: it finds the downloaded audio by itself.

---

**ব্যবহারের নিয়ম**
1. Vokal TTS অ্যাপে: **Generate → Studio**, লেখা দিন, ভয়েস বাছুন, **Colab-এ শুরু করুন** চাপুন।
2. এখানে: **Runtime → Run all** (ফোনে: উপরে বাঁয়ের মেনু **☰** → **Runtime → Run all**)। GitHub নিয়ে সতর্কবার্তা এলে **Run anyway** চাপুন।
3. ③ ধাপের নিচে **Choose files** চেপে **vokal-studio-file.json** বেছে নিন (সাধারণত **Downloads**-এ)।
4. অপেক্ষা করুন। প্রথমবার প্রায় ৫–৬ মিনিট লাগে। অডিও ③ ধাপের নিচে বাজবে এবং ডাউনলোড হবে।
5. অ্যাপে ফিরে যান: ডাউনলোড হওয়া অডিও অ্যাপ নিজেই খুঁজে নেবে।

If Colab says there is no GPU: (**☰** →) **Runtime → Change runtime type → T4 GPU → Save**, then **Run all** again.

**Expression tags / অভিব্যক্তি ট্যাগ**

| Tag | Bangla voices | English (US) voice | English (Indian) voices |
|---|---|---|---|
| `[pause]` `[pause 2s]` `[slow]` `[fast]` `[soft]` `[loud]` `[normal]` | ✅ | ✅ | ✅ |
| `[happy]` `[angry]` `[fear]` `[surprised]` | ✅ | ✅ | ✅ |
| `[sad]` `[disgust]` `[clear]` `[formal]` `[chat]` | ✅ | — | ✅ |
| `[whisper]` `[narration]` `[dramatic]` | ✅ | ✅ (experimental) | — |
| `[laugh]` `[chuckle]` `[sigh]` `[gasp]` `[cough]` `[groan]` `[sniff]` `[shush]` `[clear throat]` `[crying]` | ✅ (made in the same voice) | ✅ | — |
| `[sarcastic]` | — | ✅ (experimental) | — |
| `[hmm]` (a thinking "hmm…") `[breath]` (a breathing pause) | ✅ | ✅ | ✅ |

An emotion tag changes the voice from that point until the next emotion tag, `[neutral]` or `[normal]`.
Tags a voice cannot perform are skipped and listed after the audio is made. Results vary from run to run;
run again if a sentence does not sound right.
"""

STEP_1 = '''
#@title ① Settings (no need to change) / সেটিংস (বদলানোর দরকার নেই)
#@markdown Leave this as it is when you use the **Studio file** from the app.
TEXT_SOURCE = "Studio file from the Vokal app"  #@param ["Studio file from the Vokal app", "Text box below"]
QUALITY = "best"  #@param ["best", "fast"]
#@markdown **best** makes two takes of every sentence, listens to them (Whisper) and keeps the clearest. **fast** makes one take.
DOWNLOAD_TO_THIS_DEVICE = True  #@param {type:"boolean"}
SAVE_TO_GOOGLE_DRIVE = False  #@param {type:"boolean"}
#@markdown ---
#@markdown Only for **Text box below**: paste your text between the three quotes `"""` and choose the voice.
TEXT = """
আজ সকালে ঘুম থেকে উঠে দেখি, বাইরে হালকা বৃষ্টি পড়ছে। [happy] কী সুন্দর একটা দিন! [pause] [sad] কিন্তু আমার ছাতাটা কোথাও খুঁজে পাচ্ছি না। [normal] যাই হোক, চা খেয়ে বের হব।
"""
VOICE = "Bangla - Female"  #@param ["Bangla - Female", "Bangla - Male", "English (US) - Studio voice", "English (US) - My voice sample", "English (Indian) - Female", "English (Indian) - Male"]
#@markdown **English (US) - My voice sample:** tick only if the sample is your own voice (or you have the speaker's permission).
I_CONFIRM_THE_SAMPLE_IS_MY_OWN_VOICE = False  #@param {type:"boolean"}
'''

STEP_3 = '''
#@title ③ Make the audio / অডিও তৈরি করুন
from IPython.display import Audio, display
from google.colab import files

require_gpu()
if TEXT_SOURCE.startswith("Studio file"):
    print("Tap 'Choose files' and pick vokal-studio-file.json (usually in Downloads).")
    print("'Choose files' চেপে vokal-studio-file.json বেছে নিন (সাধারণত Downloads-এ)।")
    uploaded = files.upload()
    if not uploaded:
        raise SystemExit("No file was chosen. Click ▶ on step ③ to try again.")
    job_bytes = list(uploaded.values())[0]
    try:
        text, voice, own_voice_ok = parse_job(job_bytes)
    except ValueError as problem:
        raise SystemExit(str(problem))
    voice_label = voice.label
    QUALITY = job_quality(job_bytes)
    bangla_repo = job_bangla_repo(job_bytes)
else:
    text, voice_label, own_voice_ok = TEXT, VOICE, I_CONFIRM_THE_SAMPLE_IS_MY_OWN_VOICE
    bangla_repo = None

reference = None
if voice_label == "English (US) - My voice sample":
    if not own_voice_ok:
        raise SystemExit("Only use your own voice: confirm it in the app (or tick the box in step ①).")
    print("Choose a 10-20 second recording of your own voice (WAV, MP3 or M4A):")
    sample = files.upload()
    if not sample:
        raise SystemExit("No voice sample was chosen.")
    reference = prepare_reference("/content/" + list(sample.keys())[0])

audio_path, studio_report = run(text, voice_label, reference, QUALITY, bangla_repo=bangla_repo)
display(Audio(audio_path))

if SAVE_TO_GOOGLE_DRIVE:
    import shutil
    from google.colab import drive
    drive.mount("/content/drive")
    folder = "/content/drive/MyDrive/Vokal Studio"
    os.makedirs(folder, exist_ok=True)
    shutil.copy(audio_path, folder)
    print("Saved to Google Drive: My Drive > Vokal Studio")

if DOWNLOAD_TO_THIS_DEVICE:
    files.download(audio_path)
    print("Downloading:", os.path.basename(audio_path), "- then in the app tap 'Import Studio audio'.")
'''

OUTRO = """
### ④ Put it in the app / অ্যাপে নিন
Go back to Vokal TTS. Studio step 3 finds the downloaded audio by itself
(or tap **Choose the file myself** and pick it from **Downloads** or **Google Drive → Vokal Studio**).

Want another version? Tap **Start in Colab** in the app again, then click ▶ on step ③ here. The models stay loaded, so it is much faster.

**Time:** the first run of a session downloads and installs the models (Bangla about 5–7 minutes, plus about
5 more when the text has sounds such as [laugh]; English about 6 minutes). After that it is much faster.

---
**Models and licences**
- Bangla: [IndicF5](https://huggingface.co/ai4bharat/IndicF5) by AI4Bharat (MIT), from a public copy, speaking
  in the tone of emotional samples made with [Indic Parler-TTS](https://huggingface.co/ai4bharat/indic-parler-tts)
  (Apache-2.0). Sounds such as laughs are made in the same voice by Chatterbox-Turbo (below).
- Indian English, and the Bangla backup: [svara-TTS v1](https://huggingface.co/kenpath/svara-tts-v1) (Apache-2.0)
  with [SNAC 24 kHz](https://huggingface.co/hubertsiuzdak/snac_24khz) (MIT).
- English (US): [Chatterbox-Turbo](https://huggingface.co/ResembleAI/chatterbox-turbo) by Resemble AI (MIT).
  Every Chatterbox file carries Resemble AI's inaudible PerTh watermark.

**Use responsibly:** only copy your own voice or a voice you have permission to use. Do not create audio
that pretends to be another real person.

Colab's free GPU time is limited per day. If Colab says no GPU is available, try again later.
"""


def build() -> dict:
    with open(os.path.join(HERE, "vokal_studio.py"), encoding="utf-8") as handle:
        engine = handle.read()
    engine_cell = "#@title ② Studio engine (no need to open) / ইঞ্জিন (খোলার দরকার নেই)\n" + engine
    return {
        "cells": [markdown(INTRO), code(STEP_1), code(engine_cell, hidden=True), code(STEP_3), markdown(OUTRO)],
        "metadata": {
            "accelerator": "GPU",
            "colab": {"gpuType": "T4", "provenance": [], "name": "Vokal_Studio.ipynb"},
            "kernelspec": {"display_name": "Python 3", "name": "python3"},
            "language_info": {"name": "python"},
        },
        "nbformat": 4,
        "nbformat_minor": 0,
    }


RUNNER = """

# ============================================================================================
# Automatic Kaggle job: the Vokal TTS app fills in the Studio file and runs this script.
# ============================================================================================
import base64
import shutil

JOB_BYTES = base64.b64decode("__VOKAL_JOB__")
KAGGLE_OUT = "/kaggle/working"


def kaggle_main() -> None:
    status: Dict[str, object] = {"ok": False}
    try:
        text, voice, _ = parse_job(JOB_BYTES)
        if voice.key == "en_us_mine":
            raise ValueError("Your own voice sample works only in Colab.")
        own = None
        own_job = json.loads(JOB_BYTES.decode("utf-8-sig")).get("own_bangla")
        if isinstance(own_job, dict) and voice.engine == "bangla" and REPO_RE.fullmatch(str(own_job.get("repo", ""))):
            say("Using your own voice (quick clone).")
            own = own_bangla_reference(str(own_job["repo"]), str(own_job.get("token", "")))
        path, report = run(text, voice.label, None, job_quality(JOB_BYTES), out_dir=WORK_DIR + "/out",
                           bangla_repo=job_bangla_repo(JOB_BYTES), own_bangla=own)
        name = os.path.basename(path)
        shutil.move(path, os.path.join(KAGGLE_OUT, name))
        status = {"ok": True, "file": name, **report}
    except BaseException as problem:  # noqa: BLE001 - the app shows the message
        status = {"ok": False, "error": str(problem) or problem.__class__.__name__}
        say("Stopped: " + str(status["error"]))
    finally:
        try:
            status["job_id"] = json.loads(JOB_BYTES.decode("utf-8")).get("job_id")
        except ValueError:
            pass
        with open(os.path.join(KAGGLE_OUT, "vokal-report.json"), "w", encoding="utf-8") as handle:
            json.dump(status, handle, ensure_ascii=False)


kaggle_main()
"""

CREATE_RUNNER = """

# ============================================================================================
# Automatic Kaggle job: the Vokal TTS app fills in the job and runs this script to clean the
# user's recordings and make a quick clone of their voice (section 9).
# ============================================================================================
import base64

JOB_BYTES = base64.b64decode("__VOKAL_JOB__")
KAGGLE_OUT = "/kaggle/working"


def create_main() -> None:
    status: Dict[str, object] = {"ok": False}
    job: Dict[str, object] = {}
    try:
        job = json.loads(JOB_BYTES.decode("utf-8"))
        if job.get("kind") != CREATE_JOB_KIND:
            raise ValueError("This is not a voice-creation job.")
        status = create_voice(job, KAGGLE_OUT)
    except BaseException as problem:  # noqa: BLE001 - the app shows the message
        status["ok"] = False
        status["error"] = (str(problem) or problem.__class__.__name__)[-2000:]
        say("Stopped: " + str(status["error"]))
    finally:
        status["job_id"] = job.get("job_id")
        with open(os.path.join(KAGGLE_OUT, "vokal-report.json"), "w", encoding="utf-8") as handle:
            json.dump(status, handle, ensure_ascii=False)


create_main()
"""

TRAIN_RUNNER = CREATE_RUNNER.replace("create_voice(job, KAGGLE_OUT)", "train_offline(job, KAGGLE_OUT)").replace(
    "CREATE_JOB_KIND", "TRAIN_JOB_KIND").replace("a voice-creation job", "an offline-voice job").replace(
    "clean the\n# user's recordings and make a quick clone of their voice (section 9).",
    "train the\n# user's offline voice (section 10).")

# The app carries a copy, so the user can upload it to Colab when GitHub cannot be reached.
APP_COPY = os.path.join(HERE, "..", "app", "src", "main", "assets", "studio", "Vokal_Studio.ipynb")
# The script the app sends to Kaggle; it replaces __VOKAL_JOB__ with the Base64 Studio file.
APP_RUNNER = os.path.join(HERE, "..", "app", "src", "main", "assets", "studio", "kaggle_runner.py")
# The scripts that clean the recordings / make the quick clone, and train the offline voice.
APP_TRAIN_RUNNER = os.path.join(HERE, "..", "app", "src", "main", "assets", "studio", "train_offline_runner.py")
APP_CREATE_RUNNER = os.path.join(HERE, "..", "app", "src", "main", "assets", "studio", "create_voice_runner.py")


def runner() -> str:
    with open(os.path.join(HERE, "vokal_studio.py"), encoding="utf-8") as handle:
        return handle.read() + RUNNER


def text() -> str:
    return json.dumps(build(), ensure_ascii=False, indent=1) + "\n"


if __name__ == "__main__":
    for target in (os.path.join(HERE, "Vokal_Studio.ipynb"), APP_COPY):
        os.makedirs(os.path.dirname(target), exist_ok=True)
        with open(target, "w", encoding="utf-8") as handle:
            handle.write(text())
        print("Wrote", os.path.normpath(target))
    with open(APP_RUNNER, "w", encoding="utf-8") as handle:
        handle.write(runner())
    print("Wrote", os.path.normpath(APP_RUNNER))
    with open(os.path.join(HERE, "vokal_studio.py"), encoding="utf-8") as handle:
        engine = handle.read()
    with open(APP_CREATE_RUNNER, "w", encoding="utf-8") as handle:
        handle.write(engine + CREATE_RUNNER)
    print("Wrote", os.path.normpath(APP_CREATE_RUNNER))
    with open(APP_TRAIN_RUNNER, "w", encoding="utf-8") as handle:
        handle.write(engine + TRAIN_RUNNER)
    print("Wrote", os.path.normpath(APP_TRAIN_RUNNER))
