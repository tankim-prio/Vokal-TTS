package io.github.tankimprio.voicestudio.domain.accounts

/**
 * Turns the setup's error report into plain words for the owner: which step stopped, the most
 * likely reason, and what to do. Only reads the report's text; the token is already removed there.
 */
object SetupFailure {

    /** The setup's steps, as the setup script names them in its report ("stage"). */
    enum class Step { START, CHECK, PREPARE, COPY, LISTENER, SAMPLES, TEST, UPLOAD, UNKNOWN }

    /** The most likely reason, from the error text. */
    enum class Reason { NOT_AGREED, WRONG_TOKEN, NO_GPU, GPU_MEMORY, NEEDS_UPDATE, INSTALL, NETWORK, OTHER }

    fun step(stage: String?): Step = when (stage?.trim()?.lowercase()) {
        "start" -> Step.START
        "check" -> Step.CHECK
        "prepare" -> Step.PREPARE
        "copy" -> Step.COPY
        "listener" -> Step.LISTENER
        "samples" -> Step.SAMPLES
        "test" -> Step.TEST
        "upload" -> Step.UPLOAD
        else -> Step.UNKNOWN
    }

    fun reason(detail: String): Reason {
        val text = detail.lowercase()
        return when {
            "gatedrepo" in text || "gated repo" in text || "awaiting a review" in text ||
                "access to model" in text && "restricted" in text -> Reason.NOT_AGREED
            "invalid user token" in text || "401" in text && "unauthorized" in text ||
                "invalid token" in text -> Reason.WRONG_TOKEN
            "out of memory" in text || "outofmemoryerror" in text -> Reason.GPU_MEMORY
            "no gpu" in text || "cuda is not available" in text || "no cuda gpus" in text ||
                "found no nvidia driver" in text -> Reason.NO_GPU
            // Versions that cannot fit this machine: trying again does not help, the app needs a fix.
            "no solution found" in text || "you require cpython" in text || "has no wheels" in text ||
                "requires-python" in text || "unsatisfiable" in text ||
                "do not work together" in text -> Reason.NEEDS_UPDATE
            "could not install" in text || "could not prepare python" in text ||
                "failed to build" in text -> Reason.INSTALL
            "connectionerror" in text || "read timed out" in text || "name resolution" in text ||
                "max retries exceeded" in text -> Reason.NETWORK
            else -> Reason.OTHER
        }
    }

    /** The last lines of the report, the ones that say why; empty lines dropped. */
    fun lastLines(detail: String, count: Int = 12): String =
        detail.lines().map { it.trimEnd() }.filter { it.isNotBlank() }.takeLast(count).joinToString("\n")
}
