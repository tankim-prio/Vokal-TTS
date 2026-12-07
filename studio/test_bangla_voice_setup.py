"""Unit tests for the one-time Bangla voice setup (the parts that do not need a GPU)."""

import ast
import json
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))

import bangla_voice_setup as setup  # noqa: E402
import build_bangla_setup as builder  # noqa: E402


def test_every_mood_has_a_sample_text_and_a_description_for_both_voices():
    assert set(setup.SAMPLE_TEXTS) == set(setup.DESCRIPTIONS)
    for gender, speaker in setup.SPEAKERS.items():
        for mood in setup.SAMPLE_TEXTS:
            d = setup.description(gender, mood)
            assert d.startswith(speaker) and d.endswith(setup.CLEAR)
            assert setup.sample_name(gender, mood) == f"{gender}-{mood}"


def test_the_clearest_sample_is_kept():
    text = setup.SAMPLE_TEXTS["happy"]
    exact = setup.sample_score(text, text, 6.0)
    sloppy = setup.sample_score(text[: len(text) // 2], text, 6.0)
    too_short = setup.sample_score(text, text, 2.0)
    assert exact == 0.0 and sloppy > 0.3 and too_short > 0.0
    assert setup.choose([("a", sloppy), ("b", exact), ("c", too_short)]) == 1


def test_patch_points_the_copy_at_its_new_home(tmp_path):
    (tmp_path / "model.py").write_text('REPO = "ai4bharat/IndicF5"\n', encoding="utf-8")
    (tmp_path / "config.json").write_text('{"_name_or_path": "ai4bharat/IndicF5"}', encoding="utf-8")
    (tmp_path / "vocab.txt").write_text("ai4bharat/IndicF5", encoding="utf-8")
    (tmp_path / "weights.safetensors").write_bytes(b"\x00ai4bharat/IndicF5")
    changed = setup.patch_repo_id(str(tmp_path), "ai4bharat/IndicF5", "owner/vokal-bangla")
    assert changed == ["config.json", "model.py"]
    assert "owner/vokal-bangla" in (tmp_path / "model.py").read_text(encoding="utf-8")
    assert (tmp_path / "vocab.txt").read_text(encoding="utf-8") == "ai4bharat/IndicF5"


def test_model_card_credits_ai4bharat_and_keeps_their_terms():
    card = setup.model_card("owner/vokal-bangla")
    assert "license: mit" in card and "ai4bharat/IndicF5" in card and "explicit permission" in card


def test_workers_compile_and_the_notebook_is_current():
    ast.parse(setup.SAMPLER_WORKER)
    ast.parse(setup.VOICE_WORKER)
    with open(builder.TARGET, encoding="utf-8") as handle:
        assert handle.read() == builder.text(), "run: python studio/build_bangla_setup.py"
    for cell in json.loads(builder.text())["cells"]:
        if cell["cell_type"] == "code":
            ast.parse("".join(cell["source"]))
