package io.github.tankimprio.voicestudio.domain.accounts

import io.github.tankimprio.voicestudio.domain.accounts.SetupFailure.Reason
import io.github.tankimprio.voicestudio.domain.accounts.SetupFailure.Step
import org.junit.Assert.assertEquals
import org.junit.Test

class SetupFailureTest {
    @Test
    fun namesTheStepThatStopped() {
        assertEquals(Step.SAMPLES, SetupFailure.step("samples"))
        assertEquals(Step.COPY, SetupFailure.step(" Copy "))
        assertEquals(Step.PREPARE, SetupFailure.step("prepare"))
        assertEquals(Step.UNKNOWN, SetupFailure.step(null))
        assertEquals(Step.UNKNOWN, SetupFailure.step("something"))
    }

    @Test
    fun findsTheLikelyReason() {
        assertEquals(Reason.NOT_AGREED, SetupFailure.reason("huggingface_hub.errors.GatedRepoError: 403 Client Error"))
        assertEquals(Reason.WRONG_TOKEN, SetupFailure.reason("401 Client Error: Unauthorized ... Invalid user token."))
        assertEquals(Reason.GPU_MEMORY, SetupFailure.reason("torch.OutOfMemoryError: CUDA out of memory."))
        assertEquals(Reason.NO_GPU, SetupFailure.reason("RuntimeError: Found no NVIDIA driver on your system."))
        assertEquals(Reason.INSTALL, SetupFailure.reason("Could not install sampler.\nerror: Failed to build `x`"))
        // The real first failure on Kaggle: version clash, retrying does not help.
        assertEquals(
            Reason.NEEDS_UPDATE,
            SetupFailure.reason(
                "Could not install sampler.\nerror: No solution found when resolving dependencies:\n" +
                    "cause: Because torchaudio==2.5.1 has no wheels...\nhint: You require CPython 3.13 (`cp313`)",
            ),
        )
        assertEquals(Reason.NETWORK, SetupFailure.reason("requests.exceptions.ConnectionError: Max retries exceeded"))
        assertEquals(
            Reason.NEEDS_UPDATE,
            SetupFailure.reason("The sampler libraries do not work together.\nImportError: cannot import name 'runtime_version'"),
        )
        assertEquals(Reason.OTHER, SetupFailure.reason("sampler stopped with an error.\nImportError: cannot import name 'x'"))
    }

    @Test
    fun keepsOnlyTheLastLines() {
        val detail = (1..30).joinToString("\n") { "line $it" } + "\n\n"
        val shown = SetupFailure.lastLines(detail, count = 3)
        assertEquals("line 28\nline 29\nline 30", shown)
    }
}
