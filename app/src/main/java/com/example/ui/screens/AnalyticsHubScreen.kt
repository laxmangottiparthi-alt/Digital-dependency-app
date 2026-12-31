package com.example.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.AiChatMessage
import com.example.ai.AiChatStatus
import com.example.ai.AiPlanUiState
import com.example.data.model.RangeReport
import com.example.ui.viewmodel.AnalysisSubTab
import com.example.ui.viewmodel.DependencyUiState

/**
 * Unified ANALYTICS tab combining Reports Overview (daily/7d/30d/custom trends & snapshots)
 * with Patterns, Smart Feedback, Gemini AI Coach, Habits, and Self-Awareness Quiz.
 */
@Composable
fun AnalyticsHubScreen(
    state: DependencyUiState,
    activeTab: AnalysisSubTab,
    onSelectTab: (AnalysisSubTab) -> Unit,
    onDateRangeSelected: (String, String) -> Unit,
    onSaveSnapshot: (RangeReport) -> Unit,
    onSaveFeedbackNote: (title: String, body: String) -> Unit,
    onToggleHabit: (index: Int, completed: Boolean) -> Unit,
    onSaveAssessment: (Int) -> Unit,
    aiPlanState: AiPlanUiState,
    aiMessages: List<AiChatMessage>,
    aiChatStatus: AiChatStatus,
    onGenerateAiPlan: () -> Unit,
    onSendAiMessage: (String) -> Unit,
    onClearAiChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visibleTabs = listOf(
        AnalysisSubTab.OVERVIEW,
        AnalysisSubTab.PATTERNS,
        AnalysisSubTab.FEEDBACK,
        AnalysisSubTab.AI_COACH,
        AnalysisSubTab.HABITS,
        AnalysisSubTab.QUIZ
    )
    val selectedIndex = visibleTabs.indexOf(activeTab).coerceAtLeast(0)

    Column(modifier = modifier.fillMaxSize()) {
        PrimaryScrollableTabRow(
            selectedTabIndex = selectedIndex,
            edgePadding = 16.dp,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            visibleTabs.forEach { tab ->
                Tab(
                    selected = activeTab == tab,
                    onClick = { onSelectTab(tab) },
                    text = { Text(tab.label, maxLines = 1) },
                    modifier = Modifier.testTag("analytics_tab_${tab.name.lowercase()}")
                )
            }
        }

        when (activeTab) {
            AnalysisSubTab.OVERVIEW -> ReportsScreen(
                state = state,
                onDateRangeSelected = onDateRangeSelected,
                onSaveSnapshot = onSaveSnapshot
            )
            AnalysisSubTab.PATTERNS,
            AnalysisSubTab.FEEDBACK,
            AnalysisSubTab.AI_COACH,
            AnalysisSubTab.HABITS,
            AnalysisSubTab.QUIZ -> ActivityAnalysisScreen(
                state = state,
                activeTab = activeTab,
                focusState = com.example.ui.viewmodel.FocusTimerState(),
                onSelectTab = onSelectTab,
                onSaveFeedbackNote = onSaveFeedbackNote,
                onToggleHabit = onToggleHabit,
                onSelectFocusDuration = {},
                onStartFocus = {},
                onPauseFocus = {},
                onResetFocus = {},
                onToggleAutoLock = {},
                onRefreshFocusLockStatus = {},
                onSaveAssessment = onSaveAssessment,
                aiPlanState = aiPlanState,
                aiMessages = aiMessages,
                aiChatStatus = aiChatStatus,
                onGenerateAiPlan = onGenerateAiPlan,
                onSendAiMessage = onSendAiMessage,
                onClearAiChat = onClearAiChat,
                hideTabBar = true
            )
            AnalysisSubTab.FOCUS -> ReportsScreen(
                state = state,
                onDateRangeSelected = onDateRangeSelected,
                onSaveSnapshot = onSaveSnapshot
            )
        }
    }
}
