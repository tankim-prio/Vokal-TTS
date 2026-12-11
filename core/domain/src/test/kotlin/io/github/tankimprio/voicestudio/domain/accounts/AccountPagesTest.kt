package io.github.tankimprio.voicestudio.domain.accounts

import org.junit.Assert.assertEquals
import org.junit.Test

class AccountPagesTest {
    @Test
    fun opensTheUsersOwnProfile() {
        assertEquals("https://www.kaggle.com/someone", AccountPages.kaggle(" someone "))
        assertEquals("https://huggingface.co/someone", AccountPages.huggingFace("someone"))
        assertEquals("https://colab.research.google.com/", AccountPages.COLAB_HOME)
    }
}
