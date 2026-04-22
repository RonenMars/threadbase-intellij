package com.claudehistory.services

import com.claudehistory.core.model.DateRangeOption
import com.claudehistory.core.model.HistoryMessageDisplay
import com.claudehistory.core.model.SortOption
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage

@State(
    name = "ClaudeHistorySettings",
    storages = [Storage("claude-history.xml")]
)
class HistorySettings : PersistentStateComponent<HistorySettings.State> {

    class State {
        var sortOption: String = "RECENT"
        var dateRange: String = "ALL"
        var lastSearchQuery: String = ""
        var defaultProfile: String = "default"
        var historyMessageDisplay: String = "FIRST"
    }

    private var myState = State()

    companion object {
        fun getInstance(): HistorySettings {
            return ApplicationManager.getApplication().getService(HistorySettings::class.java)
        }
    }

    override fun getState(): State = myState

    override fun loadState(state: State) {
        myState = state
    }

    var sortOption: SortOption
        get() = try {
            SortOption.valueOf(myState.sortOption)
        } catch (e: IllegalArgumentException) {
            SortOption.RECENT
        }
        set(value) {
            myState.sortOption = value.name
        }

    var dateRange: DateRangeOption
        get() = try {
            DateRangeOption.valueOf(myState.dateRange)
        } catch (e: IllegalArgumentException) {
            DateRangeOption.ALL
        }
        set(value) {
            myState.dateRange = value.name
        }

    var lastSearchQuery: String
        get() = myState.lastSearchQuery
        set(value) {
            myState.lastSearchQuery = value
        }

    var defaultProfile: String
        get() = myState.defaultProfile
        set(value) {
            myState.defaultProfile = value
        }

    var historyMessageDisplay: HistoryMessageDisplay
        get() = try {
            HistoryMessageDisplay.valueOf(myState.historyMessageDisplay)
        } catch (e: IllegalArgumentException) {
            HistoryMessageDisplay.FIRST
        }
        set(value) {
            myState.historyMessageDisplay = value.name
        }
}
