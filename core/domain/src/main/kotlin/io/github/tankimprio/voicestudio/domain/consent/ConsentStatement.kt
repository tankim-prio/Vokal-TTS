package io.github.tankimprio.voicestudio.domain.consent

import io.github.tankimprio.voicestudio.domain.script.RecordingLanguage
import kotlin.random.Random

/**
 * The spoken consent statement (spec section 22). It is randomised with a short number
 * sequence so an old consent recording cannot simply be replayed for a new voice.
 * The statement is stored together with its revision; it is never treated as proof of identity.
 */
data class ConsentStatement(
    val language: RecordingLanguage,
    val text: String,
    val code: String,
    val revision: Int = REVISION,
) {
    companion object {
        /** Increase whenever the wording below changes. */
        const val REVISION = 1
        const val CODE_LENGTH = 4

        private val BANGLA = listOf(
            "আমি স্বেচ্ছায় আমার নিজের কণ্ঠ রেকর্ড করছি এবং এই অ্যাপকে আমার ব্যক্তিগত এআই কণ্ঠ তৈরি করার অনুমতি দিচ্ছি। আজকের সংখ্যা: %s।",
            "এটি আমার নিজের কণ্ঠ। আমি জেনে-বুঝে এই রেকর্ডিং দিয়ে আমার ব্যক্তিগত এআই কণ্ঠ তৈরির অনুমতি দিচ্ছি। আমার সংখ্যা: %s।",
            "আমি নিশ্চিত করছি যে এই কণ্ঠ আমার এবং আমি নিজের ইচ্ছায় এটি দিয়ে একটি ব্যক্তিগত এআই কণ্ঠ তৈরি করতে চাই। সংখ্যাটি হলো: %s।",
        )
        private val ENGLISH = listOf(
            "I am voluntarily recording my own voice and I authorize this app to create my personal AI voice. Today's number is %s.",
            "This is my own voice. I knowingly allow these recordings to be used to create my personal AI voice. My number is %s.",
            "I confirm that this voice belongs to me and that I choose to create a personal AI voice from it. The number is %s.",
        )
        private val BANGLA_DIGITS = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

        fun create(language: RecordingLanguage, random: Random = Random.Default): ConsentStatement {
            val digits = List(CODE_LENGTH) { random.nextInt(10) }
            val templates = if (language == RecordingLanguage.BANGLA) BANGLA else ENGLISH
            val template = templates[random.nextInt(templates.size)]
            val spokenCode = when (language) {
                RecordingLanguage.BANGLA -> digits.joinToString(" ") { BANGLA_DIGITS[it].toString() }
                RecordingLanguage.ENGLISH -> digits.joinToString(" ")
            }
            return ConsentStatement(
                language = language,
                text = template.format(spokenCode),
                code = digits.joinToString(""),
            )
        }
    }
}
