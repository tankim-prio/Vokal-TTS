"""Unit tests for the one-time Bangla voice setup (the parts that do not need a GPU)."""

import ast
import json
import os
import sys

import pytest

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
    import base64
    import re
    import zlib

    def unpacked(notebook):
        # The packed engine differs between zlib versions, so compare what it unpacks to.
        cells = []
        for cell in notebook["cells"]:
            source = "".join(cell["source"])
            match = re.search(r'^SOURCE = "([^"]+)"\n', source, re.M)
            if match:
                engine = zlib.decompress(base64.b64decode(match.group(1))).decode("utf-8")
                source = source[:match.start()] + engine + source[match.end():]
            cells.append((cell["cell_type"], source))
        return cells

    with open(builder.TARGET, encoding="utf-8") as handle:
        saved = unpacked(json.load(handle))
    built = unpacked(builder.build())
    assert saved == built, "run: python studio/build_bangla_setup.py"
    with open(os.path.join(os.path.dirname(__file__), builder.SOURCE), encoding="utf-8") as handle:
        assert handle.read() in built[1][1]
    # One play button: the intro, then a single code cell whose first line is its title.
    assert [kind for kind, _ in built] == ["markdown", "code"]
    assert built[1][1].startswith("#@title ")
    for kind, source in built:
        if kind == "code":
            ast.parse(source)


def _runner_namespace(tmp_path, job):
    import base64

    source = builder.runner()
    assert source.count("__VOKAL_JOB__") == 1
    source = source.replace("__VOKAL_JOB__", base64.b64encode(json.dumps(job).encode()).decode())
    source = source[: source.rindex("kaggle_setup_main()")]  # do not run on import
    import types

    module = types.ModuleType("bangla_setup_runner_test")
    sys.modules[module.__name__] = module  # dataclasses look their module up
    exec(compile(source, "bangla_setup_runner.py", "exec"), module.__dict__)
    module.__dict__["KAGGLE_OUT"] = str(tmp_path)
    return module.__dict__


def test_kaggle_runner_reports_success_with_test_clips(tmp_path):
    ns = _runner_namespace(tmp_path, {"kind": "bangla-setup", "job_id": "j1", "hf_token": "hf_secret"})
    clip = tmp_path / "female-happy.wav"
    clip.write_bytes(b"RIFF")
    ns["check_token"] = lambda setup: setattr(setup, "username", "me")
    ns["prepare_workers"] = lambda setup: None
    ns["download"] = lambda setup: None
    ns["whisper_listener"] = lambda: (lambda audio: "", lambda: None)
    ns["make_samples"] = lambda setup, heard: {}
    ns["try_voice"] = lambda setup: [str(clip)]
    ns["upload"] = lambda setup: setup.repo
    ns["kaggle_setup_main"]()
    report = json.loads((tmp_path / "vokal-setup-report.json").read_text())
    assert report == {"ok": True, "repo": "me/vokal-bangla", "tests": ["vokal-test-female-happy.wav"], "job_id": "j1"}
    assert (tmp_path / "vokal-test-female-happy.wav").exists()


def test_kaggle_runner_never_reports_the_token(tmp_path):
    ns = _runner_namespace(tmp_path, {"kind": "bangla-setup", "job_id": "j2", "hf_token": "hf_secret123"})

    def leak(setup):
        raise SystemExit("bad token hf_secret123 for you")

    ns["check_token"] = leak
    ns["kaggle_setup_main"]()
    report = json.loads((tmp_path / "vokal-setup-report.json").read_text())
    assert report["ok"] is False and report["job_id"] == "j2"
    assert "hf_secret123" not in report["error"] and "***" in report["error"]


def test_kaggle_runner_refuses_other_jobs(tmp_path):
    ns = _runner_namespace(tmp_path, {"kind": "studio", "job_id": "j3"})
    ns["kaggle_setup_main"]()
    report = json.loads((tmp_path / "vokal-setup-report.json").read_text())
    assert report["ok"] is False and "not a Bangla voice setup" in report["error"]


def test_app_runner_copy_is_current():
    with open(builder.APP_RUNNER, encoding="utf-8") as handle:
        assert handle.read() == builder.runner(), "run: python studio/build_bangla_setup.py"


def test_kaggle_runner_says_where_it_stopped(tmp_path):
    ns = _runner_namespace(tmp_path, {"kind": "bangla-setup", "job_id": "j4", "hf_token": "hf_x"})
    ns["check_token"] = lambda setup: setattr(setup, "username", "me")
    ns["prepare_workers"] = lambda setup: None
    ns["download"] = lambda setup: None
    ns["whisper_listener"] = lambda: (lambda audio: "", lambda: None)

    def broken(setup, heard):
        raise SystemExit(ns["failure"]("sampler stopped with an error.", ["Traceback", "ImportError: numpy"]))

    ns["make_samples"] = broken
    ns["kaggle_setup_main"]()
    report = json.loads((tmp_path / "vokal-setup-report.json").read_text())
    assert report["ok"] is False and report["stage"] == "samples"
    assert report["error"].endswith("ImportError: numpy")


def test_failed_worker_reports_its_last_lines(tmp_path, monkeypatch):
    monkeypatch.setattr(setup, "ensure_env", lambda work, name, packages: sys.executable)
    source = "import sys\nfor i in range(40):\n    print('line', i)\nraise SystemExit('real reason here')\n"
    with pytest.raises(SystemExit) as stopped:
        setup.run_worker(str(tmp_path), "sampler", source, (), {}, "hf_x")
    message = str(stopped.value)
    assert message.startswith("sampler stopped with an error.")
    assert "real reason here" in message and "line 39" in message
    assert "line 5\n" not in message  # only the last lines are kept
    assert len(message.splitlines()) <= setup.TAIL_LINES + 1


def test_workers_use_clean_environments_frozen_in_time():
    import inspect
    for packages in (setup.SAMPLER_PACKAGES, setup.VOICE_PACKAGES):
        assert "torch==2.5.1" in packages and "torchaudio==2.5.1" in packages
        # Git sources pinned to a commit, so they cannot change under us either.
        assert all("@ git+" not in p or "@" in p.split("@ git+")[1] for p in packages)
    assert "transformers==4.46.1" in setup.SAMPLER_PACKAGES  # Parler-TTS pins exactly this
    assert "numpy==1.26.4" in setup.VOICE_PACKAGES  # IndicF5 needs numpy<=1.26.4
    assert "transformers==4.49.0" in setup.VOICE_PACKAGES  # IndicF5's authors: transformers<4.50
    source = inspect.getsource(setup.ensure_env)
    assert "\"--system-site-packages\"" not in source
    # Every package as it was on one date: today's releases cannot break the set (runs 2-4 broke on them).
    assert setup.EXCLUDE_NEWER.startswith("2025-") and '"--exclude-newer", EXCLUDE_NEWER' in source
    assert setup.WORKER_PYTHON == "3.10" and "WORKER_PYTHON" in source


def test_sampler_keeps_sentencepiece_that_fits_protobuf_4():
    # The third real run: sentencepiece 0.2.3 needs protobuf's runtime_version, audiotools keeps protobuf < 5;
    # 0.2.0 (before the frozen date) uses the older protobuf API.
    assert "sentencepiece==0.2.0" in setup.SAMPLER_PACKAGES
    assert "protobuf>=4,<5" in setup.SAMPLER_PACKAGES
    assert "sentencepiece_model_pb2" in setup.SAMPLER_CHECK and "import_protobuf()" in setup.SAMPLER_CHECK


def test_environments_prove_their_libraries_load_right_after_install(tmp_path, monkeypatch):
    calls = []

    def fake_run(command, env=None):
        calls.append(list(command))
        if command[:2] == [f"{tmp_path}/env-sampler/bin/python", "-c"]:
            return 1, ["ImportError: cannot import name 'runtime_version'"]
        return 0, []

    monkeypatch.setattr(setup, "run_logged", fake_run)
    monkeypatch.setattr(setup.subprocess, "run", lambda *a, **k: None)
    with pytest.raises(SystemExit) as stopped:
        setup.ensure_env(str(tmp_path), "sampler", setup.SAMPLER_PACKAGES)
    assert "do not work together" in str(stopped.value) and "runtime_version" in str(stopped.value)
    assert not (tmp_path / "env-sampler" / ".ready").exists()  # tried again next time
    assert calls[-1][1:] == ["-c", setup.SAMPLER_CHECK]


def test_both_environments_are_prepared_before_the_long_steps(monkeypatch):
    prepared = []
    monkeypatch.setattr(setup, "ensure_env", lambda work, name, packages: prepared.append(name))
    setup.prepare_workers(setup.Setup(token="hf_x", work="/tmp/x"))
    assert prepared == ["sampler", "voice"]
    source = open(builder.APP_RUNNER, encoding="utf-8").read()
    assert source.index("prepare_workers(setup)") < source.index("download(setup)\n        stage")


def test_copy_loads_its_files_from_its_own_folder(tmp_path, monkeypatch):
    import types
    hub = types.ModuleType("huggingface_hub")  # stand-in: a real call here would mean "went online"

    def online(*args, **kwargs):
        raise AssertionError("tried to download instead of using the folder")

    hub.hf_hub_download = hub.snapshot_download = online
    monkeypatch.setitem(sys.modules, "huggingface_hub", hub)
    # The fifth real run: IndicF5's model.py calls hf_hub_download(config.name_or_path, ...), which
    # refuses a folder path ("Repo id must be in the form ...").
    folder = tmp_path / "model"
    (folder / "checkpoints").mkdir(parents=True)
    (folder / "checkpoints" / "vocab.txt").write_text("a\n")
    (folder / "model.safetensors").write_bytes(b"x")
    (folder / "model.py").write_text(
        "from huggingface_hub import hf_hub_download, snapshot_download\n"
        "def load(config):\n"
        "    vocab = hf_hub_download(config.name_or_path, filename='checkpoints/vocab.txt')\n"
        "    weights = hf_hub_download(config.name_or_path, 'model.safetensors')\n"
        "    root = snapshot_download(config.name_or_path)\n"
        "    return vocab, weights, root\n"
    )
    assert setup.make_local_loadable(str(folder)) == ["model.py"]
    assert setup.make_local_loadable(str(folder)) == []  # once only
    source = (folder / "model.py").read_text()
    ast.parse(source)
    assert "hf_hub_download(config" not in source and "_vokal_fetch(config" in source
    namespace = {}
    exec(compile(source, "model.py", "exec"), namespace)

    class Config:
        name_or_path = str(folder)

    vocab, weights, root = namespace["load"](Config())
    assert vocab == str(folder / "checkpoints" / "vocab.txt")
    assert weights == str(folder / "model.safetensors")
    assert root == str(folder)


def test_download_teaches_the_copy_to_load_from_its_folder():
    import inspect
    source = inspect.getsource(setup.download)
    assert source.index("patch_repo_id(") < source.index("make_local_loadable(setup.model_dir)")
