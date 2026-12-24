package com.example.data.web

/**
 * Facade preserving the public API for all Vodafone eShop reservation scripts.
 * Implementations are split across focused internal objects:
 * - [VodafoneSearchDetectScript]: read-only search input and "لنفسي" detectors.
 * - [VodafoneReserveFlowScript]: line search/selection, plan click, and pause at "لنفسي".
 * - [VodafoneCheckoutScript]: cart proceed click and final complete-purchase button centering.
 * - [VodafoneFillDetailsScript]: buyer details fill, payment proof, consent checkbox, and go-to-payment click.
 */
object VodafoneReserveScript {

    const val POST_CARD_CLICK_DELAY_MS = 350L
    const val PRE_NEXT_CLICK_DELAY_MS = 250L

    const val STAGE_START = "START"
    const val STAGE_AFTER_CARD_CLICKED = "AFTER_CARD_CLICKED"
    const val STAGE_AFTER_LINE_CHOSEN = "AFTER_LINE_CHOSEN"
    const val STAGE_AFTER_PLAN_CHOSEN = "AFTER_PLAN_CHOSEN"

    const val CHECKOUT_PHASE_CART_PROCEED = "CART_PROCEED"
    const val CHECKOUT_PHASE_CENTER_COMPLETE_PURCHASE = "CENTER_COMPLETE_PURCHASE"

    fun buildDetectSearchInputPhoneJs(): String =
        VodafoneSearchDetectScript.buildDetectSearchInputPhoneJs()

    fun buildReserveNumberJs(
        phoneNumber: String,
        attemptNonce: Long = 0L,
        postCardClickDelayMs: Long = POST_CARD_CLICK_DELAY_MS,
        resumeStage: String = STAGE_START,
    ): String = VodafoneReserveFlowScript.buildReserveNumberJs(
        phoneNumber = phoneNumber,
        attemptNonce = attemptNonce,
        postCardClickDelayMs = postCardClickDelayMs,
        resumeStage = resumeStage,
    )

    fun buildDetectMyselfSelectedJs(): String =
        VodafoneSearchDetectScript.buildDetectMyselfSelectedJs()

    fun buildCheckoutStepJs(phase: String): String =
        VodafoneCheckoutScript.buildCheckoutStepJs(phase = phase)

    fun buildFillUserDetailsJs(
        nationalId: String,
        firstName: String,
        lastName: String,
        paymentProofOption: String = "DOCUMENTS",
        attemptNonce: Long = 0L,
        preNextClickDelayMs: Long = PRE_NEXT_CLICK_DELAY_MS,
    ): String = VodafoneFillDetailsScript.buildFillUserDetailsJs(
        nationalId = nationalId,
        firstName = firstName,
        lastName = lastName,
        paymentProofOption = paymentProofOption,
        attemptNonce = attemptNonce,
        preNextClickDelayMs = preNextClickDelayMs,
    )
}
