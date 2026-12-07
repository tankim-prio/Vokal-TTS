# Accounts: how connecting works, and the owner's one-time steps

Vokal TTS has no account of its own. Studio uses the user's own free accounts. Settings → Accounts (and
the card on Home) shows each one as **Connected** (green, with **Edit**) or **Not connected** (with
**Connect**). Edit offers: use another account, change the key only (Kaggle), and disconnect.

| Service | Needed for | How it connects | What the app stores |
|---|---|---|---|
| Kaggle | Automatic Studio (free GPU, about 30 hours a week) | 4 steps: sign in (Google works on Kaggle's page) → verify phone → create key → paste key. Kaggle has no sign-in for other apps, so the key is pasted once. | Username and key, encrypted |
| Hugging Face | Only the owner's one-time Bangla voice setup | "Sign in with Hugging Face" (OAuth + PKCE, nothing to copy) once the owner set up the OAuth app below; otherwise a pasted token | Username and token, encrypted |
| Google Colab | Studio in Colab (optional) | Sign in with Google on Colab's page; Colab gives apps no key | Only "ready" |

Each connect screen opens the next step by itself when the user comes back from the page it opened
("I already did this" skips a step).

## Owner, once: turn on "Sign in with Hugging Face" (5 minutes, free)

1. Open https://huggingface.co/settings/applications/new (signed in).
2. **Application name:** Vokal TTS. **Homepage URL:** https://github.com/tankim-prio/Vokal-TTS
3. **Redirect URI:** `io.github.tankimprio.voicestudio:/oauth/huggingface` (exactly this).
4. **Scopes:** openid, profile, gated-repos, contribute-repos. Nothing else.
5. Tick **Public app** (no client secret).
6. Create, then send Claude the **Client ID** (it is public, not a secret). It goes into
   `VokalConfig.HF_CLIENT_ID`. Never send a client secret or a token.

Until then, Hugging Face connects with a pasted token instead (same screens, two steps).

## Owner, once: set up the Bangla voice (about 25 minutes, free)

1. Connect Kaggle and Hugging Face in the app.
2. Settings → **Set up Bangla voice**. Tap **Agree** on the two AI4Bharat pages it shows (IndicF5 and
   Indic Parler-TTS); the app ticks them when it sees access.
3. Tap **Start setup**. It runs on your Kaggle GPU; you can close the app.
4. When it says **Bangla voice is ready**, listen to the four test clips. Studio on this phone uses the
   new voice at once. Send Claude the copy's name (for example `yourname/vokal-bangla`): it goes into
   `VokalConfig.BANGLA_VOICE_REPO`, so every user's Studio uses it.

The setup script holds your Hugging Face token while it runs, so it is private and the app deletes it
from Kaggle when the setup ends.
