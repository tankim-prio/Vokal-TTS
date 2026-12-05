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
1. In the Vokal TTS app: **Generate → Studio**, write your text, choose a voice, tap **Save Studio file**.
2. Here: **Runtime → Run all** (on a phone: menu **☰** at the top left → **Runtime → Run all**). If Colab warns that the notebook is from GitHub, tap **Run anyway**.
3. Below step ③ tap **Choose files** and pick **vokal-studio-file.json** (usually in **Downloads**).
4. Wait. The first run takes about 5–6 minutes. The audio plays below step ③ and downloads.
5. In the app: **Import Studio audio** and choose the downloaded file.

---

**ব্যবহারের নিয়ম**
1. Vokal TTS অ্যাপে: **Generate → Studio**, লেখা দিন, ভয়েস বাছুন, **Save Studio file** চাপুন।
2. এখানে: **Runtime → Run all** (ফোনে: উপরে বাঁয়ের মেনু **☰** → **Runtime → Run all**)। GitHub নিয়ে সতর্কবার্তা এলে **Run anyway** চাপুন।
3. ③ ধাপের নিচে **Choose files** চেপে **vokal-studio-file.json** বেছে নিন (সাধারণত **Downloads**-এ)।
4. অপেক্ষা করুন। প্রথমবার প্রায় ৫–৬ মিনিট লাগে। অডিও ③ ধাপের নিচে বাজবে এবং ডাউনলোড হবে।
5. অ্যাপে: **Import Studio audio** চেপে ডাউনলোড করা ফাইলটি বেছে নিন।

If Colab says there is no GPU: (**☰** →) **Runtime → Change runtime type → T4 GPU → Save**, then **Run all** again.

**Expression tags / অভিব্যক্তি ট্যাগ**

| Tag | Bangla and Indian English voices | English (US) voice |
|---|---|---|
| `[pause]` `[pause 2s]` `[slow]` `[fast]` `[soft]` `[loud]` `[normal]` | ✅ | ✅ |
| `[happy]` `[angry]` `[fear]` `[surprised]` | ✅ | ✅ |
| `[sad]` `[disgust]` `[clear]` `[formal]` `[chat]` | ✅ | — |
| `[laugh]` `[chuckle]` `[sigh]` `[gasp]` `[cough]` `[groan]` `[sniff]` `[shush]` `[clear throat]` `[crying]` | — | ✅ |
| `[whisper]` `[dramatic]` `[sarcastic]` `[narration]` | — | ✅ (experimental) |

An emotion tag changes the voice from that point until the next emotion tag, `[neutral]` or `[normal]`.
Tags a voice cannot perform are skipped and listed after the audio is made. Results vary from run to run;
run again if a sentence does not sound right.
"""

STEP_1 = '''
#@title ① Settings (no need to change) / সেটিংস (বদলানোর দরকার নেই)
#@markdown Leave this as it is when you use the **Studio file** from the app.
TEXT_SOURCE = "Studio file from the Vokal app"  #@param ["Studio file from the Vokal app", "Text box below"]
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
    try:
        text, voice, own_voice_ok = parse_job(list(uploaded.values())[0])
    except ValueError as problem:
        raise SystemExit(str(problem))
    voice_label = voice.label
else:
    text, voice_label, own_voice_ok = TEXT, VOICE, I_CONFIRM_THE_SAMPLE_IS_MY_OWN_VOICE

reference = None
if voice_label == "English (US) - My voice sample":
    if not own_voice_ok:
        raise SystemExit("Only use your own voice: confirm it in the app (or tick the box in step ①).")
    print("Choose a 10-20 second recording of your own voice (WAV, MP3 or M4A):")
    sample = files.upload()
    if not sample:
        raise SystemExit("No voice sample was chosen.")
    reference = prepare_reference("/content/" + list(sample.keys())[0])

audio_path = run(text, voice_label, reference)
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
Vokal TTS → **Generate** → **Studio** → step 4 **Import Studio audio** → choose the file from **Downloads**
(or from **Google Drive → Vokal Studio** if you saved it there).

Want another version? Save a new Studio file in the app and click ▶ on step ③ again. The models stay loaded, so it is much faster.

**Time:** the first run of a session downloads the models (Bangla about 5 minutes; English about 6 minutes
because its tools are installed once). After that, speech takes about 2 seconds of work per second of audio.

---
**Models and licences**
- Bangla and Indian English: [svara-TTS v1](https://huggingface.co/kenpath/svara-tts-v1) (Apache-2.0) with
  [SNAC 24 kHz](https://huggingface.co/hubertsiuzdak/snac_24khz) (MIT).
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


# The app carries a copy, so the user can upload it to Colab when GitHub cannot be reached.
APP_COPY = os.path.join(HERE, "..", "app", "src", "main", "assets", "studio", "Vokal_Studio.ipynb")


def text() -> str:
    return json.dumps(build(), ensure_ascii=False, indent=1) + "\n"


if __name__ == "__main__":
    for target in (os.path.join(HERE, "Vokal_Studio.ipynb"), APP_COPY):
        os.makedirs(os.path.dirname(target), exist_ok=True)
        with open(target, "w", encoding="utf-8") as handle:
            handle.write(text())
        print("Wrote", os.path.normpath(target))
