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
        out_dir: str = "/content/vokal-output", bangla_repo: Optional[str] = None) -> Tuple[str, Dict[str, object]]:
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
        path, report = run(text, voice.label, None, job_quality(JOB_BYTES), out_dir=WORK_DIR + "/out",
                           bangla_repo=job_bangla_repo(JOB_BYTES))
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
