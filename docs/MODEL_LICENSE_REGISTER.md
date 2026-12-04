# AI model licence register

No model is integrated yet. Every row must be completed and verified **before** integration (spec section 33 & 62).
"Commercial OK" must be confirmed from the official model card AND the weights' training-data terms.

| Model | Purpose | Official source | Code licence | Weights licence | Commercial OK? | Languages | Size / RAM | Android runtime | Status |
|---|---|---|---|---|---|---|---|---|---|
| Qwen3-TTS 1.7B VoiceDesign | Original voice design (EN) | github.com/QwenLM/Qwen3-TTS | Apache-2.0 | Apache-2.0 (per model card) | Likely yes — verify | 10 langs (no Bangla) | TBD | TBD (likely notebook only) | Planned (Phase 2) |
| Qwen3-TTS 1.7B Base | Voice cloning (EN) | same | Apache-2.0 | Apache-2.0 | Likely yes — verify | 10 langs | TBD | TBD | Planned |
| Qwen3-TTS 0.6B Base | Low-resource cloning / fine-tune | same | Apache-2.0 | Apache-2.0 | Likely yes — verify | 10 langs | TBD | Candidate for on-device | Planned |
| IndicF5 | Bangla cloning | huggingface.co/ai4bharat/IndicF5 | MIT (listed) | MIT listed; F5-TTS lineage + training data may carry non-commercial terms | **Uncertain** — personal use OK | 11 Indic incl. Bengali | ~0.4B params | ONNX exports exist (community) — verify | Planned |
| DeepFilterNet | Noise reduction | github.com/Rikorose/DeepFilterNet | Verify | Verify | Verify | — | small | Verify | Planned (Phase 5) |
| Silero VAD | Speech detection | github.com/snakers4/silero-vad | Verify | Verify | Verify | — | very small | ONNX | Planned |
| SpeechBrain ECAPA-TDNN | Speaker verification | huggingface.co/speechbrain/spkrec-ecapa-voxceleb | Verify | Verify | Verify | — | small | Needs conversion | Planned |
| Whisper (small/base) | Reading-mistake check | github.com/openai/whisper | MIT | MIT | Verify | multilingual (Bangla accuracy to test) | 74M–244M | whisper.cpp / other — verify | Planned |
| Maya 2 Native | Bangla candidate | unknown | — | — | — | — | — | — | Needs research |
