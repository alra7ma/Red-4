package com.example.ui.screens

import android.webkit.WebView
import com.example.data.web.VodafoneReserveScript
import com.example.util.ReserveUserProfile

internal data class ReserveEffectCallbacks(
    val loadUsers: () -> List<ReserveUserProfile>,
    val isWebViewAlive: () -> Boolean,
    val isPageTrusted: () -> Boolean,
    val getSelectedUser: () -> ReserveUserProfile?,
    val isPickerOpen: () -> Boolean,
    val getPickerDismissedForNonce: () -> Long,
    val onSelectSingleUser: (ReserveUserProfile) -> Unit,
    val onShowPicker: (List<ReserveUserProfile>) -> Unit,
    val onStatusChange: (String?) -> Unit,
    val onMyselfReady: () -> Unit,
    val onHideMyselfPrompt: () -> Unit,
    val onShowMyselfPrompt: () -> Unit,
    val onAutoFillUser: (ReserveUserProfile) -> Unit,
    val onShowNoUsers: () -> Unit,
    val onHideNoUsers: () -> Unit,
    val onSetRunnerActive: (Boolean) -> Unit,
    val onResetStateForRun: () -> Unit,
    val onReserveAttemptFinished: (
        isExternal: Boolean,
        activeNonce: Long,
        lineNotFoundNoClick: Boolean,
        statusMessage: String?,
        showMyselfPrompt: Boolean,
        incrementClearToken: Boolean,
    ) -> Unit,
    val onExternalHandled: () -> Unit,
)

internal suspend fun executeLiveReserveRequest(
    webView: WebView,
    isExternal: Boolean,
    isManual: Boolean,
    activeNonce: Long,
    numberToReserve: String,
    startingStage: String,
    callbacks: ReserveEffectCallbacks,
) {
    callbacks.onSetRunnerActive(true)
    callbacks.onResetStateForRun()
    var buyerPromptAttempted = startingStage == VodafoneReserveScript.STAGE_AFTER_CARD_CLICKED
    if (startingStage == VodafoneReserveScript.STAGE_AFTER_CARD_CLICKED) {
        val users = callbacks.loadUsers()
        when {
            users.size == 1 -> callbacks.onSelectSingleUser(users.first())
            users.size > 1 && callbacks.getPickerDismissedForNonce() != activeNonce ->
                callbacks.onShowPicker(users)
        }
        callbacks.onStatusChange(
            callbacks.getSelectedUser()?.let {
                "تم رصد الرقم المختار $numberToReserve لـ ${it.fullName} • جاري المتابعة…"
            } ?: "تم رصد الرقم المختار $numberToReserve • جاري الضغط على «إختر هذا الخط»…",
        )
    }

    val summary = try {
        runReserveNumberLoop(
            webView = webView,
            numberToReserve = numberToReserve,
            activeNonce = activeNonce,
            isManual = isManual,
            startingStage = startingStage,
            isWebViewAlive = callbacks.isWebViewAlive,
            isPageTrusted = callbacks.isPageTrusted,
            getSelectedUser = callbacks.getSelectedUser,
            onCardClickedForBuyerPrompt = {
                if (!buyerPromptAttempted &&
                    callbacks.getSelectedUser() == null &&
                    !callbacks.isPickerOpen() &&
                    callbacks.getPickerDismissedForNonce() != activeNonce
                ) {
                    buyerPromptAttempted = true
                    val users = callbacks.loadUsers()
                    when {
                        users.size == 1 -> callbacks.onSelectSingleUser(users.first())
                        users.size > 1 -> callbacks.onShowPicker(users)
                    }
                }
            },
            onStatusChange = callbacks.onStatusChange,
            onMyselfConfirmed = {
                callbacks.onMyselfReady()
                callbacks.onHideMyselfPrompt()
                resolveBuyerAfterMyselfSelected(
                    alreadySelectedUser = callbacks.getSelectedUser(),
                    loadUsers = callbacks.loadUsers,
                    onAutoFillUser = { user, message ->
                        callbacks.onStatusChange(message)
                        callbacks.onAutoFillUser(user)
                    },
                    onSelectSingleUser = callbacks.onSelectSingleUser,
                    onShowNoUsers = { message ->
                        callbacks.onStatusChange(message)
                        callbacks.onShowNoUsers()
                    },
                    onShowPicker = { users, message ->
                        callbacks.onHideNoUsers()
                        callbacks.onShowPicker(users)
                        callbacks.onStatusChange(message)
                    },
                )
            },
            onWaitingUserMyself = {
                callbacks.onStatusChange(null)
                callbacks.onShowMyselfPrompt()
            },
        )
    } finally {
        callbacks.onSetRunnerActive(false)
    }

    var shouldShowMyself = false
    val statusMsg = if (!summary.finished && !summary.myselfConfirmed) {
        when {
            summary.whoDropdownOpened -> {
                shouldShowMyself = true
                null
            }
            summary.planEverClicked -> {
                shouldShowMyself = true
                "تم اختيار الباقة • اختر «لنفسي» ثم اضغط «إتمام العملية»"
            }
            summary.lineButtonClicked -> "تم اختيار $numberToReserve • اضغط «إختار باقة» عند ظهورها"
            summary.cardEverClicked -> "تم اختيار الخط $numberToReserve • اضغط «إختر هذا الخط» أسفل الصفحة"
            else -> null
        }
    } else null

    callbacks.onReserveAttemptFinished(
        isExternal,
        activeNonce,
        summary.lineNotFoundAborted && !summary.cardEverClicked,
        if (!summary.finished && !summary.myselfConfirmed) statusMsg else null,
        shouldShowMyself,
        !summary.myselfConfirmed,
    )
    if (isExternal) {
        callbacks.onExternalHandled()
    }
}
