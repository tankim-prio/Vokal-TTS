"""Unit tests for the Bangla emotion test (the parts that do not need a GPU)."""

import ast
import json
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(__file__))

import bangla_emotion_test as t  # noqa: E402
import build_emotion_test as b  # noqa: E402


def test_every_expression_has_a_prompt_for_every_model():
    for e in t.EXPRESSIONS:
        assert e.key in t.SVARA_STYLE
        assert e.key in t.PARLER_STYLE
        assert e.line != e.reference


def test_sounds_use_known_moods_and_turbo_tags():
    for s in t.SOUNDS:
        assert s.mood in t.EXPRESSION_BY_KEY
        assert s.turbo_prompt.startswith("[")
    for _, mood, text in t.OMNI_SOUNDS:
        assert mood in t.EXPRESSION_BY_KEY and text.startswith("[")


def test_svara_prompts_put_the_emotion_at_the_end():
    assert t.svara_prompt("Bengali (Female)", "কেমন আছ?", "happy") == "Bengali (Female): কেমন আছ? <happy>"
    assert t.svara_prompt("Bengali (Male)", "চুপ।", "whisper") == "Bengali (Male): চুপ।"


def test_parler_description_names_the_speaker_and_asks_for_clear_audio():
    d = t.parler_description("Aditi", "sad")
    assert d.startswith("Aditi speaks in a sad") and d.endswith(t.CLEAR)


def test_items_cover_lines_samples_and_sound_lines():
    n = len(t.EXPRESSIONS)
    ids = [i.id for i in t.svara_items("Bengali (Female)")]
    assert len(ids) == len(set(ids)) == 2 * n + len(t.SOUNDS)
    assert {i.id for i in t.parler_items("Aditi")} == set(ids)
    cloned = t.cloned_items("/x")
    assert [i.id for i in cloned] == [e.key for e in t.EXPRESSIONS]
    assert cloned[0].extra["ref_audio"] == "/x/ref-calm.wav"
    assert all(i.extra["ref_text"] for i in t.omni_sound_items("/x"))


def test_every_worker_compiles():
    for name, source in t.WORKERS.items():
        ast.parse(source, filename=name)
    assert set(t.ENVIRONMENTS) == set(t.WORKERS) - {"svara"}


def test_audio_helpers():
    rate = t.RATE
    tone = (0.5 * np.sin(np.linspace(0, 200, rate))).astype(np.float32)
    padded = np.concatenate([np.zeros(rate, np.float32), tone, np.zeros(rate, np.float32)])
    trimmed = t.trim(padded)
    assert rate <= trimmed.size < rate + rate // 10
    assert t.trim(np.zeros(100, np.float32)).size == 0
    levelled = t.level(tone)
    assert abs(float(np.sqrt(np.mean(levelled ** 2))) - 0.1) < 0.01
    joined = t.join([tone, np.zeros(0, np.float32), tone], gap_ms=100)
    assert joined.size == 2 * tone.size + rate // 10
    assert t.describe(tone)[1] == "ok"
    assert t.describe(np.zeros(rate, np.float32))[1] == "SILENT"
    assert t.describe(np.zeros(10, np.float32))[1] == "EMPTY"


def test_notebook_is_current_and_carries_both_files():
    with open(b.TARGET, encoding="utf-8") as handle:
        assert handle.read() == b.text(), "run: python studio/build_emotion_test.py"
    notebook = json.loads(b.text())
    for cell in notebook["cells"]:
        if cell["cell_type"] == "code":
            ast.parse("".join(cell["source"]))
    engine = "".join(notebook["cells"][3]["source"])
    for name in b.FILES:
        assert f'"{name}"' in engine
