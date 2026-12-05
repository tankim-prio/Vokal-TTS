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
    script = vs.parse_script("Oh no [Gasps] that is [laughs] funny [ANGER] really [wobble]")
    assert len(script.segments) == 1
    tags = [v for k, v in script.segments[0].items if k == "tag"]
    assert tags == ["gasp", "laugh", "angry"]
    assert script.unknown_tags == ["[wobble]"]


def test_tag_before_delivery_tag_is_kept():
    script = vs.parse_script("[happy] [slow] Good morning.")
    assert len(script.segments) == 1
    assert script.segments[0].items[0] == ("tag", "happy")
    assert script.segments[0].speed == vs.SLOW


def test_svara_plan_puts_emotion_at_sentence_end_and_persists():
    script = vs.parse_script("আমি খুশি। [happy] আজ ভালো দিন। কাল দেখা হবে। [slow] ধীরে। [normal] শেষ।")
    plan = vs.plan_svara(script, "Bengali (Female)")
    assert plan.chunks[0] == ["Bengali (Female): আমি খুশি।", "Bengali (Female): আজ ভালো দিন। কাল দেখা হবে। <happy>"]
    assert plan.chunks[1] == ["Bengali (Female): ধীরে। <happy>"]
    assert plan.chunks[2] == ["Bengali (Female): শেষ।"]
    assert plan.used_tags == ["happy"]


def test_svara_skips_sounds_and_turbo_keeps_them_inline():
    script = vs.parse_script("[sad] That was close [sigh] okay.")
    svara = vs.plan_svara(script, "English (Female)")
    assert svara.chunks == [["English (Female): That was close okay. <sad>"]]
    assert svara.skipped_tags == ["sigh"]
    turbo = vs.plan_turbo(script)
    assert turbo.chunks == [["That was close [sigh] okay."]]
    assert turbo.skipped_tags == ["sad"]
    script = vs.parse_script("[whisper] Come here.")
    assert vs.plan_turbo(script).chunks == [["[whispering] Come here."]]


def test_long_text_is_packed_under_the_limit():
    sentence = "This is a fairly ordinary sentence for testing."
    text = " ".join([sentence] * 20) + " " + ("word " * 120)
    chunks = vs.pack_sentences(vs.split_sentences(text), 200)
    assert all(len(c) <= 200 for c in chunks)
    assert " ".join(chunks).split() == text.split()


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
    script = vs.parse_script("One. [pause 500ms] [loud] Two.")
    tone = np.full(200, 0.9, dtype=np.float32)
    audio = vs.assemble([[tone], [tone]], script.segments, rate=rate, speed_fn=lambda a, s: a)
    assert np.max(np.abs(audio)) <= 0.97 + 1e-6
    assert audio.size == 200 + 500 + 200
    quiet_middle = audio[200:700]
    assert np.all(quiet_middle == 0)


def test_write_wav(tmp_path):
    path = tmp_path / "out.wav"
    vs.write_wav(str(path), np.zeros(2400, dtype=np.float32))
    with wave.open(str(path)) as w:
        assert (w.getframerate(), w.getnchannels(), w.getsampwidth(), w.getnframes()) == (24000, 1, 2, 2400)


def test_voice_list_is_consistent():
    for voice in vs.VOICES.values():
        assert voice.engine in ("svara", "turbo")
        assert (voice.speaker is None) == (voice.engine == "turbo")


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
