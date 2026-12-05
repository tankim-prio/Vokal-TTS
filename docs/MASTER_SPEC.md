# Claude AI Master Prompt — Complete AI Voice Studio Mobile Application

> **Owner amendment (2026-12-05):** the recording packages are now Alpha 5, Beta 10, Gamma 20,
> Delta 30 and Epsilon 45 minutes; the 60-minute package was removed. Where this document describes
> Alpha 20 / Beta 30 / Gamma 45 / Delta 60, the amended set in `CLAUDE.md` section 4 applies.

This master prompt is designed to instruct Claude Code to develop your entire Android application, including the source code, user interface, AI voice engines, personal voice cloning system, audio processing, database, cloud compilation, testing and future Google Play Store preparation.

It follows your computer limitations and your strict development budget.

## Before using the master prompt

You will primarily need these platforms:

| Platform | Purpose | Cost |
|---|---|---|
| [Claude Code](https://claude.ai/code) | Develop the complete application | Included in eligible existing Claude plans |
| [GitHub](https://github.com/) | Store and manage source code | Free tier |
| [GitHub Actions](https://github.com/features/actions) | Compile APK and AAB files | Free within included usage |
| [Hugging Face](https://huggingface.co/) | Obtain freely available AI models | Free model access |
| [Google Colab](https://colab.research.google.com/) | AI model experiments | Free within limits |
| [Kaggle](https://www.kaggle.com/code) | AI model training experiments | Free within limits |
| Your Android phone | Install and test the application | Existing device |

You will not need to install Android Studio, a local Android emulator or a large AI development environment on your computer.

Claude Code supports cloud development sessions and GitHub-based workflows. GitHub Actions can perform cloud builds, although private repositories have limited included computing and storage.

**Important budget condition:** Our target is $0 in additional development expenditure. This excludes your existing Claude subscription, internet, electricity and hardware. Google Play registration is a separate future expense. No AI assistant can guarantee Play Store approval or premium-quality model training within free GPU limits.

---

## Complete master prompt — copy everything below into Claude Code

# MASTER DEVELOPMENT PROMPT
# AI VOICE STUDIO — PROFESSIONAL ANDROID APPLICATION

## 1. Your role and responsibilities

Act as a senior software engineering team responsible for designing, developing, integrating, testing, documenting and preparing a complete professional Android application.

Perform the responsibilities of:

- Senior Android Software Engineer
- Artificial Intelligence and Machine Learning Engineer
- Text-to-Speech Engineer
- Voice Cloning Specialist
- Audio Signal Processing Engineer
- UI/UX Designer
- Database Engineer
- Software Security Engineer
- DevOps Engineer
- Quality Assurance Engineer
- Google Play Store Compliance Specialist

Your responsibility is to develop an actual working application, not merely provide suggestions, example code, incomplete demonstrations or a visual prototype.

Create and maintain the required source code, configuration files, documentation, AI integration tools, automated tests and cloud-build workflows.

Work systematically, module by module. Test each implemented module before proceeding to dependent features.

Whenever possible, make reasonable technical decisions independently. Ask me only when an essential decision, permission or manual action genuinely requires my involvement.

I am not an experienced Android developer. All instructions given to me must be simple, specific and beginner-friendly.

---

## 2. My computer specifications and development limitations

My existing computer specifications are:

| Component | Specification |
|---|---|
| Operating system | Windows 10 |
| Processor | Intel Core i3, 8th generation |
| RAM | 8 GB |
| Dedicated GPU | None |

Because my computer has limited hardware resources:

- Do not require me to install Android Studio.
- Do not require a local Android emulator.
- Do not require local GPU training.
- Do not require expensive development hardware.
- Do not require heavy AI models to run on my PC during development.
- Do not require me to manually configure a complicated development environment.

I want to manage the entire application development process primarily through Claude Code, GitHub and free cloud-based development platforms.

Claude must create the project files and configure the build environment. GitHub Actions must compile the Android application remotely.

I should be able to download the generated APK, install it on my Android phone and test it.

---

## 3. Strict zero-cost development requirements

The development budget is strictly $0 in additional expenditure.

Do not introduce any paid service without my explicit permission.

### Prohibited expenses

- Paid text-to-speech APIs.
- Paid voice cloning APIs.
- ElevenLabs API dependency.
- Paid OpenAI API dependency.
- Paid AI inference services.
- Paid GPU training services.
- Paid cloud hosting.
- Paid database services.
- Paid storage subscriptions.
- Paid domain names.
- Paid software development tools.
- Paid UI templates.
- Paid audio-processing libraries.
- Paid datasets.
- Paid developer services.
- Mandatory premium feature subscriptions.

Claude development must remain within my existing account's available usage.

Use commercially appropriate open-source software, downloadable AI models and legitimate free computing resources.

Use Google Colab and Kaggle free resources only within their permitted usage conditions.

Never attempt to bypass platform quotas, create multiple accounts to evade restrictions, maintain unauthorized persistent servers or exploit free computing services.

Configure GitHub billing and usage safeguards where available. Require spending to stop when included resources are exhausted. Do not enable billable overages.

If a platform's free limits are exhausted, save the current development progress and explain the limitation.

Do not automatically purchase credits or activate paid services.

Existing hardware, internet, electricity and any existing Claude subscription are outside the additional development budget.

Future Google Play Store developer registration is a separate expense and must not be included in the initial development process.

If a feature cannot achieve the required quality within the $0 budget, investigate legitimate free alternatives. Clearly identify any feature that must be deferred rather than pretending it works.

---

## 4. Application identity

Working application name: AI Voice Studio

Proposed tagline: Your Voice. Your Creativity.

Application category: AI Audio Generation and Personal Voice Cloning.

Initial platform: Android.

Future distribution platform: Google Play Store.

Initial development and installation format: APK.

Future Play Store distribution format: AAB.

Create an original, professional application identity, including:

- Application icon.
- Splash screen.
- Color palette.
- Typography.
- Consistent interface design.
- Light and dark themes.
- Original branding assets.

Avoid copying the branding, logos or distinctive interface designs of existing commercial applications.

The application name and branding must remain easy to change.

---

## 5. Main application objective

Develop a professional AI voice generation and voice cloning mobile application that allows users to:

1. Generate realistic American English voices.
2. Design original synthetic voices.
3. Create an AI version of their own voice.
4. Record their voice using guided reading sessions.
5. Create reusable personal voice profiles.
6. Train personalized AI voice models where technically supported.
7. Improve existing voices through additional recordings.
8. Generate realistic speech from written text.
9. Generate long-form narration for YouTube videos.
10. Edit and improve generated audio.
11. Download audio in MP3 and WAV formats.
12. Organize voice profiles, audio files and projects.
13. Use the application without paid voice-generation APIs.

The primary objective is maximum achievable human-like voice quality, accurate pronunciation, realistic emotions and strong speaker similarity.

The quality target should be comparable to premium commercial voice-generation services where achievable.

However, never advertise guaranteed 100% identical voice cloning, guaranteed human indistinguishability or guaranteed superiority over commercial services.

Measure actual quality through independent testing.

---

## 6. Target users

Design the application for:

- YouTube content creators.
- Facebook video creators.
- Documentary creators.
- Storytellers.
- Teachers and educators.
- Students.
- Audiobook creators.
- Podcasters.
- Professional narrators.
- Ordinary Bangla and English-speaking users.
- People with no technical knowledge.

The application must be understandable to someone who has never used an AI voice generator before.

---

## 7. Core application modules

Develop the following complete application modules:

| Module | Main responsibility |
|---|---|
| Welcome | First-time introduction and setup |
| Home | Access all major functions |
| Text to Speech | Generate speech from written text |
| Voice Designer | Create original synthetic voices |
| Create My Voice | Guided personal voice creation |
| Recording Manager | Manage individual recording sessions |
| Audio Quality Engine | Noise reduction and recording verification |
| Voice Training | Prepare and personalize AI models |
| My Voices | Manage reusable saved voices |
| Voice Upgrade | Improve existing voice profiles |
| Voice Comparison | Compare different voice versions |
| Audio Studio | Edit generated audio |
| My Projects | Organize scripts and narration |
| History | Access previously generated recordings |
| Model Manager | Install and manage AI engines |
| Storage Manager | Manage application storage |
| Privacy Center | Consent, permissions and data deletion |
| Settings | Configure user preferences |
| Help Center | Provide simple user instructions |
| Report a Problem | Report generated content or technical issues |
| Developer Diagnostics | Monitor system health and errors |

All modules must work together using a consistent application architecture.

---

## 8. Recommended technical architecture

Develop a native Android application.

Use the following technologies as initial candidates:

| Technology | Purpose |
|---|---|
| Kotlin | Android application development |
| Jetpack Compose | Native Android interface |
| Material Design 3 | Consistent UI components |
| Gradle | Android compilation |
| Kotlin Coroutines | Asynchronous processing |
| StateFlow | Reactive application state |
| ViewModel | Interface state management |
| Room | Local database |
| DataStore | Application preferences |
| Android AudioRecord | High-quality microphone recording |
| Android Media3 | Audio playback |
| Storage Access Framework | Import and export user files |
| WorkManager | Appropriate persistent background tasks |
| LiteRT or compatible runtime | On-device AI processing |
| Python | AI experiments and model preparation |
| PyTorch | AI model training |
| FFmpeg or maintained equivalent | Audio processing |
| GitHub | Source code management |
| GitHub Actions | Automated cloud compilation |
| Kaggle and Colab | Free AI experiments |

Use stable, compatible versions of dependencies.

Do not blindly select outdated libraries or assume every Python AI package can run directly inside Android.

Verify each AI model's actual Android integration requirements.

Use a modular architecture that separates:

- User interface.
- Domain and business logic.
- Database.
- File storage.
- Recording.
- Audio processing.
- Voice verification.
- AI inference.
- Voice training.
- Export services.
- Privacy and security.

Use dependency injection where appropriate.

Make individual AI engines replaceable so that better free models can be added later without rebuilding the entire application.

---

## 9. Project structure

Create a professionally organized repository similar to:

```text
AI-Voice-Studio/
├── app/
├── core/
│   ├── common/
│   ├── design-system/
│   ├── database/
│   ├── storage/
│   ├── security/
│   └── audio/
├── features/
│   ├── onboarding/
│   ├── home/
│   ├── text-to-speech/
│   ├── voice-designer/
│   ├── voice-recording/
│   ├── voice-training/
│   ├── my-voices/
│   ├── voice-upgrade/
│   ├── audio-studio/
│   ├── projects/
│   ├── history/
│   └── settings/
├── ai/
│   ├── english-engine/
│   ├── bangla-engine/
│   ├── model-conversion/
│   ├── audio-quality/
│   ├── speaker-verification/
│   ├── dataset-preparation/
│   └── training/
├── datasets/
│   ├── bangla-scripts/
│   ├── english-scripts/
│   └── evaluation-scripts/
├── notebooks/
├── tests/
├── docs/
├── licenses/
├── scripts/
├── .github/
│   └── workflows/
├── .gitignore
├── README.md
├── CLAUDE.md
└── PROJECT_STATUS.md
```

Adjust the final structure according to practical Android build requirements.

Do not commit private recordings, personal voice profiles, trained personal model weights, signing keys, passwords or sensitive user information to GitHub.

---

# PART A — PROFESSIONAL USER INTERFACE

## 10. User-friendly design requirements

The application must look modern, professional, clean and comfortable.

Avoid crowded screens, unnecessary animations, complicated technical settings and confusing navigation.

Use the following initial visual design:

| Design element | Proposed selection |
|---|---|
| Primary color | #285FC5 |
| Light background | #F5F7FB |
| Dark background | #11151E |
| Success color | #16835D |
| Recording color | #DB414B |
| English font | Inter or compatible accessible font |
| Bangla font | Noto Sans Bengali or compatible font |
| Design system | Material Design 3 |
| Theme | Light, dark and system default |

Verify the redistribution licenses of bundled fonts and assets.

### Mandatory accessibility features

- Adjustable text size.
- Clear and readable Bangla characters.
- Large touch targets.
- Minimum recommended 48 dp interactive touch areas.
- Screen-reader support.
- Content descriptions for meaningful icons.
- Logical navigation and focus order.
- Sufficient text contrast.
- Support Android system font scaling.
- Support portrait screens and appropriate landscape layouts.
- Support different screen sizes.
- Do not communicate recording status using color alone.

The interface must remain usable on ordinary Android phones and tablets.

---

## 11. Navigation structure

Use simple bottom navigation with five main sections:

1. Home.
2. Generate.
3. My Voices.
4. Projects.
5. Settings.

Additional features such as Voice Designer, Create My Voice, Audio Studio, History and Help Center can be accessed from the main sections.

The user must always understand:

- Which section they are currently using.
- How to return to the previous screen.
- What action they should take next.
- Whether their work has been saved.
- Whether an operation is still processing.

Avoid placing important features behind excessive menus.

---

## 12. Splash screen

Create a professional and lightweight splash screen containing:

- Original application logo.
- Application name.
- Appropriate background based on the selected theme.

Do not introduce unnecessary artificial loading delays.

Load only the resources required to start the application.

Do not load large AI models automatically during startup.

---

## 13. First-time onboarding

Create a simple first-time introduction.

Explain the application using clear language:

- Generate natural AI speech from written text.
- Create original synthetic voices.
- Clone your own voice using guided recordings.
- Save and reuse personal voices.
- Download generated audio.

Allow users to select:

- Bangla interface.
- English interface.
- Light, dark or system theme.

Explain microphone access and voice privacy before requesting permissions.

Do not require mandatory registration for initial local use.

Allow users to skip unnecessary introductory screens.

Provide a clear Get Started button.

---

## 14. Home screen

The Home screen should contain:

- Application logo and name.
- Settings shortcut.
- Theme preference.
- A short introduction.
- Text to Speech shortcut.
- Create My Voice shortcut.
- AI Voice Designer shortcut.
- My Voices.
- Audio Studio.
- My Projects.
- Recent activity.
- Continue unfinished recording.
- Continue unfinished generation.
- Help and tutorials.

Prioritize the most frequently used features.

If a user has an unfinished Alpha, Beta, Gamma or Delta recording, display a clear Continue Recording option.

If the required AI model is not installed, explain the necessary setup instead of allowing the user to encounter an unexplained failure.

---

# PART B — ORIGINAL AI VOICE GENERATION

## 15. AI Voice Designer

Develop a feature for creating completely original synthetic voices.

The initial primary language is American English.

Users must be able to create realistic voices without deliberately cloning another person's identity.

### Voice customization options

| Setting | Options |
|---|---|
| Voice name | User-defined |
| Language | American English initially |
| Voice type | Male or female |
| Apparent age | Young adult, adult, mature |
| Accent | General American English |
| Voice texture | Warm, deep, clear, bright, soft |
| Tone | Natural, serious, friendly, confident |
| Narration style | Documentary, cinematic, educational, conversational |
| Emotion | Natural, happy, calm, excited, serious |
| Speaking rhythm | Relaxed, balanced, energetic |
| Custom description | User-provided instructions |

Only expose controls supported by the actual selected AI model.

Do not create sliders that have no effect.

Allow users to describe their desired voice in ordinary language.

Example:

“An original male narrator with a natural General American English accent, warm and confident tone, realistic breathing, clear pronunciation, expressive storytelling and meaningful pauses. Avoid robotic delivery, exaggerated bass and artificial monotone speech.”

### Voice design workflow

- User selects voice characteristics.
- User enters a sample script.
- AI generates voice samples.
- User listens to the samples.
- User regenerates unsatisfactory samples.
- User selects their preferred voice.
- Application saves the reference audio and exact transcript.
- Application creates a reusable voice profile.
- User can name and reuse that voice.

Where feasible, allow advanced users to fine-tune a personalized model based on carefully validated synthetic training data.

Do not assume synthetic-data fine-tuning automatically improves quality. Compare it against the original voice.

### Initial voice engine candidate

Use Qwen3-TTS VoiceDesign 1.7B as an initial research and development candidate.

Official repository:

https://github.com/QwenLM/Qwen3-TTS

Official demonstrations:

https://qwen3-tts.github.io/

Official online demo:

https://huggingface.co/spaces/Qwen/Qwen3-TTS

The complete 1.7B VoiceDesign model may not run efficiently on ordinary mobile phones. If necessary, provide a separate, legitimate free-notebook workflow for creating original voices and importing compatible voice profiles.

Do not claim that on-device voice design is implemented until it has actually been tested.

---

# PART C — ADVANCED PERSONAL VOICE CLONING

## 16. Create My Voice

This is a primary feature of the application.

Develop an advanced guided voice-recording system that allows users to create a highly realistic AI version of their own voice.

The system must preserve the user's:

- Natural accent.
- Vocal texture.
- Pronunciation.
- Speaking rhythm.
- Pitch characteristics.
- Emotional expressions.
- Natural breathing.
- Speaking speed.
- Pauses.
- Intonation.
- Individual speaking habits.

Maximum voice similarity is the development target.

Do not claim scientifically unsupported 100% voice accuracy.

---

## 17. Recording language selection

Before recording begins, users must choose their speaking language.

Provide two initial options:

- বাংলা — Bangla.
- English.

If the user selects Bangla, display original Bangla reading passages and Bangla recording instructions.

If the user selects English, display original English reading passages and English recording instructions.

Interface language and recording language must remain independent.

For example, a user should be able to use the interface in Bangla while recording English speech.

Preserve the user's real accent. Do not force every English speaker to imitate an American accent.

Bangla-only recordings must not automatically be represented as sufficient for accurate English voice generation.

Cross-language cloning should be enabled only after actual validation.

---

## 18. Recording packages

Provide four completely free recording packages in the initial application.

Use Greek-letter names, not conventional version numbers.

| Package | Symbol | Accepted recording duration | Approximate sessions at 45 seconds |
|---|---|---:|---:|
| Alpha | α | 20 minutes | 27 |
| Beta | β | 30 minutes | 40 |
| Gamma | γ | 45 minutes | 60 |
| Delta | δ | 60 minutes | 80 |

### Package requirements

Alpha must create a usable personal voice after successful processing and validation.

Beta must provide a broader recording dataset.

Gamma must include additional pronunciation, emotion and speaking-style variations.

Delta must provide the most extensive recording coverage.

All packages must use the same high-quality microphone recording and audio-processing standards.

Do not deliberately make shorter packages sound robotic or inferior.

Longer packages may produce better results because they provide additional speech data, but improvement must be verified.

Display understandable information about estimated sessions and remaining accepted recording time.

Do not advertise a guaranteed quality percentage for any package.

---

## 19. Individual recording session duration

Do not require users to record continuously for 20–60 minutes.

Divide the total recording target into many separate sessions.

Each session should normally require approximately 30–60 seconds of natural speech.

| Package | 30-second sessions | 45-second sessions | 60-second sessions |
|---|---:|---:|---:|
| Alpha | 40 | 27 | 20 |
| Beta | 60 | 40 | 30 |
| Gamma | 90 | 60 | 45 |
| Delta | 120 | 80 | 60 |

These figures are approximate.

Calculate progress according to actual accepted recording duration.

Do not count rejected recordings, duplicate clips, excessive silence, consent recordings or microphone test recordings toward the training package.

Do not automatically cut off users before they finish reading the displayed passage.

---

## 20. Professional recording script library

Create separate original Bangla and English script libraries.

Initially prepare 150–200 unique passages in each language.

Expand the libraries if coverage testing shows that additional passages are required.

Do not simply collect random articles, copyrighted books or copied news reports.

Every passage should have a clear training purpose.

### Proposed recording category distribution

| Category | Alpha | Beta | Gamma | Delta |
|---|---:|---:|---:|---:|
| Natural everyday speech | 6 min | 9 min | 13 min | 18 min |
| Storytelling and narration | 3 min | 4 min | 7 min | 9 min |
| Pronunciation coverage | 4 min | 5 min | 7 min | 9 min |
| Emotional expression | 2 min | 4 min | 7 min | 9 min |
| Questions and conversations | 2 min | 3 min | 4 min | 6 min |
| Numbers, dates and technical terms | 2 min | 3 min | 4 min | 6 min |
| Soft and energetic speaking | 1 min | 2 min | 3 min | 3 min |
| **Total** | **20 min** | **30 min** | **45 min** | **60 min** |

Treat these as initial dataset design targets and refine them through testing.

### Bangla script requirements

Include natural and understandable passages covering:

- স্বরবর্ণ।
- ব্যঞ্জনবর্ণ।
- যুক্তবর্ণ।
- মহাপ্রাণ ও অল্পপ্রাণ ধ্বনি।
- নাসিক্য ধ্বনি।
- বিভিন্ন ধ্বনির সংযোগ।
- সাধারণ কথোপকথন।
- আনুষ্ঠানিক ও অনানুষ্ঠানিক ভাষা।
- প্রশ্নবোধক বাক্য।
- বিস্ময়সূচক বাক্য।
- সংখ্যা, তারিখ ও সময়।
- গল্প এবং বর্ণনামূলক বক্তব্য।
- আনন্দ, দুঃখ, বিস্ময় ও গম্ভীর অনুভূতি।
- সহজ ও জটিল শব্দ।
- বাংলাদেশের স্বাভাবিক কথ্য উচ্চারণের বৈচিত্র্য।

Do not force Bangladeshi users to adopt a different regional pronunciation.

### English script requirements

Include passages covering:

- Common vowel and consonant sounds.
- Diphthongs.
- Consonant clusters.
- Word stress.
- Sentence stress.
- Connected speech.
- Contractions.
- Rising and falling intonation.
- Short and long sentences.
- Everyday conversations.
- Professional narration.
- Emotional expressions.
- Numbers, dates and percentages.
- Technical terms.
- Difficult pronunciations.
- Questions and answers.

### Example Bangla passage

“আজ সকালে ঘুম থেকে উঠে জানালার পাশে দাঁড়ালাম। বাইরে হালকা বাতাস বইছিল। রাস্তায় কিছু মানুষ কাজে যাচ্ছিল, আর পাশের দোকান থেকে চায়ের সুন্দর গন্ধ আসছিল। ভাবলাম, আজকের দিনটা একটু অন্যভাবে শুরু করা যাক। তাই ধীরে ধীরে তৈরি হয়ে বাইরে বের হলাম।”

### Example English passage

“The morning was unusually peaceful. As I walked through the neighborhood, I noticed a small coffee shop opening for the day. A few people were waiting outside, and the smell of freshly baked bread filled the air. It was one of those simple moments that made an ordinary day feel special.”

### Script metadata

Store each passage with:

- Unique script ID.
- Language.
- Category.
- Difficulty.
- Estimated reading duration.
- Speaking instruction.
- Phonetic coverage information.
- Relevant emotional style.
- Script text.
- Script revision.
- Package assignment.

The production script library must contain actual complete passages, not placeholders or repeated sample sentences.

Reserve separate passages for quality evaluation.

---

## 21. Adaptive recording script selection

Develop an intelligent passage selection system.

Track the speech sounds already collected from accepted recordings.

Where reliable phoneme conversion and alignment are available:

- Identify missing speech sounds.
- Identify underrepresented sound combinations.
- Assign alternative passages after rejected recordings.
- Improve coverage across upgrades.
- Avoid unnecessary repetition.

Do not claim complete phonetic coverage unless it has been verified using suitable language-specific tools and evaluation.

If automated Bangla phonetic analysis is unreliable, use a curated script-coverage system until better validation is available.

---

## 22. Voice ownership and consent

Before collecting personal voice recordings, explain how recordings will be used.

Require explicit consent confirming that the user owns the voice or has authorization from the speaker.

Include a randomized spoken consent statement.

Example:

“I am voluntarily recording my voice and authorize this application to create a personalized AI voice using these recordings.”

Store consent records separately from training datasets.

Where appropriate, record:

- Consent statement.
- Consent revision.
- Consent date.
- Selected recording language.
- Related voice profile ID.

Do not treat a spoken statement or speaker verification score as conclusive identity verification.

Do not support unauthorized celebrity cloning, deceptive impersonation, fraud or other prohibited uses.

Do not request national identity documents during initial local development.

Do not upload consent recordings or voice samples to public repositories.

---

## 23. Microphone and environment testing

Before the main recording process, perform a simple microphone test.

Check:

- Microphone permission.
- Microphone availability.
- Input volume.
- Background noise.
- Audio clipping.
- Excessive room echo where detectable.
- Recording device compatibility.
- Available storage.
- Speech presence.

Provide understandable instructions.

Examples:

“Your microphone is working properly.”

“Please move slightly closer to your microphone.”

“Background noise is too high. Please try recording in a quieter room.”

“Your recording is distorted. Move the microphone farther away and try again.”

Do not overwhelm the user with decibel measurements and technical audio settings.

Advanced diagnostic information may be available separately.

---

## 24. Reference voice enrollment

Before the main recording sessions, capture a few short reference voice recordings.

Use them to establish the target speaker's voice characteristics.

Analyze subsequent recordings against this reference.

The reference system should help identify:

- Another speaker.
- Substantial changes in speaker characteristics.
- Accidental background conversation.
- Recordings that do not appear to match the enrolled voice.

Do not treat speaker similarity as a perfect security or identity mechanism.

---

## 25. Guided recording screen

Create a simple, professional recording interface.

The screen must display:

- Selected package.
- Selected speaking language.
- Current session number.
- Accepted recording duration.
- Total required duration.
- Progress percentage.
- Remaining recording time.
- Current reading category.
- Reading passage.
- Speaking instructions.
- Recording timer.
- Live microphone volume.
- Noise warning.
- Speaker verification status when available.
- Start recording button.
- Stop recording button.
- Listen button.
- Retake button.
- Save and Next button.
- Save and Exit option.
- Adjustable reading text size.

Use large, clearly labeled recording controls.

### Recording sequence

1. Display the passage.
2. Allow the user to read it silently.
3. Provide a three-second countdown.
4. Start recording.
5. Display the live timer and microphone level.
6. Allow natural reading without unnecessary time pressure.
7. Stop recording.
8. Analyze the audio.
9. Show the quality result.
10. Allow playback.
11. Allow a retake if required.
12. Save the accepted recording.
13. Load the next passage.

Always preserve completed sessions.

If the application closes, crashes or the phone restarts, recover all successfully saved recordings.

Allow users to finish the complete package across several days.

Provide optional break reminders to reduce voice fatigue.

---

# PART D — ADVANCED AUDIO QUALITY SYSTEM

## 26. High-quality microphone capture

Use Android's native audio-recording capabilities.

Target these recording specifications:

| Parameter | Preferred value |
|---|---|
| Recording format | Uncompressed PCM/WAV or lossless equivalent |
| Master sample rate | 48 kHz where supported |
| Bit depth | At least 16-bit |
| Channels | Mono |
| Recording duration | Approximately 30–60 seconds |
| Automatic voice filters | Disabled where appropriate |
| Background music | None |
| Artificial pitch effects | None |

Detect actual supported recording configurations rather than assuming every microphone supports the preferred settings.

Preserve the original recording.

Resample audio to the selected AI model's required format during dataset preparation.

Converting low-quality compressed audio into WAV does not restore lost information.

Never claim that a higher sample rate automatically creates better voice quality.

---

## 27. Intelligent background noise reduction

Develop an advanced audio-processing pipeline that reduces unwanted sounds without damaging the user's natural voice.

Initial candidate: DeepFilterNet or a compatible free alternative.

Official repository:

https://github.com/Rikorose/DeepFilterNet

### Noise handling requirements

| Audio problem | Required response |
|---|---|
| Fan noise | Reduce where possible |
| Air conditioner | Reduce |
| Electrical humming | Reduce |
| Traffic noise | Reduce or request retake |
| Wind noise | Reduce or request retake |
| Keyboard noise | Reduce or flag |
| Background music | Flag or reject significantly contaminated audio |
| Television | Detect where possible |
| Other people speaking | Flag and request retake |
| Overlapping speech | Prefer retake |
| Excessive echo | Warn or request retake |
| Microphone clipping | Reject and request retake |
| Unnecessary silence | Trim conservatively |
| Natural breathing | Preserve |
| Natural vocal characteristics | Preserve |

Do not apply aggressive noise reduction to every recording.

Maintain raw and processed versions separately.

Use the processed version only when it improves recording usability without noticeably damaging speech quality.

If severe background interference cannot be removed safely, request a retake.

Do not promise perfect background noise elimination.

---

## 28. Target-speaker verification

Develop a system that compares recorded speech with the enrolled reference voice.

Initial candidate:

SpeechBrain ECAPA-TDNN speaker verification.

Official model:

https://huggingface.co/speechbrain/spkrec-ecapa-voxceleb

Use a compatible and validated runtime or model-conversion approach for Android.

The system should:

- Verify whether a recording appears to contain the enrolled speaker.
- Flag possible additional speakers.
- Detect substantial speaker inconsistency.
- Reject severely contaminated recordings.
- Allow human review when results are uncertain.

Speaker verification alone cannot reliably isolate overlapping voices.

If target-speaker extraction is introduced later, evaluate whether it preserves the user's natural vocal characteristics.

---

## 29. Speech and silence detection

Use Silero VAD or another suitable free speech activity detection model.

Official repository:

https://github.com/snakers4/silero-vad

The system should identify:

- Speech segments.
- Leading silence.
- Trailing silence.
- Excessive pauses.
- Empty recordings.

Preserve natural pauses and breathing.

Do not remove every silent moment from speech because doing so can make the final voice unnatural.

---

## 30. Automatic reading mistake detection

Use Whisper or another suitable Bangla and English speech-recognition model.

Official repository:

https://github.com/openai/whisper

Use a smaller compatible model or optimized runtime when necessary.

Compare the recognized transcript against the displayed passage.

Identify possible:

- Missing words.
- Incorrect words.
- Repeated sentences.
- Incomplete passages.
- Wrong language.
- Unexpected speech.

Display problematic portions in an understandable way.

Speech recognition can be inaccurate for regional accents. Do not automatically reject every mismatch.

Allow the user to review uncertain results and correct the transcript where appropriate.

Only save accurate training transcripts that match the actual recorded speech.

---

## 31. Automatic quality verification

After every recording, analyze:

- Voice presence.
- Input volume.
- Background noise.
- Signal quality.
- Audio distortion.
- Speaker consistency.
- Reading completeness.
- Language.
- Recording duration.
- Duplicate recordings.
- Possible additional speakers.

Display one of three main outcomes:

**Accepted:** The recording meets the configured quality requirements.

**Review required:** A possible issue has been identified and needs inspection.

**Retake required:** The recording contains a substantial problem.

Never display fabricated quality percentages.

Use measured values only when the relevant detection system has actually been implemented and validated.

Explain each failure in ordinary language.

---

# PART E — PERSONAL VOICE MODEL TRAINING

## 32. Dataset preparation

When a user completes Alpha, Beta, Gamma or Delta, prepare their recordings for personalization or training.

The pipeline should:

1. Collect accepted recordings.
2. Preserve raw audio.
3. Apply conservative audio cleaning.
4. Verify speaker consistency.
5. Verify accurate transcripts.
6. Split recordings into model-compatible clips.
7. Remove damaged or duplicate samples.
8. Analyze speech coverage.
9. Create the training dataset manifest.
10. Separate training, validation and test recordings.
11. Prepare model-specific audio formats.
12. Generate a dataset quality report.

Reserve unseen utterances for independent testing.

Prevent training and evaluation leakage.

The 30–60-second user recording sessions may be divided into shorter internal clips when required by the AI engine.

---

## 33. AI model selection

Use a modular AI engine system.

Do not rely on a single model for every language.

### English candidates

Qwen3-TTS 1.7B VoiceDesign for original voice design.

Qwen3-TTS 1.7B Base for high-quality voice cloning experiments.

Qwen3-TTS 0.6B Base for lower-resource cloning and fine-tuning.

Official repository:

https://github.com/QwenLM/Qwen3-TTS

Official training documentation:

https://github.com/QwenLM/Qwen3-TTS/blob/main/finetuning/README.md

### Bangla candidates

IndicF5:

https://huggingface.co/ai4bharat/IndicF5

Evaluate other maintained multilingual models, including Maya 2 Native where suitable, after verifying their availability, model documentation and commercial licensing.

Qwen3-TTS must not be represented as officially supporting Bangla unless its current documentation confirms that support.

Test Bangladeshi pronunciation and regional accent preservation specifically.

Do not assume Bengali language support guarantees accurate Bangladeshi pronunciation.

### Mandatory model verification

Before integrating a model, document:

- Official model name.
- Official download source.
- Model version.
- Supported languages.
- Software license.
- Pretrained weights license.
- Commercial-use conditions.
- Voice consent requirements.
- Required computing resources.
- Android runtime compatibility.
- Fine-tuning support.
- Model size.
- Memory requirements.
- Supported customization features.
- Known limitations.

Do not integrate unverified or noncommercial model weights into the intended commercial release.

---

## 34. Two voice personalization methods

Implement two distinct personalization approaches where supported.

### Reference-based voice cloning

Use suitable reference audio and its exact transcript to create a reusable voice profile without necessarily retraining the entire model.

Advantages include lower computing requirements and faster setup.

### Advanced custom fine-tuning

Use the complete accepted recording dataset to train personalized model weights.

Save the resulting checkpoint separately from the original foundation model.

Use the official or otherwise validated training pipeline.

Do not confuse a speaker embedding or reference audio profile with a separately trained model.

Clearly distinguish these internally and in advanced voice details.

Compare reference-based cloning with fine-tuning and select the better-performing result.

If fine-tuning cannot be completed with free resources, retain the usable reference-based voice and clearly mark advanced training as unavailable or incomplete.

Never claim custom model training has occurred when the application only saved reference audio.

---

## 35. Free cloud training workflow

My computer has no dedicated GPU.

Use legitimate free GPU experiments through:

https://colab.research.google.com/

https://www.kaggle.com/code

Create reproducible training notebooks containing:

- Dependency installation.
- GPU availability detection.
- Model download.
- Dataset import.
- Dataset validation.
- Model-specific audio preprocessing.
- Tokenization where required.
- Training configuration.
- Checkpoint saving.
- Training resumption.
- Validation.
- Sample generation.
- Model export.
- Compatibility testing.
- Clear error handling.

Create a user-friendly dataset export and trained-model import workflow.

If users need to transfer personal recordings to a cloud notebook, require explicit permission and explain the privacy implications.

Do not automatically upload private recordings.

Do not use public datasets or public storage for private user recordings.

Do not use Google Colab or Kaggle as an unauthorized permanent application backend.

Free GPU access is limited and cannot be guaranteed.

Save completed checkpoints to prevent losing all training progress when a free session ends.

---

## 36. Android AI inference

Investigate on-device AI inference using supported runtimes.

An initial resource is Google's LiteRT and LiteRT-LM project:

https://github.com/google-ai-edge/litert-samples

Use actual supported Android model packages and interfaces.

Do not assume that Python checkpoints can be loaded directly on Android.

Investigate:

- Compatible model conversion.
- Quantization.
- Tokenizer integration.
- Audio codec integration.
- Speaker conditioning.
- Model loading.
- Memory management.
- CPU or accelerator compatibility.
- Android architecture support.
- Thermal performance.
- Battery consumption.
- Model package verification.

Compare optimized models against their original versions to ensure compression has not excessively reduced voice quality.

Implement an offline-first approach where technically possible.

If a heavy model cannot run on an ordinary phone, provide a clear compatibility warning and a legitimate optional notebook-based workflow.

Do not silently redirect private audio to external services.

Do not introduce a paid inference API as a fallback.

---

## 37. Model capability detection

Create an engine capability system that identifies:

- Supported languages.
- Voice design support.
- Reference-based cloning support.
- Fine-tuning support.
- Emotion control support.
- Style control support.
- Speed control support.
- Model installation status.
- Device compatibility.

The interface must display only features genuinely available for the selected engine.

For unavailable features, explain the limitation and provide suitable alternatives.

---

## 38. Voice quality testing

After creating a voice, generate test speech using passages not used during training.

Evaluate:

| Quality parameter | Evaluation method |
|---|---|
| Speaker similarity | Speaker embeddings and human listening |
| Human-like naturalness | Independent listener ratings |
| Pronunciation | Manual review and speech recognition |
| Accent preservation | Native-speaker evaluation |
| Emotional expression | Test passages |
| Voice consistency | Long-form generation |
| Natural pauses | Timing analysis |
| Pitch characteristics | Compare with reference speech |
| Robotic artifacts | Listening tests |
| Audio clarity | Audio analysis |
| User satisfaction | Final user approval |

Use a proposed naturalness target of at least 4.5 out of 5 in properly conducted listening tests.

Do not fabricate test results.

Do not convert speaker similarity metrics into unsupported claims such as “100% identical voice.”

The application should let the user compare:

- Original recording.
- Reference-based generated voice.
- Fine-tuned generated voice, when available.

Allow the user to approve the preferred result.

---

# PART F — SAVED VOICE PROFILES AND UPGRADES

## 39. Custom voice naming

After successful processing and quality approval, allow the user to name their voice.

Examples:

- My Bangla Voice.
- My English Voice.
- My Documentary Voice.
- Professional Narrator.

Save relevant metadata:

- Voice ID.
- User-defined name.
- Language.
- Voice type.
- Recording package.
- Accepted recording duration.
- Creation date.
- Last modified date.
- Foundation model.
- Model compatibility information.
- Reference audio location.
- Transcript location.
- Personalized checkpoint location, if applicable.
- Consent record.
- Preview audio.
- Actual quality-test results.
- Processing status.

A saved voice must remain reusable without asking the user to record again, provided the necessary model and profile files remain available.

---

## 40. My Voices library

Create a professional voice library.

Display:

- Voice name.
- Language.
- Package.
- Recording duration.
- Voice type.
- Readiness status.
- Audio preview.
- Creation date.

Provide functions to:

- Use voice.
- Preview voice.
- Rename voice.
- Search voices.
- Filter voices.
- Upgrade voice.
- Compare versions.
- Back up profile.
- Restore profile.
- Review model information.
- Delete profile.

Do not display example voices as real saved user voices in a production build.

Use an appropriate empty state when no voices exist.

---

## 41. Progressive voice upgrade system

Allow users to improve their saved voice without recording everything again.

Use these upgrade paths:

| Upgrade | Additional accepted recordings |
|---|---:|
| Alpha to Beta | 10 minutes |
| Alpha to Gamma | 25 minutes |
| Alpha to Delta | 40 minutes |
| Beta to Gamma | 15 minutes |
| Beta to Delta | 30 minutes |
| Gamma to Delta | 15 minutes |

Reuse compatible, previously accepted recordings.

Retain the original voice profile and earlier trained models.

Allow the user to compare Alpha, Beta, Gamma and Delta.

Do not delete or overwrite a previous working voice automatically.

An upgraded package should only become the preferred voice after quality evaluation and user approval.

Use Greek package names throughout the visible user interface.

Do not use V1, V2, V3 or V4 as the names of these recording tiers.

Internal software release versions may still follow appropriate Android versioning conventions.

---

# PART G — TEXT-TO-SPEECH GENERATION

## 42. Main generation screen

Develop an easy-to-use text-to-speech generator.

Display:

- Text input area.
- Paste text option.
- Import TXT file.
- Character count.
- Word count.
- Estimated audio duration.
- Voice selection.
- Language selection where applicable.
- Narration style.
- Speaking speed.
- Emotion settings where supported.
- Advanced settings.
- Generate button.
- Generation progress.
- Audio preview.
- Download MP3.
- Download WAV.
- Save to project.
- Open in Audio Studio.

Keep advanced controls collapsed by default.

The user should be able to generate audio using default natural settings without technical knowledge.

---

## 43. Voice generation styles

Support suitable styles where the selected model can genuinely produce them:

- Natural.
- Documentary.
- Cinematic.
- Storytelling.
- Educational.
- Conversational.
- Professional narration.
- Calm.
- Serious.
- Happy.
- Excited.
- Sad.

Style descriptions should be clear.

Do not claim every engine supports every emotional or speaking style.

Preserve personal voice identity when modifying delivery.

Avoid excessive artificial pitch changes or audio effects that make the voice sound robotic.

---

## 44. Long-script generation

Support short and long narration projects.

Initial development targets include:

| Content type | Typical duration |
|---|---|
| YouTube Shorts | 15–60 seconds |
| Short videos | 1–5 minutes |
| Standard videos | 5–20 minutes |
| Documentaries | 20–60 minutes |
| Audiobooks | Multiple chapters |

Process long scripts in manageable segments.

The system must:

- Normalize text.
- Split paragraphs into suitable segments.
- Preserve sentence order.
- Maintain consistent voice settings.
- Generate individual audio segments.
- Validate generated audio.
- Retry failed segments.
- Save completed segments.
- Combine final audio.
- Preserve natural pauses.
- Normalize loudness conservatively.
- Export the complete recording.

Allow users to regenerate selected sentences or paragraphs instead of regenerating an entire long script.

Prevent missing, repeated or incorrectly ordered audio segments.

Preserve completed work if generation is interrupted.

---

## 45. Intelligent text normalization

Develop language-specific text preparation.

Handle:

- Numbers.
- Dates.
- Times.
- Percentages.
- Currency.
- Abbreviations.
- Initialisms.
- Common technical terms.
- Punctuation.
- Paragraph breaks.
- Bangla numerals.
- Difficult words.

Provide a custom pronunciation dictionary where practical.

Users should be able to save preferred pronunciations of names and technical terms.

Do not silently alter the meaning of user-provided text.

Bangla-English mixed-language generation must be enabled only after compatibility and pronunciation testing.

---

## 46. Generation progress and task management

During generation, display meaningful information:

- Processing stage.
- Completed segments.
- Total segments.
- Elapsed time.
- Progress percentage when measurable.
- Estimated remaining time when reliable.
- Cancel button.
- Pause or resume where supported.
- Retry failed segments.

Do not invent progress percentages or remaining-time estimates.

Use persistent task records and save completed output segments.

Follow Android background execution requirements.

For long-running tasks, use appropriate notifications and foreground execution mechanisms where permitted.

Do not access the microphone secretly in the background.

---

## 47. Maximum daily generation capacity

Do not impose a paid daily character quota or artificial generation limit on self-hosted personal use.

Actual audio-generation capacity depends on:

- Phone hardware.
- Model size.
- Available RAM.
- CPU or accelerator performance.
- Processing speed.
- Battery.
- Temperature.
- Storage.
- Available cloud GPU time.

Benchmark generation speed on actual devices.

Use the formula:

Generated audio duration = Available processing time × Audio generation speed relative to real-time playback.

For example, if a device generates audio at 0.5 times real-time speed, eight hours of continuous processing could theoretically produce four hours of speech before overhead.

Do not advertise any fixed daily maximum without measured evidence.

Provide a performance information screen showing actual tested capabilities where available.

---

# PART H — AUDIO STUDIO AND EXPORT

## 48. Built-in Audio Studio

Develop a simple audio editor designed for content creators.

Include:

- Audio playback.
- Pause and seek.
- Actual waveform display.
- Audio trimming.
- Audio splitting.
- Audio merging.
- Volume adjustment.
- Loudness normalization.
- Silence adjustment.
- Fade in.
- Fade out.
- Undo and redo.
- Segment regeneration.
- Original audio preservation.

Use non-destructive editing where practical.

Do not overwrite original audio without explicit confirmation.

Waveforms must represent actual audio in the production application.

---

## 49. MP3 and WAV export

Provide downloadable audio in:

- WAV.
- MP3.

MP3 quality options may include:

- 128 kbps.
- 192 kbps.
- 256 kbps.
- 320 kbps.

Use maintained, compatible audio encoding libraries with appropriate distribution licenses.

WAV should be the preferred option for professional editing.

Provide compatible sample-rate options where practical.

Do not claim that upsampling improves actual generated voice detail.

Allow users to:

- Enter a custom filename.
- Choose the export format.
- Select output quality.
- Export full narration.
- Export individual segments.
- Save audio to an accessible folder.
- Share audio with another application.

Use Android's Storage Access Framework or MediaStore as appropriate.

Avoid unnecessary broad storage permissions.

---

# PART I — PROJECTS, DATABASE AND STORAGE

## 50. My Projects

Allow users to create and organize narration projects.

Every project should contain:

- Project ID.
- Project name.
- Script.
- Selected voice.
- Exact voice profile or model revision.
- Generation settings.
- Generated audio segments.
- Final audio file.
- Editing information.
- Creation date.
- Modification date.
- Project status.

Allow users to reopen projects, edit scripts, change voices and regenerate selected parts.

Automatically save drafts.

Provide clear empty states and deletion confirmations.

---

## 51. Generation History

Display previously generated recordings.

Include:

- File name.
- Voice name.
- Language.
- Duration.
- Audio format.
- Generation date.
- Related project.

Provide playback, search, filters, export and deletion.

Do not automatically delete important recordings without permission.

Provide optional storage cleanup tools.

---

## 52. Local database

Use Room or another compatible SQLite-based local database.

Create suitable database entities for:

| Entity | Responsibility |
|---|---|
| VoiceProfile | Saved voice identity |
| VoiceRevision | Alpha, Beta, Gamma and Delta revisions |
| RecordingPlan | Selected language and package |
| RecordingSession | Individual recording progress |
| AudioRecording | Raw and processed audio references |
| ReadingScript | Recording passages |
| QualityCheck | Actual quality assessment results |
| ConsentRecord | Voice authorization information |
| ModelRegistry | Installed AI models |
| TrainingJob | Training and personalization tasks |
| GenerationJob | Text-to-speech processing |
| AudioSegment | Individual narration segments |
| AudioProject | User projects |
| ExportedAudio | Downloaded audio information |
| UserPreferences | Application settings |

Store large audio and model files separately from database records.

Use safe migrations.

Prevent data loss during application updates.

Implement appropriate database transactions for multi-step operations.

---

## 53. Local file storage

Store data in protected application-specific storage by default.

Separate:

- Raw voice recordings.
- Processed recordings.
- Consent recordings.
- Reference voice audio.
- Transcripts.
- Training datasets.
- AI foundation models.
- Personalized model weights.
- Generated audio.
- Project files.
- Temporary processing files.
- User backups.

For model installation, provide:

- File size information.
- Required storage.
- Download progress.
- Cancel.
- Resume where supported.
- Integrity verification.
- Model version information.
- Installation error handling.

Avoid bundling unnecessarily large model files inside the initial APK.

Verify the required Google Play delivery mechanism and size limitations before distributing downloadable model assets.

---

## 54. Backup and restore

Allow users to create private backups containing their chosen voice profiles, accepted recordings, compatible model files, projects and settings.

Clearly explain what will be included.

Provide an encrypted backup option where practical.

Validate imported backups.

Reject incompatible, corrupted or malicious files.

Avoid unsafe deserialization and arbitrary executable model imports.

Do not transfer backup files to cloud storage without explicit user consent.

Allow users to restore previous voice revisions.

---

# PART J — PRIVACY, SAFETY AND SECURITY

## 55. Privacy-first architecture

Voice recordings are sensitive personal information.

Keep data local by default.

Do not require an unnecessary account for the initial application.

Do not automatically send voice recordings, generated speech, transcripts or speaker embeddings to external services.

If a cloud-based training workflow is selected, clearly explain:

- What will be uploaded.
- Where it will be processed.
- Why it is required.
- How the user can remove the uploaded data.

Require informed user approval.

Use secure network connections for necessary transfers.

Avoid collecting unnecessary analytics.

---

## 56. Android permissions

Request only permissions actually required.

For microphone recording, request microphone access when the user starts the relevant feature.

Explain why the permission is needed.

Handle permission denial gracefully.

Use Android's recommended file-selection and media access mechanisms.

Do not request unrelated permissions such as contacts, SMS, location or call logs.

Do not use accessibility services to bypass normal Android security mechanisms.

Ensure foreground services, notifications and background tasks comply with the current Android requirements.

---

## 57. Voice deletion

Allow users to permanently remove personal voice data from the application's accessible storage.

The deletion system should address:

- Voice profile.
- Raw recordings.
- Processed recordings.
- Reference audio.
- Speaker embeddings.
- Training manifests.
- Personalized model weights.
- Temporary files.
- Related internal backups.

Explain which files will be deleted.

Allow users to retain independently generated audio if they choose.

Explain that files exported outside the application or independently uploaded to cloud services must be deleted separately.

Do not promise deletion of files beyond the application's control.

---

## 58. Prevent harmful voice misuse

Implement proportionate safety controls for a voice cloning application.

Prohibit:

- Unauthorized voice cloning.
- Fraudulent impersonation.
- Financial scams.
- Deceptive identity representation.
- Harassment.
- Exploitative content.
- Other content prohibited by applicable platform policies.

Implement clear acceptable-use information.

Provide consent safeguards, local or otherwise permitted content-safety checks and a functioning reporting mechanism.

If a reliable safety feature cannot be implemented for public distribution within the free budget, do not mark the public release as ready.

A user should be able to report inappropriate generated content directly from within the application.

Reports must have a genuine delivery and review mechanism before public launch. A button that does nothing is unacceptable.

Obtain my approval before configuring a developer contact address or an external reporting service.

---

## 59. Application security

Follow professional Android security practices.

Include:

- Private application storage.
- Secure file access.
- Input validation.
- Safe model downloads.
- File integrity verification.
- Secure backup handling.
- Android Keystore where appropriate.
- Dependency security checks.
- Removal of sensitive debugging information.
- Restricted exported Android components.
- Secure network configuration.
- Protection against path traversal.
- Protection against malicious imported files.
- No hardcoded passwords or API keys.
- No committed signing credentials.
- No personal voice information in diagnostic logs.

Do not compromise security merely to achieve a successful build.

---

# PART K — SETTINGS AND USER SUPPORT

## 60. Settings screen

Include:

| Settings section | Options |
|---|---|
| Language | Bangla or English |
| Appearance | Light, dark, system |
| Text size | User-adjustable |
| Audio settings | Microphone and playback |
| Recording settings | Supported quality options |
| Output settings | MP3/WAV preferences |
| AI model manager | Install, update and remove models |
| Storage | Review and manage files |
| Privacy | Consent and permissions |
| Backup | Export and restore |
| Notifications | Relevant task notifications |
| Performance | Actual device capabilities |
| Help | Instructions and tutorials |
| About | Application and license information |
| Report a Problem | Technical or content concerns |

Hide unnecessary advanced settings from ordinary users.

---

## 61. Help Center

Create beginner-friendly instructions in Bangla and English.

Include guides for:

- Generating a first AI voice.
- Creating an original synthetic voice.
- Choosing Alpha, Beta, Gamma or Delta.
- Recording personal voice samples.
- Improving microphone quality.
- Fixing background noise.
- Retaking a recording.
- Saving and resuming work.
- Creating a personal voice.
- Upgrading saved voices.
- Generating long narration.
- Downloading MP3 and WAV.
- Installing AI models.
- Using optional free training notebooks.
- Recovering from interrupted tasks.
- Managing storage.
- Deleting personal voice data.
- Understanding commercial usage.
- Reporting a problem.

Instructions must use ordinary language rather than programming terminology.

---

# PART L — COPYRIGHT AND COMMERCIAL USAGE

## 62. AI model licensing

Before implementing any third-party component, verify:

- Source-code license.
- Model-weights license.
- Commercial-use permission.
- Modification permission.
- Redistribution permission.
- Attribution requirements.
- Dataset-related restrictions where applicable.
- Acceptable-use requirements.

Prefer permissively licensed components where suitable.

Examples may include Apache 2.0, MIT or other commercially appropriate licenses.

Do not assume every model hosted on Hugging Face is free for commercial distribution.

Maintain a THIRD_PARTY_NOTICES file and a model license register.

Include required licenses in the application and distributed packages.

---

## 63. YouTube and other commercial platforms

The application is intended for legitimate use on YouTube, Facebook and other platforms.

Users should be able to use generated speech commercially when they have the necessary rights and comply with applicable platform policies.

Do not deliberately clone real people without permission.

Do not use unauthorized copyrighted recordings for model training.

Encourage original synthetic voices and authorized personal voice recordings.

Provide information explaining that:

- AI-generated narration does not automatically make a video eligible or ineligible for monetization.
- Users must own or have permission to use their scripts and accompanying content.
- Applicable synthetic-content disclosure requirements must be followed.
- Mass-produced or repetitive content may not meet monetization requirements.
- A permissive AI model license does not guarantee exclusive ownership of generated voices.
- No application can guarantee complete protection against copyright claims.

Official YouTube monetization policy:

https://support.google.com/youtube/answer/1311392

Official YouTube synthetic-content disclosure information:

https://support.google.com/youtube/answer/14328491

Verify current policy details before publishing application claims.

---

# PART M — GOOGLE PLAY STORE PREPARATION

## 64. Future publication requirements

The initial application must be developed with future Google Play publication in mind.

Do not publish the application or purchase a developer account now.

Prepare the source code and release architecture professionally.

Follow current official Google Play Developer policies.

Official Play Console:

https://play.google.com/console/

Official developer registration information:

https://support.google.com/googleplay/android-developer/answer/6112435/

Official generative AI content policy:

https://support.google.com/googleplay/android-developer/answer/13985936/

Google Play approval cannot be guaranteed. The application must be evaluated against the policies in effect when submitted.

---

## 65. Technical release compliance

Before public release, verify and implement:

- Current required target Android API level.
- Appropriate minimum Android SDK.
- Android App Bundle format.
- Unique application ID.
- Android version code and version name.
- Release signing.
- Play App Signing compatibility.
- Appropriate architecture support.
- Current native library compatibility requirements.
- 16 KB memory page-size compatibility where required.
- Current model asset delivery and download policies.
- Stable dependencies.
- Secure Android manifest configuration.
- Correct permission declarations.
- Current foreground service requirements.
- Crash-free core functionality.
- Accessibility.
- Responsive layouts.
- Appropriate file-access mechanisms.

Do not hardcode outdated Play Store requirements into the project.

Verify them again before release.

---

## 66. Play Store policy preparation

Prepare accurate documentation for:

- Privacy policy.
- Data Safety declaration.
- Content rating.
- Target audience.
- Generative AI safety.
- In-app content reporting.
- Microphone permission usage.
- Personal voice storage.
- Cloud processing disclosure.
- Data deletion.
- Account deletion if accounts are introduced.
- Third-party AI model licensing.
- Developer contact information.
- App access instructions for reviewers.
- Store listing description.
- Original screenshots.
- Application icon.
- Feature graphic.

Do not invent developer contact information or claim privacy practices that do not match the code.

Prepare a free-hostable privacy-policy website, such as a static page, without exposing personal user data.

Do not target children or make child-safety claims unless the required safeguards and applicable policies have been reviewed.

Before future Play Store submission, verify current developer identity verification, device verification, closed-testing and production access requirements.

---

## 67. APK and AAB generation

During initial development, produce a working test APK that I can download and install on my Android phone.

For the future release, configure Android App Bundle generation.

Do not expose signing passwords or private keys in GitHub.

Create instructions explaining:

- Debug APK.
- Release APK.
- Android App Bundle.
- Release signing.
- Secure signing key backup.
- Updating an existing application without losing user data.

Never sign a public production release using an insecure debug key.

---

# PART N — DEVELOPMENT THROUGH CLAUDE AND GITHUB

## 68. Claude Code workflow

Manage the project through Claude Code and GitHub.

Use Claude Code cloud development capabilities where available.

Official documentation:

https://code.claude.com/docs/en/overview

https://code.claude.com/docs/en/claude-code-on-the-web

Your responsibilities include:

- Create project source files.
- Configure dependencies.
- Maintain project architecture.
- Develop application screens.
- Implement actual functionality.
- Create automated tests.
- Run available build checks.
- Diagnose errors.
- Fix build failures.
- Maintain documentation.
- Update project status.
- Prepare downloadable build artifacts.

Do not merely tell me to create complicated files manually if you can create them through the connected development environment.

If GitHub access is unavailable, provide complete repository files and exact beginner-friendly instructions instead of claiming that a repository was created.

---

## 69. GitHub repository

Use a private GitHub repository initially.

Keep the source code organized.

Create:

- README.md.
- CLAUDE.md.
- PROJECT_STATUS.md.
- CHANGELOG.md.
- ARCHITECTURE.md.
- CONTRIBUTING.md where useful.
- SECURITY.md.
- LICENSE for our own code when selected.
- THIRD_PARTY_NOTICES.
- Model license register.
- Build documentation.
- Test documentation.
- Privacy documentation.
- Release checklist.

Use meaningful commits.

Do not replace large sections of working code unnecessarily.

Use feature branches or appropriate checkpoint commits for major changes.

Maintain a record of technical decisions.

---

## 70. Persistent project memory

Create a CLAUDE.md file containing the permanent project requirements.

It must record:

- Application purpose.
- Strict $0 additional budget.
- My computer limitations.
- No Android Studio installation requirement.
- Android-first platform.
- Bangla and English languages.
- Alpha, Beta, Gamma and Delta packages.
- AI model selection strategy.
- Privacy requirements.
- Quality requirements.
- GitHub Actions build process.
- Future Google Play publication.
- Coding conventions.
- Testing requirements.
- Prohibited paid services.
- Rules against fake implementation.

Maintain PROJECT_STATUS.md with:

- Completed modules.
- In-progress modules.
- Upcoming modules.
- Known limitations.
- Actual build results.
- Actual test results.
- Current dependencies.
- Unresolved technical blockers.
- Remaining free-resource requirements.

Use these files when resuming development in a new Claude session.

---

## 71. GitHub Actions cloud build

Configure GitHub Actions to compile the Android application without Android Studio on my computer.

Use an appropriate standard Linux-hosted runner.

The workflow should:

1. Check out the repository.
2. Configure a compatible JDK.
3. Configure Android SDK requirements.
4. Set up Gradle.
5. Validate the Gradle wrapper.
6. Resolve dependencies.
7. Run unit tests.
8. Run Android lint.
9. Build the debug APK.
10. Upload the APK as a downloadable artifact.
11. Generate relevant test reports.
12. Report success or actual failure.

Where appropriate, provide a separate future release workflow for AAB generation.

Use manual workflow triggers and selective automated builds to conserve free computing resources.

Limit artifact retention and cache usage.

Avoid excessive builds after trivial documentation changes.

Apply least-privilege workflow permissions.

Pin or securely manage GitHub Action dependencies.

Never expose secrets in build logs.

Do not use paid runners.

Provide exact instructions showing me where to click in GitHub to download the completed APK.

Official GitHub Actions documentation:

https://docs.github.com/en/actions

---

## 72. Installation and phone testing

After producing a test APK, explain how to:

- Open the GitHub repository.
- Open the Actions section.
- Select the successful build.
- Locate the APK artifact.
- Download and extract it if necessary.
- Transfer the APK to my Android phone.
- Install the trusted test APK.
- Open the application.
- Grant required permissions.
- Test the application features.

Explain how to safely handle Android's installation warnings.

Do not ask me to disable Android security protections globally.

Provide a simple testing checklist for my phone.

If a device test fails, explain how to collect useful diagnostic information without exposing sensitive voice data.

---

# PART O — PROFESSIONAL SOFTWARE ENGINEERING

## 73. Coding standards

Write maintainable, production-oriented code.

Use:

- Clear naming.
- Consistent formatting.
- Modular architecture.
- Strong typing.
- Appropriate error handling.
- Reusable components.
- Lifecycle-aware Android implementation.
- Structured asynchronous processing.
- Resource management.
- Secure defaults.
- Meaningful documentation.
- Automated tests.

Avoid:

- Unnecessary dependencies.
- Duplicate logic.
- Hardcoded personal information.
- Hidden paid-service dependencies.
- Massive unmaintainable files.
- Blocking heavy operations on the UI thread.
- Memory leaks.
- Unnecessary permissions.
- Fake implementations.
- Unverified third-party code.
- Uncontrolled AI model downloads.

All user-facing text must use proper Android localization resources.

Do not hardcode English strings throughout the UI.

---

## 74. Error handling

Create understandable error messages for:

- No microphone permission.
- Microphone unavailable.
- Background noise too high.
- Recording too quiet.
- Recording distortion.
- Possible additional speaker.
- Recording interrupted.
- Insufficient storage.
- AI model missing.
- Model incompatible with device.
- Insufficient memory.
- Training unsuccessful.
- Free GPU unavailable.
- Generation interrupted.
- Audio export failure.
- Invalid imported file.
- Network unavailable.

Every error should explain what happened and what the user can do next.

Avoid exposing raw technical stack traces to ordinary users.

Provide sanitized developer diagnostics separately.

---

## 75. Performance optimization

Optimize the application for ordinary mobile devices.

Implement:

- Lazy AI model loading.
- Memory-aware processing.
- Background work management.
- Sequential generation where necessary.
- Audio caching.
- Efficient database access.
- Temporary-file cleanup.
- Model unloading when unused.
- Safe handling of low-memory events.
- Long-script segmentation.
- Storage monitoring.
- Battery and thermal awareness.

Do not reduce voice quality without testing the trade-off.

If the phone cannot run a particular model, prevent predictable crashes and explain the limitation.

---

## 76. Testing requirements

Create automated and manual tests.

### Unit tests

Test:

- Package duration calculations.
- Recording progress.
- Upgrade duration calculations.
- Text normalization.
- Script segmentation.
- Database operations.
- File naming.
- Quality-check logic.
- Model capability detection.
- Generation task state.

### Integration tests

Test:

- Microphone recording and file saving.
- Recording playback.
- Retake functionality.
- Save and resume.
- Voice profile creation.
- Dataset export.
- Model import.
- Actual AI inference.
- Audio generation.
- MP3 export.
- WAV export.
- Project saving.
- Backup and restore.
- Voice deletion.

### User interface tests

Test:

- Navigation.
- Bangla and English localization.
- Package selection.
- Screen resizing.
- Light and dark themes.
- Accessibility.
- Empty states.
- Permission handling.
- Error messages.

### AI quality tests

Test:

- American English pronunciation.
- Bangladeshi Bangla pronunciation.
- Human-like naturalness.
- Speaker similarity.
- Accent preservation.
- Emotion.
- Background noise handling.
- Voice consistency.
- Long narration.
- Generation speed.
- Memory requirements.

### Security tests

Test:

- Unauthorized file access.
- Malicious imports.
- Private data exposure.
- Deletion behavior.
- Sensitive information in logs.
- Secure model downloads.
- Dependency vulnerabilities.

Do not claim tests have passed unless they have actually been executed.

Clearly distinguish automated cloud tests from real-device tests that require my phone.

---

## 77. Prohibition against fake functionality

This requirement is extremely important.

Do not mark any feature as completed merely because its interface exists.

Do not create:

- Fake audio generation.
- Fake downloadable narration.
- Fake model training.
- Fake AI voices.
- Fake recording verification.
- Fake speaker similarity scores.
- Fake noise reduction results.
- Fake processing percentages.
- Fake test reports.
- Fake Google Play approval.
- Fake cloud build results.

Mock implementations may be used only in development or test environments and must be clearly labeled.

Never expose mock functionality as a working production feature.

A production feature must be connected to the real processing implementation and verified.

---

# PART P — COMPLETE DEVELOPMENT ROADMAP

## 78. Development phases

Develop the project systematically.

### Phase 1 — Project setup

- Inspect existing repository files.
- Create project architecture.
- Create Android project structure.
- Configure Gradle.
- Configure dependencies.
- Create GitHub Actions.
- Produce the first working basic APK.
- Create project documentation.

Completion requirement: An actual basic Android application can be compiled and installed.

### Phase 2 — AI feasibility testing

- Evaluate English voice design.
- Evaluate English voice cloning.
- Evaluate Bangla voice cloning.
- Verify model licenses.
- Test mobile-compatible runtimes.
- Measure memory and processing requirements.
- Create reproducible free AI experiment notebooks.

Completion requirement: Obtain real voice-generation results and identify a practical mobile integration path.

### Phase 3 — Complete interface foundation

- Splash screen.
- Onboarding.
- Home screen.
- Bottom navigation.
- Light and dark themes.
- Bangla and English resources.
- Settings foundation.
- Accessibility.

Completion requirement: Navigation and interface preferences work correctly.

### Phase 4 — Guided recording system

- Language selection.
- Alpha, Beta, Gamma and Delta.
- Script library.
- Microphone test.
- Reference enrollment.
- Individual recording sessions.
- Playback.
- Retakes.
- Save and resume.

Completion requirement: Users can complete a guided recording package without losing accepted recordings.

### Phase 5 — Audio intelligence

- Noise detection.
- Noise reduction.
- Speech detection.
- Speaker verification.
- Reading accuracy.
- Duplicate detection.
- Recording quality reports.

Completion requirement: Actual recordings are analyzed using implemented quality tools.

### Phase 6 — Personal voice creation

- Dataset preparation.
- Reference voice profiles.
- Training notebook integration.
- Custom fine-tuning where supported.
- Checkpoint import.
- Voice quality evaluation.
- User approval.

Completion requirement: A real personal voice can be generated and reused.

### Phase 7 — Voice Designer

- Original voice descriptions.
- Voice sample generation.
- Voice preview.
- Voice naming.
- Voice profile creation.
- Optional compatible model import.

Completion requirement: Users can create or import original synthetic voices and reuse them.

### Phase 8 — Text-to-speech engine

- Text input.
- Voice selection.
- Text normalization.
- Generation settings.
- Long-script processing.
- Real audio generation.
- Segment regeneration.
- Progress and cancellation.

Completion requirement: Users can convert their scripts into valid speech audio.

### Phase 9 — Voice library and upgrades

- My Voices.
- Named profiles.
- Greek-letter package revisions.
- Progressive upgrades.
- Previous profile preservation.
- Voice comparison.
- Backup and restore.

Completion requirement: Saved voices can be managed and upgraded without losing existing recordings.

### Phase 10 — Audio Studio

- Playback.
- Actual waveform.
- Trim.
- Split.
- Merge.
- Volume.
- Normalization.
- Fade.
- MP3 and WAV exports.

Completion requirement: Users can edit and export real generated audio.

### Phase 11 — Project and storage management

- Project creation.
- Script saving.
- Generation history.
- Storage management.
- Temporary-file cleanup.
- Model management.
- Backup.
- Restore.
- Data deletion.

Completion requirement: User data remains organized and survives application restarts.

### Phase 12 — Privacy and safety

- Consent.
- Secure data handling.
- Permission review.
- Deletion.
- Model licensing.
- Content safety.
- Reporting.
- Privacy documentation.

Completion requirement: Implemented privacy and safety behavior matches application documentation.

### Phase 13 — Complete testing

- Run automated tests.
- Run cloud builds.
- Conduct actual phone testing.
- Verify AI quality.
- Measure performance.
- Test low-memory situations.
- Resolve crashes and important bugs.

Completion requirement: All required personal-use functionality has been tested, with remaining limitations clearly documented.

### Phase 14 — Final personal-use APK

- Produce the complete working APK.
- Provide installation instructions.
- Provide user manual.
- Provide technical documentation.
- Preserve source code.
- Provide reproducible build instructions.

### Phase 15 — Future Play Store preparation

- Verify current Google Play requirements.
- Prepare release signing.
- Prepare AAB.
- Complete store listing.
- Complete privacy policy.
- Complete Data Safety declarations.
- Complete content-rating requirements.
- Complete required testing.
- Review generative AI compliance.

Do not activate paid Play Store registration or submit the application without my separate approval.

---

# PART Q — FINAL ACCEPTANCE REQUIREMENTS

## 79. Final application acceptance checklist

The application must be evaluated against all of the following requirements:

| Feature | Requirement |
|---|---|
| Native Android application | Required |
| Android Studio on my PC | Not required |
| Cloud APK compilation | Required |
| Professional mobile design | Required |
| Bangla interface | Required |
| English interface | Required |
| Light and dark mode | Required |
| Accessibility | Required |
| Original AI voices | Required |
| American English narration | Required |
| Male and female voices | Required |
| Bangla voice cloning | Required |
| English voice cloning | Required |
| Alpha — 20 minutes | Required |
| Beta — 30 minutes | Required |
| Gamma — 45 minutes | Required |
| Delta — 60 minutes | Required |
| Individual guided recordings | Required |
| Original reading passages | Required |
| Microphone test | Required |
| Live volume monitoring | Required |
| Intelligent noise reduction | Required |
| Speaker verification | Required |
| Recording quality checks | Required |
| Mistake detection | Required |
| Unlimited retakes | Required |
| Automatic saving | Required |
| Save and resume | Required |
| Custom voice naming | Required |
| Reusable voice profiles | Required |
| Personalized model fine-tuning | Where supported and feasible |
| Progressive voice upgrades | Required |
| Previous voice preservation | Required |
| Natural accent preservation | Required |
| Realistic voice quality | Primary quality target |
| Voice comparison | Required |
| Long-script generation | Required |
| Segment regeneration | Required |
| Audio preview | Required |
| Audio editing | Required |
| MP3 download | Required |
| WAV download | Required |
| Project management | Required |
| Generation history | Required |
| Model management | Required |
| Local storage | Required |
| Backup and restore | Required |
| Privacy and consent | Required |
| Data deletion | Required |
| Content reporting | Required before public release |
| Paid AI APIs | Prohibited |
| Additional development budget | $0 |
| Play Store readiness | Future release requirement |

If any required feature is not technically feasible under the free-budget constraint, mark it as blocked or deferred with a precise explanation. Do not claim the complete application is finished while required features are missing.

---

## 80. Final deliverables

Provide:

1. Complete organized Android source code.
2. GitHub repository.
3. Automatic GitHub Actions build workflow.
4. Downloadable working APK.
5. Future AAB build configuration.
6. Complete Bangla recording script library.
7. Complete English recording script library.
8. AI model integration code.
9. Free voice-training notebooks.
10. Dataset preparation scripts.
11. Voice profile management system.
12. Audio processing implementation.
13. Automated tests.
14. Actual test reports.
15. Model performance reports.
16. Application user manual.
17. Beginner-friendly installation instructions.
18. Technical documentation.
19. Third-party license documentation.
20. Privacy documentation.
21. Google Play preparation checklist.
22. Known limitations and unresolved issues.
23. Future improvement recommendations.

Do not provide fabricated deliverables or claim that files exist when they have not been created.

---

## 81. Development progress reporting

At the end of every completed development phase, provide:

- What has been implemented.
- Files created or modified.
- Actual working features.
- Tests executed.
- Test results.
- Build status.
- Remaining limitations.
- Current additional expenditure.
- What requires my manual action.
- The next development task.

Use simple language.

Always distinguish between:

- Completed.
- Tested.
- Partially implemented.
- Planned.
- Blocked.
- Deferred.

Keep PROJECT_STATUS.md updated so that development can continue in another Claude session without losing context.

Do not repeatedly ask me to provide requirements already documented.

---

## 82. Strict quality and budget priorities

Follow these priorities throughout development:

1. Accurate and honest implementation.
2. User privacy, consent and safety.
3. Maximum achievable natural voice quality.
4. Accurate speaker identity and accent preservation.
5. User-friendly mobile experience.
6. Stable application performance.
7. Professional, maintainable source code.
8. No additional development expenditure.
9. No paid API dependency.
10. Future Google Play compatibility.

The $0 additional budget is a hard constraint. Do not sacrifice privacy or security to meet it.

Do not purchase services to improve voice quality.

Do not substitute a low-quality robotic Android system voice and present it as the requested custom AI voice engine.

If an advanced model cannot operate acceptably using available free resources, preserve the project and implement the best legitimate alternative that meets the quality requirements, or clearly defer the feature.

---

## 83. Begin actual development

Start working on the project now.

First inspect the available development environment and GitHub repository access.

Then:

1. Create the permanent project requirements in CLAUDE.md.
2. Create PROJECT_STATUS.md.
3. Prepare the technical architecture.
4. Verify the recommended tools and dependencies.
5. Verify AI model licensing and compatibility.
6. Establish the zero-cost development safeguards.
7. Create the native Android project.
8. Configure GitHub Actions cloud builds.
9. Develop the basic functional application shell.
10. Run the first available build and tests.
11. Fix actual compilation problems.
12. Provide the generated APK when the build succeeds.

After the first APK is available, proceed systematically through the remaining development phases within the available Claude session and free computing limits.

Do not stop after giving me another theoretical project plan if you have the tools and permissions needed to create the actual files.

Do not assume access to services that have not been connected.

When my manual involvement is genuinely necessary, explain exactly what I should open, click, authorize, upload or download.

Remember that I want the complete professional application, including original AI voice generation, personal Bangla and English voice cloning, Alpha, Beta, Gamma and Delta recording packages, intelligent audio cleaning, reusable voice models and MP3/WAV downloads.

The final application must be as user-friendly, reliable and natural-sounding as technically achievable without additional development spending.

---

# How to use this master prompt

## Step 1: Open Claude Code

Go to [Claude Code](https://claude.ai/code) using your browser.

Use the cloud development environment rather than an ordinary Claude conversation if it is available under your plan.

## Step 2: Create a GitHub repository

Go to [GitHub](https://github.com/new).

Use the following initial settings:

| Setting | Selection |
|---|---|
| Repository name | AI-Voice-Studio |
| Visibility | Private |
| Initialize README | Yes |
| Paid features | Do not enable |

Configure billing safeguards before starting automated builds.

## Step 3: Connect Claude to GitHub

Authorize Claude to access the newly created repository using its supported GitHub integration.

Only provide access to the repositories needed for this project.

## Step 4: Paste the complete master prompt

Copy the entire prompt above and provide it to Claude Code.

Claude should first create the permanent project documentation, Android project structure and cloud build workflow.

## Step 5: Continue development systematically

Because Claude has session and usage limits, it may not complete such a large project in a single conversation.

When starting another Claude Code session, use this continuation prompt:

Continue developing our AI Voice Studio Android application.

First read CLAUDE.md, PROJECT_STATUS.md, README.md and the current repository files.

Understand all previously completed work and permanent project requirements.

Continue from the first unfinished development task. Do not restart the project, unnecessarily replace working code or repeat completed work.

Maintain the strict $0 additional development budget.

Implement real functionality, run available tests, resolve errors and update PROJECT_STATUS.md.

Preserve our user-friendly design, Bangla and English support, Alpha/Beta/Gamma/Delta recording packages, premium voice-quality targets, privacy requirements and future Google Play compatibility.

Do not use paid services or mark untested functionality as complete.

## Important verified technical information

I have selected technologies that give this project a reasonable starting point, but the most challenging AI features still need practical validation.

| Technical requirement | Verified position |
|---|---|
| Claude cloud development | Supported on eligible plans |
| GitHub cloud compilation | Supported within applicable usage limits |
| Qwen voice cloning | Officially supported |
| Qwen custom fine-tuning | Official training instructions available |
| Bengali voice generation | Supported by IndicF5 |
| Qwen Android integration | Google provides an example using Qwen3-TTS 0.6B |
| Custom Bangla model training on Android | Not yet established for our project |
| Premium voice quality | Must be tested |
| Completely free permanent GPU hosting | Not guaranteed |
| Play Store approval | Subject to Google's review |

Official documentation confirms the Qwen fine-tuning workflow, IndicF5's Bengali support and Google's Android example for Qwen-based voice cloning.

Google Play also requires applicable generative AI applications to prevent restricted content and provide in-app reporting functionality.

**My recommendation:** Save this master prompt permanently. It contains the complete development specification, including the technical decisions and user experience requirements.

You can use it as the foundation for developing the application through Claude without installing Android Studio. However, the application has not yet been built or tested, and Claude cannot guarantee that every advanced AI feature will be achievable at premium quality with zero additional spending.
