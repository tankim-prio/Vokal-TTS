package io.github.tankimprio.voicestudio.domain.accounts

/**
 * How far a half-finished account connection got, so the user can continue where they stopped.
 * [step] counts from 0; the screen shows [shownStep] ("Step 2 of 4"). [tokenMode] is for
 * Hugging Face, which has a sign-in path and a paste-a-token path with different steps.
 */
data class ConnectProgress(val step: Int, val total: Int, val tokenMode: Boolean = false) {
    init {
        require(total in 1..MAX_STEPS) { "total out of range" }
        require(step in 0 until total) { "step out of range" }
    }

    val shownStep: Int get() = step + 1

    /** Stored form, for example "1/4/t". */
    fun encode(): String = "$step/$total/${if (tokenMode) "t" else "s"}"

    companion object {
        const val MAX_STEPS = 10

        /** Reads the stored form; anything damaged or out of range gives null (start from the beginning). */
        fun decode(value: String?): ConnectProgress? {
            val parts = value?.split('/') ?: return null
            if (parts.size != 3) return null
            val step = parts[0].toIntOrNull() ?: return null
            val total = parts[1].toIntOrNull() ?: return null
            val mode = when (parts[2]) {
                "t" -> true
                "s" -> false
                else -> return null
            }
            if (total !in 1..MAX_STEPS || step !in 0 until total) return null
            return ConnectProgress(step, total, mode)
        }

        /**
         * The step a wizard of [total] steps (in [tokenMode]) should open at. A saved step from a
         * different set of steps (for example the sign-in path when the app now uses the token
         * path) is ignored.
         */
        fun resumeStep(saved: ConnectProgress?, total: Int, tokenMode: Boolean = false): Int =
            if (saved != null && saved.total == total && saved.tokenMode == tokenMode) saved.step else 0
    }
}
