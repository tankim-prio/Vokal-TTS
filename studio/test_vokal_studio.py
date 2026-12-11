"""Unit tests for the parts of Vokal Studio that do not need a GPU. Run: python -m pytest studio"""

import os
import sys
import wave

import numpy as np

sys.path.insert(0, os.path.dirname(__file__))

import vokal_studio as vs  # noqa: E402


def texts(segment):
    return "".join(v for k, v in segment.items if k == "text").strip()


def test_delivery_tags_follow_the_phone_rules():
    script = vs.parse_script("Hello. [pause] [slow] Slowly now. [fast] Quick! [normal] Done. [pause 2s]")
    assert [texts(s) for s in script.segments] == ["Hello.", "Slowly now.", "Quick!", "Done.", ""]
    assert script.segments[1].pause_before_ms == vs.DEFAULT_PAUSE_MS
    assert script.segments[1].speed == vs.SLOW
    assert script.segments[2].speed == vs.FAST
    assert script.segments[3].speed == 1.0
    assert script.segments[4].pause_before_ms == 2000


def test_pause_values_are_clamped_and_millis_work():
    script = vs.parse_script("A [pause 300ms] B [pause 99s] C")
    assert [s.pause_before_ms for s in script.segments] == [0, 300, vs.MAX_PAUSE_MS]


def test_expression_tags_do_not_split_and_aliases_work():
    script = vs.parse_script("Oh no [Gasps] that is [laughs] funny [ANGER] really [Confused] hmm [inhale] [wobble]")
    assert len(script.segments) == 1
    tags = [v for k, v in script.segments[0].items if k == "tag"]
    assert tags == ["gasp", "laugh", "angry", "hmm", "breath"]
    assert script.unknown_tags == ["[wobble]"]


def test_tag_before_delivery_tag_is_kept():
    script = vs.parse_script("[happy] [slow] Good morning.")
    assert len(script.segments) == 1
    assert script.segments[0].items[0] == ("tag", "happy")
    assert script.segments[0].speed == vs.SLOW


BN = vs.VOICES["Bangla - Female"]
EN = vs.VOICES["English (US) - Studio voice"]
EN_IN = vs.VOICES["English (Indian) - Female"]
# The svara rules, as the Bangla backup voice uses them.
BN_SVARA = vs.Voice("bn_svara", "Bangla svara (test)", "svara", "Bengali (Female)", "bn")


def prompts(text, voice):
    return [u.prompt for u in vs.plan_utterances(vs.parse_script(text), voice).utterances]


def test_svara_emotion_goes_at_each_sentence_end_and_persists_until_neutral():
    text = "আমি আজ খুব ক্লান্ত হয়ে আছি। [happy] আজ খুব সুন্দর একটা দিন। কাল আবার দেখা হবে বন্ধু। [slow] ধীরে ধীরে সব ঠিক হবে। [normal] এবার শেষ করছি সবাইকে।"
    assert prompts(text, BN_SVARA) == [
        "Bengali (Female): আমি আজ খুব ক্লান্ত হয়ে আছি।",
        # A short sentence is joined with the next one, so it does not sound clipped.
        "Bengali (Female): আজ খুব সুন্দর একটা দিন। কাল আবার দেখা হবে বন্ধু। <happy>",
        "Bengali (Female): ধীরে ধীরে সব ঠিক হবে। <happy>",
        "Bengali (Female): এবার শেষ করছি সবাইকে।",
    ]
    plan = vs.plan_utterances(vs.parse_script(text), BN_SVARA)
    assert plan.used_tags == ["happy"]
    assert plan.utterances[2].speed == vs.SLOW


def test_turbo_keeps_tags_inline_and_skips_what_it_cannot_do():
    plan = vs.plan_utterances(vs.parse_script("[sad] That was really close [sigh] okay. [laugh] We made it home!"), EN)
    assert [u.prompt for u in plan.utterances] == ["That was really close [sigh] okay.", "[laugh] We made it home!"]
    assert plan.skipped_tags == ["sad"] and plan.used_tags == ["sigh", "laugh"]
    assert prompts("[whisper] Come here right now, please.", EN) == ["[whispering] Come here right now, please."]
    svara = vs.plan_utterances(vs.parse_script("[sad] That was really close [sigh] okay."), EN_IN)
    assert svara.utterances[0].prompt == "English (Female): That was really close okay. <sad>"
    assert svara.skipped_tags == ["sigh"]


def test_natural_pauses_follow_punctuation_paragraphs_and_tags():
    text = "Is anyone there in this old house tonight? I am really not sure at all!\n\nA new day begins here. [pause 2s] The very end of it."
    utterances = vs.plan_utterances(vs.parse_script(text), EN).utterances
    assert [u.pause_before_ms for u in utterances] == [0, 460, 750, 2000]


def test_hesitation_and_breath_tags_work_for_every_voice():
    utterances = vs.plan_utterances(vs.parse_script("I know the answer. [hmm] Maybe it is seven. [breath] Yes, it is."), EN).utterances
    assert utterances[1].prompt == "Hmm... Maybe it is seven."
    assert utterances[2].pause_before_ms == vs.BREATH_PAUSE_MS
    bangla = prompts("আমি জানি উত্তরটা কী। [confused] হয়তো এটা সাত হবে।", BN)
    assert bangla[1] == "হুম... হয়তো এটা সাত হবে।"


def test_short_sentences_are_joined_and_long_ones_split():
    utterances = vs.plan_utterances(vs.parse_script("Hi. Okay. This sentence is long enough to stand on its own."), EN).utterances
    assert [u.prompt for u in utterances] == ["Hi. Okay. This sentence is long enough to stand on its own."]
    parts = vs.plan_utterances(vs.parse_script("word, " * 100 + "end."), EN).utterances
    assert all(len(u.prompt) <= vs.MAX_CHARS for u in parts) and len(parts) > 1


def test_bangla_numbers_are_read_as_words():
    assert vs.bangla_number(0) == "শূন্য"
    assert vs.bangla_number(21) == "একুশ"
    assert vs.bangla_number(100) == "একশো"
    assert vs.bangla_number(105) == "একশো পাঁচ"
    assert vs.bangla_number(2026) == "দুই হাজার ছাব্বিশ"
    assert vs.bangla_number(150000) == "এক লাখ পঞ্চাশ হাজার"
    assert vs.bangla_number(25000000) == "দুই কোটি পঞ্চাশ লাখ"
    assert vs.bangla_numbers_to_words("সকাল ১০টা, ৩.৫ কেজি, 1,000 টাকা") == "সকাল দশটা, তিন দশমিক পাঁচ কেজি, এক হাজার টাকা"
    assert "দশটায়" in prompts("অনুষ্ঠান শুরু হবে সকাল ১০টায় সবাই আসবেন।", BN)[0]


def test_quality_scores_prefer_the_take_heard_as_written():
    assert vs.char_error_rate("Hello there!", "hello there") == 0.0
    assert vs.char_error_rate("Hollo thera", "hello there") == 0.2
    assert vs.duration_penalty(1.0, "a" * 20, "en") == 0.0
    assert vs.duration_penalty(0.1, "a" * 20, "en") > 0.5
    good, bad = vs.Take(np.zeros(1), 0.1), vs.Take(np.zeros(1), 0.6)
    assert vs.pick_best([bad, good]) is good


def test_even_loudness_matches_sentences():
    quiet = (np.sin(np.linspace(0, 400, 24000)) * 0.02).astype(np.float32)
    loud = (np.sin(np.linspace(0, 400, 24000)) * 0.5).astype(np.float32)
    a, b = vs.even_loudness(quiet), vs.even_loudness(loud)
    assert abs(np.sqrt((a ** 2).mean()) - np.sqrt((b ** 2).mean())) < 0.01


def test_job_quality_defaults_to_best():
    assert vs.job_quality(b'{"quality":"fast"}') == "fast"
    assert vs.job_quality(b'{"app":"vokal-tts"}') == "best"
    assert vs.job_quality(b"nonsense") == "best"


def interleave(c0, c1, c2):
    """The svara/Orpheus frame order (codec.py encode_audio), with model offsets added."""
    tokens = []
    for i in range(len(c0)):
        frame = [c0[i], c1[2 * i], c2[4 * i], c2[4 * i + 1], c1[2 * i + 1], c2[4 * i + 2], c2[4 * i + 3]]
        tokens.extend(code + vs.AUDIO_TOKENS_START + n * vs.CODEBOOK for n, code in enumerate(frame))
    return tokens


def test_svara_codes_round_trip_into_snac_layers():
    rng = np.random.default_rng(1)
    c0 = rng.integers(0, 4096, 5).tolist()
    c1 = rng.integers(0, 4096, 10).tolist()
    c2 = rng.integers(0, 4096, 20).tolist()
    generated = [vs.START_OF_HUMAN, 128000, 55, vs.END_OF_TEXT, vs.END_OF_HUMAN, 128261, vs.START_OF_SPEECH]
    generated += interleave(c0, c1, c2) + [vs.AUDIO_TOKENS_START + 3, vs.END_OF_SPEECH, vs.PAD_TOKEN]
    codes = vs.svara_codes(generated)
    assert len(codes) == 35  # the incomplete last frame is dropped
    assert vs.redistribute(codes) == (c0, c1, c2)


def test_svara_codes_without_speech_start_is_empty_and_bad_codes_are_rejected():
    assert vs.svara_codes([1, 2, 3]) == []
    bad = [vs.CODEBOOK * 2] + [0] * 6  # first position must be below 4096
    assert vs.redistribute(bad) is None


def test_assemble_applies_pauses_volume_and_peak_limit():
    rate = 1000
    plan = vs.plan_utterances(vs.parse_script("One more line here. [pause 500ms] [loud] Two more lines here."), EN)
    tone = np.full(200, 0.9, dtype=np.float32)
    audio = vs.assemble([tone, tone], plan.utterances, rate=rate, speed_fn=lambda a, s: a, clean=lambda a, r: a)
    assert np.max(np.abs(audio)) <= 0.95 + 1e-6
    assert audio.size == 200 + 500 + 200
    assert np.all(audio[200:700] == 0)


def test_write_wav(tmp_path):
    path = tmp_path / "out.wav"
    vs.write_wav(str(path), np.zeros(2400, dtype=np.float32))
    with wave.open(str(path)) as w:
        assert (w.getframerate(), w.getnchannels(), w.getsampwidth(), w.getnframes()) == (24000, 1, 2, 2400)


def test_voice_list_is_consistent():
    for voice in vs.VOICES.values():
        assert voice.engine in ("bangla", "svara", "turbo")
        assert (voice.speaker is None) == (voice.engine == "turbo")
        if voice.engine == "bangla":
            assert voice.speaker in ("female", "male") and voice.backup and voice.language == "bn"
    assert set(vs.BANGLA_TAGS.values()) <= set(vs.BANGLA_MOODS)
    assert set(vs.BANGLA_SOUNDS) == set(vs.SOUNDS)
    import bangla_voice_setup as setup

    assert set(setup.SAMPLE_TEXTS) == set(vs.BANGLA_MOODS) == set(setup.DESCRIPTIONS)


def test_notebook_is_built_from_this_engine_and_every_cell_compiles():
    import ast
    import json

    import build_notebook

    here = os.path.dirname(__file__)
    with open(os.path.join(here, "Vokal_Studio.ipynb"), encoding="utf-8") as handle:
        saved = json.load(handle)
    assert saved == json.loads(json.dumps(build_notebook.build())), "Run: python studio/build_notebook.py"
    with open(build_notebook.APP_COPY, encoding="utf-8") as handle:
        assert handle.read() == build_notebook.text(), "The app's copy is out of date. Run: python studio/build_notebook.py"
    for cell in saved["cells"]:
        if cell["cell_type"] == "code":
            ast.parse("".join(cell["source"]))


def test_studio_file_from_the_app_is_read():
    here = os.path.dirname(__file__)
    with open(os.path.join(here, "testdata", "sample-job.json"), "rb") as handle:
        text, voice, confirmed = vs.parse_job(handle.read())
    assert text == 'আজ বৃষ্টি। [happy] "Yes!" she said\\\\no.\nLine 2\ttab'
    assert voice.key == "bn_female" and voice.label == "Bangla - Female"
    assert confirmed is False


def test_bad_studio_files_are_refused_with_a_message():
    import pytest

    for data in (b"not json", b"[]", b'{"app":"other"}', b'{"app":"vokal-tts","version":9,"voice":"bn_female","text":"x"}',
                 b'{"app":"vokal-tts","version":1,"voice":"zz","text":"hi"}',
                 b'{"app":"vokal-tts","version":1,"voice":"bn_female","text":"  "}'):
        with pytest.raises(ValueError):
            vs.parse_job(data)
    _, voice, confirmed = vs.parse_job(b'{"app":"vokal-tts","version":1,"voice":"en_us_mine","own_voice_confirmed":true,"text":"Hi"}')
    assert voice.key == "en_us_mine" and confirmed is True


def test_kaggle_runner_is_current_and_runs_the_job():
    import ast

    import build_notebook

    with open(build_notebook.APP_RUNNER, encoding="utf-8") as handle:
        text = handle.read()
    assert text == build_notebook.runner(), "Run: python studio/build_notebook.py"
    assert text.count("__VOKAL_JOB__") == 1
    ast.parse(text.replace("__VOKAL_JOB__", "e30="))


def test_report_counts_sentences_made_again():
    plan = vs.plan_utterances(vs.parse_script("This is the first full sentence of the test. And this is the second full sentence."), EN)
    best = [vs.Take(np.zeros(1), 0.1, "one"), vs.Take(np.zeros(1), 0.3, "two")]
    report = vs.build_report(EN, "best", plan, [], best, takes_made=5, retried=1, seconds=12.4, length=3.0)
    assert (report["sentences"], report["takes"], report["retried"]) == (2, 5, 1)
    assert report["match"] == 0.8
    assert "made again: 1" in vs.report_lines(report)[0]


# --------------------------------------------------------------------------------------------
# Bangla engine v3
# --------------------------------------------------------------------------------------------

def test_bangla_plan_keeps_moods_sounds_and_flow():
    text = ("[happy] আজ খুব ভালো দিন! আমি পরীক্ষায় প্রথম হয়েছি। [laugh] সত্যি বলছি। "
            "[sad] কিন্তু ১২টা বাজে, সে আসেনি। [whisper] চুপ। [sarcastic] বাহ। [narration] এক দেশে ছিল এক রাজা।")
    plan = vs.plan_utterances(vs.parse_script(text), BN)
    got = [(u.sound or u.mood, u.prompt) for u in plan.utterances]
    assert got == [
        # Sentences in one mood are joined, so the voice flows instead of restarting.
        ("happy", "আজ খুব ভালো দিন! আমি পরীক্ষায় প্রথম হয়েছি।"),
        ("laugh", vs.BANGLA_SOUNDS["laugh"]),
        ("happy", "সত্যি বলছি।"),
        ("sad", "কিন্তু বারোটা বাজে, সে আসেনি।"),
        ("whisper", "চুপ। বাহ।"),
        ("story", "এক দেশে ছিল এক রাজা।"),
    ]
    assert plan.used_tags == ["happy", "laugh", "sad", "whisper", "narration"]
    assert plan.skipped_tags == ["sarcastic"]
    sound = plan.utterances[1]
    assert sound.target == "" and sound.volume == vs.SOUND_VOLUME
    assert plan.utterances[0].target == "আজ খুব ভালো দিন আমি পরীক্ষায় প্রথম হয়েছি"


def test_every_vokal_tag_works_for_bangla_except_sarcasm():
    for tag in vs.EMOTIONS + vs.STYLES + vs.SOUNDS + vs.FILLERS:
        plan = vs.plan_utterances(vs.parse_script(f"আমি বাসায় যাচ্ছি। [{tag}] আজ বৃষ্টি হবে।"), BN)
        assert (tag in plan.skipped_tags) == (tag == "sarcastic"), tag


def test_bangla_without_tags_is_calm_and_backup_prompts_follow_svara_rules():
    plan = vs.plan_utterances(vs.parse_script("আমি ভালো আছি। তুমি কেমন আছ?"), BN)
    assert [u.mood for u in plan.utterances] == ["calm"]
    assert vs.svara_prompt("Bengali (Female)", "হ্যালো", "happy") == "Bengali (Female): হ্যালো <happy>"
    assert vs.svara_prompt("Bengali (Female)", "হ্যালো", "story") == "Bengali (Female): হ্যালো <clear>"
    assert vs.svara_prompt("Bengali (Male)", "হ্যালো", "whisper") == "Bengali (Male): হ্যালো"
    assert vs.svara_prompt("Bengali (Male)", "হ্যালো", "calm") == "Bengali (Male): হ্যালো"


def test_quality_check_keeps_bangla_vowel_signs():
    assert vs.plain_words("আমি, ভালো!") == "আমি ভালো"
    # Missing vowel signs are now noticed (they used to be thrown away before comparing).
    assert vs.char_error_rate("আম ভল", "আমি ভালো") > 0.2


class _FakeBangla(vs.BanglaEngine):
    fail_load = False

    def load(self):
        if self.fail_load:
            raise RuntimeError("the Bangla voice copy is not set up yet")
        self.model_dir = "/fake"

    def speak(self, utterances):
        self.spoken = getattr(self, "spoken", []) + [u.prompt for u in utterances]
        return [np.full(vs.SAMPLE_RATE, 0.2, np.float32) for _ in utterances]


class _FakeTurbo(vs.TurboEngine):
    def load(self):
        pass

    def speak(self, prompts):
        self.spoken = list(prompts)
        return [np.full(vs.SAMPLE_RATE // 2, 0.3, np.float32) for _ in prompts]


class _FakeSvara(vs.SvaraEngine):
    def load(self):
        pass

    def speak(self, prompts, batch_size=6):
        self.spoken = list(prompts)
        return [np.full(vs.SAMPLE_RATE, 0.2, np.float32) for _ in prompts]


def _run_with_fakes(tmp_path, monkeypatch, fail_load=False):
    monkeypatch.setattr(vs, "require_gpu", lambda: None)
    monkeypatch.setattr(vs, "WORK_DIR", str(tmp_path / "work"))
    monkeypatch.setattr(vs, "remove_rumble", lambda audio, rate=vs.SAMPLE_RATE: audio)
    bangla, turbo, svara = _FakeBangla("female"), _FakeTurbo(), _FakeSvara()
    bangla.fail_load = fail_load
    monkeypatch.setattr(vs, "_CACHE", {"bangla-female-me/vokal-bangla": bangla, "turbo": turbo, "svara": svara})
    path, report = vs.run("[happy] আজ খুব ভালো দিন! [laugh] সত্যি বলছি। [crying] আমি দুঃখিত।",
                          "Bangla - Female", quality="fast", out_dir=str(tmp_path / "out"),
                          bangla_repo="me/vokal-bangla")
    return path, report, bangla, turbo, svara


def test_run_makes_speech_with_indicf5_and_sounds_in_the_same_voice(tmp_path, monkeypatch):
    path, report, bangla, turbo, _ = _run_with_fakes(tmp_path, monkeypatch)
    assert report["engine"] == "indicf5" and report["sounds"] == 2
    assert bangla.spoken == ["আজ খুব ভালো দিন!", "সত্যি বলছি।", "আমি দুঃখিত।"]
    assert turbo.spoken == [vs.BANGLA_SOUNDS["laugh"], vs.BANGLA_SOUNDS["crying"]]
    assert turbo.reference and os.path.exists(turbo.reference)
    with wave.open(path) as wav:
        seconds = wav.getnframes() / wav.getframerate()
    assert 3.5 < seconds < 6.5  # three 1 s parts, two 0.5 s sounds and the pauses


def test_run_falls_back_to_svara_when_the_copy_is_missing(tmp_path, monkeypatch):
    _, report, _, _, svara = _run_with_fakes(tmp_path, monkeypatch, fail_load=True)
    assert report["engine"] == "svara"
    assert svara.spoken[0] == "Bengali (Female): আজ খুব ভালো দিন! <happy>"


def test_studio_file_names_the_bangla_copy_only_in_a_safe_shape():
    assert vs.job_bangla_repo(b'{"bangla_repo":"me/vokal-bangla"}') == "me/vokal-bangla"
    assert vs.job_bangla_repo(b'{"bangla_repo":"me/../x"}') is None
    assert vs.job_bangla_repo(b'{"bangla_repo":"https://evil/x"}') is None
    assert vs.job_bangla_repo(b'{}') is None
    assert vs.job_bangla_repo(b'not json') is None
    assert vs.BanglaEngine("female", "me/vokal-bangla").repo == "me/vokal-bangla"


def test_bangla_engine_uses_a_clean_environment_with_matching_versions():
    import inspect
    assert "numpy==1.26.4" in vs.BANGLA_PACKAGES and "torch==2.5.1" in vs.BANGLA_PACKAGES
    assert "\"--system-site-packages\"" not in inspect.getsource(vs.BanglaEngine)
    assert '"--exclude-newer", BANGLA_EXCLUDE_NEWER' in inspect.getsource(vs.BanglaEngine)
    assert vs.BANGLA_PYTHON == "3.10" and "transformers==4.49.0" in vs.BANGLA_PACKAGES
