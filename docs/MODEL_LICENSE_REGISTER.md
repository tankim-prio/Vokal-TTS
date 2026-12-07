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

## Studio models (free Colab notebook, never inside the APK)
| Model | Purpose | Source | Code licence | Weights licence | Commercial OK? | Languages | Size | Runs on | Status |
|---|---|---|---|---|---|---|---|---|---|
| svara-TTS v1 (`kenpath/svara-tts-v1`) | Expressive Bangla + Indian English, emotion tags | huggingface.co/kenpath/svara-tts-v1 | Apache-2.0 (inference code) | Apache-2.0 (model card); Llama-3.2-based — check Llama terms before commercial use | Personal use yes; commercial: verify the base-model terms | 19 Indic incl. Bengali, Indian English | 3 B params, 13.2 GB download (fp32), ~6.6 GB GPU in fp16 | Colab T4 GPU | Tested in Colab 2026-12-06 |
| SNAC 24 kHz (`hubertsiuzdak/snac_24khz`) | Audio decoder for svara-TTS | huggingface.co/hubertsiuzdak/snac_24khz | MIT | MIT | Yes | — | 80 MB | Colab | Tested in Colab 2026-12-06 |
| Whisper large-v3-turbo (`openai/whisper-large-v3-turbo`) | Listening check in Studio "best" quality (picks the clearest take) | huggingface.co/openai/whisper-large-v3-turbo | MIT | MIT | Yes | 99 languages incl. Bengali | 0.8 B params, 1.6 GB | Colab / Kaggle GPU | Tested in Colab 2026-12-06 |
| Chatterbox-Turbo (`ResembleAI/chatterbox-turbo`, code commit `ab55923`) | Expressive US English, sound tags, reference-based voice copy | github.com/resemble-ai/chatterbox | MIT | MIT | Yes (output carries an inaudible PerTh watermark) | English | 350 M params | Colab T4 GPU | Tested in Colab 2026-12-06 |

### Bangla emotion test (`studio/Vokal_Bangla_Emotion_Test.ipynb`, listening test only — not in the app yet)
| Model | Purpose in the test | Source | Code licence | Weights licence | Commercial OK? | Access | Status |
|---|---|---|---|---|---|---|---|
| Indic Parler-TTS (`ai4bharat/indic-parler-tts`) | Bangla emotion described in words (Bengali has official emotion support) | huggingface.co/ai4bharat/indic-parler-tts | Apache-2.0 | Apache-2.0 | Yes | Gated: free Hugging Face token + accept terms | In the test, not yet run on a GPU |
| IndicF5 (`ai4bharat/IndicF5`) | Copies the tone of an emotional Bangla sample | huggingface.co/ai4bharat/IndicF5 | MIT (listed) | MIT listed; see the candidate row below | **Uncertain** — personal use OK | Gated: same token | In the test, not yet run on a GPU |
| OmniVoice (`k2-fsa/OmniVoice`) | Copies the tone of a sample; `[laughter]` `[sigh]` symbols; Bengali listed (≈272 h) | github.com/k2-fsa/OmniVoice | Apache-2.0 | **CC-BY-NC** | **No** — personal testing only | Open | In the test, not yet run on a GPU |
| Chatterbox-Turbo (same commit as above) | Laugh, sigh, crying and other sounds in the Bangla speaker's voice (sound layer) | see above | MIT | MIT | Yes | Open | In the test, not yet run on a GPU |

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
