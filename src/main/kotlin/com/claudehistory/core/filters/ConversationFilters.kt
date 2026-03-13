package com.claudehistory.core.filters

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import com.claudehistory.core.model.ConversationMeta
import com.claudehistory.core.model.DateRangeOption
import com.claudehistory.core.model.SortOption

data class FilterOptions(
    val project: String? = null,
    val account: String? = null,
    val dateRange: DateRangeOption? = null,
    val sortBy: SortOption? = null
)

object ConversationFilters {

    fun applyFilters(items: List<ConversationMeta>, opts: FilterOptions): List<ConversationMeta> {
        var result = items

        if (opts.project != null) {
            result = result.filter { m ->
                m.projectPath == opts.project || m.projectName.contains(opts.project)
            }
        }

        if (opts.account != null) {
            result = result.filter { m -> m.account == opts.account }
        }

        if (opts.dateRange != null && opts.dateRange != DateRangeOption.ALL) {
            val cutoff = getDateRangeCutoff(opts.dateRange)
            result = result.filter { m ->
                val ts = try {
                    Instant.parse(m.timestamp)
                } catch (e: Exception) {
                    Instant.EPOCH
                }
                !ts.isBefore(cutoff)
            }
        }

        return applySorting(result, opts.sortBy ?: SortOption.RECENT)
    }

    fun applySorting(items: List<ConversationMeta>, sortBy: SortOption): List<ConversationMeta> {
        return when (sortBy) {
            SortOption.RECENT -> items.sortedByDescending { it.timestamp }
            SortOption.OLDEST -> items.sortedBy { it.timestamp }
            SortOption.MOST_MESSAGES -> items.sortedByDescending { it.messageCount }
            SortOption.LEAST_MESSAGES -> items.sortedBy { it.messageCount }
            SortOption.ALPHABETICAL -> items.sortedBy { it.projectName }
        }
    }

    private fun getDateRangeCutoff(range: DateRangeOption): Instant {
        return when (range) {
            DateRangeOption.TODAY -> LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()
            DateRangeOption.WEEK -> Instant.now().minus(7, ChronoUnit.DAYS)
            DateRangeOption.MONTH -> LocalDate.now().minusMonths(1).atStartOfDay(ZoneId.systemDefault()).toInstant()
            DateRangeOption.ALL -> Instant.EPOCH
        }
    }
}
