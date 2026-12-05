# AI model licence register

The app ships a speech **runtime** but no voice model. Voices are files the user imports; each keeps its own licence.
Every row must be completed and verified **before** integration (spec section 33 & 62).

## Runtime and libraries shipped in the app
| Component | Purpose | Source | Licence | Size in APK | Status |
|---|---|---|---|---|---|
| sherpa-onnx 1.13.7 (AAR, SHA-256 `c4ef49e3…8a73c8`) | On-device TTS runtime for VITS/Piper voices | github.com/k2-fsa/sherpa-onnx | Apache-2.0 | JNI ~4.8 MB (arm64) | Integrated — verify on owner's phone |
| ONNX Runtime (inside the AAR) | Neural network inference on CPU | github.com/microsoft/onnxruntime | MIT | ~21.7 MB uncompressed (arm64), compressed in APK | Integrated |
| Apache Commons Compress 1.27.1 | Reads .tar.bz2 / .tar.gz voice packages | commons.apache.org/compress | Apache-2.0 | shrunk by R8 | Integrated |

## Data inside user-imported voice packages (not shipped by the app)
| Item | Licence | Note |
|---|---|---|
| espeak-ng-data | GPL-3.0 (data files) | Comes inside Piper/VITS voice packages; the app reads it from the package and does not redistribute it. |
| Piper voices (rhasspy/piper-voices) | Per voice MODEL_CARD (many CC-BY / public-domain datasets; some non-commercial) | The user is told to check each voice's licence. |
| Meta MMS TTS (e.g. Bengali `vits-mms-ben`) | CC-BY-NC 4.0 | Personal use only — not for commercial use. |
| Owner's own trained voice | Owner's recordings; base checkpoint licence applies | Training notebook planned (free Colab). |

## Candidate models
"Commercial OK" must be confirmed from the official model card AND the weights' training-data terms.

| Model | Purpose | Official source | Code licence | Weights licence | Commercial OK? | Languages | Size / RAM | Android runtime | Status |
|---|---|---|---|---|---|---|---|---|---|
| Qwen3-TTS 1.7B VoiceDesign | Original voice design (EN) | github.com/QwenLM/Qwen3-TTS | Apache-2.0 | Apache-2.0 (per model card) | Likely yes — verify | 10 langs (no Bangla) | TBD | TBD (likely notebook only) | Planned |
| Qwen3-TTS 1.7B Base | Voice cloning (EN) | same | Apache-2.0 | Apache-2.0 | Likely yes — verify | 10 langs | TBD | TBD | Planned |
| Qwen3-TTS 0.6B Base | Low-resource cloning / fine-tune | same | Apache-2.0 | Apache-2.0 | Likely yes — verify | 10 langs | TBD | Candidate for on-device | Planned |
| IndicF5 | Bangla cloning | huggingface.co/ai4bharat/IndicF5 | MIT (listed) | MIT listed; F5-TTS lineage + training data may carry non-commercial terms | **Uncertain** — personal use OK | 11 Indic incl. Bengali | ~0.4B params | ONNX exports exist (community) — verify | Planned |
| DeepFilterNet | Noise reduction | github.com/Rikorose/DeepFilterNet | Verify | Verify | Verify | — | small | Verify | Planned |
| Silero VAD | Speech detection | github.com/snakers4/silero-vad | Verify | Verify | Verify | — | very small | ONNX | Planned |
| SpeechBrain ECAPA-TDNN | Speaker verification | huggingface.co/speechbrain/spkrec-ecapa-voxceleb | Verify | Verify | Verify | — | small | Needs conversion | Planned |
| Whisper (small/base) | Reading-mistake check | github.com/openai/whisper | MIT | MIT | Verify | multilingual (Bangla accuracy to test) | 74M–244M | whisper.cpp / other — verify | Planned |
| Maya 2 Native | Bangla candidate | unknown | — | — | — | — | — | — | Needs research |
