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

**How to use (3 steps)**
1. Top menu: **Runtime → Change runtime type → T4 GPU → Save**.
2. In step ① below, paste your text between the quotes and choose a voice.
3. Top menu: **Runtime → Run all**. If Colab warns that the notebook is from GitHub, click **Run anyway**. When it finishes, the audio plays below step ③ and downloads to your phone or PC.

Then in the Vokal TTS app: **Generate → Studio → Import Studio audio**, and pick the downloaded file.

---

**ব্যবহারের নিয়ম (৩ ধাপ)**
1. উপরের মেনু: **Runtime → Change runtime type → T4 GPU → Save**।
2. নিচে ① ধাপে তিনটি উদ্ধৃতি চিহ্নের মাঝে আপনার লেখা পেস্ট করুন ও ভয়েস বাছুন।
3. উপরের মেনু: **Runtime → Run all**। GitHub নিয়ে সতর্কবার্তা এলে **Run anyway** চাপুন। শেষ হলে ③ ধাপের নিচে অডিও বাজবে এবং ডাউনলোড হবে।

তারপর Vokal TTS অ্যাপে: **Generate → Studio → Import Studio audio**, ডাউনলোড করা ফাইলটি বেছে নিন।

**Expression tags / অভিব্যক্তি ট্যাগ**

| Tag | Bangla voices | English (US) voice |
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
#@title ① Your text and voice / আপনার লেখা ও ভয়েস
#@markdown Paste your text between the three quotes `"""` below (replace the example).
TEXT = """
আজ সকালে ঘুম থেকে উঠে দেখি, বাইরে হালকা বৃষ্টি পড়ছে। [happy] কী সুন্দর একটা দিন! [pause] [sad] কিন্তু আমার ছাতাটা কোথাও খুঁজে পাচ্ছি না। [normal] যাই হোক, চা খেয়ে বের হব।
"""
VOICE = "Bangla - Female"  #@param ["Bangla - Female", "Bangla - Male", "English (US) - Studio voice", "English (US) - My voice sample", "English (Indian) - Female", "English (Indian) - Male"]
#@markdown **English (US) - My voice sample:** you upload 10-20 seconds of **your own** clear speech. Tick the box only if the voice is yours (or you have the speaker's permission).
I_CONFIRM_THE_SAMPLE_IS_MY_OWN_VOICE = False  #@param {type:"boolean"}
DOWNLOAD_TO_THIS_DEVICE = True  #@param {type:"boolean"}
SAVE_TO_GOOGLE_DRIVE = False  #@param {type:"boolean"}
'''

STEP_3 = '''
#@title ③ Make the audio / অডিও তৈরি করুন
from IPython.display import Audio, display

reference = None
if VOICE == "English (US) - My voice sample":
    if not I_CONFIRM_THE_SAMPLE_IS_MY_OWN_VOICE:
        raise SystemExit("Tick 'I_CONFIRM_THE_SAMPLE_IS_MY_OWN_VOICE' in step 1 first. Only use your own voice.")
    from google.colab import files
    print("Choose a 10-20 second recording of your own voice (WAV, MP3 or M4A):")
    uploaded = files.upload()
    if not uploaded:
        raise SystemExit("No file was chosen.")
    sample = "/content/" + list(uploaded.keys())[0]
    reference = prepare_reference(sample)

audio_path = run(TEXT, VOICE, reference)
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
    from google.colab import files
    files.download(audio_path)
    print("Downloading:", os.path.basename(audio_path))
'''

OUTRO = """
### ④ Put it in the app / অ্যাপে নিন
Vokal TTS → **Generate** → **Studio** → **Import Studio audio** → choose the file from **Downloads**
(or from **Google Drive → Vokal Studio** if you saved it there).

Want another version? Change the text and click **Runtime → Run all** again. The models stay loaded, so it is much faster.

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


if __name__ == "__main__":
    target = os.path.join(HERE, "Vokal_Studio.ipynb")
    with open(target, "w", encoding="utf-8") as handle:
        json.dump(build(), handle, ensure_ascii=False, indent=1)
        handle.write("\n")
    print("Wrote", target)
