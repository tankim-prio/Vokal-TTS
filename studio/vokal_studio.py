"""Vokal Studio: expressive speech on a free Google Colab GPU.

This file is the engine behind ``Vokal_Studio.ipynb``. ``build_notebook.py`` copies it into the
notebook, so the notebook works on its own. The text parser and the audio assembly are plain Python
and NumPy and are unit-tested in ``test_vokal_studio.py``; the model code only runs on Colab.

Voices
------
* Bangla and Indian English: svara-TTS v1 (kenpath/svara-tts-v1, Apache-2.0) with the SNAC 24 kHz
  decoder (hubertsiuzdak/snac_24khz, MIT). Emotion and style tags are added at the end of each
  sentence, the way the svara-TTS authors describe.
* American English: Chatterbox-Turbo (ResembleAI/chatterbox-turbo, MIT). Tags such as ``[laugh]``
  stay inline in the text. Chatterbox adds Resemble AI's inaudible PerTh watermark to every file.
  It runs in its own virtual environment because it pins older library versions than Colab has.

Nothing here sends audio or text anywhere except to download the free models from Hugging Face.
"""

from __future__ import annotations

import dataclasses
import json
import os
import re
import subprocess
import sys
import time
import wave
from typing import Dict, Iterable, List, Optional, Sequence, Tuple

import numpy as np

STUDIO_VERSION = "1.0.0"
SAMPLE_RATE = 24_000

# --- Delivery tags (the same rules as the phone engine, DeliveryScript.kt) ---------------------
DEFAULT_PAUSE_MS = 700
MAX_PAUSE_MS = 5_000
SLOW = 0.8
FAST = 1.25
SOFT = 0.55
LOUD = 1.35

TAG_RE = re.compile(r"\[([^\[\]]{1,24})\]")
PAUSE_RE = re.compile(r"pause(?:\s+(\d+(?:\.\d+)?)\s*(s|ms)?)?")
WHITESPACE_RE = re.compile(r"\s+")

DELIVERY = {"slow", "fast", "soft", "loud", "normal"}

# --- Expression tags --------------------------------------------------------------------------
EMOTIONS = ("happy", "sad", "angry", "fear", "surprised", "disgust")
STYLES = ("clear", "formal", "chat", "whisper", "dramatic", "sarcastic", "narration")
SOUNDS = ("laugh", "chuckle", "sigh", "gasp", "cough", "groan", "sniff", "shush", "clear throat", "crying")

ALIASES = {
    "anger": "angry",
    "mad": "angry",
    "scared": "fear",
    "afraid": "fear",
    "fearful": "fear",
    "surprise": "surprised",
    "disgusted": "disgust",
    "whispering": "whisper",
    "whispers": "whisper",
    "laughs": "laugh",
    "laughing": "laugh",
    "chuckles": "chuckle",
    "sighs": "sigh",
    "gasps": "gasp",
    "coughs": "cough",
    "cry": "crying",
    "cries": "crying",
    "sniffs": "sniff",
    "groans": "groan",
    "casual": "chat",
    "neutral": "neutral",
}

# svara-TTS: style tag at the end of the sentence (from the official demo app).
SVARA_TAGS = {
    "happy": "<happy>",
    "sad": "<sad>",
    "angry": "<anger>",
    "fear": "<fear>",
    "surprised": "<surprise>",
    "disgust": "<disgust>",
    "clear": "<clear>",
    "formal": "<formal>",
    "chat": "<chat>",
}

# Chatterbox-Turbo: tokens from the model's added_tokens.json, kept inline.
TURBO_TAGS = {
    "laugh": "[laugh]",
    "chuckle": "[chuckle]",
    "sigh": "[sigh]",
    "gasp": "[gasp]",
    "cough": "[cough]",
    "groan": "[groan]",
    "sniff": "[sniff]",
    "shush": "[shush]",
    "clear throat": "[clear throat]",
    "crying": "[crying]",
    "happy": "[happy]",
    "angry": "[angry]",
    "fear": "[fear]",
    "surprised": "[surprised]",
    "whisper": "[whispering]",
    "dramatic": "[dramatic]",
    "sarcastic": "[sarcastic]",
    "narration": "[narration]",
}


@dataclasses.dataclass(frozen=True)
class Voice:
    key: str
    label: str
    engine: str  # "svara" or "turbo"
    speaker: Optional[str]  # svara speaker id
    language: str  # "bn" or "en"


VOICES: Dict[str, Voice] = {
    v.label: v
    for v in (
        Voice("bn_female", "Bangla - Female", "svara", "Bengali (Female)", "bn"),
        Voice("bn_male", "Bangla - Male", "svara", "Bengali (Male)", "bn"),
        Voice("en_us", "English (US) - Studio voice", "turbo", None, "en"),
        Voice("en_us_mine", "English (US) - My voice sample", "turbo", None, "en"),
        Voice("en_in_female", "English (Indian) - Female", "svara", "English (Female)", "en"),
        Voice("en_in_male", "English (Indian) - Male", "svara", "English (Male)", "en"),
    )
}


VOICES_BY_KEY: Dict[str, Voice] = {v.key: v for v in VOICES.values()}

JOB_VERSION = 1


def parse_job(data: bytes) -> Tuple[str, Voice, bool]:
    """Reads the Studio file saved by the Vokal TTS app: (text, voice, own-voice confirmation)."""
    try:
        job = json.loads(data.decode("utf-8-sig"))
    except (UnicodeDecodeError, ValueError):
        raise ValueError("This is not a Vokal Studio file. In the app, tap 'Save Studio file' and choose that file.")
    if not isinstance(job, dict) or job.get("app") != "vokal-tts":
        raise ValueError("This is not a Vokal Studio file. In the app, tap 'Save Studio file' and choose that file.")
    if not isinstance(job.get("version"), int) or job["version"] > JOB_VERSION:
        raise ValueError("This Studio file needs a newer notebook. Open Studio again from the app.")
    voice = VOICES_BY_KEY.get(job.get("voice"))
    if voice is None:
        raise ValueError("The Studio file names an unknown voice. Choose the voice again in the app.")
    text = job.get("text")
    if not isinstance(text, str) or not any(ch.isalnum() for ch in text):
        raise ValueError("The Studio file has no text. Write your text in the app first.")
    return text, voice, job.get("own_voice_confirmed") is True


# ============================================================================================
# 1. Reading the script
# ============================================================================================


@dataclasses.dataclass
class Segment:
    """Text that shares one speed and loudness. ``items`` keeps expression tags in place."""

    items: List[Tuple[str, str]]  # ("text", words) or ("tag", canonical name)
    speed: float = 1.0
    volume: float = 1.0
    pause_before_ms: int = 0


@dataclasses.dataclass
class Script:
    segments: List[Segment]
    unknown_tags: List[str]


def canonical_tag(raw: str) -> Optional[str]:
    """Returns the Vokal name of an expression tag, or None when it is not one."""
    tag = WHITESPACE_RE.sub(" ", raw.strip().lower())
    tag = ALIASES.get(tag, tag)
    if tag == "neutral" or tag in EMOTIONS or tag in STYLES or tag in SOUNDS:
        return tag
    return None


def _pause_ms(amount: str, unit: str) -> int:
    if not amount:
        return DEFAULT_PAUSE_MS
    try:
        value = float(amount)
    except ValueError:
        return DEFAULT_PAUSE_MS
    millis = value if unit == "ms" else value * 1000
    return int(min(max(millis, 0), MAX_PAUSE_MS))


def parse_script(text: str) -> Script:
    segments: List[Segment] = []
    unknown: List[str] = []
    speed, volume, pending = 1.0, 1.0, 0
    items: List[Tuple[str, str]] = []

    def has_words(parts: Iterable[Tuple[str, str]]) -> bool:
        return any(kind == "text" and any(ch.isalnum() for ch in value) for kind, value in parts)

    def flush() -> None:
        nonlocal items, pending
        if has_words(items):
            segments.append(Segment(items, speed, volume, pending))
            pending = 0
            items = []
        else:
            # Keep expression tags that came before the words, for example "[happy] [slow] Hi".
            items = [part for part in items if part[0] == "tag"]

    last = 0
    for match in TAG_RE.finditer(text):
        if match.start() > last:
            items.append(("text", text[last : match.start()]))
        last = match.end()
        raw = match.group(1)
        tag = WHITESPACE_RE.sub(" ", raw.strip().lower())
        pause = PAUSE_RE.fullmatch(tag)
        if pause:
            flush()
            pending += _pause_ms(pause.group(1) or "", pause.group(2) or "")
        elif tag in DELIVERY:
            flush()
            if tag == "slow":
                speed = SLOW
            elif tag == "fast":
                speed = FAST
            elif tag == "soft":
                volume = SOFT
            elif tag == "loud":
                volume = LOUD
            else:  # [normal] resets the delivery and the expression
                speed, volume = 1.0, 1.0
                items.append(("tag", "neutral"))
        else:
            name = canonical_tag(raw)
            if name is None:
                label = "[" + raw.strip() + "]"
                if label not in unknown:
                    unknown.append(label)
            else:
                items.append(("tag", name))
    if last < len(text):
        items.append(("text", text[last:]))
    flush()
    if pending and segments:
        segments.append(Segment([], 1.0, 1.0, pending))
    return Script(segments, unknown)


# ============================================================================================
# 2. Turning segments into model inputs
# ============================================================================================

SENTENCE_END_RE = re.compile(r"(?<=[\.\!\?।॥])\s+")


def split_sentences(text: str) -> List[str]:
    text = WHITESPACE_RE.sub(" ", text).strip()
    if not text:
        return []
    return [s.strip() for s in SENTENCE_END_RE.split(text) if s.strip()]


def _split_long(sentence: str, max_chars: int) -> List[str]:
    if len(sentence) <= max_chars:
        return [sentence]
    parts: List[str] = []
    current = ""
    for piece in re.split(r"(?<=[,;:—])\s+|\s+", sentence):
        candidate = (current + " " + piece).strip()
        if len(candidate) > max_chars and current:
            parts.append(current)
            current = piece
        else:
            current = candidate
    if current:
        parts.append(current)
    return parts


def pack_sentences(sentences: Sequence[str], max_chars: int) -> List[str]:
    """Joins short sentences and splits very long ones so every chunk stays under ``max_chars``."""
    chunks: List[str] = []
    current = ""
    for sentence in sentences:
        for part in _split_long(sentence, max_chars):
            candidate = (current + " " + part).strip()
            if len(candidate) > max_chars and current:
                chunks.append(current)
                current = part
            else:
                current = candidate
    if current:
        chunks.append(current)
    return chunks


@dataclasses.dataclass
class Plan:
    """What the model will read: one list of chunks per segment, plus a tag report."""

    chunks: List[List[str]]
    segments: List[Segment]
    used_tags: List[str]
    skipped_tags: List[str]


def plan_svara(script: Script, speaker: str, max_chars: int = 200) -> Plan:
    used: List[str] = []
    skipped: List[str] = []
    style: Optional[str] = None
    all_chunks: List[List[str]] = []
    for segment in script.segments:
        groups: List[Tuple[Optional[str], str]] = []  # (style, text)
        buffer = ""
        for kind, value in segment.items:
            if kind == "text":
                buffer += value
                continue
            if value == "neutral":
                groups.append((style, buffer))
                buffer, style = "", None
            elif value in SVARA_TAGS:
                groups.append((style, buffer))
                buffer, style = "", value
                if value not in used:
                    used.append(value)
            elif value not in skipped:
                skipped.append(value)
        groups.append((style, buffer))
        chunks: List[str] = []
        for group_style, group_text in groups:
            tail = " " + SVARA_TAGS[group_style] if group_style else ""
            for chunk in pack_sentences(split_sentences(group_text), max_chars):
                chunks.append(f"{speaker}: {chunk}{tail}")
        all_chunks.append(chunks)
    return Plan(all_chunks, script.segments, used, skipped)


def plan_turbo(script: Script, max_chars: int = 280) -> Plan:
    used: List[str] = []
    skipped: List[str] = []
    all_chunks: List[List[str]] = []
    for segment in script.segments:
        text = ""
        for kind, value in segment.items:
            if kind == "text":
                text += value
            elif value == "neutral":
                continue
            elif value in TURBO_TAGS:
                text += " " + TURBO_TAGS[value] + " "
                if value not in used:
                    used.append(value)
            elif value not in skipped:
                skipped.append(value)
        all_chunks.append(pack_sentences(split_sentences(text), max_chars))
    return Plan(all_chunks, script.segments, used, skipped)


# ============================================================================================
# 3. svara-TTS token handling (mirrors the official kenpath/svara-tts demo)
# ============================================================================================

START_OF_HUMAN = 128259
END_OF_TEXT = 128009
END_OF_HUMAN = 128260
START_OF_SPEECH = 128257
END_OF_SPEECH = 128258
PAD_TOKEN = 128263
AUDIO_TOKENS_START = 128266
CODEBOOK = 4096


def svara_codes(generated: Sequence[int]) -> List[int]:
    """Audio codes after the last START_OF_SPEECH, without offsets, whole frames of 7 only."""
    tokens = list(generated)
    if START_OF_SPEECH in tokens:
        last = len(tokens) - 1 - tokens[::-1].index(START_OF_SPEECH)
        tokens = tokens[last + 1 :]
    else:
        return []
    codes: List[int] = []
    for token in tokens:
        if token == END_OF_SPEECH:
            break
        if AUDIO_TOKENS_START <= token < AUDIO_TOKENS_START + 7 * CODEBOOK:
            codes.append(token - AUDIO_TOKENS_START)
    return codes[: len(codes) // 7 * 7]


def redistribute(codes: Sequence[int]) -> Optional[Tuple[List[int], List[int], List[int]]]:
    """Splits 7-code frames into the three SNAC layers. Returns None if a code is out of range."""
    layer_1: List[int] = []
    layer_2: List[int] = []
    layer_3: List[int] = []
    for i in range(len(codes) // 7):
        f = codes[7 * i : 7 * i + 7]
        values = [f[0], f[1] - CODEBOOK, f[2] - 2 * CODEBOOK, f[3] - 3 * CODEBOOK,
                  f[4] - 4 * CODEBOOK, f[5] - 5 * CODEBOOK, f[6] - 6 * CODEBOOK]
        if any(v < 0 or v >= CODEBOOK for v in values):
            return None
        layer_1.append(values[0])
        layer_2.extend([values[1], values[4]])
        layer_3.extend([values[2], values[3], values[5], values[6]])
    return layer_1, layer_2, layer_3


# ============================================================================================
# 4. Building the final audio
# ============================================================================================

CHUNK_GAP_MS = 140
SEGMENT_GAP_MS = 220
FADE_MS = 8


def silence(ms: int, rate: int = SAMPLE_RATE) -> np.ndarray:
    return np.zeros(int(rate * ms / 1000), dtype=np.float32)


def trim_silence(audio: np.ndarray, threshold: float = 0.01, keep_ms: int = 40,
                 rate: int = SAMPLE_RATE) -> np.ndarray:
    audio = np.asarray(audio, dtype=np.float32)
    loud = np.flatnonzero(np.abs(audio) > threshold)
    if loud.size == 0:
        return audio[:0]
    keep = int(rate * keep_ms / 1000)
    return audio[max(loud[0] - keep, 0) : min(loud[-1] + keep + 1, audio.size)]


def fade(audio: np.ndarray, ms: int = FADE_MS, rate: int = SAMPLE_RATE) -> np.ndarray:
    audio = np.array(audio, dtype=np.float32)
    n = min(int(rate * ms / 1000), audio.size // 2)
    if n > 0:
        ramp = np.linspace(0.0, 1.0, n, dtype=np.float32)
        audio[:n] *= ramp
        audio[-n:] *= ramp[::-1]
    return audio


def change_speed(audio: np.ndarray, speed: float) -> np.ndarray:
    if abs(speed - 1.0) < 1e-3 or audio.size == 0:
        return audio
    import librosa  # available on Colab

    return librosa.effects.time_stretch(audio.astype(np.float32), rate=speed).astype(np.float32)


def assemble(segment_audio: Sequence[Sequence[np.ndarray]], segments: Sequence[Segment],
             rate: int = SAMPLE_RATE, speed_fn=change_speed) -> np.ndarray:
    """Joins chunks with short gaps, applies speed, loudness and pauses, and limits the peak."""
    parts: List[np.ndarray] = []
    for index, (chunks, segment) in enumerate(zip(segment_audio, segments)):
        if segment.pause_before_ms:
            parts.append(silence(segment.pause_before_ms, rate))
        elif index > 0 and parts:
            parts.append(silence(SEGMENT_GAP_MS, rate))
        pieces: List[np.ndarray] = []
        for i, chunk in enumerate(chunks):
            chunk = trim_silence(np.asarray(chunk, dtype=np.float32), rate=rate)
            if chunk.size == 0:
                continue
            if pieces:
                pieces.append(silence(CHUNK_GAP_MS, rate))
            pieces.append(fade(chunk, rate=rate))
        if not pieces:
            continue
        joined = np.concatenate(pieces)
        joined = speed_fn(joined, segment.speed)
        parts.append(joined * np.float32(segment.volume))
    if not parts:
        return np.zeros(0, dtype=np.float32)
    audio = np.concatenate(parts).astype(np.float32)
    peak = float(np.max(np.abs(audio))) if audio.size else 0.0
    if peak > 0.97:
        audio *= np.float32(0.97 / peak)
    elif 0 < peak < 0.5:
        audio *= np.float32(0.8 / peak)
    return audio


def write_wav(path: str, audio: np.ndarray, rate: int = SAMPLE_RATE) -> None:
    pcm = (np.clip(audio, -1.0, 1.0) * 32767.0).astype("<i2")
    with wave.open(path, "wb") as out:
        out.setnchannels(1)
        out.setsampwidth(2)
        out.setframerate(rate)
        out.writeframes(pcm.tobytes())


def report(plan: Plan, unknown: Sequence[str]) -> List[str]:
    lines = []
    if plan.used_tags:
        lines.append("Expression tags used: " + ", ".join("[" + t + "]" for t in plan.used_tags))
    if plan.skipped_tags:
        lines.append("Not supported by this voice, skipped: "
                     + ", ".join("[" + t + "]" for t in plan.skipped_tags))
    if unknown:
        lines.append("Unknown tags, skipped: " + ", ".join(unknown))
    return lines


# ============================================================================================
# 5. Models (Colab only)
# ============================================================================================


def say(message: str) -> None:
    print(message, flush=True)


def require_gpu() -> None:
    import torch

    if not torch.cuda.is_available():
        raise SystemExit(
            "No GPU found. Click Runtime > Change runtime type > T4 GPU > Save, then Runtime > Run all.\n"
            "GPU পাওয়া যায়নি। Runtime > Change runtime type > T4 GPU > Save চাপুন, তারপর Runtime > Run all।"
        )


class SvaraEngine:
    REPO = "kenpath/svara-tts-v1"
    SNAC_REPO = "hubertsiuzdak/snac_24khz"

    def __init__(self) -> None:
        self.model = None
        self.tokenizer = None
        self.snac = None

    def load(self) -> None:
        if self.model is not None:
            return
        try:
            import snac  # noqa: F401
        except ImportError:
            say("Installing the SNAC audio decoder (once)...")
            subprocess.run([sys.executable, "-m", "pip", "install", "-q", "snac"], check=True)
        import torch
        import transformers
        from snac import SNAC
        from transformers import AutoModelForCausalLM, AutoTokenizer

        say("Loading svara-TTS (about 6.5 GB, the first time takes a few minutes)...")
        # T4 GPUs (compute capability 7.5) only emulate bfloat16, which is slow: use float16 there.
        dtype = torch.bfloat16 if torch.cuda.get_device_capability()[0] >= 8 else torch.float16
        version = tuple(int(x) for x in re.findall(r"\d+", transformers.__version__)[:2])
        kwargs = {"dtype": dtype} if version >= (4, 56) else {"torch_dtype": dtype}
        self.tokenizer = AutoTokenizer.from_pretrained(self.REPO)
        self.model = AutoModelForCausalLM.from_pretrained(self.REPO, **kwargs).to("cuda").eval()
        self.snac = SNAC.from_pretrained(self.SNAC_REPO).eval().to("cuda")

    def _inputs(self, prompts: Sequence[str]):
        import torch

        rows = []
        for prompt in prompts:
            ids = self.tokenizer(prompt, return_tensors="pt").input_ids[0].tolist()
            rows.append([START_OF_HUMAN] + ids + [END_OF_TEXT, END_OF_HUMAN])
        width = max(len(r) for r in rows)
        input_ids = torch.tensor([[PAD_TOKEN] * (width - len(r)) + r for r in rows], dtype=torch.long)
        mask = torch.tensor([[0] * (width - len(r)) + [1] * len(r) for r in rows], dtype=torch.long)
        return input_ids.to("cuda"), mask.to("cuda")

    def _decode(self, codes: Sequence[int]) -> Optional[np.ndarray]:
        import torch

        layers = redistribute(codes)
        if layers is None or not layers[0]:
            return None
        tensors = [torch.tensor(layer, dtype=torch.long, device="cuda").unsqueeze(0) for layer in layers]
        with torch.inference_mode():
            audio = self.snac.decode(tensors)
        return audio.detach().float().squeeze().cpu().numpy()

    def synthesize(self, prompts: Sequence[str], batch_size: int = 4) -> List[np.ndarray]:
        import torch

        results: List[np.ndarray] = []
        for start in range(0, len(prompts), batch_size):
            batch = list(prompts[start : start + batch_size])
            for attempt in range(2):
                input_ids, mask = self._inputs(batch)
                with torch.inference_mode():
                    out = self.model.generate(
                        input_ids=input_ids,
                        attention_mask=mask,
                        max_new_tokens=2048,
                        do_sample=True,
                        temperature=0.7,
                        top_p=0.8,
                        repetition_penalty=1.1,
                        eos_token_id=END_OF_SPEECH,
                        pad_token_id=PAD_TOKEN,
                    )
                audio = [self._decode(svara_codes(row.tolist())) for row in out]
                if all(a is not None and a.size for a in audio) or attempt == 1:
                    break
                say("  One part came out empty, trying that batch again...")
            for a in audio:
                results.append(a if a is not None else np.zeros(0, dtype=np.float32))
            say(f"  Spoken {min(start + batch_size, len(prompts))} of {len(prompts)} parts")
        return results


TURBO_ENV = "/content/vokal-english-env"
TURBO_PACKAGE = (
    "chatterbox-tts @ git+https://github.com/resemble-ai/chatterbox.git"
    "@ab55923c27757c90cfcc407baa57dc25a7d25217"
)
TURBO_WORKER = r'''
import json, sys
import numpy as np
import torch
from chatterbox.tts_turbo import ChatterboxTurboTTS

job = json.load(open(sys.argv[1]))
model = ChatterboxTurboTTS.from_pretrained(device="cuda")
if job.get("reference"):
    model.prepare_conditionals(job["reference"])
for index, text in enumerate(job["chunks"]):
    wav = model.generate(text)
    np.save(f"{job['out']}/{index:04d}.npy", wav.squeeze(0).cpu().numpy().astype(np.float32))
    print(f"  Spoken {index + 1} of {len(job['chunks'])} parts", flush=True)
json.dump({"sample_rate": model.sr}, open(f"{job['out']}/done.json", "w"))
'''


class TurboEngine:
    """Chatterbox-Turbo in its own virtual environment (it pins torch 2.6 and numpy 1.x)."""

    def load(self) -> None:
        python = f"{TURBO_ENV}/bin/python"
        marker = f"{TURBO_ENV}/.vokal-ready"
        if os.path.exists(marker):
            return
        say("Preparing the English studio voice (once per session, about 5 minutes)...")
        subprocess.run([sys.executable, "-m", "pip", "install", "-q", "uv"], check=True)
        subprocess.run(["uv", "venv", "-q", "--python", sys.executable, TURBO_ENV], check=True)
        # uv prints a short summary (and any error) below the cell.
        result = subprocess.run(["uv", "pip", "install", "--python", python, TURBO_PACKAGE])
        if result.returncode != 0:
            raise SystemExit("Could not install the English studio voice (see the message above). "
                             "Please send a screenshot to the developer.")
        with open("/content/vokal_turbo_worker.py", "w") as handle:
            handle.write(TURBO_WORKER)
        open(marker, "w").close()

    def synthesize(self, chunks: Sequence[str], reference: Optional[str]) -> Tuple[List[np.ndarray], int]:
        out = f"/content/vokal-turbo-{int(time.time())}"
        os.makedirs(out, exist_ok=True)
        job = f"{out}/job.json"
        with open(job, "w") as handle:
            json.dump({"chunks": list(chunks), "reference": reference, "out": out}, handle)
        process = subprocess.run([f"{TURBO_ENV}/bin/python", "/content/vokal_turbo_worker.py", job])
        if process.returncode != 0 or not os.path.exists(f"{out}/done.json"):
            raise SystemExit("The English studio voice stopped with an error (see above).")
        rate = json.load(open(f"{out}/done.json"))["sample_rate"]
        return [np.load(f"{out}/{i:04d}.npy") for i in range(len(chunks))], rate


_ENGINES: Dict[str, object] = {}


def _engine(name: str):
    if name not in _ENGINES:
        _ENGINES[name] = SvaraEngine() if name == "svara" else TurboEngine()
    return _ENGINES[name]


def prepare_reference(path: str) -> str:
    """Converts the user's own voice sample to a 24 kHz mono WAV of 6-20 seconds."""
    import librosa

    audio, _ = librosa.load(path, sr=SAMPLE_RATE, mono=True)
    audio = trim_silence(audio)
    seconds = audio.size / SAMPLE_RATE
    if seconds < 6:
        raise SystemExit(f"Your voice sample is {seconds:.1f} s long. Please upload 10-20 seconds of clear speech.")
    audio = audio[: SAMPLE_RATE * 20]
    target = "/content/vokal-my-voice-sample.wav"
    write_wav(target, audio / max(float(np.max(np.abs(audio))), 1e-6) * 0.9)
    return target


def run(text: str, voice_label: str, reference: Optional[str] = None,
        out_dir: str = "/content/vokal-output") -> str:
    """Makes one WAV file from the script and returns its path."""
    voice = VOICES[voice_label]
    script = parse_script(text)
    if not script.segments:
        raise SystemExit("The text is empty. Paste your text between the quotes in step 1.")
    require_gpu()
    plan = plan_svara(script, voice.speaker) if voice.engine == "svara" else plan_turbo(script)
    total = sum(len(c) for c in plan.chunks)
    say(f"Voice: {voice.label} | {total} parts to speak")
    flat = [chunk for chunks in plan.chunks for chunk in chunks]
    started = time.time()
    if voice.engine == "svara":
        engine = _engine("svara")
        engine.load()
        audio_flat = engine.synthesize(flat)
        rate = SAMPLE_RATE
    else:
        engine = _engine("turbo")
        engine.load()
        audio_flat, rate = engine.synthesize(flat, reference)
    grouped: List[List[np.ndarray]] = []
    cursor = 0
    for chunks in plan.chunks:
        grouped.append(audio_flat[cursor : cursor + len(chunks)])
        cursor += len(chunks)
    audio = assemble(grouped, plan.segments, rate=rate)
    os.makedirs(out_dir, exist_ok=True)
    name = time.strftime("vokal-studio-%Y%m%d-%H%M%S") + f"-{voice.key}.wav"
    path = os.path.join(out_dir, name)
    write_wav(path, audio, rate)
    say(f"Done in {time.time() - started:.0f} s. Length: {audio.size / rate:.1f} s")
    for line in report(plan, script.unknown_tags):
        say(line)
    return path
