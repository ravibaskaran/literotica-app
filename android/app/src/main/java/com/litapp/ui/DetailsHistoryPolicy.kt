package com.litapp.ui

import com.litapp.data.Work

/** Origin captured when a tag search is opened from an existing details stack. */
internal data class DetailsHistorySnapshot(
    val selected: Work,
    val from: Route,
    val stack: List<Pair<Work, Route>>,
)

internal fun captureDetailsHistory(
    origin: Route,
    selected: Work?,
    from: Route,
    stack: List<Pair<Work, Route>>,
): DetailsHistorySnapshot? =
    if (origin == Route.Details && selected != null) {
        DetailsHistorySnapshot(selected, from, stack.toList())
    } else {
        null
    }
