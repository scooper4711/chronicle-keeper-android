package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.record.wealth.CreditTiming
import io.github.scooper4711.chroniclekeeper.screens.FactValue
import io.github.scooper4711.chroniclekeeper.screens.SessionDetailState
import io.github.scooper4711.chroniclekeeper.screens.SessionFactKind
import io.github.scooper4711.chroniclekeeper.screens.SessionFactState

/**
 * The text of the page: what the adventure was and how the session counted, one fact at a time (`SessionFacts`).
 * The last fact, "Ready to Claim", lists the free rewards this session earned.
 */
@Composable
fun SessionFacts(detail: SessionDetailState, actions: FactActions) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (detail.summary.isNotEmpty()) Text(detail.summary)
        for (fact in detail.facts) SessionFact(fact, detail, actions)
    }
}

/**
 * What the page's menus and its field change: the track, as a row's menu does, who played the session, when a credit
 * given at 1st level applies, and the Chronicle's number.
 */
class FactActions(
    val row: RowActions,
    val choosePregen: (level: Int?) -> Unit,
    val chooseTiming: (timing: CreditTiming) -> Unit,
    val typeNumber: (number: Int?) -> Unit
)

/** One fact: what it is, its value, and a sentence of explanation where the value needs one (`SessionFact`). */
@Composable
private fun SessionFact(fact: SessionFactState, detail: SessionDetailState, actions: FactActions) {
    Column(Modifier.testTag(sessionFactTag(fact.kind)), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        // The Swift's `.textCase(.uppercase)`.
        Text(
            fact.kind.label.uppercase(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
            color = quiet()
        )
        when (val value = fact.value) {
            is FactValue.Line -> Text(value.text)
            // Keyed, so that another session's page saves what was typed on this one.
            is FactValue.NumberField -> key(detail.sessionId) { ChronicleNumberField(value.number, actions.typeNumber) }
            is FactValue.TrackChoice -> TrackButton(SESSION_POSITION, detail.row, actions.row)
            is FactValue.PlayedAsChoice -> PlayedAsMenu(detail.sessionId, value.playedAs, actions.choosePregen)
            is FactValue.CreditTimingChoice -> CreditTimingMenu(detail.sessionId, value.timing, actions.chooseTiming)
            is FactValue.Gauge -> Gauge(value)
            is FactValue.Rewards -> ClaimableRewardsList(value.rewards, SESSION_CLAIM)
        }
        if (fact.note.isNotEmpty()) Text(fact.note, style = MaterialTheme.typography.bodyMedium, color = quiet())
    }
}

/** A line over a short bar; the line says it all, so the bar is hidden from TalkBack. */
@Composable
private fun Gauge(gauge: FactValue.Gauge) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(gauge.text, style = tabular())
        LinearProgressIndicator(
            progress = { gauge.fraction.toFloat() },
            modifier = Modifier.size(width = 260.dp, height = 4.dp).clearAndSetSemantics {}
        )
    }
}

/**
 * The position the page's date and track menu give their tags, as a row of the table would (`adventure.track.<n>`):
 * no row has this one, and the table isn't shown while the page is.
 */
const val SESSION_POSITION = -1

/** The tag of a fact, `session.fact.<kind>`. */
fun sessionFactTag(kind: SessionFactKind): String = "session.fact.${kind.name}"
