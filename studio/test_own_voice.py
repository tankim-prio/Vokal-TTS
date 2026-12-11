"""Tests for the own-voice section (9) of the Studio engine. librosa is replaced by a small stand-in."""
import os
import sys
import types

import numpy as np
import pytest

sys.path.insert(0, os.path.dirname(__file__))
import vokal_studio as vs  # noqa: E402

RATE = 1000


def fake_librosa(monkeypatch, voiced):
    effects = types.SimpleNamespace(split=lambda *a, **k: np.array(voiced))
    monkeypatch.setitem(sys.modules, "librosa", types.SimpleNamespace(effects=effects))


def test_sentences_split_on_bangla_and_latin_marks():
    assert vs.own_sentences("আমি যাই। তুমি এসো! Ok? end.") == ["আমি যাই।", "তুমি এসো!", "Ok?", "end."]


def test_longest_pauses_separate_sentences(monkeypatch):
    # Three sentences of similar length; the two long pauses (300 samples) are the sentence ends.
    fake_librosa(monkeypatch, [[0, 900], [950, 2000], [2300, 4000], [4300, 5200]])
    spans = vs.sentence_spans(np.zeros(5200), RATE, ["ক" * 20, "খ" * 17, "গ" * 9])
    assert spans == [(0, 2000), (2300, 4000), (4300, 5200)]


def test_parts_that_do_not_fit_the_words_are_refused(monkeypatch):
    fake_librosa(monkeypatch, [[0, 100], [400, 5000]])
    assert vs.sentence_spans(np.zeros(5000), RATE, ["ক" * 20, "খ" * 20]) is None


def test_single_sentence_reference_needs_6_to_14_seconds():
    assert vs.reference_candidates(np.zeros(8 * RATE), RATE, "একটি বাক্য।")[0][1] == "একটি বাক্য।"
    assert vs.reference_candidates(np.zeros(20 * RATE), RATE, "একটি বাক্য।") == []


def test_runs_of_whole_sentences_become_references(monkeypatch):
    fake_librosa(monkeypatch, [[0, 4000], [4500, 8000], [8500, 12000]])
    found = vs.reference_candidates(np.zeros(12000), RATE, "ক ক ক ক। খ খ খ। গ গ গ।")
    words = [text for _, text in found]
    assert "ক ক ক ক। খ খ খ।" in words and "খ খ খ। গ গ গ।" in words


def test_no_matching_part_is_an_honest_error():
    with pytest.raises(RuntimeError):
        vs.pick_reference([(np.zeros(30 * RATE), "একটি বাক্য।")], RATE)


def test_clearer_audio_scores_higher():
    rng = np.random.default_rng(1)
    quiet = rng.normal(0, 0.001, 48000)
    speech = quiet.copy()
    speech[10000:30000] += np.sin(np.arange(20000) / 5) * 0.3
    noisy = speech + rng.normal(0, 0.05, 48000)
    assert vs.clarity(speech.astype(np.float32)) > vs.clarity(noisy.astype(np.float32))


def test_own_voice_replaces_every_mood():
    engine = vs.BanglaEngine("female", "owner/vokal-bangla")
    engine.own = ("/tmp/me.wav", "আমার কথা।")
    assert engine.sample("happy") == ("/tmp/me.wav", "আমার কথা।")


def test_runners_are_built():
    here = os.path.dirname(__file__)
    assets = os.path.join(here, "..", "app", "src", "main", "assets", "studio")
    create = open(os.path.join(assets, "create_voice_runner.py"), encoding="utf-8").read()
    studio = open(os.path.join(assets, "kaggle_runner.py"), encoding="utf-8").read()
    assert "create_main()" in create and "__VOKAL_JOB__" in create
    assert "own_bangla=own" in studio


def test_sentences_become_training_segments(monkeypatch):
    fake_librosa(monkeypatch, [[0, 2000], [2400, 4000]])
    parts = vs.sentence_segments(np.zeros(4000), RATE, "ক ক ক ক ক। খ খ খ খ।")
    assert [words for _, words in parts] == ["ক ক ক ক ক।", "খ খ খ খ।"]


def test_too_long_single_sentence_is_left_out():
    assert vs.sentence_segments(np.zeros(20 * RATE), RATE, "একটি বাক্য।") == []


def test_offline_runner_is_built():
    here = os.path.dirname(__file__)
    script = open(os.path.join(here, "..", "app", "src", "main", "assets", "studio", "train_offline_runner.py"), encoding="utf-8").read()
    assert "train_offline(job, KAGGLE_OUT)" in script and "TRAIN_JOB_KIND" in script


def test_missing_pause_joins_sentences_instead_of_dropping(monkeypatch):
    # Only the first sentence end has a pause; the other two sentences stay together in one piece.
    fake_librosa(monkeypatch, [[0, 3000], [3300, 9000]])
    parts = vs.sentence_segments(np.zeros(9000), RATE, "ককক। খখখ। গগগ।")
    assert [words for _, words in parts] == ["ককক।", "খখখ। গগগ।"]


def test_too_long_piece_without_pauses_is_dropped(monkeypatch):
    # 20 s of speech with no pause: it cannot be cut into sentences, so only this piece is left out.
    fake_librosa(monkeypatch, [[0, 20000]])
    assert vs.sentence_segments(np.zeros(20000), RATE, "ককক। খখখ।") == []
