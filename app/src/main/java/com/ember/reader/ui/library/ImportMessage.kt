package com.ember.reader.ui.library

import com.ember.reader.core.repository.ImportResult
import com.ember.reader.core.repository.LinkOutcome

/** What to tell the user once a file has been brought into Ember. */
fun ImportResult.message(): String {
    val added = if (alreadyInLibrary) "\"$title\" is already in your library" else "Added \"$title\""
    return when (val outcome = link) {
        is LinkOutcome.Linked -> "$added, linked to ${outcome.serverName}"
        is LinkOutcome.NotFound -> {
            val where = outcome.servers.singleOrNull()?.name ?: "your Grimmory servers"
            "$added. It isn't on $where: upload it from the book's menu to sync it"
        }
        LinkOutcome.NoServer, null -> added
    }
}
