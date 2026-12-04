package io.github.tankimprio.voicestudio.ui.screens.manage

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons

private val helpTopics = listOf(
    R.string.help_q_personal_voice to R.string.help_a_personal_voice,
    R.string.help_q_pause to R.string.help_a_pause,
    R.string.help_q_better_recording to R.string.help_a_better_recording,
    R.string.help_q_generate to R.string.help_a_generate,
    R.string.help_q_model to R.string.help_a_model,
    R.string.help_q_download to R.string.help_a_download,
    R.string.help_q_delete to R.string.help_a_delete,
    R.string.help_q_free to R.string.help_a_free,
)

/** Plain-language answers to everyday questions. */
@Composable
fun HelpScreen() {
    VokalPage(
        title = stringResource(R.string.screen_help_title),
        description = stringResource(R.string.help_description),
    ) {
        helpTopics.forEach { (question, answer) -> HelpItem(stringResource(question), stringResource(answer)) }
    }
}

@Composable
private fun HelpItem(question: String, answer: String) {
    var expanded by rememberSaveable(question) { mutableStateOf(false) }
    val state = stringResource(if (expanded) R.string.cd_expanded else R.string.cd_collapsed)
    Card(
        onClick = { expanded = !expanded },
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .semantics { stateDescription = state },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.heightIn(min = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    VokalIcons.ChevronDown,
                    contentDescription = null,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(if (expanded) 0f else -90f),
                )
                Text(question, style = MaterialTheme.typography.titleSmall)
            }
            if (expanded) {
                Text(
                    answer,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
