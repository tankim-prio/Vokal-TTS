"""Bangla emotion test: the same Bangla lines through several free models, side by side.

This is a listening test, not part of the app. It answers one question: which free model (or
combination) gives the most human Bangla voice for each emotion? The owner listens and picks; the
winners then become the Studio's Bangla engine.

``build_emotion_test.py`` copies this file and ``vokal_studio.py`` into
``Vokal_Bangla_Emotion_Test.ipynb``. Every model runs in its own worker process (some in their own
virtual environment) so their library versions never clash and GPU memory is freed between them.

Models (licences are recorded in docs/MODEL_LICENSE_REGISTER.md):
* svara-TTS v1 - the current Studio Bangla voice (Apache-2.0). No account needed.
* Indic Parler-TTS - emotion described in words (Apache-2.0). Gated: needs a free Hugging Face token.
* IndicF5 - copies the tone of a short emotional sample (MIT). Gated: needs the same token.
* OmniVoice - copies the tone of a sample and has [laughter]/[sigh] (code Apache-2.0, weights
  CC-BY-NC: personal testing only). No account needed.
* Sound layer - Chatterbox-Turbo (MIT, already used for English) makes laughs, sighs, crying and
  other sounds in the same voice as the Bangla speaker; they are joined to Bangla speech.
"""

from __future__ import annotations

import dataclasses
import json
import os
import shutil
import subprocess
import sys
import time
from typing import Callable, Dict, List, Optional, Sequence, Tuple

import numpy as np

RATE = 24_000
TEST_VERSION = "1.0.0"


# ============================================================================================
# 1. The test script
# ============================================================================================

@dataclasses.dataclass(frozen=True)
class Expression:
    key: str
    label: str  # shown to the owner
    line: str  # the test sentence
    reference: str  # a different sentence in the same mood (the sample for IndicF5 and OmniVoice)


EXPRESSIONS: Tuple[Expression, ...] = (
    Expression("calm", "Calm", "আজ সকালে আমি বাজারে গিয়েছিলাম, তারপর বাসায় ফিরে এক কাপ চা খেলাম।",
               "আমি প্রতিদিন সকালে একটু হাঁটতে বের হই। তারপর বাসায় ফিরে পত্রিকা পড়ি।"),
    Expression("happy", "Happy", "কী দারুণ খবর! আমি পরীক্ষায় প্রথম হয়েছি, বিশ্বাসই হচ্ছে না!",
               "আজকের দিনটা সত্যিই অসাধারণ! আমি এত খুশি যে বলে বোঝাতে পারব না।"),
    Expression("sad", "Sad", "সে আর কখনো ফিরে আসবে না। ভাবতেই বুকটা ভারী হয়ে যায়।",
               "আমার মনটা আজ খুব খারাপ। কিছুই আর ভালো লাগছে না।"),
    Expression("angry", "Angry", "আমি তোমাকে কতবার বলেছি, এভাবে কাজ করবে না! আর একবারও না!",
               "এটা একদম ঠিক হয়নি! আমি ভীষণ রেগে আছি, আমার সাথে কথা বলবে না!"),
    Expression("fear", "Scared", "শুনছ? বাইরে কেউ হাঁটছে... দরজাটা কি বন্ধ আছে?",
               "আমার খুব ভয় করছে। অন্ধকারে কিছু একটা নড়ছে, তুমি কি দেখতে পাচ্ছ?"),
    Expression("surprise", "Surprised", "তুমি এখানে? আমি তো ভেবেছিলাম তুমি ঢাকায় আছো!",
               "সত্যি বলছ? এটা তো আমি স্বপ্নেও ভাবতে পারিনি!"),
    Expression("disgust", "Disgusted", "ছি! এই নষ্ট খাবারটা কে রেখে গেছে? গন্ধে টেকা যাচ্ছে না।",
               "ছি, কী বাজে গন্ধ! এটা এখনই এখান থেকে সরাও।"),
    Expression("whisper", "Whisper", "আস্তে কথা বলো, বাবু ঘুমাচ্ছে। কেউ যেন টের না পায়।",
               "চুপ, কেউ যেন শুনতে না পায়। আমি তোমাকে একটা গোপন কথা বলব।"),
    Expression("story", "Storytelling", "অনেক দিন আগে, এক ছোট্ট গ্রামে এক বুড়ি থাকত। তার ছিল একটা লাল বিড়াল।",
               "এক দেশে ছিল এক রাজা। তার ছিল সাত ছেলে আর এক সুন্দর বাগান।"),
)


@dataclasses.dataclass(frozen=True)
class Sound:
    key: str
    label: str
    turbo_prompt: str  # Chatterbox-Turbo tag plus a language-free vocal sound
    mood: str  # the Bangla line after the sound uses this expression
    line: str
    sound_first: bool = True


SOUNDS: Tuple[Sound, ...] = (
    Sound("laugh", "Laugh", "[laugh] Ha ha ha!", "happy", "তুমি সত্যিই খুব মজার মানুষ!"),
    Sound("chuckle", "Chuckle", "[chuckle] Heh heh.", "happy", "আচ্ছা, তোমার চালাকি আমি বুঝে গেছি।"),
    Sound("sigh", "Sigh", "[sigh] Haaah...", "sad", "আজকের দিনটা খুব লম্বা ছিল।"),
    Sound("crying", "Crying", "[crying] Huh... huh...", "sad", "আমি ওকে খুব মিস করি।"),
    Sound("gasp", "Gasp", "[gasp] Ah!", "surprise", "এটা কীভাবে হলো!"),
    Sound("sniff", "Sniff", "[sniff]", "sad", "ঠিক আছে, আমি ঠিক আছি।"),
    Sound("cough", "Cough", "[cough] Ahem.", "calm", "মাফ করবেন, কোথায় যেন ছিলাম?"),
)

# OmniVoice's own non-verbal symbols (from its README), tried inside a Bangla sentence.
OMNI_SOUNDS: Tuple[Tuple[str, str, str], ...] = (
    ("laugh", "happy", "[laughter] তুমি সত্যিই খুব মজার মানুষ!"),
    ("sigh", "sad", "[sigh] আজকের দিনটা খুব লম্বা ছিল।"),
    ("gasp", "surprise", "[surprise-oh] এটা কীভাবে হলো!"),
)

EXPRESSION_BY_KEY: Dict[str, Expression] = {e.key: e for e in EXPRESSIONS}


# ============================================================================================
# 2. How each model is asked for an expression
# ============================================================================================

SPEAKERS = {
    # (svara speaker, Indic Parler speaker - the ones its model card recommends for Bengali)
    "Female": ("Bengali (Female)", "Aditi"),
    "Male": ("Bengali (Male)", "Arjun"),
}

# svara-TTS: an emotion tag at the end of the sentence (same table as the Studio engine).
SVARA_STYLE = {
    "calm": "",
    "happy": "<happy>",
    "sad": "<sad>",
    "angry": "<anger>",
    "fear": "<fear>",
    "surprise": "<surprise>",
    "disgust": "<disgust>",
    "whisper": "",  # svara has no whisper; the plain voice is the honest baseline
    "story": "<clear>",
}

CLEAR = "The recording is very clear audio with no background noise."
PARLER_STYLE = {
    "calm": "{s} speaks in a calm, neutral and natural tone at a moderate pace with a moderate pitch.",
    "happy": "{s} speaks in a happy, cheerful, expressive and animated tone at a slightly fast pace.",
    "sad": "{s} speaks in a sad, low and emotional tone at a slow pace with a low pitch.",
    "angry": "{s} speaks in an angry, loud and intense tone at a fast pace.",
    "fear": "{s} speaks in a fearful, anxious and trembling tone at a slightly fast pace.",
    "surprise": "{s} speaks in a surprised, astonished and expressive tone with a high pitch.",
    "disgust": "{s} speaks in a disgusted, annoyed tone at a moderate pace.",
    "whisper": "{s} whispers very softly and quietly, very close to the microphone, at a slow pace.",
    "story": "{s} narrates a story in an engaging, warm and expressive tone at a moderate pace.",
}


def svara_prompt(speaker: str, text: str, key: str) -> str:
    tag = SVARA_STYLE.get(key, "")
    return f"{speaker}: {text}" + (f" {tag}" if tag else "")


def parler_description(speaker: str, key: str) -> str:
    return PARLER_STYLE[key].format(s=speaker) + " " + CLEAR


@dataclasses.dataclass
class Item:
    id: str  # also the file name
    text: str
    extra: Dict[str, str] = dataclasses.field(default_factory=dict)


def svara_items(speaker: str) -> List[Item]:
    items = []
    for e in EXPRESSIONS:
        items.append(Item(f"{e.key}", e.line, {"prompt": svara_prompt(speaker, e.line, e.key)}))
        items.append(Item(f"ref-{e.key}", e.reference, {"prompt": svara_prompt(speaker, e.reference, e.key)}))
    for s in SOUNDS:
        items.append(Item(f"line-{s.key}", s.line, {"prompt": svara_prompt(speaker, s.line, s.mood)}))
    return items


def parler_items(speaker: str) -> List[Item]:
    items = []
    for e in EXPRESSIONS:
        d = parler_description(speaker, e.key)
        items.append(Item(e.key, e.line, {"description": d}))
        items.append(Item(f"ref-{e.key}", e.reference, {"description": d}))
    for s in SOUNDS:
        items.append(Item(f"line-{s.key}", s.line, {"description": parler_description(speaker, s.mood)}))
    return items


def cloned_items(reference_dir: str) -> List[Item]:
    """IndicF5 and OmniVoice: each expression copies the tone of a sample in the same mood."""
    items = []
    for e in EXPRESSIONS:
        items.append(Item(e.key, e.line, {"ref_audio": f"{reference_dir}/ref-{e.key}.wav", "ref_text": e.reference}))
    return items


def omni_sound_items(reference_dir: str) -> List[Item]:
    return [
        Item(f"sound-{key}", text, {"ref_audio": f"{reference_dir}/ref-{mood}.wav",
                                     "ref_text": EXPRESSION_BY_KEY[mood].reference})
        for key, mood, text in OMNI_SOUNDS
    ]


# ============================================================================================
# 3. Workers (each runs in its own process)
# ============================================================================================

SVARA_WORKER = r'''
import json, sys
import soundfile as sf
sys.path.insert(0, sys.argv[2])
from vokal_studio import SvaraEngine
job = json.load(open(sys.argv[1]))
engine = SvaraEngine()
engine.load()
items = job["items"]
audio = engine.speak([item["extra"]["prompt"] for item in items])
for item, wav in zip(items, audio):
    sf.write(f"{job['out']}/{item['id']}.wav", wav, 24000)
'''

PARLER_WORKER = r'''
import json, sys
import soundfile as sf
import torch
from parler_tts import ParlerTTSForConditionalGeneration
from transformers import AutoTokenizer
job = json.load(open(sys.argv[1]))
repo = "ai4bharat/indic-parler-tts"
model = ParlerTTSForConditionalGeneration.from_pretrained(repo).to("cuda").eval()
prompt_tokenizer = AutoTokenizer.from_pretrained(repo)
description_tokenizer = AutoTokenizer.from_pretrained(model.config.text_encoder._name_or_path)
for item in job["items"]:
    torch.manual_seed(7)
    d = description_tokenizer(item["extra"]["description"], return_tensors="pt").to("cuda")
    p = prompt_tokenizer(item["text"], return_tensors="pt").to("cuda")
    with torch.inference_mode():
        out = model.generate(input_ids=d.input_ids, attention_mask=d.attention_mask,
                             prompt_input_ids=p.input_ids, prompt_attention_mask=p.attention_mask)
    sf.write(f"{job['out']}/{item['id']}.wav", out.float().cpu().numpy().squeeze(), model.config.sampling_rate)
    print("  made", item["id"], flush=True)
'''

INDICF5_WORKER = r'''
import json, sys
import numpy as np
import soundfile as sf
from transformers import AutoModel
job = json.load(open(sys.argv[1]))
model = AutoModel.from_pretrained("ai4bharat/IndicF5", trust_remote_code=True)
try:
    model = model.to("cuda")
except Exception as error:
    print("  (IndicF5 stays on the CPU:", error, ")", flush=True)
for item in job["items"]:
    audio = model(item["text"], ref_audio_path=item["extra"]["ref_audio"], ref_text=item["extra"]["ref_text"])
    audio = np.asarray(audio)
    if audio.dtype == np.int16:
        audio = audio.astype(np.float32) / 32768.0
    sf.write(f"{job['out']}/{item['id']}.wav", audio.astype(np.float32).squeeze(), 24000)
    print("  made", item["id"], flush=True)
'''

OMNI_WORKER = r'''
import json, sys
import soundfile as sf
import torch
from omnivoice import OmniVoice
job = json.load(open(sys.argv[1]))
model = OmniVoice.from_pretrained("k2-fsa/OmniVoice", device_map="cuda:0", dtype=torch.float16)
for item in job["items"]:
    audio = model.generate(text=item["text"], ref_audio=item["extra"]["ref_audio"],
                           ref_text=item["extra"]["ref_text"], num_step=32)
    sf.write(f"{job['out']}/{item['id']}.wav", audio[0], 24000)
    print("  made", item["id"], flush=True)
'''

TURBO_WORKER = r'''
import json, sys
import numpy as np
import soundfile as sf
from chatterbox.tts_turbo import ChatterboxTurboTTS
job = json.load(open(sys.argv[1]))
model = ChatterboxTurboTTS.from_pretrained(device="cuda")
model.prepare_conditionals(job["reference"])
for item in job["items"]:
    wav = model.generate(item["text"])
    sf.write(f"{job['out']}/{item['id']}.wav", wav.squeeze(0).cpu().numpy().astype(np.float32), model.sr)
    print("  made", item["id"], flush=True)
'''

WORKERS = {
    "svara": SVARA_WORKER,
    "parler": PARLER_WORKER,
    "indicf5": INDICF5_WORKER,
    "omnivoice": OMNI_WORKER,
    "sounds": TURBO_WORKER,
}

TURBO_PACKAGE = (
    "chatterbox-tts @ git+https://github.com/resemble-ai/chatterbox.git"
    "@ab55923c27757c90cfcc407baa57dc25a7d25217"
)

# Packages for each worker's own environment. "shared": the environment can see Colab's torch.
ENVIRONMENTS: Dict[str, Tuple[bool, Tuple[str, ...]]] = {
    "parler": (True, ("git+https://github.com/huggingface/parler-tts.git",)),
    "indicf5": (True, ("git+https://github.com/ai4bharat/IndicF5.git", "transformers==4.50.0")),
    "omnivoice": (True, ("omnivoice",)),
    "sounds": (False, (TURBO_PACKAGE,)),
}


# ============================================================================================
# 4. Audio helpers (plain NumPy, unit-tested)
# ============================================================================================

def load_wav(path: str) -> np.ndarray:
    import soundfile as sf

    audio, rate = sf.read(path, dtype="float32", always_2d=False)
    if audio.ndim > 1:
        audio = audio.mean(axis=1)
    if rate != RATE:
        import librosa

        audio = librosa.resample(audio, orig_sr=rate, target_sr=RATE)
    return audio.astype(np.float32)


def trim(audio: np.ndarray, threshold: float = 0.01, keep_ms: int = 30) -> np.ndarray:
    loud = np.flatnonzero(np.abs(audio) > threshold)
    if loud.size == 0:
        return np.zeros(0, dtype=np.float32)
    keep = int(RATE * keep_ms / 1000)
    return audio[max(0, loud[0] - keep): loud[-1] + keep + 1]


def level(audio: np.ndarray, target_rms: float = 0.1) -> np.ndarray:
    if audio.size == 0:
        return audio
    rms = float(np.sqrt(np.mean(audio ** 2)))
    if rms < 1e-5:
        return audio
    out = audio * (target_rms / rms)
    peak = float(np.max(np.abs(out)))
    return out / peak * 0.95 if peak > 0.95 else out


def join(parts: Sequence[np.ndarray], gap_ms: int = 160) -> np.ndarray:
    gap = np.zeros(int(RATE * gap_ms / 1000), dtype=np.float32)
    pieces: List[np.ndarray] = []
    for part in parts:
        if part.size == 0:
            continue
        if pieces:
            pieces.append(gap)
        pieces.append(part.astype(np.float32))
    return np.concatenate(pieces) if pieces else np.zeros(0, dtype=np.float32)


def describe(audio: np.ndarray) -> Tuple[float, str]:
    """Length in seconds and a plain verdict, so empty or broken files are easy to spot."""
    seconds = audio.size / RATE
    if seconds < 0.3:
        return seconds, "EMPTY"
    if float(np.sqrt(np.mean(audio ** 2))) < 0.003:
        return seconds, "SILENT"
    if seconds > 30:
        return seconds, "TOO LONG"
    return seconds, "ok"


# ============================================================================================
# 5. Running the test
# ============================================================================================

def say(message: str) -> None:
    print(message, flush=True)


@dataclasses.dataclass
class Settings:
    voice: str = "Female"
    work: str = "/content/vokal-test"
    out: str = "/content/bangla-emotion-test"
    hf_token: str = ""
    models: Tuple[str, ...] = ("svara", "parler", "indicf5", "omnivoice", "sounds")


def ensure_env(name: str, settings: Settings) -> str:
    """Creates the worker's own environment once; returns its python."""
    if name == "svara":
        return sys.executable
    shared, packages = ENVIRONMENTS[name]
    env = f"{settings.work}/env-{name}"
    python = f"{env}/bin/python"
    if os.path.exists(f"{env}/.ready"):
        return python
    say(f"Installing {name} (once, a few minutes)...")
    subprocess.run([sys.executable, "-m", "pip", "install", "-q", "uv"], check=True)
    command = ["uv", "venv", "-q", "--python", sys.executable, env]
    if shared:
        command.append("--system-site-packages")
    subprocess.run(command, check=True)
    result = subprocess.run(["uv", "pip", "install", "-q", "--python", python, *packages])
    if result.returncode != 0:
        raise RuntimeError(f"could not install {name}")
    open(f"{env}/.ready", "w").close()
    return python


def run_worker(name: str, items: Sequence[Item], out: str, settings: Settings,
               extra: Optional[Dict[str, str]] = None) -> None:
    os.makedirs(out, exist_ok=True)
    python = ensure_env(name, settings)
    script = f"{settings.work}/worker_{name}.py"
    with open(script, "w") as handle:
        handle.write(WORKERS[name])
    job = f"{out}/job.json"
    with open(job, "w") as handle:
        json.dump({"items": [dataclasses.asdict(i) for i in items], "out": out, **(extra or {})}, handle,
                  ensure_ascii=False)
    env = dict(os.environ)
    if settings.hf_token:
        env["HF_TOKEN"] = settings.hf_token
    result = subprocess.run([python, script, job, settings.work], env=env)
    if result.returncode != 0:
        raise RuntimeError(f"{name} stopped with an error (see above)")


def build_reference(directory: str, target: str, seconds: float = 12.0) -> str:
    """Calm + storytelling samples joined into one longer clip (voice samples work best at 6-20 s)."""
    parts = [level(trim(load_wav(f"{directory}/{name}.wav")))
             for name in ("ref-calm", "calm", "ref-story", "story") if os.path.exists(f"{directory}/{name}.wav")]
    audio = join(parts, 250)[: int(RATE * seconds)]
    import soundfile as sf

    sf.write(target, audio, RATE)
    return target


def make_sound_mixes(voice_dir: str, sounds_dir: str, out_dir: str) -> None:
    """Sound made in the same voice + the Bangla line in the matching mood."""
    import soundfile as sf

    os.makedirs(out_dir, exist_ok=True)
    for s in SOUNDS:
        sound_path, line_path = f"{sounds_dir}/{s.key}.wav", f"{voice_dir}/line-{s.key}.wav"
        if not (os.path.exists(sound_path) and os.path.exists(line_path)):
            continue
        sound = level(trim(load_wav(sound_path)), 0.08)
        line = level(trim(load_wav(line_path)))
        parts = [sound, line] if s.sound_first else [line, sound]
        sf.write(f"{out_dir}/{s.key}.wav", join(parts, 180), RATE)


@dataclasses.dataclass
class Outcome:
    name: str
    ok: bool
    note: str = ""


def run_all(settings: Settings) -> List[Outcome]:
    svara_speaker, parler_speaker = SPEAKERS[settings.voice]
    out = settings.out
    shutil.rmtree(out, ignore_errors=True)
    os.makedirs(settings.work, exist_ok=True)
    outcomes: List[Outcome] = []
    started = time.time()

    def step(name: str, action: Callable[[], None], needs_token: bool = False) -> bool:
        if name not in settings.models and not name.startswith("sounds"):
            return False
        if needs_token and not settings.hf_token:
            outcomes.append(Outcome(name, False, "skipped: needs a Hugging Face token"))
            return False
        say(f"\n=== {name} ===")
        t0 = time.time()
        try:
            action()
        except Exception as error:  # one model failing must not stop the others
            say(f"  {name} failed: {error}")
            outcomes.append(Outcome(name, False, str(error)))
            return False
        outcomes.append(Outcome(name, True, f"{time.time() - t0:.0f} s"))
        return True

    svara_ok = step("svara", lambda: run_worker("svara", svara_items(svara_speaker), f"{out}/1-svara", settings))
    parler_ok = step("parler", lambda: run_worker("parler", parler_items(parler_speaker), f"{out}/2-indic-parler",
                                                  settings), needs_token=True)

    # Emotional samples for the voice-copying models: Indic Parler's if available, else svara's.
    reference_dir = f"{out}/2-indic-parler" if parler_ok else f"{out}/1-svara"
    if svara_ok or parler_ok:
        step("indicf5", lambda: run_worker("indicf5", cloned_items(reference_dir), f"{out}/3-indicf5", settings),
             needs_token=True)
        step("omnivoice", lambda: run_worker("omnivoice", cloned_items(reference_dir) + omni_sound_items(reference_dir),
                                             f"{out}/4-omnivoice", settings))

    # Sound layer: sounds in the same voice as each Bangla voice, joined to its Bangla lines.
    if "sounds" in settings.models:
        for voice_dir, label in ((f"{out}/1-svara", "svara"), (f"{out}/2-indic-parler", "indic-parler")):
            if not os.path.exists(f"{voice_dir}/calm.wav"):
                continue

            def sounds(voice_dir: str = voice_dir, label: str = label) -> None:
                sound_dir = f"{settings.work}/sounds-{label}"
                reference = build_reference(voice_dir, f"{settings.work}/reference-{label}.wav")
                run_worker("sounds", [Item(s.key, s.turbo_prompt) for s in SOUNDS], sound_dir, settings,
                           {"reference": reference})
                make_sound_mixes(voice_dir, sound_dir, f"{out}/5-sounds-with-{label}")

            step(f"sounds ({label})", sounds)

    say(f"\nAll done in {(time.time() - started) / 60:.1f} minutes.")
    return outcomes


# ============================================================================================
# 6. Showing the results
# ============================================================================================

FOLDERS = (
    ("1-svara", "svara-TTS (current)"),
    ("2-indic-parler", "Indic Parler-TTS"),
    ("3-indicf5", "IndicF5"),
    ("4-omnivoice", "OmniVoice (test only)"),
)


def result_table(out: str) -> List[Tuple[str, str, str, float, str]]:
    """(expression, model, path, seconds, verdict) for every file the models made."""
    rows = []
    for e in EXPRESSIONS:
        for folder, model in FOLDERS:
            path = f"{out}/{folder}/{e.key}.wav"
            if os.path.exists(path):
                seconds, verdict = describe(load_wav(path))
                rows.append((e.label, model, path, seconds, verdict))
    for s in SOUNDS:
        for folder, model in (("5-sounds-with-svara", "Sound layer + svara"),
                              ("5-sounds-with-indic-parler", "Sound layer + Indic Parler")):
            path = f"{out}/{folder}/{s.key}.wav"
            if os.path.exists(path):
                seconds, verdict = describe(load_wav(path))
                rows.append((s.label, model, path, seconds, verdict))
        path = f"{out}/4-omnivoice/sound-{s.key}.wav"
        if os.path.exists(path):
            seconds, verdict = describe(load_wav(path))
            rows.append((s.label, "OmniVoice tag", path, seconds, verdict))
    return rows


def show(out: str, outcomes: Sequence[Outcome]) -> str:
    """Prints a summary, plays every file in the notebook and returns the zip path."""
    from IPython.display import Audio, HTML, display

    say("\nModels:")
    for o in outcomes:
        say(f"  {'OK  ' if o.ok else 'MISS'} {o.name}: {o.note}")
    rows = result_table(out)
    current = None
    for label, model, path, seconds, verdict in rows:
        if label != current:
            display(HTML(f"<h3 style='margin:18px 0 4px'>{label}</h3>"))
            current = label
        display(HTML(f"<b>{model}</b> &nbsp; {seconds:.1f} s &nbsp; {'' if verdict == 'ok' else verdict}"))
        display(Audio(path, rate=RATE))
    archive = shutil.make_archive(out, "zip", out)
    say(f"\n{len(rows)} files. All of them are in {archive}")
    return archive
