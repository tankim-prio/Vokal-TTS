"""One-time setup of the Studio Bangla voice (the owner runs it once; app users never see it).

Why: the best free Bangla model, IndicF5 (AI4Bharat, MIT), sits behind a Hugging Face sign-in. The
licence allows copies, so this notebook puts one public copy under the owner's Hugging Face account.
The automatic Kaggle job (and the Colab notebook) then download that copy without any account.

IndicF5 speaks by copying the tone of a short sample. So this notebook also makes one emotional sample
per voice and emotion with Indic Parler-TTS (AI4Bharat, Apache-2.0), where Bengali emotions are
officially supported. Each sample is made three times and the clearest is kept: a Whisper listening
check makes sure the sample says exactly its text, which IndicF5 needs.

Steps: download -> point the copy at its new home -> make the emotion samples -> try IndicF5 from the
copy -> upload. ``build_bangla_setup.py`` copies this file into ``Vokal_Bangla_Voice_Setup.ipynb``.
"""

from __future__ import annotations

import collections
import dataclasses
import json
import os
import re
import shutil
import subprocess
import sys
from typing import Dict, List, Optional, Sequence, Tuple

import numpy as np

SOURCE_MODEL = "ai4bharat/IndicF5"
SOURCE_SAMPLER = "ai4bharat/indic-parler-tts"
COPY_NAME = "vokal-bangla"
RATE = 24_000
SETUP_VERSION = "1.0.0"

# The two built-in Bangla voices: Indic Parler-TTS speakers its model card recommends for Bengali.
SPEAKERS = {"female": "Aditi", "male": "Arjun"}

# One sample per emotion. Two sentences each (about 5-9 s), in the same mood, everyday Bangladeshi Bangla.
SAMPLE_TEXTS: Dict[str, str] = {
    "calm": "আমি প্রতিদিন সকালে একটু হাঁটতে বের হই। তারপর বাসায় ফিরে চা খেতে খেতে পত্রিকা পড়ি।",
    "happy": "আজকের দিনটা সত্যিই অসাধারণ! আমি এত খুশি যে কাউকে বলে বোঝাতে পারব না।",
    "sad": "আমার মনটা আজ খুব খারাপ। কিছুই আর ভালো লাগছে না, শুধু ওর কথা মনে পড়ছে।",
    "angry": "এটা একদম ঠিক হয়নি! আমি ভীষণ রেগে আছি, এখন আমার সাথে কথা বলবে না!",
    "fear": "আমার খুব ভয় করছে। অন্ধকারে কিছু একটা নড়ছে, তুমি কি শুনতে পাচ্ছ?",
    "surprised": "সত্যি বলছ? এটা তো আমি স্বপ্নেও ভাবতে পারিনি! কীভাবে সম্ভব হলো?",
    "disgust": "ছি, কী বাজে গন্ধ! এই নষ্ট জিনিসটা এখনই এখান থেকে সরাও।",
    "whisper": "চুপ, আস্তে কথা বলো। কেউ যেন শুনতে না পায়, আমি তোমাকে একটা গোপন কথা বলব।",
    "story": "অনেক দিন আগে এক ছোট্ট গ্রামে এক বুড়ি থাকত। তার ছিল একটা লাল বিড়াল আর একটা সুন্দর বাগান।",
}

CLEAR = "The recording is very clear audio with no background noise."
DESCRIPTIONS: Dict[str, str] = {
    "calm": "{s} speaks in a calm, warm and natural conversational tone at a moderate pace with a moderate pitch.",
    "happy": "{s} speaks in a happy, cheerful, expressive and animated tone at a slightly fast pace.",
    "sad": "{s} speaks in a sad, low and emotional tone at a slow pace with a low pitch.",
    "angry": "{s} speaks in an angry, loud and intense tone at a fast pace.",
    "fear": "{s} speaks in a fearful, anxious and trembling tone at a slightly fast pace.",
    "surprised": "{s} speaks in a surprised, astonished and expressive tone with a high pitch.",
    "disgust": "{s} speaks in a disgusted, annoyed tone at a moderate pace.",
    "whisper": "{s} whispers very softly and quietly, very close to the microphone, at a slow pace.",
    "story": "{s} narrates a story in an engaging, warm and expressive tone at a moderate pace.",
}

TRIES = 3  # samples made per voice and emotion; the clearest is kept


def description(gender: str, emotion: str) -> str:
    return DESCRIPTIONS[emotion].format(s=SPEAKERS[gender]) + " " + CLEAR


def sample_name(gender: str, emotion: str) -> str:
    return f"{gender}-{emotion}"


# ============================================================================================
# Choosing the clearest sample (plain Python, unit-tested)
# ============================================================================================

def plain(text: str) -> str:
    text = re.sub(r"[^\w\s]", " ", text)
    return re.sub(r"\s+", "", text).lower()


def edit_distance(a: str, b: str) -> int:
    previous = list(range(len(b) + 1))
    for i, ca in enumerate(a, 1):
        current = [i]
        for j, cb in enumerate(b, 1):
            current.append(min(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + (ca != cb)))
        previous = current
    return previous[-1]


def sample_score(heard: str, text: str, seconds: float) -> float:
    """Lower is better: letters heard wrongly, plus a penalty outside 3.5-12 seconds."""
    target = plain(text)
    error = min(1.0, edit_distance(plain(heard), target) / max(len(target), 1))
    if seconds < 3.5:
        error += (3.5 - seconds) * 0.3
    elif seconds > 12:
        error += (seconds - 12) * 0.2
    return error


def choose(candidates: Sequence[Tuple[str, float]]) -> int:
    """Index of the best (score, ...) candidate; ties keep the first."""
    return min(range(len(candidates)), key=lambda i: candidates[i][1])


def patch_repo_id(folder: str, old: str, new: str) -> List[str]:
    """Points the copy's own code and settings at its new home. Returns the files changed."""
    changed = []
    for root, _, files in os.walk(folder):
        if "/.cache" in root or "/.git" in root:
            continue
        for name in files:
            if not name.endswith((".py", ".json", ".yaml", ".yml", ".txt")) or name == "vocab.txt":
                continue
            path = os.path.join(root, name)
            try:
                with open(path, encoding="utf-8") as handle:
                    content = handle.read()
            except (UnicodeDecodeError, OSError):
                continue
            if old in content:
                with open(path, "w", encoding="utf-8") as handle:
                    handle.write(content.replace(old, new))
                changed.append(os.path.relpath(path, folder))
    return sorted(changed)


# IndicF5's own model code fetches its files by repo name (hf_hub_download(config.name_or_path, ...)).
# Loaded from a folder (the setup's copy, Studio's download), that name is a folder path and Hugging
# Face refuses it. The copy's code is taught to read files from its own folder when it has them.
LOCAL_MARK = "# vokal: read files from the model's own folder when loaded from a folder"
LOCAL_HELPER = LOCAL_MARK + """
def _vokal_fetch(repo_id, *args, **kwargs):
    import os as _os
    from huggingface_hub import hf_hub_download as _download
    name = args[0] if args else kwargs.get("filename")
    if isinstance(repo_id, str) and _os.path.isdir(repo_id) and name:
        local = _os.path.join(repo_id, kwargs.get("subfolder") or "", name)
        if _os.path.exists(local):
            return local
    return _download(repo_id, *args, **kwargs)


def _vokal_snapshot(repo_id, *args, **kwargs):
    import os as _os
    from huggingface_hub import snapshot_download as _snapshot
    if isinstance(repo_id, str) and _os.path.isdir(repo_id):
        return repo_id
    return _snapshot(repo_id, *args, **kwargs)
"""
_FETCH = re.compile(r"(?<![\w.])hf_hub_download\(")
_SNAPSHOT = re.compile(r"(?<![\w.])snapshot_download\(")


def make_local_loadable(folder: str) -> List[str]:
    """Patches the model's Python files so they load from their own folder. Returns the files changed."""
    changed = []
    for root, _, files in os.walk(folder):
        if "/.cache" in root or "/.git" in root:
            continue
        for name in files:
            if not name.endswith(".py"):
                continue
            path = os.path.join(root, name)
            with open(path, encoding="utf-8") as handle:
                content = handle.read()
            if LOCAL_MARK in content or not (_FETCH.search(content) or _SNAPSHOT.search(content)):
                continue
            body = _SNAPSHOT.sub("_vokal_snapshot(", _FETCH.sub("_vokal_fetch(", content))
            lines = body.split("\n")
            at = 0  # after a docstring-free "from __future__" block, so the file stays valid Python
            while at < len(lines) and lines[at].startswith("from __future__"):
                at += 1
            lines.insert(at, LOCAL_HELPER)
            with open(path, "w", encoding="utf-8") as handle:
                handle.write("\n".join(lines))
            changed.append(os.path.relpath(path, folder))
    return sorted(changed)


def model_card(repo: str) -> str:
    return f"""---
license: mit
language:
- bn
pipeline_tag: text-to-speech
tags:
- text-to-speech
- bangla
---

# Vokal Bangla voice (copy of IndicF5)

An unchanged copy of [ai4bharat/IndicF5](https://huggingface.co/{SOURCE_MODEL}) (MIT licence, by AI4Bharat),
made so the free **Vokal TTS** app can download it without a Hugging Face sign-in. All credit for the model
goes to AI4Bharat. Only the repository name inside its code was changed to `{repo}`.

The folder `vokal/` holds short emotional voice samples (calm, happy, sad, angry, scared, surprised,
disgusted, whisper, storytelling) for two voices. They were made with
[ai4bharat/indic-parler-tts](https://huggingface.co/{SOURCE_SAMPLER}) (Apache-2.0); no real person's voice
is used. IndicF5 copies the tone of these samples.

**Terms of use from AI4Bharat:** only clone voices for which you have explicit permission. Unauthorized
voice cloning is not allowed.

Original model card: see `ORIGINAL_README.md`.
"""


# ============================================================================================
# Workers (each in its own environment, so library versions never clash)
# ============================================================================================

SAMPLER_WORKER = r'''
import json, sys
import soundfile as sf
import torch
from parler_tts import ParlerTTSForConditionalGeneration
from transformers import AutoTokenizer
job = json.load(open(sys.argv[1]))
repo = job["repo"]
model = ParlerTTSForConditionalGeneration.from_pretrained(repo).to("cuda").eval()
prompt_tokenizer = AutoTokenizer.from_pretrained(repo)
description_tokenizer = AutoTokenizer.from_pretrained(model.config.text_encoder._name_or_path)
for item in job["items"]:
    torch.manual_seed(item["seed"])
    d = description_tokenizer(item["description"], return_tensors="pt").to("cuda")
    p = prompt_tokenizer(item["text"], return_tensors="pt").to("cuda")
    with torch.inference_mode():
        out = model.generate(input_ids=d.input_ids, attention_mask=d.attention_mask,
                             prompt_input_ids=p.input_ids, prompt_attention_mask=p.attention_mask)
    sf.write(item["path"], out.float().cpu().numpy().squeeze(), model.config.sampling_rate)
    print("  made", item["name"], flush=True)
'''

VOICE_WORKER = r'''
import json, sys
import numpy as np
import soundfile as sf
import torch
from transformers import AutoModel
job = json.load(open(sys.argv[1]))
model = AutoModel.from_pretrained(job["model"], trust_remote_code=True)
if torch.cuda.is_available():
    try:
        model = model.to("cuda")
    except Exception as error:
        print("  (the voice model stays on the CPU:", error, ")", flush=True)
for item in job["items"]:
    audio = np.asarray(model(item["text"], ref_audio_path=item["ref_audio"], ref_text=item["ref_text"]))
    if audio.dtype == np.int16:
        audio = audio.astype(np.float32) / 32768.0
    sf.write(item["path"], audio.astype(np.float32).squeeze(), 24000)
    print("  made", item["path"].rsplit("/", 1)[-1], flush=True)
'''

# Each helper program gets a clean environment frozen in time. IndicF5 and Indic Parler-TTS were
# published in early 2025 and work with the libraries of that time; mixing in today's newest versions
# broke one library after another (Python 3.13, then sentencepiece vs protobuf, then pyarrow vs numpy).
# uv's --exclude-newer resolves every package as it was on this date, so the whole set stays consistent
# whatever Kaggle or Colab update later. Git sources are pinned to commits for the same reason.
EXCLUDE_NEWER = "2025-06-01T00:00:00Z"

# The workers' own Python (uv downloads it): IndicF5's own instructions use Python 3.10, and Kaggle's
# Python 3.13 has no builds of these libraries.
WORKER_PYTHON = "3.10"

TORCH = ("torch==2.5.1", "torchaudio==2.5.1")
# IndicF5 needs numpy<=1.26.4 and, by its authors' own later note, transformers<4.50.
VOICE_PACKAGES = (*TORCH, "numpy==1.26.4", "transformers==4.49.0", "soundfile",
                  "f5_tts @ git+https://github.com/ai4bharat/IndicF5.git@13f7c4d627cc10111aea8fe9c0039462cacacdc7")
# Parler-TTS pins transformers 4.46.1; its descript-audiotools part keeps protobuf below 5, which
# sentencepiece 0.2.0 works with.
SAMPLER_PACKAGES = (*TORCH, "numpy<2", "transformers==4.46.1", "sentencepiece==0.2.0", "protobuf>=4,<5",
                    "soundfile",
                    "parler_tts @ git+https://github.com/huggingface/parler-tts.git@d108732cd57788ec86bc857d99a6cabd66663d68")

# Right after installing, each environment proves its libraries load together (seconds), so a clash
# shows at the start instead of after the long steps.
SAMPLER_CHECK = (
    "import torch, soundfile, transformers, parler_tts\n"
    "from sentencepiece import sentencepiece_model_pb2\n"
    "from transformers.convert_slow_tokenizer import import_protobuf\n"
    "import_protobuf()\n"
    "print('  sampler libraries OK, transformers', transformers.__version__, flush=True)\n"
)
VOICE_CHECK = (
    "import numpy, torch, torchaudio, soundfile, transformers\n"
    "import f5_tts.infer.utils_infer\n"
    "print('  voice libraries OK, numpy', numpy.__version__, flush=True)\n"
)
CHECKS = {"sampler": SAMPLER_CHECK, "voice": VOICE_CHECK}

# The last lines a failed step printed: they name the real reason, and the app shows them.
TAIL_LINES = 25


def say(message: str) -> None:
    print(message, flush=True)


def run_logged(command: Sequence[str], env: Optional[Dict[str, str]] = None) -> Tuple[int, List[str]]:
    """Runs a command, shows its output as it comes, and keeps its last lines for the error report."""
    tail: "collections.deque[str]" = collections.deque(maxlen=TAIL_LINES)
    process = subprocess.Popen(list(command), stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True,
                               env=env, bufsize=1, errors="replace")
    assert process.stdout is not None
    for line in process.stdout:
        print(line, end="", flush=True)
        line = line.rstrip()
        if line:
            tail.append(line[-300:])
    return process.wait(), list(tail)


def failure(what: str, tail: Sequence[str]) -> str:
    """The message the app shows: what stopped, then the lines that say why."""
    return what + ("\n" + "\n".join(tail) if tail else "")


def ensure_env(work: str, name: str, packages: Sequence[str]) -> str:
    env = f"{work}/env-{name}"
    python = f"{env}/bin/python"
    if os.path.exists(f"{env}/.ready"):
        return python
    say(f"Installing {name} (once, a few minutes)...")
    subprocess.run([sys.executable, "-m", "pip", "install", "-q", "uv"], check=True)
    # No --system-site-packages: the worker sees only its own, matching versions.
    code, tail = run_logged(["uv", "venv", "-q", "--python", WORKER_PYTHON, env])
    if code != 0:
        raise SystemExit(failure(f"Could not prepare Python {WORKER_PYTHON} for {name}.", tail))
    code, tail = run_logged(["uv", "pip", "install", "-q", "--exclude-newer", EXCLUDE_NEWER, "--python", python,
                             *packages])
    if code != 0:
        raise SystemExit(failure(f"Could not install {name}.", tail))
    check = CHECKS.get(name)
    if check:
        code, tail = run_logged([python, "-c", check])
        if code != 0:
            raise SystemExit(failure(f"The {name} libraries do not work together.", tail))
    open(f"{env}/.ready", "w").close()
    return python


def prepare_workers(setup: Setup) -> None:
    """Installs and checks both helper environments first, before the long steps."""
    ensure_env(setup.work, "sampler", SAMPLER_PACKAGES)
    ensure_env(setup.work, "voice", VOICE_PACKAGES)


def run_worker(work: str, name: str, source: str, packages: Sequence[str], job: Dict[str, object],
               token: str) -> None:
    python = ensure_env(work, name, packages)
    script, job_path = f"{work}/{name}_worker.py", f"{work}/{name}_job.json"
    with open(script, "w") as handle:
        handle.write(source)
    with open(job_path, "w") as handle:
        json.dump(job, handle, ensure_ascii=False)
    env = dict(os.environ, HF_TOKEN=token)
    code, tail = run_logged([python, script, job_path], env=env)
    if code != 0:
        raise SystemExit(failure(f"{name} stopped with an error.", tail))


# ============================================================================================
# The setup
# ============================================================================================

@dataclasses.dataclass
class Setup:
    token: str
    work: str = "/content/vokal-setup"
    username: str = ""

    @property
    def repo(self) -> str:
        return f"{self.username}/{COPY_NAME}"

    @property
    def model_dir(self) -> str:
        return f"{self.work}/model"

    @property
    def samples_dir(self) -> str:
        return f"{self.model_dir}/vokal"


def check_token(setup: Setup) -> None:
    from huggingface_hub import HfApi

    try:
        info = HfApi(token=setup.token).whoami()
    except Exception:
        raise SystemExit("This token does not work. Create a new token with the 'Write' role and try again.")
    setup.username = info["name"]
    say(f"Hugging Face account: {setup.username}")
    for repo in (SOURCE_MODEL, SOURCE_SAMPLER):
        try:
            HfApi(token=setup.token).model_info(repo, files_metadata=False)
            HfApi(token=setup.token).list_repo_files(repo)
        except Exception:
            raise SystemExit(
                f"No access to {repo} yet. Open https://huggingface.co/{repo}, tap 'Agree and access "
                "repository', then run this notebook again."
            )


def download(setup: Setup) -> None:
    from huggingface_hub import snapshot_download

    say("Downloading IndicF5 (about 1.4 GB)...")
    shutil.rmtree(setup.model_dir, ignore_errors=True)
    snapshot_download(SOURCE_MODEL, local_dir=setup.model_dir, token=setup.token)
    changed = patch_repo_id(setup.model_dir, SOURCE_MODEL, setup.repo)
    say("Pointed at the copy: " + (", ".join(changed) if changed else "nothing needed"))
    local = make_local_loadable(setup.model_dir)
    say("Loads from its own folder: " + (", ".join(local) if local else "nothing needed"))
    readme = f"{setup.model_dir}/README.md"
    if os.path.exists(readme):
        os.replace(readme, f"{setup.model_dir}/ORIGINAL_README.md")
    with open(readme, "w", encoding="utf-8") as handle:
        handle.write(model_card(setup.repo))


def make_samples(setup: Setup, heard_fn) -> Dict[str, Dict[str, str]]:
    """Makes TRIES samples per voice and emotion and keeps the clearest one."""
    raw = f"{setup.work}/samples-raw"
    shutil.rmtree(raw, ignore_errors=True)
    os.makedirs(raw)
    os.makedirs(setup.samples_dir, exist_ok=True)
    items = []
    for gender in SPEAKERS:
        for emotion, text in SAMPLE_TEXTS.items():
            for attempt in range(TRIES):
                name = sample_name(gender, emotion)
                items.append({"name": f"{name} ({attempt + 1})", "text": text, "seed": 11 + attempt * 101,
                              "description": description(gender, emotion), "path": f"{raw}/{name}-{attempt}.wav"})
    say(f"Making {len(items)} emotional samples with Indic Parler-TTS...")
    run_worker(setup.work, "sampler", SAMPLER_WORKER, SAMPLER_PACKAGES, {"repo": SOURCE_SAMPLER, "items": items},
               setup.token)

    import librosa
    import soundfile as sf

    index: Dict[str, Dict[str, str]] = {}
    for gender in SPEAKERS:
        for emotion, text in SAMPLE_TEXTS.items():
            name = sample_name(gender, emotion)
            scored = []
            for attempt in range(TRIES):
                audio, _ = librosa.load(f"{raw}/{name}-{attempt}.wav", sr=RATE, mono=True)
                audio, _ = librosa.effects.trim(audio, top_db=35)
                scored.append((audio, sample_score(heard_fn(audio), text, audio.size / RATE)))
            best = choose([(str(i), s) for i, (_, s) in enumerate(scored)])
            audio = scored[best][0]
            audio = audio / max(float(np.max(np.abs(audio))), 1e-6) * 0.9
            sf.write(f"{setup.samples_dir}/{name}.wav", audio.astype(np.float32), RATE)
            index.setdefault(gender, {})[emotion] = text
            say(f"  {name}: kept try {best + 1} (score {scored[best][1]:.2f})")
    with open(f"{setup.samples_dir}/samples.json", "w", encoding="utf-8") as handle:
        json.dump({"version": SETUP_VERSION, "rate": RATE, "samples": index}, handle, ensure_ascii=False, indent=1)
    return index


def try_voice(setup: Setup) -> List[str]:
    """IndicF5 from the local copy speaks two new lines per voice: proof the copy works."""
    out = f"{setup.work}/try"
    os.makedirs(out, exist_ok=True)
    lines = {"happy": "কী দারুণ খবর! আমি পরীক্ষায় প্রথম হয়েছি।", "sad": "সে আর কখনো ফিরে আসবে না।"}
    items = []
    for gender in SPEAKERS:
        for emotion, text in lines.items():
            items.append({"text": text, "ref_audio": f"{setup.samples_dir}/{sample_name(gender, emotion)}.wav",
                          "ref_text": SAMPLE_TEXTS[emotion], "path": f"{out}/{gender}-{emotion}.wav"})
    say("Trying the Bangla voice from the copy...")
    run_worker(setup.work, "voice", VOICE_WORKER, VOICE_PACKAGES, {"model": setup.model_dir, "items": items},
               setup.token)
    return [item["path"] for item in items]


def whisper_listener():
    """Whisper large-v3-turbo (MIT) as a Bangla listener. Returns (heard_fn, release_fn)."""
    import librosa
    import torch
    from transformers import pipeline

    say("Loading the listening check (Whisper)...")
    pipe = pipeline("automatic-speech-recognition", model="openai/whisper-large-v3-turbo", device=0,
                    torch_dtype=torch.float16)

    def heard(audio) -> str:
        sample = librosa.resample(audio, orig_sr=RATE, target_sr=16000)
        return pipe({"raw": sample, "sampling_rate": 16000},
                    generate_kwargs={"language": "bengali", "task": "transcribe"})["text"]

    def release() -> None:
        nonlocal pipe
        pipe = None
        torch.cuda.empty_cache()

    return heard, release


def scrub(message: str, secret: str) -> str:
    """Error text without the token, in case a library repeats it."""
    return message.replace(secret, "***") if secret else message


def upload(setup: Setup) -> str:
    from huggingface_hub import HfApi

    api = HfApi(token=setup.token)
    api.create_repo(setup.repo, repo_type="model", private=False, exist_ok=True)
    say(f"Uploading the copy to https://huggingface.co/{setup.repo} ...")
    api.upload_folder(repo_id=setup.repo, folder_path=setup.model_dir, repo_type="model",
                      ignore_patterns=[".cache/*", ".cache/**"],
                      commit_message="Vokal TTS: copy of ai4bharat/IndicF5 with emotional samples")
    return setup.repo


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
