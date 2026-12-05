package io.github.tankimprio.voicestudio.data.db

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Room checks the database shape after every migration and crashes the app if it differs.
 * This test compares the hand-written migration SQL with the schema Room exports during the
 * build, so a mismatch fails the cloud build instead of a user's phone.
 */
class MigrationSqlTest {
    private val schema = File("schemas/${VokalDatabase::class.java.name}/3.json")

    private fun roomForm(sql: String, table: String): String =
        sql.replace("EXISTS `$table`", "EXISTS `\${TABLE_NAME}`")
            .replace("ON `$table`", "ON `\${TABLE_NAME}`")

    @Test
    fun everyMigrationMatchesTheExportedSchema() {
        assertTrue("Exported schema not found at ${schema.absolutePath}", schema.isFile)
        val exported = schema.readText()
        val expected = mapOf(
            Migrations.CREATE_VOICE_PROFILES to "voice_profiles",
            Migrations.CREATE_VOICE_CONSENTS to "voice_consents",
            Migrations.CREATE_VOICE_CONSENTS_INDEX to "voice_consents",
            Migrations.CREATE_VOICE_RECORDINGS to "voice_recordings",
            Migrations.CREATE_VOICE_RECORDINGS_INDEX to "voice_recordings",
            Migrations.CREATE_VOICE_PACKS to "voice_packs",
            Migrations.CREATE_GENERATIONS to "generations",
        )
        expected.forEach { (sql, table) ->
            val form = roomForm(sql, table)
            assertTrue("Migration SQL differs from Room's schema:\n$form", exported.contains(form))
        }
    }
}
