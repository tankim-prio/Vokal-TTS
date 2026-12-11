"""Vokal Studio: expressive speech on a free Google Colab GPU.

This file is the engine behind ``Vokal_Studio.ipynb``. ``build_notebook.py`` copies it into the
notebook, so the notebook works on its own. The text parser and the audio assembly are plain Python
and NumPy and are unit-tested in ``test_vokal_studio.py``; the model code only runs on Colab.

Voices
------
* Bangla (engine v3): IndicF5 (AI4Bharat, MIT), downloaded from the owner's public copy
  (``BANGLA_REPO``, made once by ``Vokal_Bangla_Voice_Setup.ipynb``). It speaks each sentence by copying
  the tone of a short emotional sample of the same voice (calm, happy, sad, angry, scared, surprised,
  disgusted, whisper, storytelling). Laughs, sighs, crying and other sounds are made in the same voice by
  Chatterbox-Turbo and placed where the tag is. If the copy cannot be used, svara-TTS takes over.
* Indian English (and the Bangla backup): svara-TTS v1 (kenpath/svara-tts-v1, Apache-2.0) with the SNAC
  24 kHz decoder (hubertsiuzdak/snac_24khz, MIT). Emotion and style tags are added at the end of each
  sentence, the way the svara-TTS authors describe.
* American English: Chatterbox-Turbo (ResembleAI/chatterbox-turbo, MIT). Tags such as ``[laugh]``
  stay inline in the text. Chatterbox adds Resemble AI's inaudible PerTh watermark to every file.
  It runs in its own virtual environment because it pins older library versions than Colab has.

Version 2 adds a quality pipeline: one sentence per take, natural pauses from punctuation, Bangla
numbers read as words, hesitation and breathing tags, Whisper checks that pick the best of several
takes ("best" quality), even loudness and soft joins, and a JSON report.

Nothing here sends audio or text anywhere except to download the free models from Hugging Face.
The same file runs in the Colab notebook and as the automatic Kaggle job.
"""

from __future__ import annotations

import dataclasses
import json
import os
import re
import subprocess
import shutil
import sys
import time
import unicodedata
import wave
from typing import Dict, Iterable, List, Optional, Sequence, Tuple

import numpy as np

STUDIO_VERSION = "3.0.0"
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
# Handled by the planner for every voice: a hesitation word, or a short breathing pause.
FILLERS = ("hmm", "breath")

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
    "confused": "hmm",
    "thinking": "hmm",
    "um": "hmm",
    "uh": "hmm",
    "breathe": "breath",
    "breathing": "breath",
    "inhale": "breath",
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


# Bangla engine v3. The owner's public copy of IndicF5 with the emotional samples (see the module notes).
BANGLA_REPO = ""  # "<owner>/vokal-bangla", filled in after the owner's one-time setup
BANGLA_MOODS = ("calm", "happy", "sad", "angry", "fear", "surprised", "disgust", "whisper", "story")
# Vokal tag -> the emotional sample IndicF5 copies. Tags missing here are skipped for Bangla.
BANGLA_TAGS = {
    "happy": "happy",
    "sad": "sad",
    "angry": "angry",
    "fear": "fear",
    "surprised": "surprised",
    "disgust": "disgust",
    "whisper": "whisper",
    "clear": "calm",
    "formal": "calm",
    "chat": "calm",
    "narration": "story",
    "dramatic": "story",
}
# Sounds for the Bangla voices: Chatterbox-Turbo makes them in the same voice. The short vocal after the
# tag is language-free and helps the model perform the sound.
BANGLA_SOUNDS = {
    "laugh": "[laugh] Ha ha ha!",
    "chuckle": "[chuckle] Heh heh.",
    "sigh": "[sigh] Haaah...",
    "gasp": "[gasp] Ah!",
    "cough": "[cough] Ahem.",
    "groan": "[groan] Ugh...",
    "sniff": "[sniff]",
    "shush": "[shush] Shhh.",
    "clear throat": "[clear throat] Ahem.",
    "crying": "[crying] Huh... huh...",
}
BANGLA_MAX_CHARS = 180  # sentences in one mood are joined up to this length, so speech flows
SOUND_VOLUME = 0.75


@dataclasses.dataclass(frozen=True)
class Voice:
    key: str
    label: str
    engine: str  # "bangla", "svara" or "turbo"
    speaker: Optional[str]  # svara speaker id, or "female"/"male" for the Bangla engine
    language: str  # "bn" or "en"
    backup: Optional[str] = None  # svara speaker used when the Bangla engine cannot run


VOICES: Dict[str, Voice] = {
    v.label: v
    for v in (
        Voice("bn_female", "Bangla - Female", "bangla", "female", "bn", "Bengali (Female)"),
        Voice("bn_male", "Bangla - Male", "bangla", "male", "bn", "Bengali (Male)"),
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


REPO_RE = re.compile(r"[A-Za-z0-9][A-Za-z0-9._-]{0,95}/[A-Za-z0-9][A-Za-z0-9._-]{0,95}")


def job_bangla_repo(data: bytes) -> Optional[str]:
    """The owner's copy of the Bangla voice named in the Studio file, if it has the safe shape."""
    try:
        repo = json.loads(data.decode("utf-8-sig")).get("bangla_repo")
    except (UnicodeDecodeError, ValueError, AttributeError):
        return None
    return repo if isinstance(repo, str) and REPO_RE.fullmatch(repo) else None


def job_quality(data: bytes) -> str:
    """"best" (checked takes, slower) or "fast"."""
    try:
        quality = json.loads(data.decode("utf-8-sig")).get("quality")
    except (UnicodeDecodeError, ValueError, AttributeError):
        return "best"
    return quality if quality in ("best", "fast") else "best"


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
    if tag == "neutral" or tag in EMOTIONS or tag in STYLES or tag in SOUNDS or tag in FILLERS:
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
# 2. Bangla numbers as words
# ============================================================================================

BANGLA_DIGITS = str.maketrans("০১২৩৪৫৬৭৮৯", "0123456789")
_UNDER_100 = (
    "শূন্য এক দুই তিন চার পাঁচ ছয় সাত আট নয় দশ এগারো বারো তেরো চৌদ্দ পনেরো ষোলো সতেরো আঠারো উনিশ "
    "বিশ একুশ বাইশ তেইশ চব্বিশ পঁচিশ ছাব্বিশ সাতাশ আঠাশ ঊনত্রিশ ত্রিশ একত্রিশ বত্রিশ তেত্রিশ চৌত্রিশ "
    "পঁয়ত্রিশ ছত্রিশ সাঁইত্রিশ আটত্রিশ ঊনচল্লিশ চল্লিশ একচল্লিশ বিয়াল্লিশ তেতাল্লিশ চুয়াল্লিশ পঁয়তাল্লিশ "
    "ছেচল্লিশ সাতচল্লিশ আটচল্লিশ ঊনপঞ্চাশ পঞ্চাশ একান্ন বাহান্ন তিপ্পান্ন চুয়ান্ন পঞ্চান্ন ছাপ্পান্ন সাতান্ন "
    "আটান্ন ঊনষাট ষাট একষট্টি বাষট্টি তেষট্টি চৌষট্টি পঁয়ষট্টি ছেষট্টি সাতষট্টি আটষট্টি ঊনসত্তর সত্তর "
    "একাত্তর বাহাত্তর তিয়াত্তর চুয়াত্তর পঁচাত্তর ছিয়াত্তর সাতাত্তর আটাত্তর ঊনআশি আশি একাশি বিরাশি "
    "তিরাশি চুরাশি পঁচাশি ছিয়াশি সাতাশি আটাশি ঊননব্বই নব্বই একানব্বই বিরানব্বই তিরানব্বই চুরানব্বই "
    "পঁচানব্বই ছিয়ানব্বই সাতানব্বই আটানব্বই নিরানব্বই"
).split()
NUMBER_RE = re.compile(r"[0-9০-৯][0-9০-৯,]*(?:[.৷][0-9০-৯]+)?")


def bangla_number(value: int) -> str:
    """Whole numbers in Bangla words, e.g. 2026 -> "দুই হাজার ছাব্বিশ"."""
    if value < 0:
        return "মাইনাস " + bangla_number(-value)
    if value < 100:
        return _UNDER_100[value]
    parts: List[str] = []
    for size, name in ((10_000_000, "কোটি"), (100_000, "লাখ"), (1_000, "হাজার"), (100, "শো")):
        if value >= size:
            count, value = divmod(value, size)
            parts.append(bangla_number(count) + (name if size == 100 else " " + name))
    if value:
        parts.append(_UNDER_100[value])
    return " ".join(parts)


def bangla_numbers_to_words(text: str) -> str:
    """Replaces digits (Bangla or Latin) with Bangla words; decimals read digit by digit."""

    def spell(match: "re.Match[str]") -> str:
        raw = match.group(0).translate(BANGLA_DIGITS).replace(",", "")
        whole, _, fraction = raw.replace("৷", ".").partition(".")
        if not whole.isdigit() or len(whole) > 12:
            return match.group(0)
        words = bangla_number(int(whole))
        if fraction:
            words += " দশমিক " + " ".join(_UNDER_100[int(d)] for d in fraction)
        return words

    return NUMBER_RE.sub(spell, text)


# ============================================================================================
# 3. Planning: one sentence per take, with natural pauses
# ============================================================================================

SENTENCE_END_RE = re.compile(r"(?<=[\.\!\?।॥…])\s+")
PARAGRAPH_RE = re.compile(r"\n\s*\n")
PAUSE_AFTER = {"?": 460, "!": 430, "…": 650, "।": 380, "॥": 450, ".": 380}
COMMA_PAUSE_MS = 180
PARAGRAPH_PAUSE_MS = 750
BREATH_PAUSE_MS = 420
SHORT_SENTENCE = 28
MAX_CHARS = 220
FILLER_WORD = {"bn": "হুম...", "en": "Hmm..."}


@dataclasses.dataclass
class Utterance:
    """One take for the model: ``prompt`` is what it reads, ``target`` the words to check."""

    prompt: str
    target: str
    speed: float = 1.0
    volume: float = 1.0
    pause_before_ms: int = 0
    mood: str = ""  # Bangla engine: which emotional sample to copy
    sound: str = ""  # a sound (laugh, sigh...) instead of words


@dataclasses.dataclass
class Plan:
    utterances: List[Utterance]
    used_tags: List[str]
    skipped_tags: List[str]


def split_sentences(text: str) -> List[str]:
    text = WHITESPACE_RE.sub(" ", text).strip()
    if not text:
        return []
    return [s.strip() for s in SENTENCE_END_RE.split(text) if s.strip()]


def _split_long(sentence: str, max_chars: int) -> List[str]:
    """Very long sentences are cut at commas first, then at spaces."""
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


def pause_after(sentence: str) -> int:
    end = sentence.rstrip()[-1:] if sentence.strip() else ""
    if sentence.rstrip().endswith("...") or end == "…":
        return PAUSE_AFTER["…"]
    if end in PAUSE_AFTER:
        return PAUSE_AFTER[end]
    if end in ",;:":
        return COMMA_PAUSE_MS
    return 300


def plain_words(text: str) -> str:
    """Words only: no tags, no speaker name, no punctuation (for quality checks).

    Letters, digits and combining marks are kept. Bangla vowel signs (া ি ু ...) and the hasanta are
    combining marks, which a plain ``\\w`` regex would throw away.
    """
    text = TAG_RE.sub(" ", text)
    text = re.sub(r"<[a-z]+>", " ", text)
    text = "".join(ch if unicodedata.category(ch)[0] in "LMN" else " " for ch in text)
    return WHITESPACE_RE.sub(" ", text).strip().lower()


def _merge(sentences: List[str], short: int, limit: int) -> List[str]:
    """Joins very short sentences (and, for the Bangla engine, sentences up to [limit]) with the next."""
    merged: List[str] = []
    for sentence in sentences:
        if merged and len(merged[-1]) < short and len(merged[-1]) + len(sentence) < limit:
            merged[-1] = merged[-1] + " " + sentence
        else:
            merged.append(sentence)
    return merged


def svara_prompt(speaker: str, words: str, mood: Optional[str]) -> str:
    """svara-TTS prompt; a Bangla-engine mood is translated to the nearest svara tag."""
    tag = SVARA_TAGS.get({"story": "clear", "calm": "", "whisper": ""}.get(mood or "", mood or ""), "")
    return f"{speaker}: {words}" + (" " + tag if tag else "")


def plan_utterances(script: Script, voice: "Voice") -> Plan:
    """Turns the parsed script into takes for [voice], following each engine's tag rules."""
    mode = voice.engine  # "bangla", "svara" or "turbo"
    used: List[str] = []
    skipped: List[str] = []
    utterances: List[Utterance] = []
    style: Optional[str] = None  # svara: emotion for the following sentences; bangla: the mood
    pending_pause = 0
    inline: List[str] = []  # turbo: tags waiting for the next words
    filler = False

    def note(tag: str, ok: bool) -> None:
        if tag not in used and tag not in skipped:
            (used if ok else skipped).append(tag)

    def add_text(text: str, segment: Segment) -> None:
        nonlocal pending_pause, inline, filler
        for p_index, paragraph in enumerate(PARAGRAPH_RE.split(text)):
            if p_index > 0:
                pending_pause = max(pending_pause, PARAGRAPH_PAUSE_MS)
            sentences: List[str] = []
            for sentence in split_sentences(paragraph):
                sentences.extend(_split_long(sentence, MAX_CHARS))
            if mode == "bangla":
                # IndicF5 keeps a natural flow across sentences: fewer cuts sound more human.
                merged = _merge(sentences, BANGLA_MAX_CHARS, BANGLA_MAX_CHARS)
            else:
                merged = _merge(sentences, SHORT_SENTENCE, MAX_CHARS)
            for sentence in merged:
                if not any(ch.isalnum() for ch in sentence):
                    continue
                words = sentence
                if filler:
                    words = FILLER_WORD[voice.language] + " " + words
                    filler = False
                if voice.language == "bn":
                    words = bangla_numbers_to_words(words)
                if mode == "bangla":
                    prompt = words
                elif mode == "svara":
                    tail = " " + SVARA_TAGS[style] if style else ""
                    prompt = f"{voice.speaker}: {words}{tail}"
                else:
                    prompt = " ".join(inline + [words])
                    inline = []
                utterances.append(Utterance(prompt, plain_words(words), segment.speed, segment.volume, pending_pause,
                                            mood=(style or "calm") if mode == "bangla" else ""))
                pending_pause = pause_after(sentence)

    for segment in script.segments:
        if segment.pause_before_ms:
            pending_pause = segment.pause_before_ms  # an explicit [pause] replaces the natural one
        buffer = ""
        for kind, value in segment.items:
            if kind == "text":
                buffer += value
                continue
            if value in ("hmm", "breath"):
                add_text(buffer, segment)
                buffer = ""
                if value == "breath":
                    pending_pause = max(pending_pause, BREATH_PAUSE_MS)
                else:
                    filler = True
                note(value, True)
                continue
            if value == "neutral":
                add_text(buffer, segment)
                buffer, style = "", None
                continue
            if mode == "bangla":
                if value in BANGLA_TAGS:
                    add_text(buffer, segment)
                    buffer, style = "", BANGLA_TAGS[value]
                    note(value, True)
                elif value in BANGLA_SOUNDS:
                    add_text(buffer, segment)
                    buffer = ""
                    utterances.append(Utterance(BANGLA_SOUNDS[value], "", 1.0, SOUND_VOLUME * segment.volume,
                                                min(pending_pause, 250), sound=value))
                    pending_pause = 180
                    note(value, True)
                else:
                    note(value, False)
            elif mode == "svara":
                if value in SVARA_TAGS:
                    add_text(buffer, segment)
                    buffer, style = "", value
                    note(value, True)
                else:
                    note(value, False)
            else:
                if value in TURBO_TAGS:
                    if any(ch.isalnum() for ch in buffer):
                        buffer += " " + TURBO_TAGS[value] + " "
                    else:
                        inline.append(TURBO_TAGS[value])
                    note(value, True)
                else:
                    note(value, False)
        add_text(buffer, segment)
    if utterances:
        utterances[0].pause_before_ms = 0
    return Plan(utterances, used, skipped)


# ============================================================================================
# 4. svara-TTS token handling (mirrors the official kenpath/svara-tts demo)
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
# 5. Quality: duration sanity and a Whisper check that picks the best take
# ============================================================================================

SECONDS_PER_CHAR = {"bn": 0.075, "en": 0.062}


def edit_distance(a: str, b: str) -> int:
    previous = list(range(len(b) + 1))
    for i, ca in enumerate(a, 1):
        current = [i]
        for j, cb in enumerate(b, 1):
            current.append(min(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + (ca != cb)))
        previous = current
    return previous[-1]


def char_error_rate(heard: str, target: str) -> float:
    """0 = every letter right. Spaces and punctuation are ignored."""
    a = plain_words(heard).replace(" ", "")
    b = plain_words(target).replace(" ", "")
    if not b:
        return 0.0
    return min(1.0, edit_distance(a, b) / len(b))


def duration_penalty(seconds: float, target: str, language: str) -> float:
    """0 when the length fits the text; grows when the take is far too short or too long."""
    chars = len(target.replace(" ", ""))
    if chars < 4:
        return 0.0
    ratio = seconds / (chars * SECONDS_PER_CHAR[language])
    if ratio < 0.45:
        return (0.45 - ratio) * 2
    if ratio > 2.2:
        return (ratio - 2.2) * 0.5
    return 0.0


@dataclasses.dataclass
class Take:
    audio: np.ndarray
    score: float  # lower is better
    heard: str = ""


def pick_best(takes: Sequence[Take]) -> Take:
    return min(takes, key=lambda t: t.score)


class QualityChecker:
    """Whisper large-v3-turbo (MIT) listens to each take and compares it with the text."""

    REPO = "openai/whisper-large-v3-turbo"

    def __init__(self) -> None:
        self.pipe = None

    def load(self) -> None:
        if self.pipe is not None:
            return
        import torch
        from transformers import pipeline

        say("Loading the listening check (Whisper)...")
        self.pipe = pipeline("automatic-speech-recognition", model=self.REPO, device=0, torch_dtype=torch.float16)

    def heard(self, audio: np.ndarray, rate: int, language: str) -> str:
        import librosa

        sample = librosa.resample(audio.astype(np.float32), orig_sr=rate, target_sr=16_000)
        result = self.pipe(
            {"raw": sample, "sampling_rate": 16_000},
            generate_kwargs={"language": "bengali" if language == "bn" else "english", "task": "transcribe"},
        )
        return result["text"]


def score_take(audio: np.ndarray, rate: int, target: str, language: str,
               checker: Optional[QualityChecker]) -> Take:
    if audio is None or audio.size == 0:
        return Take(np.zeros(0, dtype=np.float32), 9.0)
    trimmed = trim_silence(audio, rate=rate)
    penalty = duration_penalty(trimmed.size / rate, target, language)
    if checker is None or not target:
        return Take(audio, penalty)
    heard = checker.heard(trimmed, rate, language)
    return Take(audio, char_error_rate(heard, target) + penalty, heard)


# ============================================================================================
# 6. Building the final audio
# ============================================================================================

FADE_MS = 12
TARGET_RMS = 0.1  # about -20 dBFS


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


def even_loudness(audio: np.ndarray, target: float = TARGET_RMS) -> np.ndarray:
    """Brings every sentence to the same speech loudness (measured on the louder 50 ms frames)."""
    if audio.size == 0:
        return audio
    frame = 1200
    frames = audio[: audio.size // frame * frame].reshape(-1, frame) if audio.size >= frame else audio[None, :]
    rms = np.sqrt((frames.astype(np.float64) ** 2).mean(axis=1))
    voiced = rms[rms > max(rms.max() * 0.1, 1e-4)]
    if voiced.size == 0:
        return audio
    gain = target / float(np.median(voiced))
    return (audio * np.float32(min(gain, 8.0))).astype(np.float32)


def remove_rumble(audio: np.ndarray, rate: int = SAMPLE_RATE) -> np.ndarray:
    """A gentle 60 Hz high-pass removes hum without touching the voice."""
    try:
        from scipy.signal import butter, sosfiltfilt
    except ImportError:
        return audio
    if audio.size < rate // 10:
        return audio
    sos = butter(2, 60, btype="highpass", fs=rate, output="sos")
    return sosfiltfilt(sos, audio).astype(np.float32)


def change_speed(audio: np.ndarray, speed: float) -> np.ndarray:
    if abs(speed - 1.0) < 1e-3 or audio.size == 0:
        return audio
    import librosa

    return librosa.effects.time_stretch(audio.astype(np.float32), rate=speed).astype(np.float32)


def finish_take(audio: np.ndarray, utterance: Utterance, rate: int, speed_fn=change_speed,
                clean=remove_rumble) -> np.ndarray:
    audio = trim_silence(np.asarray(audio, dtype=np.float32), rate=rate)
    if audio.size == 0:
        return audio
    audio = even_loudness(clean(audio, rate))
    audio = speed_fn(audio, utterance.speed)
    return fade(audio * np.float32(utterance.volume), rate=rate)


def assemble(takes: Sequence[np.ndarray], utterances: Sequence[Utterance], rate: int = SAMPLE_RATE,
             speed_fn=change_speed, clean=remove_rumble) -> np.ndarray:
    """Joins the finished sentences with their pauses and limits the peak."""
    parts: List[np.ndarray] = []
    for audio, utterance in zip(takes, utterances):
        piece = finish_take(audio, utterance, rate, speed_fn, clean)
        if piece.size == 0:
            continue
        if parts and utterance.pause_before_ms:
            parts.append(silence(utterance.pause_before_ms, rate))
        elif parts:
            parts.append(silence(120, rate))
        parts.append(piece)
    if not parts:
        return np.zeros(0, dtype=np.float32)
    audio = np.concatenate(parts).astype(np.float32)
    peak = float(np.max(np.abs(audio)))
    if peak > 0.95:
        audio *= np.float32(0.95 / peak)
    return audio


def write_wav(path: str, audio: np.ndarray, rate: int = SAMPLE_RATE) -> None:
    pcm = (np.clip(audio, -1.0, 1.0) * 32767.0).astype("<i2")
    with wave.open(path, "wb") as out:
        out.setnchannels(1)
        out.setsampwidth(2)
        out.setframerate(rate)
        out.writeframes(pcm.tobytes())


def build_report(voice: Voice, quality: str, plan: Plan, unknown: Sequence[str], best: Sequence[Take],
                 takes_made: int, retried: int, seconds: float, length: float) -> Dict[str, object]:
    checked = [t.score for t in best if t.heard]
    return {
        "studio_version": STUDIO_VERSION,
        "voice": voice.key,
        "quality": quality,
        "sentences": len(plan.utterances),
        "takes": takes_made,
        "retried": retried,
        "match": round(max(0.0, 1.0 - sum(checked) / len(checked)), 3) if checked else None,
        "tags_used": plan.used_tags,
        "tags_skipped": plan.skipped_tags,
        "unknown_tags": list(unknown),
        "length_seconds": round(length, 1),
        "work_seconds": round(seconds),
    }


def report_lines(report: Dict[str, object]) -> List[str]:
    lines = [f"Sentences: {report['sentences']} | takes: {report['takes']} | made again: {report['retried']}"
             f" | length: {report['length_seconds']} s"]
    if report.get("match") is not None:
        lines.append(f"Listening check: {round(100 * report['match'])}% of the letters heard as written")
    if report["tags_used"]:
        lines.append("Expression tags used: " + ", ".join("[" + t + "]" for t in report["tags_used"]))
    if report["tags_skipped"]:
        lines.append("Not supported by this voice, skipped: " + ", ".join("[" + t + "]" for t in report["tags_skipped"]))
    if report["unknown_tags"]:
        lines.append("Unknown tags, skipped: " + ", ".join(report["unknown_tags"]))
    return lines


# ============================================================================================
# 7. Models (GPU only: Colab or Kaggle)
# ============================================================================================

WORK_DIR = "/tmp/vokal"


def say(message: str) -> None:
    print(message, flush=True)


def require_gpu() -> None:
    import torch

    if not torch.cuda.is_available():
        raise SystemExit(
            "No GPU found. Colab: Runtime > Change runtime type > T4 GPU > Save, then Run all.\n"
            "GPU পাওয়া যায়নি। Colab: Runtime > Change runtime type > T4 GPU > Save, তারপর Run all।"
        )


class SvaraEngine:
    REPO = "kenpath/svara-tts-v1"
    SNAC_REPO = "hubertsiuzdak/snac_24khz"
    rate = SAMPLE_RATE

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

        say("Loading svara-TTS (the first time downloads about 13 GB)...")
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

    def _decode(self, codes: Sequence[int]) -> np.ndarray:
        import torch

        layers = redistribute(codes)
        if layers is None or not layers[0]:
            return np.zeros(0, dtype=np.float32)
        tensors = [torch.tensor(layer, dtype=torch.long, device="cuda").unsqueeze(0) for layer in layers]
        with torch.inference_mode():
            audio = self.snac.decode(tensors)
        return audio.detach().float().squeeze().cpu().numpy()

    def speak(self, prompts: Sequence[str], batch_size: int = 6) -> List[np.ndarray]:
        """One take per prompt; repeat a prompt to get several takes of it."""
        import torch

        results: List[np.ndarray] = []
        for start in range(0, len(prompts), batch_size):
            batch = list(prompts[start : start + batch_size])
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
            results.extend(self._decode(svara_codes(row.tolist())) for row in out)
        return results


TURBO_PACKAGE = (
    "chatterbox-tts @ git+https://github.com/resemble-ai/chatterbox.git"
    "@ab55923c27757c90cfcc407baa57dc25a7d25217"
)
TURBO_WORKER = r'''
import json, sys
import numpy as np
from chatterbox.tts_turbo import ChatterboxTurboTTS

job = json.load(open(sys.argv[1]))
model = ChatterboxTurboTTS.from_pretrained(device="cuda")
if job.get("reference"):
    model.prepare_conditionals(job["reference"])
for index, text in enumerate(job["prompts"]):
    wav = model.generate(text)
    np.save(f"{job['out']}/{index:04d}.npy", wav.squeeze(0).cpu().numpy().astype(np.float32))
json.dump({"sample_rate": model.sr}, open(f"{job['out']}/done.json", "w"))
'''


class TurboEngine:
    """Chatterbox-Turbo in its own virtual environment (it pins torch 2.6 and numpy 1.x)."""

    env = f"{WORK_DIR}/english-env"
    rate = SAMPLE_RATE

    def __init__(self) -> None:
        self.reference: Optional[str] = None

    def load(self) -> None:
        marker = f"{self.env}/.vokal-ready"
        if os.path.exists(marker):
            return
        say("Preparing the English studio voice (once per session, about 5 minutes)...")
        os.makedirs(WORK_DIR, exist_ok=True)
        subprocess.run([sys.executable, "-m", "pip", "install", "-q", "uv"], check=True)
        subprocess.run(["uv", "venv", "-q", "--python", sys.executable, self.env], check=True)
        result = subprocess.run(["uv", "pip", "install", "-q", "--python", f"{self.env}/bin/python", TURBO_PACKAGE])
        if result.returncode != 0:
            raise SystemExit("Could not install the English studio voice. Please try again later.")
        with open(f"{WORK_DIR}/turbo_worker.py", "w") as handle:
            handle.write(TURBO_WORKER)
        open(marker, "w").close()

    def speak(self, prompts: Sequence[str]) -> List[np.ndarray]:
        out = f"{WORK_DIR}/turbo-{int(time.time() * 1000)}"
        os.makedirs(out, exist_ok=True)
        job = f"{out}/job.json"
        with open(job, "w") as handle:
            json.dump({"prompts": list(prompts), "reference": self.reference, "out": out}, handle)
        process = subprocess.run([f"{self.env}/bin/python", f"{WORK_DIR}/turbo_worker.py", job])
        if process.returncode != 0 or not os.path.exists(f"{out}/done.json"):
            raise SystemExit("The English studio voice stopped with an error (see above).")
        self.rate = json.load(open(f"{out}/done.json"))["sample_rate"]
        return [np.load(f"{out}/{i:04d}.npy") for i in range(len(prompts))]


# A clean environment frozen in time, the same as the owner's setup (studio/bangla_voice_setup.py):
# every package as it was on BANGLA_EXCLUDE_NEWER, IndicF5 pinned to a commit, transformers<4.50 and
# numpy 1.26.4 as IndicF5 needs, its own Python 3.10 (uv downloads it).
BANGLA_EXCLUDE_NEWER = "2025-06-01T00:00:00Z"
BANGLA_PYTHON = "3.10"
BANGLA_PACKAGES = ("torch==2.5.1", "torchaudio==2.5.1", "numpy==1.26.4", "transformers==4.49.0", "soundfile",
                   "f5_tts @ git+https://github.com/ai4bharat/IndicF5.git@13f7c4d627cc10111aea8fe9c0039462cacacdc7")
BANGLA_WORKER = r'''
import json, sys
import numpy as np
import torch
from transformers import AutoModel
job = json.load(open(sys.argv[1]))
model = AutoModel.from_pretrained(job["model"], trust_remote_code=True)
try:
    model = model.to("cuda")
except Exception as error:
    print("  (the Bangla voice stays on the CPU:", error, ")", flush=True)
for index, item in enumerate(job["items"]):
    torch.manual_seed(item["seed"])
    np.random.seed(item["seed"] % (2 ** 32))
    audio = np.asarray(model(item["text"], ref_audio_path=item["ref_audio"], ref_text=item["ref_text"]))
    if audio.dtype == np.int16:
        audio = audio.astype(np.float32) / 32768.0
    np.save(f"{job['out']}/{index:04d}.npy", audio.astype(np.float32).squeeze())
json.dump({"sample_rate": 24000}, open(f"{job['out']}/done.json", "w"))
'''


class BanglaEngine:
    """IndicF5 from the owner's copy, in its own clean environment frozen at BANGLA_EXCLUDE_NEWER."""

    env = f"{WORK_DIR}/bangla-env"
    rate = SAMPLE_RATE

    def __init__(self, gender: str, repo: Optional[str] = None) -> None:
        self.gender = gender
        self.repo = repo or BANGLA_REPO
        self.model_dir: Optional[str] = None
        self.texts: Dict[str, str] = {}
        self.seed = int(time.time()) % 100_000
        # The user's own voice (quick clone): (reference WAV, its exact words), used for every mood.
        self.own: Optional[Tuple[str, str]] = None

    def load(self) -> None:
        if self.model_dir is not None:
            return
        if not self.repo or not REPO_RE.fullmatch(self.repo):
            raise RuntimeError("the Bangla voice copy is not set up yet")
        from huggingface_hub import snapshot_download

        say("Loading the Bangla studio voice (IndicF5, about 1.4 GB the first time)...")
        model_dir = snapshot_download(self.repo)
        with open(f"{model_dir}/vokal/samples.json", encoding="utf-8") as handle:
            self.texts = json.load(handle)["samples"][self.gender]
        marker = f"{self.env}/.vokal-ready"
        if not os.path.exists(marker):
            say("Preparing the Bangla studio voice (once per session, about 3 minutes)...")
            os.makedirs(WORK_DIR, exist_ok=True)
            subprocess.run([sys.executable, "-m", "pip", "install", "-q", "uv"], check=True)
            # Its own clean environment: no packages shared with the notebook (see BANGLA_PACKAGES).
            # Python of its own (uv downloads it): the notebook's Python may be too new for torch 2.5.1.
            subprocess.run(["uv", "venv", "-q", "--python", BANGLA_PYTHON, self.env], check=True)
            result = subprocess.run(["uv", "pip", "install", "-q", "--exclude-newer", BANGLA_EXCLUDE_NEWER,
                                     "--python", f"{self.env}/bin/python", *BANGLA_PACKAGES])
            if result.returncode != 0:
                raise RuntimeError("could not install the Bangla studio voice")
            # Prove the libraries load together before using them (a clash then falls back clearly).
            check = subprocess.run([f"{self.env}/bin/python", "-c", "import torch, soundfile, f5_tts.infer.utils_infer"])
            if check.returncode != 0:
                raise RuntimeError("the Bangla studio voice libraries do not work together")
            with open(f"{WORK_DIR}/bangla_worker.py", "w") as handle:
                handle.write(BANGLA_WORKER)
            open(marker, "w").close()
        self.model_dir = model_dir

    def sample(self, mood: str) -> Tuple[str, str]:
        """The emotional sample to copy (falls back to calm) and its exact words."""
        if self.own is not None:
            return self.own
        mood = mood if mood in self.texts else "calm"
        return f"{self.model_dir}/vokal/{self.gender}-{mood}.wav", self.texts[mood]

    def speak(self, utterances: Sequence[Utterance]) -> List[np.ndarray]:
        out = f"{WORK_DIR}/bangla-{int(time.time() * 1000)}"
        os.makedirs(out, exist_ok=True)
        items = []
        for utterance in utterances:
            ref_audio, ref_text = self.sample(utterance.mood)
            self.seed += 1
            items.append({"text": utterance.prompt, "ref_audio": ref_audio, "ref_text": ref_text, "seed": self.seed})
        job = f"{out}/job.json"
        with open(job, "w", encoding="utf-8") as handle:
            json.dump({"model": self.model_dir, "items": items, "out": out}, handle, ensure_ascii=False)
        process = subprocess.run([f"{self.env}/bin/python", f"{WORK_DIR}/bangla_worker.py", job])
        if process.returncode != 0 or not os.path.exists(f"{out}/done.json"):
            raise RuntimeError("the Bangla studio voice stopped with an error (see above)")
        return [np.load(f"{out}/{i:04d}.npy") for i in range(len(items))]

    def reference(self) -> str:
        """About 12 s of the calm and storytelling samples: the voice the sound layer copies."""
        import librosa

        parts = []
        for mood in ("calm", "story"):
            audio, _ = librosa.load(self.sample(mood)[0], sr=SAMPLE_RATE, mono=True)
            parts.append(trim_silence(audio))
        joined = np.concatenate([parts[0], silence(250), parts[1]])[: SAMPLE_RATE * 14]
        path = f"{WORK_DIR}/bangla-{self.gender}-reference.wav"
        write_wav(path, joined / max(float(np.max(np.abs(joined))), 1e-6) * 0.9)
        return path


_CACHE: Dict[str, object] = {}


def _cached(name: str, factory):
    if name not in _CACHE:
        _CACHE[name] = factory()
    return _CACHE[name]


def prepare_reference(path: str) -> str:
    """Converts the user's own voice sample to a 24 kHz mono WAV of 6-20 seconds."""
    import librosa

    audio, _ = librosa.load(path, sr=SAMPLE_RATE, mono=True)
    audio = trim_silence(audio)
    seconds = audio.size / SAMPLE_RATE
    if seconds < 6:
        raise SystemExit(f"Your voice sample is {seconds:.1f} s long. Please upload 10-20 seconds of clear speech.")
    audio = audio[: SAMPLE_RATE * 20]
    os.makedirs(WORK_DIR, exist_ok=True)
    target = f"{WORK_DIR}/my-voice-sample.wav"
    write_wav(target, audio / max(float(np.max(np.abs(audio))), 1e-6) * 0.9)
    return target


# ============================================================================================
# 8. Making the audio
# ============================================================================================

# "best": 2 takes per sentence, a third for sentences whose best take still sounds wrong.
TAKES = {"best": 2, "fast": 1}
RETRY_ABOVE = {"bn": 0.45, "en": 0.3}


def _sound_reference(engine: object, speech: Sequence[np.ndarray], rate: int) -> Optional[str]:
    """The voice the sound layer copies: this job's own best speech (so it matches), at least 6 s."""
    parts, total = [], 0
    for audio in speech:
        piece = trim_silence(np.asarray(audio, dtype=np.float32), rate=rate)
        if piece.size:
            parts.append(piece)
            total += piece.size
        if total >= rate * 12:
            break
    if total < rate * 6 and isinstance(engine, BanglaEngine) and engine.model_dir:
        try:
            return engine.reference()
        except Exception as error:  # short texts still get sounds, copied from the speech we have
            say(f"  (using the speech itself as the voice for the sounds: {error})")
    if not parts:
        return None
    joined = np.concatenate(parts)[: rate * 14]
    if rate != SAMPLE_RATE:
        import librosa

        joined = librosa.resample(joined, orig_sr=rate, target_sr=SAMPLE_RATE)
    path = f"{WORK_DIR}/sound-reference.wav"
    os.makedirs(WORK_DIR, exist_ok=True)
    write_wav(path, joined / max(float(np.max(np.abs(joined))), 1e-6) * 0.9)
    return path


def make_sounds(plan: Plan, indices: Sequence[int], reference: Optional[str], rate: int) -> Dict[int, np.ndarray]:
    """Laughs, sighs and crying in the same voice (Chatterbox-Turbo). A failure only drops the sounds."""
    if not indices:
        return {}
    turbo = _cached("turbo", TurboEngine)
    try:
        turbo.load()
        turbo.reference = reference
        audio = turbo.speak([plan.utterances[i].prompt for i in indices])
    except (Exception, SystemExit) as error:  # the speech is still delivered
        say(f"  The sounds could not be made ({error}); the speech is kept without them.")
        for i in indices:
            tag = plan.utterances[i].sound
            if tag in plan.used_tags:
                plan.used_tags.remove(tag)
            if tag not in plan.skipped_tags:
                plan.skipped_tags.append(tag)
        return {}
    sounds = {}
    for i, take in zip(indices, audio):
        take = np.asarray(take, dtype=np.float32)
        if turbo.rate != rate:
            import librosa

            take = librosa.resample(take, orig_sr=turbo.rate, target_sr=rate)
        sounds[i] = take
    return sounds


def run(text: str, voice_label: str, reference: Optional[str] = None, quality: str = "best",
        out_dir: str = "/content/vokal-output", bangla_repo: Optional[str] = None,
        own_bangla: Optional[Tuple[str, str]] = None) -> Tuple[str, Dict[str, object]]:
    """Makes one WAV file from the script. Returns its path and a report."""
    voice = VOICES[voice_label]
    script = parse_script(text)
    plan = plan_utterances(script, voice)
    if not plan.utterances:
        raise SystemExit("The text is empty. Write your text in the app first.")
    require_gpu()
    started = time.time()

    engine: object
    if voice.engine == "bangla":
        repo = bangla_repo if bangla_repo and REPO_RE.fullmatch(bangla_repo) else BANGLA_REPO
        engine = _cached(f"bangla-{voice.speaker}-{repo}", lambda: BanglaEngine(str(voice.speaker), repo))
        engine.own = own_bangla
        try:
            engine.load()
        except Exception as error:
            say(f"The new Bangla voice is not available ({error}). Using the backup Bangla voice (svara-TTS).")
            engine = _cached("svara", SvaraEngine)
            engine.load()
    elif voice.engine == "svara":
        engine = _cached("svara", SvaraEngine)
        engine.load()
    else:
        engine = _cached("turbo", TurboEngine)
        engine.reference = reference
        engine.load()
    checker = _cached("whisper", QualityChecker) if quality == "best" else None
    if checker is not None:
        checker.load()

    def speak(indices: Sequence[int]) -> List[np.ndarray]:
        nonlocal engine
        utterances = [plan.utterances[i] for i in indices]
        if isinstance(engine, BanglaEngine):
            try:
                return engine.speak(utterances)
            except RuntimeError as error:
                say(f"  {error}. Switching to the backup Bangla voice (svara-TTS).")
                engine = _cached("svara", SvaraEngine)
                engine.load()
        if voice.engine == "bangla":
            return engine.speak([svara_prompt(str(voice.backup), u.prompt, u.mood) for u in utterances])
        return engine.speak([u.prompt for u in utterances])

    speech = [i for i, u in enumerate(plan.utterances) if not u.sound]
    sound_indices = [i for i, u in enumerate(plan.utterances) if u.sound]
    takes_each = TAKES.get(quality, 1)
    say(f"Voice: {voice.label} | {len(speech)} parts | {len(sound_indices)} sounds | quality: {quality}")
    order = [i for i in speech for _ in range(takes_each)]
    audio = speak(order)
    takes_made = len(order)
    candidates: Dict[int, List[Take]] = {i: [] for i in speech}
    for i, take in zip(order, audio):
        u = plan.utterances[i]
        candidates[i].append(score_take(take, engine.rate, u.target, voice.language, checker))
    say(f"  Spoken {len(speech)} of {len(speech)} parts")

    # One more take where the best one still sounds wrong (or came out empty).
    weak = [i for i in speech if pick_best(candidates[i]).score > RETRY_ABOVE[voice.language]]
    if weak:
        say(f"  Making {len(weak)} part(s) again to sound clearer...")
        extra = speak(weak)
        takes_made += len(weak)
        for i, take in zip(weak, extra):
            u = plan.utterances[i]
            candidates[i].append(score_take(take, engine.rate, u.target, voice.language, checker))

    best = {i: pick_best(candidates[i]) for i in speech}
    sounds: Dict[int, np.ndarray] = {}
    if sound_indices:
        say(f"  Making {len(sound_indices)} sound(s) in the same voice...")
        sounds = make_sounds(plan, sound_indices, _sound_reference(engine, [best[i].audio for i in speech],
                                                                   engine.rate), engine.rate)
    pieces = [best[i].audio if i in best else sounds.get(i, np.zeros(0, dtype=np.float32))
              for i in range(len(plan.utterances))]
    final = assemble(pieces, plan.utterances, rate=engine.rate)
    os.makedirs(out_dir, exist_ok=True)
    path = os.path.join(out_dir, time.strftime("vokal-studio-%Y%m%d-%H%M%S") + f"-{voice.key}.wav")
    write_wav(path, final, engine.rate)
    report = build_report(voice, quality, plan, script.unknown_tags, [best[i] for i in speech], takes_made,
                          len(weak), time.time() - started, final.size / engine.rate)
    report["engine"] = next((name for kind, name in ((BanglaEngine, "indicf5"), (SvaraEngine, "svara"),
                                                     (TurboEngine, "chatterbox-turbo")) if isinstance(engine, kind)),
                            "unknown")
    report["sounds"] = len(sounds)
    say(f"Done in {report['work_seconds']} s.")
    for line in report_lines(report):
        say(line)
    return path, report


# ============================================================================================
# 9. The user's own Bangla voice: cleaning the recordings and a quick clone (Kaggle only)
# ============================================================================================

CREATE_JOB_KIND = "create_voice"
DF_ENV = f"{WORK_DIR}/deepfilter-env"
# DeepFilterNet 0.5.6 needs torchaudio < 2.1 (it imports torchaudio.backend.common); its own frozen environment.
DF_EXCLUDE_NEWER = "2024-06-01T00:00:00Z"
DF_PACKAGES = ("torch==2.0.1", "torchaudio==2.0.2", "numpy==1.26.4", "deepfilternet==0.5.6", "soundfile")
DF_WORKER = """
import json, sys
import soundfile as sf
import torch
from df.enhance import enhance, init_df, load_audio
job = json.load(open(sys.argv[1]))
model, state, _ = init_df()
for item in job["items"]:
    audio, _ = load_audio(item["in"], sr=state.sr())
    with torch.no_grad():
        clean = enhance(model, state, audio, atten_lim_db=job["limit_db"])
    sf.write(item["out"], clean.squeeze(0).cpu().numpy(), state.sr())
print("cleaned", len(job["items"]))
"""
NOISEREDUCE = "noisereduce==3.0.3"
REFERENCE_MIN_S, REFERENCE_MAX_S, REFERENCE_BEST_S = 6.0, 14.0, 10.0
OWN_SENTENCE_END = re.compile(r"(?<=[।!?.])\s+")


def _stage(report: Dict[str, object], name: str) -> None:
    report["stage"] = name
    say(f"--- {name} ---")


def _load(path: str, rate: int) -> np.ndarray:
    import librosa

    audio, _ = librosa.load(path, sr=rate, mono=True)
    return audio.astype(np.float32)


def _room_reduce(audio: np.ndarray, room: Optional[np.ndarray], rate: int) -> np.ndarray:
    """Removes the room's steady sound (fan, hum) measured in this sitting's quiet sample."""
    import noisereduce

    if room is None or room.size < rate:
        return noisereduce.reduce_noise(y=audio, sr=rate, stationary=True, prop_decrease=0.8)
    return noisereduce.reduce_noise(y=audio, sr=rate, y_noise=room, stationary=True, prop_decrease=0.9)


def _deep_filter(items: List[Dict[str, str]]) -> bool:
    """DeepFilterNet (sudden sounds) in its own environment. False when it could not run."""
    try:
        if not os.path.exists(f"{DF_ENV}/.vokal-ready"):
            say("Preparing DeepFilterNet (once, about 3 minutes)...")
            subprocess.run([sys.executable, "-m", "pip", "install", "-q", "uv"], check=True)
            subprocess.run(["uv", "venv", "-q", "--python", "3.10", DF_ENV], check=True)
            subprocess.run(["uv", "pip", "install", "-q", "--exclude-newer", DF_EXCLUDE_NEWER,
                            "--python", f"{DF_ENV}/bin/python", *DF_PACKAGES], check=True)
            open(f"{DF_ENV}/.vokal-ready", "w").close()
        with open(f"{WORK_DIR}/df_worker.py", "w") as handle:
            handle.write(DF_WORKER)
        job = f"{WORK_DIR}/df_job.json"
        with open(job, "w") as handle:
            json.dump({"items": items, "limit_db": 24}, handle)
        subprocess.run([f"{DF_ENV}/bin/python", f"{WORK_DIR}/df_worker.py", job], check=True)
        return all(os.path.exists(item["out"]) for item in items)
    except Exception as error:  # the room-sound cleaning still stands; the report says DeepFilterNet was skipped
        say(f"DeepFilterNet could not run ({error}); keeping the room-sound cleaning only.")
        return False


def own_sentences(text: str) -> List[str]:
    return [part.strip() for part in OWN_SENTENCE_END.split(text.strip()) if part.strip()]


def sentence_spans(audio: np.ndarray, rate: int, sentences: Sequence[str]) -> Optional[List[Tuple[int, int]]]:
    """
    Where each sentence is in the recording: the (n-1) longest pauses split it into n parts.
    None when the parts do not fit the sentence lengths (then this recording is not used as reference).
    """
    import librosa

    if not sentences:
        return None
    voiced = librosa.effects.split(audio, top_db=35, frame_length=1024, hop_length=256)
    if len(voiced) < len(sentences):
        return None
    gaps = sorted(range(len(voiced) - 1), key=lambda i: voiced[i + 1][0] - voiced[i][1], reverse=True)
    cuts = sorted(gaps[: len(sentences) - 1])
    spans, start = [], int(voiced[0][0])
    for i in cuts:
        spans.append((start, int(voiced[i][1])))
        start = int(voiced[i + 1][0])
    spans.append((start, int(voiced[-1][1])))
    per_char = [(b - a) / rate / max(len(s), 1) for (a, b), s in zip(spans, sentences)]
    middle = float(np.median(per_char))
    if any(not (0.5 * middle <= value <= 2.0 * middle) for value in per_char):
        return None
    return spans


def reference_candidates(audio: np.ndarray, rate: int, text: str) -> List[Tuple[np.ndarray, str]]:
    """Runs of whole sentences lasting 6-14 seconds, with their exact words."""
    sentences = own_sentences(text)
    seconds = audio.size / rate
    if len(sentences) <= 1:
        return [(audio, text.strip())] if REFERENCE_MIN_S <= seconds <= REFERENCE_MAX_S else []
    spans = sentence_spans(audio, rate, sentences)
    if spans is None:
        return []
    found = []
    for first in range(len(spans)):
        for last in range(first, len(spans)):
            length = (spans[last][1] - spans[first][0]) / rate
            if length > REFERENCE_MAX_S:
                break
            if length >= REFERENCE_MIN_S:
                pad = int(0.08 * rate)
                piece = audio[max(spans[first][0] - pad, 0): spans[last][1] + pad]
                found.append((piece, " ".join(sentences[first: last + 1])))
    return found


def clarity(audio: np.ndarray) -> float:
    """Speech-to-quiet distance in dB (higher is clearer)."""
    frames = np.array([np.sqrt(np.mean(audio[i: i + 480] ** 2) + 1e-12) for i in range(0, audio.size - 480, 480)])
    if frames.size < 10:
        return 0.0
    return float(20 * np.log10(np.percentile(frames, 95) / max(np.percentile(frames, 10), 1e-6)))


def pick_reference(clips: Sequence[Tuple[np.ndarray, str]], rate: int) -> Tuple[np.ndarray, str]:
    """The clearest 6-14 s run of whole sentences, preferring about 10 s."""
    best, best_score = None, -1e9
    for audio, text in clips:
        for piece, words in reference_candidates(audio, rate, text):
            score = clarity(piece) - 2.0 * abs(piece.size / rate - REFERENCE_BEST_S)
            if score > best_score:
                best, best_score = (piece, words), score
    if best is None:
        raise RuntimeError("No clear 6-14 second part of your recordings could be matched to its words.")
    return best


def create_voice(job: Dict[str, object], out: str) -> Dict[str, object]:
    """Cleans the user's recordings, picks a reference and makes a sample in their voice."""
    from huggingface_hub import HfApi, snapshot_download

    report: Dict[str, object] = {"ok": False}
    _stage(report, "check")
    require_gpu()
    token, repo = str(job["hf_token"]), str(job["dataset"])
    if not REPO_RE.fullmatch(repo):
        raise ValueError("The recordings folder name is not valid.")
    _stage(report, "download")
    data = snapshot_download(repo, repo_type="dataset", token=token, local_dir=f"{WORK_DIR}/my-voice")
    with open(f"{data}/manifest.json", encoding="utf-8") as handle:
        manifest = json.load(handle)
    sessions = manifest.get("sessions") or []
    if not sessions:
        raise ValueError("No recordings were found for this voice.")

    _stage(report, "clean")
    subprocess.run([sys.executable, "-m", "pip", "install", "-q", NOISEREDUCE], check=True)
    rate = 48_000
    rooms: Dict[str, np.ndarray] = {}
    stage1 = f"{WORK_DIR}/clean-room"
    final_dir = f"{WORK_DIR}/clean"
    os.makedirs(stage1, exist_ok=True)
    os.makedirs(final_dir, exist_ok=True)
    items = []
    for index, session in enumerate(sessions):
        room_file = session.get("room")
        if room_file and room_file not in rooms:
            rooms[room_file] = _load(f"{data}/{room_file}", rate)
        audio = _load(f"{data}/{session['file']}", rate)
        cleaned = _room_reduce(audio, rooms.get(room_file) if room_file else None, rate)
        path = f"{stage1}/{index:04d}.wav"
        write_wav(path, cleaned, rate)
        items.append({"in": path, "out": f"{final_dir}/{index:04d}.wav"})
    report["room_samples"] = len(rooms)
    report["deep_filter"] = _deep_filter(items)
    if not report["deep_filter"]:
        for item in items:
            shutil.copyfile(item["in"], item["out"])

    _stage(report, "reference")
    clips = []
    for index, session in enumerate(sessions):
        if session.get("text_matches", True):
            clips.append((_load(items[index]["out"], SAMPLE_RATE), str(session.get("text", ""))))
    ref_audio, ref_text = pick_reference(clips, SAMPLE_RATE)
    ref_audio = ref_audio / max(float(np.max(np.abs(ref_audio))), 1e-6) * 0.9
    voice_dir = f"{WORK_DIR}/voice"
    os.makedirs(voice_dir, exist_ok=True)
    write_wav(f"{voice_dir}/reference.wav", ref_audio)
    with open(f"{voice_dir}/reference.json", "w", encoding="utf-8") as handle:
        json.dump({"text": ref_text, "seconds": round(ref_audio.size / SAMPLE_RATE, 1)}, handle, ensure_ascii=False)
    write_wav(f"{out}/reference.wav", ref_audio)
    report["reference_seconds"] = round(ref_audio.size / SAMPLE_RATE, 1)

    # The same ten seconds before and after cleaning, unchanged in loudness, so the difference is honest.
    before = _load(f"{data}/{sessions[0]['file']}", SAMPLE_RATE)[: SAMPLE_RATE * 10]
    after = _load(items[0]["out"], SAMPLE_RATE)[: SAMPLE_RATE * 10]
    write_wav(f"{out}/before.wav", before)
    write_wav(f"{out}/after.wav", after)

    _stage(report, "sample")
    engine = BanglaEngine("female", str(job.get("bangla_repo") or BANGLA_REPO))
    engine.load()
    engine.own = (f"{voice_dir}/reference.wav", ref_text)
    sample = engine.speak([Utterance(prompt=str(job["sample_text"]), target=str(job["sample_text"]), mood="calm")])[0]
    write_wav(f"{out}/sample.wav", trim_silence(np.asarray(sample, dtype=np.float32), rate=engine.rate), engine.rate)

    _stage(report, "upload")
    cleaned_dir = f"{WORK_DIR}/cleaned-24k"
    os.makedirs(cleaned_dir, exist_ok=True)
    lines = []
    for index, session in enumerate(sessions):
        name = f"{index:04d}.wav"
        write_wav(f"{cleaned_dir}/{name}", _load(items[index]["out"], SAMPLE_RATE))
        lines.append(json.dumps({"audio": f"cleaned/{name}", "text": session.get("text", "")}, ensure_ascii=False))
    with open(f"{cleaned_dir}/metadata.jsonl", "w", encoding="utf-8") as handle:
        handle.write("\n".join(lines) + "\n")
    api = HfApi(token=token)
    api.upload_folder(repo_id=repo, repo_type="dataset", folder_path=cleaned_dir, path_in_repo="cleaned",
                      commit_message="Cleaned recordings (Vokal TTS)")
    api.upload_folder(repo_id=repo, repo_type="dataset", folder_path=voice_dir, path_in_repo="voice",
                      commit_message="Quick-clone reference (Vokal TTS)")
    report.update({"ok": True, "sessions": len(sessions), "reference_text": ref_text})
    _stage(report, "done")
    return report


def own_bangla_reference(repo: str, token: str) -> Tuple[str, str]:
    """The saved quick-clone reference of the user's own voice: (WAV path, exact words)."""
    from huggingface_hub import hf_hub_download

    audio = hf_hub_download(repo, "voice/reference.wav", repo_type="dataset", token=token)
    with open(hf_hub_download(repo, "voice/reference.json", repo_type="dataset", token=token), encoding="utf-8") as f:
        return audio, str(json.load(f)["text"])



# ============================================================================================
# 10. The user's offline voice: a small Piper (VITS) model trained on the cleaned recordings,
#     exported for sherpa-onnx so it runs on the phone without internet (Kaggle only)
# ============================================================================================

TRAIN_JOB_KIND = "train_offline"
PIPER_ENV = f"{WORK_DIR}/piper-env"
PIPER_DIR = f"{WORK_DIR}/piper"
PIPER_TAG = "v1.2.0"
# piper_train needs torch < 2 and pytorch-lightning 1.7; frozen at a date like the other environments.
PIPER_EXCLUDE_NEWER = "2024-01-01T00:00:00Z"
PIPER_PACKAGES = (
    "torch==1.13.1", "pytorch-lightning==1.7.7", "torchmetrics==0.11.4", "piper-phonemize==1.1.0",
    "librosa==0.10.1", "numpy==1.24.4", "cython==0.29.36", "onnx==1.14.1", "onnxruntime==1.16.3",
    "soundfile", "setuptools<70",
)
PIPER_RATE = 22_050
PIPER_BASE_REPO = "rhasspy/piper-checkpoints"
PIPER_BASE_PREFIX = "en/en_US/lessac/medium/"
PACK_DIR_NAME = "vits-piper-bn_BD-vokal-medium"
SEGMENT_MIN_S, SEGMENT_MAX_S = 0.8, 15.0
MIN_SEGMENTS = 20
SHERPA_META = """
import json, sys
import onnx
model_path, config_path, tokens_path = sys.argv[1:4]
config = json.load(open(config_path, encoding="utf-8"))
model = onnx.load(model_path)
meta = {"model_type": "vits", "comment": "piper", "language": "Bengali", "voice": config["espeak"]["voice"],
        "has_espeak": 1, "n_speakers": config["num_speakers"], "sample_rate": config["audio"]["sample_rate"]}
for key, value in meta.items():
    item = model.metadata_props.add()
    item.key, item.value = key, str(value)
onnx.save(model, model_path)
with open(tokens_path, "w", encoding="utf-8") as handle:
    for symbol, ids in config["phoneme_id_map"].items():
        handle.write(f"{symbol} {ids[0]}\\n")
import piper_phonemize, os
print(os.path.join(os.path.dirname(piper_phonemize.__file__), "espeak-ng-data"))
"""


def aligned_segments(audio: np.ndarray, rate: int, sentences: Sequence[str], tolerance: float = 0.08,
                     depth: int = 0) -> List[Tuple[np.ndarray, str]]:
    """
    Cuts a recording into pieces of whole sentences with their words. Each sentence end is looked for
    near the point where its share of the text ends (a pause within [tolerance] of the speech length);
    where no pause is found, neighbouring sentences stay together in one piece instead of the whole
    recording being dropped. Pieces over 15 s are cut again once with a wider search.
    """
    import librosa

    if not sentences or audio.size == 0:
        return []
    voiced = librosa.effects.split(audio, top_db=35, frame_length=1024, hop_length=256)
    if len(voiced) == 0:
        return []
    begin, finish = int(voiced[0][0]), int(voiced[-1][1])
    total = max(finish - begin, 1)
    pauses = [(int(voiced[i][1]), int(voiced[i + 1][0])) for i in range(len(voiced) - 1)
              if voiced[i + 1][0] - voiced[i][1] >= 0.15 * rate]
    lengths = [max(len(s), 1) for s in sentences]
    window = max(tolerance * total, 0.6 * rate)
    cuts: List[Tuple[int, Tuple[int, int]]] = []  # (index of the last sentence before the cut, pause)
    used = -1
    for j in range(len(sentences) - 1):
        target = begin + total * sum(lengths[: j + 1]) / sum(lengths)
        best = None
        for k in range(used + 1, len(pauses)):
            middle = (pauses[k][0] + pauses[k][1]) / 2
            distance = abs(middle - target)
            if distance <= window and (best is None or distance < best[0]):
                best = (distance, k)
        if best is not None:
            used = best[1]
            cuts.append((j, pauses[used]))
    pad = int(0.05 * rate)
    pieces: List[Tuple[np.ndarray, str, int]] = []
    first, start_at = 0, begin
    for j, (gap_start, gap_end) in cuts + [(len(sentences) - 1, (finish, finish))]:
        words = " ".join(sentences[first: j + 1])
        piece = audio[max(start_at - pad, 0): gap_start + pad]
        pieces.append((piece, words, j - first + 1))
        first, start_at = j + 1, gap_end
    rates = [p.size / rate / max(len(w), 1) for p, w, _ in pieces]
    middle = float(np.median(rates))
    found = []
    for (piece, words, count), value in zip(pieces, rates):
        if not (0.4 * middle <= value <= 2.5 * middle):
            continue  # this piece does not fit its words; the others are kept
        seconds = piece.size / rate
        if seconds > SEGMENT_MAX_S and count > 1 and depth == 0:
            found += aligned_segments(piece, rate, own_sentences(words), tolerance=0.15, depth=1)
        elif SEGMENT_MIN_S <= seconds <= SEGMENT_MAX_S:
            found.append((piece, words))
    return found


def sentence_segments(audio: np.ndarray, rate: int, text: str) -> List[Tuple[np.ndarray, str]]:
    """One recording cut into pieces of whole sentences (0.8-15 s each) with their exact words."""
    sentences = own_sentences(text)
    if len(sentences) <= 1:
        seconds = audio.size / rate
        return [(audio, text.strip())] if sentences and SEGMENT_MIN_S <= seconds <= SEGMENT_MAX_S else []
    return aligned_segments(audio, rate, sentences)


def _piper_ready() -> str:
    """Prepares Piper's training code in its own environment; returns its Python."""
    python = f"{PIPER_ENV}/bin/python"
    if os.path.exists(f"{PIPER_ENV}/.vokal-ready"):
        return python
    say("Preparing the training tools (once, about 5 minutes)...")
    subprocess.run([sys.executable, "-m", "pip", "install", "-q", "uv"], check=True)
    subprocess.run(["uv", "venv", "-q", "--python", "3.10", PIPER_ENV], check=True)
    subprocess.run(["uv", "pip", "install", "-q", "--exclude-newer", PIPER_EXCLUDE_NEWER, "--python", python,
                    *PIPER_PACKAGES], check=True)
    if not os.path.isdir(PIPER_DIR):
        subprocess.run(["git", "clone", "-q", "--depth", "1", "--branch", PIPER_TAG,
                        "https://github.com/rhasspy/piper", PIPER_DIR], check=True)
    align = f"{PIPER_DIR}/src/python/piper_train/vits/monotonic_align"
    os.makedirs(f"{align}/monotonic_align", exist_ok=True)
    subprocess.run([f"{PIPER_ENV}/bin/cythonize", "-i", "core.pyx"], cwd=align, check=True)
    for name in os.listdir(align):
        if name.startswith("core") and name.endswith(".so"):
            shutil.move(f"{align}/{name}", f"{align}/monotonic_align/{name}")
    subprocess.run([python, "-c", "import piper_train, piper_phonemize, pytorch_lightning"], check=True,
                   env=_piper_env())
    open(f"{PIPER_ENV}/.vokal-ready", "w").close()
    return python


def _piper_env() -> Dict[str, str]:
    env = dict(os.environ)
    env["PYTHONPATH"] = f"{PIPER_DIR}/src/python"
    return env


def _newest_checkpoint(folder: str) -> Optional[str]:
    found = []
    for root, _, files in os.walk(folder):
        found += [os.path.join(root, f) for f in files if f.endswith(".ckpt")]
    return max(found, key=os.path.getmtime) if found else None


def train_offline(job: Dict[str, object], out: str) -> Dict[str, object]:
    """Trains the offline voice and writes a sherpa-onnx voice package for the phone."""
    from huggingface_hub import HfApi, hf_hub_download, snapshot_download

    report: Dict[str, object] = {"ok": False}
    _stage(report, "check")
    require_gpu()
    token, repo = str(job["hf_token"]), str(job["dataset"])
    if not REPO_RE.fullmatch(repo):
        raise ValueError("The recordings folder name is not valid.")
    minutes = max(10, min(int(job.get("train_minutes") or 90), 330))

    _stage(report, "download")
    data = snapshot_download(repo, repo_type="dataset", token=token, local_dir=f"{WORK_DIR}/my-voice",
                             allow_patterns=["cleaned/*"])
    meta_path = f"{data}/cleaned/metadata.jsonl"
    if not os.path.exists(meta_path):
        raise ValueError("No cleaned recordings yet: run 'Create my voice' first.")

    _stage(report, "segments")
    dataset = f"{WORK_DIR}/piper-data"
    shutil.rmtree(dataset, ignore_errors=True)
    os.makedirs(f"{dataset}/wav")
    rows = []
    with open(meta_path, encoding="utf-8") as handle:
        entries = [json.loads(line) for line in handle if line.strip()]
    for index, entry in enumerate(entries):
        audio = _load(f"{data}/{entry['audio']}", PIPER_RATE)
        for part, (piece, words) in enumerate(sentence_segments(audio, PIPER_RATE, str(entry.get("text", "")))):
            name = f"s{index:04d}_{part:02d}"
            write_wav(f"{dataset}/wav/{name}.wav", piece, PIPER_RATE)
            rows.append(f"{name}|{words.replace('|', ' ')}")
    report["segments"] = len(rows)
    if len(rows) < MIN_SEGMENTS:
        raise RuntimeError(f"Only {len(rows)} usable pieces were found in your recordings; at least {MIN_SEGMENTS} "
                           "are needed. Record a bigger package (for example Beta) and train again.")
    with open(f"{dataset}/metadata.csv", "w", encoding="utf-8") as handle:
        handle.write("\n".join(rows) + "\n")

    _stage(report, "prepare")
    python = _piper_ready()
    env = _piper_env()
    train_dir = f"{WORK_DIR}/piper-train"
    shutil.rmtree(train_dir, ignore_errors=True)
    subprocess.run([python, "-m", "piper_train.preprocess", "--language", "bn", "--input-dir", dataset,
                    "--output-dir", train_dir, "--dataset-format", "ljspeech", "--single-speaker",
                    "--sample-rate", str(PIPER_RATE)], check=True, env=env)
    names = [f for f in HfApi().list_repo_files(PIPER_BASE_REPO)
             if f.startswith(PIPER_BASE_PREFIX) and f.endswith(".ckpt")]
    if not names:
        raise RuntimeError("The starting voice for training was not found.")
    base = hf_hub_download(PIPER_BASE_REPO, sorted(names)[-1])
    epoch_match = re.search(r"epoch=(\d+)", os.path.basename(base))
    base_epoch = int(epoch_match.group(1)) if epoch_match else 0

    _stage(report, "train")
    say(f"Training your offline voice for about {minutes} minutes...")
    command = [python, "-m", "piper_train", "--dataset-dir", train_dir, "--accelerator", "gpu", "--devices", "1",
               "--batch-size", "16", "--validation-split", "0.0", "--num-test-examples", "0",
               "--max_epochs", str(base_epoch + 100_000), "--resume_from_checkpoint", base,
               "--checkpoint-epochs", "10", "--precision", "32", "--quality", "medium"]
    process = subprocess.Popen(command, env=env)
    try:
        process.wait(timeout=minutes * 60)
    except subprocess.TimeoutExpired:
        process.terminate()
        process.wait(timeout=300)
    checkpoint = _newest_checkpoint(f"{train_dir}/lightning_logs")
    if checkpoint is None:
        raise RuntimeError("Training stopped before it saved anything.")
    report["minutes_trained"] = minutes
    report["checkpoint"] = os.path.basename(checkpoint)

    _stage(report, "export")
    pack = f"{WORK_DIR}/{PACK_DIR_NAME}"
    shutil.rmtree(pack, ignore_errors=True)
    os.makedirs(pack)
    model = f"{pack}/bn_BD-vokal-medium.onnx"
    subprocess.run([python, "-m", "piper_train.export_onnx", checkpoint, model], check=True, env=env)
    shutil.copyfile(f"{train_dir}/config.json", f"{model}.json")
    with open(f"{WORK_DIR}/sherpa_meta.py", "w") as handle:
        handle.write(SHERPA_META)
    espeak = subprocess.run([python, f"{WORK_DIR}/sherpa_meta.py", model, f"{model}.json", f"{pack}/tokens.txt"],
                            check=True, env=env, capture_output=True, text=True).stdout.strip().splitlines()[-1]
    shutil.copytree(espeak, f"{pack}/espeak-ng-data")
    archive = f"{out}/{PACK_DIR_NAME}.tar.bz2"
    subprocess.run(["tar", "-cjf", archive, "-C", WORK_DIR, PACK_DIR_NAME], check=True)
    report["archive_mb"] = round(os.path.getsize(archive) / 1e6, 1)

    _stage(report, "upload")
    try:  # a backup of the model in the private dataset, so it can be put on a phone again
        HfApi(token=token).upload_file(path_or_fileobj=archive, path_in_repo=f"offline/{job.get('job_id')}.tar.bz2",
                                       repo_id=repo, repo_type="dataset", commit_message="Offline voice (Vokal TTS)")
    except Exception as error:  # the phone still gets the voice from the Kaggle output
        say(f"Backup to Hugging Face skipped ({error}).")
    report["ok"] = True
    _stage(report, "done")
    return report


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
