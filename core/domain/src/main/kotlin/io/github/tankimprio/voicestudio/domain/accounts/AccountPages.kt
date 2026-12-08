package io.github.tankimprio.voicestudio.domain.accounts

/** The web page each connected account opens to ("Open" next to "Edit"). */
object AccountPages {
    const val COLAB_HOME = "https://colab.research.google.com/"

    fun kaggle(username: String): String = "https://www.kaggle.com/${username.trim()}"

    fun huggingFace(username: String): String = "https://huggingface.co/${username.trim()}"
}
