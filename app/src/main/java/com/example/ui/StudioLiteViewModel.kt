// Reactive ViewModel managing browser navigation state, traffic logs, savings summary, and preferences.
package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.DomainRuleEntity
import com.example.data.local.TrafficLogEntity
import com.example.data.model.AiStudioShortcuts
import com.example.data.model.AppSettings
import com.example.data.model.AppTab
import com.example.data.model.AppTrafficSnapshot
import com.example.data.model.ConsumerStat
import com.example.data.model.ConsumerTab
import com.example.data.model.DataSaverMode
import com.example.data.model.RuleType
import com.example.data.model.TrafficAction
import com.example.data.model.TrafficFilter
import com.example.data.model.TrafficSummary
import com.example.data.network.TrafficClassifier
import com.example.data.repository.StudioLiteRepository
import com.example.ui.traffic.TrafficBreakdownCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BrowserUiState(
    val currentUrl: String = AiStudioShortcuts.HOME_URL,
    val pageTitle: String = "Google AI Studio",
    val progress: Int = 0,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val hasError: Boolean = false,
    val errorMessage: String = "",
    val consoleErrors: List<String> = emptyList(),
    val pageHealthInfo: String = "",
)

class StudioLiteViewModel(
    private val repository: StudioLiteRepository,
) : ViewModel() {
    val proxyEngine = repository.proxyEngine

    private val _selectedTab = MutableStateFlow(AppTab.BROWSE)
    val selectedTab: StateFlow<AppTab> = _selectedTab

    private val _browserState = MutableStateFlow(BrowserUiState())
    val browserState: StateFlow<BrowserUiState> = _browserState

    private val _pendingUrl = MutableStateFlow<String?>(null)
    val pendingUrl: StateFlow<String?> = _pendingUrl

    private val _selectedFilter = MutableStateFlow(TrafficFilter.ALL)
    val selectedFilter: StateFlow<TrafficFilter> = _selectedFilter

    private val _consumerTab = MutableStateFlow(ConsumerTab.SECTION)
    val consumerTab: StateFlow<ConsumerTab> = _consumerTab

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private val _baselineUidBytes = MutableStateFlow(TrafficClassifier.readAppUidBytes())
    private val _currentUidBytes = MutableStateFlow(_baselineUidBytes.value)

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes

    private val _selectedLog = MutableStateFlow<TrafficLogEntity?>(null)
    val selectedLog: StateFlow<TrafficLogEntity?> = _selectedLog

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage

    val settings: StateFlow<AppSettings> = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppSettings(),
    )

    val summary: StateFlow<TrafficSummary> = repository.summary.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TrafficSummary(),
    )

    val domainRules: StateFlow<List<DomainRuleEntity>> = repository.domainRules.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    @OptIn(FlowPreview::class)
    val filteredLogs: StateFlow<List<TrafficLogEntity>> = combine(
        repository.recentLogs,
        _selectedFilter,
        _searchQuery.debounce { if (it.isEmpty()) 0L else 120L },
    ) { logs, filter, query ->
        val trimmed = query.trim()
        logs.filter { log ->
            val matchesFilter = when (filter) {
                TrafficFilter.ALL -> true
                TrafficFilter.COMPRESSED -> log.action == TrafficAction.COMPRESSED.name
                TrafficFilter.CACHED -> log.action == TrafficAction.CACHED.name
                TrafficFilter.BLOCKED -> log.action == TrafficAction.BLOCKED.name
                TrafficFilter.DIRECT -> log.action == TrafficAction.DIRECT.name
            }
            val matchesQuery = trimmed.isEmpty() ||
                log.host.contains(trimmed, ignoreCase = true) ||
                log.path.contains(trimmed, ignoreCase = true) ||
                log.resourceType.contains(trimmed, ignoreCase = true) ||
                log.category.contains(trimmed, ignoreCase = true) ||
                log.pageSection.contains(trimmed, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    val topConsumers: StateFlow<List<ConsumerStat>> = combine(
        repository.recentLogs,
        _consumerTab,
    ) { logs, tab ->
        TrafficBreakdownCalculator.build(logs, tab)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    val appTrafficSnapshot: StateFlow<AppTrafficSnapshot> = combine(
        _baselineUidBytes,
        _currentUidBytes,
        summary,
    ) { baseline, current, sum ->
        if (baseline < 0L || current < 0L) {
            AppTrafficSnapshot(supported = false)
        } else {
            val totalDelta = (current - baseline).coerceAtLeast(0L)
            val unproxied = (totalDelta - sum.totalTransferredBytes).coerceAtLeast(0L)
            AppTrafficSnapshot(
                totalUidBytes = totalDelta,
                unproxiedBytes = unproxied,
                supported = true,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppTrafficSnapshot(),
    )

    init {
        refreshCacheSize()
        refreshUidTraffic()
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
        if (tab == AppTab.SETTINGS) refreshCacheSize()
        if (tab == AppTab.TRAFFIC) refreshUidTraffic()
    }

    fun selectConsumerTab(tab: ConsumerTab) {
        _consumerTab.value = tab
        refreshUidTraffic()
    }

    fun onConsumerItemClicked(item: ConsumerStat) {
        if (item.logId != null) {
            val match = filteredLogs.value.firstOrNull { it.id == item.logId }
            if (match != null) {
                _selectedLog.value = match
                return
            }
        }
        if (item.filterQuery.isNotBlank()) {
            _selectedFilter.value = TrafficFilter.ALL
            _searchQuery.value = item.filterQuery
        }
    }

    fun refreshUidTraffic() {
        _currentUidBytes.value = TrafficClassifier.readAppUidBytes()
    }

    fun updateBrowserState(transform: (BrowserUiState) -> BrowserUiState) {
        _browserState.value = transform(_browserState.value)
    }

    fun openShortcut(url: String) {
        _pendingUrl.value = url
        _browserState.value = _browserState.value.copy(hasError = false)
        _selectedTab.value = AppTab.BROWSE
    }

    fun consumePendingUrl() {
        _pendingUrl.value = null
    }

    fun setFilter(filter: TrafficFilter) {
        _selectedFilter.value = filter
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun inspectLog(log: TrafficLogEntity?) {
        _selectedLog.value = log
    }

    fun toggleDarkMode() {
        viewModelScope.launch {
            repository.setDarkMode(!settings.value.darkMode)
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { repository.setDarkMode(enabled) }
    }

    fun setDataSaverMode(mode: DataSaverMode) {
        viewModelScope.launch {
            repository.setDataSaverMode(mode)
            _statusMessage.value = "${mode.label} mode enabled"
        }
    }

    fun setBlockAds(enabled: Boolean) {
        viewModelScope.launch { repository.setBlockAds(enabled) }
    }

    fun setGzipAndCache(enabled: Boolean) {
        viewModelScope.launch { repository.setGzipAndCache(enabled) }
    }

    fun setBlockMedia(enabled: Boolean) {
        viewModelScope.launch { repository.setBlockMedia(enabled) }
    }

    fun setBlockFonts(enabled: Boolean) {
        viewModelScope.launch { repository.setBlockFonts(enabled) }
    }

    fun setBlockAppPreview(enabled: Boolean) {
        viewModelScope.launch {
            repository.setBlockAppPreview(enabled)
            _statusMessage.value = if (enabled) "App preview paused" else "App preview enabled"
        }
    }

    fun setShowSavedDataInUrlBar(enabled: Boolean) {
        viewModelScope.launch { repository.setShowSavedDataInUrlBar(enabled) }
    }

    fun addDomainRule(domain: String, ruleType: RuleType) {
        viewModelScope.launch {
            repository.addDomainRule(domain, ruleType)
            _statusMessage.value = "${if (ruleType == RuleType.BLOCK) "Blocked" else "Allowed"} $domain"
        }
    }

    fun deleteDomainRule(domain: String) {
        viewModelScope.launch { repository.deleteDomainRule(domain) }
    }

    fun clearLogs() {
        viewModelScope.launch {
            repository.clearLogs()
            val nowBytes = TrafficClassifier.readAppUidBytes()
            _baselineUidBytes.value = nowBytes
            _currentUidBytes.value = nowBytes
            _statusMessage.value = "Traffic log & stats cleared"
        }
    }

    fun clearCache() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearHttpCache()
            _cacheSizeBytes.value = repository.getCacheSizeBytes()
            _statusMessage.value = "HTTP disk cache cleared"
        }
    }

    fun refreshCacheSize() {
        viewModelScope.launch(Dispatchers.IO) {
            _cacheSizeBytes.value = repository.getCacheSizeBytes()
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    class Factory(private val repository: StudioLiteRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StudioLiteViewModel(repository) as T
        }
    }
}
