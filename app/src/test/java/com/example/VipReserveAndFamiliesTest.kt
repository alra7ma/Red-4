package com.example

import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.data.web.VodafoneReserveScript
import com.example.ui.theme.RedCounterTheme
import com.example.ui.vip.FamiliesTabScreen
import com.example.ui.vip.RegistrySearchMode
import com.example.ui.vip.RegistryTabScreen
import com.example.ui.vip.StatsTabScreen
import com.example.ui.vip.VaultTabScreen
import com.example.ui.vip.matchesRegistrySearch
import com.example.ui.vip.normalizeRegistrySearchDigits
import com.example.vip.SpecAnalyzer
import com.example.vip.VipVaultEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VipReserveAndFamiliesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `registry card shows reserve button without making card itself clickable`() {
        val analysis = SpecAnalyzer.analyzeHtml("<p>01043333506</p>")
        var reserved: String? = null
        composeRule.setContent {
            RedCounterTheme {
                RegistryTabScreen(
                    analysisResult = analysis,
                    onReserveNumber = { reserved = it },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("registry_card_01043333506").performScrollTo().assertHasNoClickAction()
        composeRule.onNodeWithTag("registry_reserve_01043333506").performScrollTo().assertIsDisplayed().performClick()
        assertEquals("01043333506", reserved)
    }

    @Test
    fun `registry shows added numbers button only on first run after increase and lists accepted and rejected`() {
        val base = SpecAnalyzer.analyzeHtml(
            """
            <p>01000007777</p>
            <p>01012345678</p>
            """.trimIndent()
        )
        val mixed = base.copy(
            analyzedNumbers = base.analyzedNumbers.map { item ->
                if (item.number == "01012345678") {
                    item.copy(acceptanceStatus = com.example.vip.AcceptanceStatus.REJECTED)
                } else {
                    item
                }
            }
        )

        val showFlag = androidx.compose.runtime.mutableStateOf(false)
        composeRule.setContent {
            RedCounterTheme {
                RegistryTabScreen(
                    analysisResult = mixed,
                    isFirstRunAfterIncrease = showFlag.value,
                    allAddedAfterIncreaseNumbers = setOf("01000007777", "01012345678"),
                    baselineRunTimestampMs = 1_700_000_000_000L,
                    baselineRunTitle = "فودافون ريد",
                    previousRunHasAllUnique = true,
                )
            }
        }
        composeRule.waitForIdle()
        // Normal run: only 2 buttons inside the unified box
        composeRule.onNodeWithTag("registry_first_run_scope_row").assertIsDisplayed()
        composeRule.onNodeWithTag("registry_show_all_added_after_surge_button").assertDoesNotExist()
        composeRule.onNodeWithTag("registry_filter_all_numbers").assertIsDisplayed()
        composeRule.onNodeWithTag("registry_filter_all_accepted").assertIsDisplayed()
        composeRule.onNodeWithTag("registry_filter_all_new_numbers").assertDoesNotExist()
        composeRule.onNodeWithTag("registry_filter_new_only").assertDoesNotExist()
        composeRule.onNode(hasText("كل الأرقام")).assertIsDisplayed()
        composeRule.onNode(hasText("الأرقام المقبولة فقط")).assertIsDisplayed()

        // Switch to all numbers -> both accepted and rejected cards visible with badges
        composeRule.onNodeWithTag("registry_filter_all_numbers").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("registry_card_01000007777").assertIsDisplayed()
        composeRule.onNodeWithTag("registry_card_01012345678").performScrollTo().assertIsDisplayed()
        composeRule.onNode(hasText("مرفوض")).assertDoesNotExist()
        composeRule.onNodeWithTag("registry_add_all_to_vault_button").assertDoesNotExist()

        // First run after increase: 4 buttons inside ONE unified box
        showFlag.value = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("registry_show_all_added_after_surge_button").assertDoesNotExist()
        composeRule.onNodeWithTag("registry_filter_all_numbers").assertIsDisplayed()
        composeRule.onNodeWithTag("registry_filter_all_new_numbers").assertIsDisplayed()
        composeRule.onNodeWithTag("registry_filter_all_accepted").assertIsDisplayed()
        composeRule.onNodeWithTag("registry_filter_new_only").assertIsDisplayed()
        composeRule.onNode(hasText("كل الأرقام")).assertIsDisplayed()
        composeRule.onNode(hasText("كل الأرقام الجديدة")).assertIsDisplayed()
        composeRule.onNode(hasText("كل الأرقام المقبولة")).assertIsDisplayed()
        composeRule.onNode(hasText("الأرقام الجديدة المقبولة")).assertIsDisplayed()

        // All new numbers shows both accepted and rejected with clean green/red frames only
        composeRule.onNodeWithTag("registry_filter_all_new_numbers").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("registry_card_01000007777").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("registry_card_01012345678").performScrollTo().assertIsDisplayed()
        composeRule.onNode(hasText("مرفوض")).assertDoesNotExist()
        composeRule.onNodeWithTag("registry_add_all_to_vault_button").assertDoesNotExist()

        // New accepted only -> empty because newlyArrivedNumbers wasn't supplied
        composeRule.onNodeWithTag("registry_filter_new_only").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("registry_new_only_empty").assertIsDisplayed()

        // All accepted -> shows only accepted card plus groups/list toggle and add-all button
        composeRule.onNodeWithTag("registry_filter_all_accepted").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("registry_accepted_display_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("registry_accepted_display_BY_GROUP").assertIsDisplayed()
        composeRule.onNodeWithTag("registry_accepted_display_LIST").assertIsDisplayed()
        composeRule.onNodeWithTag("registry_add_all_to_vault_button").assertIsDisplayed()
        composeRule.onNodeWithTag("registry_card_01000007777").assertIsDisplayed()
        composeRule.onNodeWithTag("registry_card_01012345678").assertDoesNotExist()
    }

    @Test
    fun `registry vodafone search bar filters by contains starts with and ends with`() {
        assertEquals("0103999", normalizeRegistrySearchDigits("٠١٠-٣٩٩٩ abc"))
        assertTrue(matchesRegistrySearch("01039991255", "999", RegistrySearchMode.CONTAINS))
        assertTrue(!matchesRegistrySearch("01039991255", "0104", RegistrySearchMode.STARTS_WITH))
        assertTrue(matchesRegistrySearch("01039991255", "0103", RegistrySearchMode.STARTS_WITH))
        assertTrue(matchesRegistrySearch("01039991255", "55", RegistrySearchMode.ENDS_WITH))
        assertTrue(!matchesRegistrySearch("01039991255", "12", RegistrySearchMode.ENDS_WITH))

        val base = SpecAnalyzer.analyzeHtml(
            """
            <p>01000007777</p>
            <p>01039991255</p>
            """.trimIndent()
        )
        composeRule.setContent {
            RedCounterTheme {
                RegistryTabScreen(analysisResult = base)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("registry_filter_all_numbers").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("registry_search_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("registry_search_mode_button").assertIsDisplayed()
        composeRule.onNode(hasText("اكتب رقم")).assertIsDisplayed()

        // Default CONTAINS mode
        composeRule.onNodeWithTag("registry_search_input").performTextInput("777")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("registry_card_01000007777").assertIsDisplayed()
        composeRule.onNodeWithTag("registry_card_01039991255").assertDoesNotExist()

        // Clear button restores both
        composeRule.onNodeWithTag("registry_search_clear").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("registry_card_01000007777").assertIsDisplayed()
        composeRule.onNodeWithTag("registry_card_01039991255").assertIsDisplayed()

        // Switch mode to ENDS_WITH
        composeRule.onNodeWithTag("registry_search_mode_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("registry_search_mode_ENDS_WITH").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("registry_search_input").performTextInput("55")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("registry_card_01039991255").assertIsDisplayed()
        composeRule.onNodeWithTag("registry_card_01000007777").assertDoesNotExist()
    }

    @Test
    fun `families tab wraps pair in its own box with registry-style buttons including reserve`() {
        val analysis = SpecAnalyzer.analyzeHtml(
            """
            <p>01022223300</p>
            <p>01022223301</p>
            """.trimIndent()
        )
        var reserved: String? = null
        var starred: String? = null
        composeRule.setContent {
            RedCounterTheme {
                FamiliesTabScreen(
                    analysisResult = analysis,
                    onToggleStar = { starred = it.number },
                    onReserveNumber = { reserved = it },
                )
            }
        }
        composeRule.waitForIdle()

        val prefix = "family_pair_1_01022223300"
        composeRule.onNode(hasText("سلسلة بفارق 1")).assertDoesNotExist()
        composeRule.onNode(hasText("سلسلة بفارق 1 (0)")).assertDoesNotExist()
        composeRule.onNodeWithTag("family_section_toggle_s1_chains").assertDoesNotExist()
        composeRule.onNodeWithTag("family_section_toggle_s1_pairs").assertIsDisplayed()
        composeRule.onNode(hasText("زوج بفارق 1 (1)")).assertIsDisplayed()
        composeRule.onNode(hasText("رقمان")).assertIsDisplayed()
        composeRule.onNodeWithTag("${prefix}_box").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("${prefix}_card_01022223300").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("${prefix}_card_01022223301").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("${prefix}_copy_01022223300").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("${prefix}_star_01022223300").performScrollTo().performClick()
        composeRule.onNodeWithTag("${prefix}_reserve_01022223301").performScrollTo().performClick()
        assertEquals("01022223300", starred)
        assertEquals("01022223301", reserved)

        // Collapse non-empty pairs header -> group box disappears; expand -> reappears
        composeRule.onNodeWithTag("family_section_toggle_s1_pairs").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("${prefix}_box").assertDoesNotExist()
        composeRule.onNodeWithTag("family_section_toggle_s1_pairs").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("${prefix}_box").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `stats detail view shows number only without any action buttons`() {
        val analysis = SpecAnalyzer.analyzeHtml("<p>01043333506</p>")
        composeRule.setContent {
            RedCounterTheme {
                StatsTabScreen(
                    analysisResult = analysis,
                    onReserveNumber = {},
                    onCopiedReport = {},
                )
            }
        }
        composeRule.waitForIdle()

        val targetRow = listOf(8, 9, 10, 5, 6, 7).first { idx ->
            analysis.statsTable20.firstOrNull { it.index == idx }?.count ?: 0 > 0
        }
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("stats_row_$targetRow"))
        composeRule.onNodeWithTag("stats_row_$targetRow").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("stats_card_01043333506").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("stats_reserve_01043333506").assertDoesNotExist()
        composeRule.onNodeWithTag("stats_star_01043333506").assertDoesNotExist()
        composeRule.onNodeWithTag("stats_copy_01043333506").assertDoesNotExist()
    }

    @Test
    fun `vault shows only number and delete button inside each card`() {
        val analysis = SpecAnalyzer.analyzeHtml("<p>01043333506</p>")
        val entries = listOf(
            VipVaultEntry(number = "01043333506", savedAtMs = 1L),
            VipVaultEntry(number = "01099998888", savedAtMs = 2L),
        )
        composeRule.setContent {
            RedCounterTheme {
                VaultTabScreen(
                    vaultEntries = entries,
                    analysisResult = analysis,
                    onUpdateNote = { _, _ -> },
                    onRemoveEntry = {},
                    onReserveNumber = { _, _ -> },
                    onCopied = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("vault_delete_btn_01043333506").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("vault_delete_btn_01099998888").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("vault_reserve_btn_01043333506").assertDoesNotExist()
        composeRule.onNodeWithTag("vault_copy_btn_01043333506").assertDoesNotExist()
        composeRule.onNodeWithTag("vault_edit_note_btn_01043333506").assertDoesNotExist()
    }

    @Test
    fun `stats chain and pair rows render each group with number-only cards and no action buttons`() {
        val analysis = SpecAnalyzer.analyzeHtml(
            """
            <p>01022223300</p>
            <p>01022223400</p>
            <p>01022223500</p>
            <p>01022224000</p>
            <p>01022224100</p>
            <p>01022224200</p>
            <p>01039991722</p>
            <p>01039991766</p>
            <p>01039991822</p>
            <p>01039991866</p>
            """.trimIndent()
        )
        composeRule.setContent {
            RedCounterTheme {
                StatsTabScreen(
                    analysisResult = analysis,
                    onToggleStar = {},
                    onReserveNumber = {},
                    onCopiedReport = {},
                )
            }
        }
        composeRule.waitForIdle()

        // Row 22 = سلسلة بفارق 100
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("stats_row_22"))
        composeRule.onNodeWithTag("stats_row_22").performClick()
        composeRule.waitForIdle()

        val chain1Prefix = "stats_chain_100_01022223300"
        val chain2Prefix = "stats_chain_100_01022224000"
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("${chain1Prefix}_box"))
        composeRule.onNodeWithTag("${chain1Prefix}_box").assertIsDisplayed()
        composeRule.onAllNodes(hasText("3 أرقام"))[0].assertIsDisplayed()
        composeRule.onNode(hasText("طول 3", substring = true)).assertDoesNotExist()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("${chain1Prefix}_card_01022223300"))
        composeRule.onNodeWithTag("${chain1Prefix}_card_01022223300").assertIsDisplayed()
        composeRule.onNodeWithTag("${chain1Prefix}_copy_01022223300").assertDoesNotExist()
        composeRule.onNodeWithTag("${chain1Prefix}_star_01022223300").assertDoesNotExist()
        composeRule.onNodeWithTag("${chain1Prefix}_reserve_01022223300").assertDoesNotExist()

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("stats_group_divider_1"))
        composeRule.onNodeWithTag("stats_group_divider_1").assertIsDisplayed()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("${chain2Prefix}_box"))
        composeRule.onNodeWithTag("${chain2Prefix}_box").assertIsDisplayed()
        composeRule.onNodeWithTag("${chain2Prefix}_reserve_01022224200").assertDoesNotExist()

        // Return to Stats list and open Row 23 = زوج بفارق 100
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("stats_detail_back_button"))
        composeRule.onNodeWithTag("stats_detail_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("stats_row_23"))
        composeRule.onNodeWithTag("stats_row_23").performClick()
        composeRule.waitForIdle()

        // Header shows 2 (number of pairs) instead of 4 (number of individual lines)
        composeRule.onNode(hasText("2")).assertIsDisplayed()
        composeRule.onNode(hasText("4")).assertDoesNotExist()

        val pair1Prefix = "stats_pair_100_01039991722"
        val pair2Prefix = "stats_pair_100_01039991766"
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("${pair1Prefix}_box"))
        composeRule.onNodeWithTag("${pair1Prefix}_box").assertIsDisplayed()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("${pair1Prefix}_card_01039991822"))
        composeRule.onNodeWithTag("${pair1Prefix}_card_01039991822").assertIsDisplayed()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("${pair2Prefix}_box"))
        composeRule.onNodeWithTag("${pair2Prefix}_box").assertIsDisplayed()
        composeRule.onNodeWithTag("${pair2Prefix}_reserve_01039991866").assertDoesNotExist()
    }

    @Test
    fun `families scope toggle switches between accepted only and all unique numbers`() {
        val base = SpecAnalyzer.analyzeHtml(
            """
            <p>01022223300</p>
            <p>01022223301</p>
            """.trimIndent()
        )
        // Mark the second number as rejected while keeping it in analyzedNumbers
        val mixed = base.copy(
            analyzedNumbers = base.analyzedNumbers.map { item ->
                if (item.number == "01022223301") {
                    item.copy(acceptanceStatus = com.example.vip.AcceptanceStatus.REJECTED)
                } else {
                    item
                }
            }
        )
        composeRule.setContent {
            RedCounterTheme {
                FamiliesTabScreen(analysisResult = mixed)
            }
        }
        composeRule.waitForIdle()

        // Default: accepted only -> rejected number excluded, so pair does not exist
        composeRule.onNode(hasText("من المقبولة فقط")).assertIsDisplayed()
        composeRule.onNodeWithTag("family_pair_1_01022223300_box").assertDoesNotExist()

        // Toggle to all unique numbers -> pair appears
        composeRule.onNodeWithTag("family_scope_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasText("من كل الأرقام")).assertIsDisplayed()
        composeRule.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasTestTag("family_pair_1_01022223300_box"))
        composeRule.onNodeWithTag("family_pair_1_01022223300_box").assertIsDisplayed()

        // Toggle back to accepted only -> pair disappears again
        composeRule.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasTestTag("family_scope_toggle"))
        composeRule.onNodeWithTag("family_scope_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasText("من المقبولة فقط")).assertIsDisplayed()
        composeRule.onNodeWithTag("family_pair_1_01022223300_box").assertDoesNotExist()
    }

    @Test
    fun `reserve script sanitizes digits and stops at myself without auto clicking`() {
        val js = VodafoneReserveScript.buildReserveNumberJs(
            phoneNumber = "010 4333-3506",
            attemptNonce = 7L,
            resumeStage = VodafoneReserveScript.STAGE_AFTER_PLAN_CHOSEN,
        )
        assertTrue(js.contains("01043333506"))
        assertTrue(js.contains("043333506"))
        assertTrue(js.contains("43333506"))
        assertTrue(js.contains("01043333506_7"))
        assertTrue(js.contains("350"))
        assertTrue(js.contains("عدد الخطوط"))
        assertTrue(js.contains("CARD_CLICKED_WAITING_DELAY"))
        assertTrue(js.contains("اختر هذا الخط"))
        assertTrue(js.contains("isFixedOrSticky"))
        assertTrue(js.contains("اختار باقه"))
        assertTrue(js.contains("red+ essential"))
        assertTrue(js.contains("بتشتري لمين"))
        assertTrue(js.contains("لنفسي"))
        assertTrue(js.contains("AFTER_PLAN_CHOSEN"))
        assertTrue(js.contains("queryAllDeep"))
        assertTrue(js.contains("isMyselfConfirmedInDom"))
        assertTrue(js.contains("MYSELF_SELECTED"))
        assertTrue(js.contains("WAITING_USER_MYSELF"))
        assertTrue(js.contains("whoScrolledIntoView"))
        assertTrue(js.contains("frameElement"))
        assertTrue(js.contains("needsRealTap"))
        assertTrue(js.contains("setFrameworkValue"))
        assertTrue(js.contains("LINE_NOT_FOUND"))
        assertTrue(js.contains("getLineAvailabilityState"))
        assertTrue(js.contains("isNoNumbersText"))
        assertTrue(js.contains("parseCounterCount"))

        // Ensure all automated clicking/mutation logic for "لنفسي" has been removed
        assertTrue(!js.contains("preferredStrategy"))
        assertTrue(!js.contains("selectNativeOption"))
        assertTrue(!js.contains("findMyselfOptionInPopup"))
        assertTrue(!js.contains("invokeReactPropsHandler"))
        assertTrue(!js.contains("dispatchPointerMouseClick"))
        assertTrue(!js.contains("strategyUsed"))
        assertTrue(!js.contains("triedStrategies"))
        assertTrue(!js.contains("dispatchKey"))
        assertTrue(!js.contains("who_dropdown_clicked"))
    }

    @Test
    fun `detect myself script is read only and never clicks or scrolls`() {
        val js = VodafoneReserveScript.buildDetectMyselfSelectedJs()
        assertTrue(js.contains("isMyselfConfirmedInDom"))
        assertTrue(js.contains("selected"))
        assertTrue(js.contains("بتشتري لمين"))
        assertTrue(js.contains("لنفسي"))
        assertTrue(!js.contains(".click("))
        assertTrue(!js.contains("scrollIntoView"))
        assertTrue(!js.contains("dispatchEvent"))
    }

    @Test
    fun `checkout step script clicks proceed to payment and centers complete purchase without clicking`() {
        val cartJs = VodafoneReserveScript.buildCheckoutStepJs(
            VodafoneReserveScript.CHECKOUT_PHASE_CART_PROCEED,
        )
        assertTrue(cartJs.contains("CART_PROCEED"))
        assertTrue(cartJs.contains("المتابعه الي الدفع"))
        assertTrue(cartJs.contains("الذهاب للدفع"))
        assertTrue(cartJs.contains("CART_PROCEED_CLICKED"))
        assertTrue(cartJs.contains("COMPLETE_PURCHASE_VISIBLE"))
        assertTrue(cartJs.contains("WAITING_CART_BUTTON"))

        val finalJs = VodafoneReserveScript.buildCheckoutStepJs(
            VodafoneReserveScript.CHECKOUT_PHASE_CENTER_COMPLETE_PURCHASE,
        )
        assertTrue(finalJs.contains("CENTER_COMPLETE_PURCHASE"))
        assertTrue(finalJs.contains("اتمام عمليه الشراء"))
        assertTrue(finalJs.contains("scrollIntoView({ behavior: \"auto\", block: \"center\" })"))
        assertTrue(finalJs.contains("visualViewport"))
        assertTrue(finalJs.contains("COMPLETE_PURCHASE_CENTERED"))
        assertTrue(finalJs.contains("WAITING_COMPLETE_PURCHASE"))
        assertTrue(!finalJs.contains("dispatchTapClick(completeBtn)"))
        assertTrue(!finalJs.contains("completeBtn.click("))
    }

    @Test
    fun `fill user details script embeds escaped profile fields excludes factory serial and selects payment proof after next`() {
        val js = VodafoneReserveScript.buildFillUserDetailsJs(
            nationalId = "2990101-1234567",
            firstName = "أحمد",
            lastName = "محمد",
            paymentProofOption = "DEPOSIT",
            attemptNonce = 42L,
        )
        assertTrue(js.contains("29901011234567"))
        assertTrue(js.contains("أحمد"))
        assertTrue(js.contains("محمد"))
        assertTrue(js.contains("DEPOSIT"))
        assertTrue(js.contains("fill_42"))
        assertTrue(js.contains("المصنع"))
        assertTrue(js.contains("el.maxLength === 14"))
        assertTrue(js.contains("الرقم القومي"))
        assertTrue(js.contains("الاسم الاول"))
        assertTrue(js.contains("الاسم الاخير"))
        assertTrue(js.contains("fieldsFilledAt"))
        assertTrue(js.contains("preNextDelayMs = 250"))
        assertTrue(!js.contains("scrollBy(0, 360)"))
        assertTrue(!js.contains("scrollBy(0, 280)"))
        assertTrue(!js.contains("nextBtn.scrollIntoView"))
        assertTrue(js.contains("التالي"))
        assertTrue(js.contains("NEXT_CLICKED_WAITING_PAYMENT"))
        assertTrue(js.contains("بيانات دعم الدفع"))
        assertTrue(js.contains("تقديم احد المستندات"))
        assertTrue(js.contains("دفع مبلغ التامين"))
        assertTrue(js.contains("VERIFYING_PAYMENT_OPTION"))
        assertTrue(js.contains("paymentSelected"))
        assertTrue(js.contains("اقر علي مشاركه بياناتي"))
        assertTrue(js.contains("فوداوفن"))
        assertTrue(js.contains("WAITING_CONSENT_CHECKBOX"))
        assertTrue(js.contains("VERIFYING_CONSENT_CHECKBOX"))
        assertTrue(js.contains("consentChecked"))
        assertTrue(js.contains("الذهاب للدفع"))
        assertTrue(js.contains("WAITING_GO_TO_PAYMENT"))
        assertTrue(js.contains("goToPaymentClicked"))
        assertTrue(js.contains("queryAllDeep"))
    }

    @Test
    fun `reserve users store enforces pin lock and manages encrypted user profiles`() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val store = com.example.util.ReserveUsersStore(context)
        context.getSharedPreferences("red3_reserve_users_secure", android.content.Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        assertTrue(!store.hasPin())
        assertTrue(!com.example.util.ReserveUsersStore.isValidPin("123"))
        assertTrue(com.example.util.ReserveUsersStore.isValidPin("1234"))
        assertTrue(!com.example.util.ReserveUsersStore.isValidNationalId("12345"))
        assertTrue(com.example.util.ReserveUsersStore.isValidNationalId("29901011234567"))

        assertTrue(store.setPin("2580"))
        assertTrue(store.hasPin())
        assertTrue(store.verifyPin("2580"))
        assertTrue(!store.verifyPin("0000"))
        assertTrue(!store.changePin("9999", "1357"))
        assertTrue(store.changePin("2580", "1357"))
        assertTrue(!store.verifyPin("2580"))
        assertTrue(store.verifyPin("1357"))

        val u1 = com.example.util.ReserveUserProfile(
            id = "u1",
            nationalId = "29901011234567",
            firstName = "أحمد",
            lastName = "علي",
            paymentProofOption = com.example.util.PaymentProofOption.DOCUMENTS,
        )
        val u2 = com.example.util.ReserveUserProfile(
            id = "u2",
            nationalId = "30002027654321",
            firstName = "سارة",
            lastName = "حسن",
            paymentProofOption = com.example.util.PaymentProofOption.DEPOSIT,
        )
        assertEquals("••••••••••4567", u1.maskedNationalId())
        assertEquals("أحمد علي", u1.fullName)
        assertEquals(
            com.example.util.PaymentProofOption.DOCUMENTS,
            com.example.util.PaymentProofOption.fromStored(null),
        )
        assertEquals(
            com.example.util.PaymentProofOption.DEPOSIT,
            com.example.util.PaymentProofOption.fromStored("DEPOSIT"),
        )

        store.upsertUser(u1)
        store.upsertUser(u2)
        val loaded = store.loadUsers()
        assertEquals(2, loaded.size)
        assertEquals("29901011234567", loaded[0].nationalId)
        assertEquals(com.example.util.PaymentProofOption.DOCUMENTS, loaded[0].paymentProofOption)
        assertEquals("سارة حسن", loaded[1].fullName)
        assertEquals(com.example.util.PaymentProofOption.DEPOSIT, loaded[1].paymentProofOption)

        val updated = u1.copy(
            firstName = "محمود",
            paymentProofOption = com.example.util.PaymentProofOption.DEPOSIT,
        )
        store.upsertUser(updated)
        val reloadedU1 = store.loadUsers().first { it.id == "u1" }
        assertEquals("محمود علي", reloadedU1.fullName)
        assertEquals(com.example.util.PaymentProofOption.DEPOSIT, reloadedU1.paymentProofOption)

        store.deleteUser("u1")
        val afterDelete = store.loadUsers()
        assertEquals(1, afterDelete.size)
        assertEquals("u2", afterDelete[0].id)
    }

    @Test
    fun `reserve back navigation steps back only during active reserve flow`() {
        assertEquals(
            com.example.ui.screens.ReserveBackAction.EXIT_TO_APP,
            com.example.ui.screens.resolveReserveBackAction(
                isReserveFlowActive = false,
                isUserPickerOpen = false,
                canWebViewGoBack = true,
            ),
        )
        assertEquals(
            com.example.ui.screens.ReserveBackAction.EXIT_TO_APP,
            com.example.ui.screens.resolveReserveBackAction(
                isReserveFlowActive = false,
                isUserPickerOpen = true,
                canWebViewGoBack = true,
            ),
        )
        assertEquals(
            com.example.ui.screens.ReserveBackAction.DISMISS_USER_PICKER,
            com.example.ui.screens.resolveReserveBackAction(
                isReserveFlowActive = true,
                isUserPickerOpen = true,
                canWebViewGoBack = true,
            ),
        )
        assertEquals(
            com.example.ui.screens.ReserveBackAction.WEBVIEW_GO_BACK,
            com.example.ui.screens.resolveReserveBackAction(
                isReserveFlowActive = true,
                isUserPickerOpen = false,
                canWebViewGoBack = true,
            ),
        )
        assertEquals(
            com.example.ui.screens.ReserveBackAction.EXIT_TO_APP,
            com.example.ui.screens.resolveReserveBackAction(
                isReserveFlowActive = true,
                isUserPickerOpen = false,
                canWebViewGoBack = false,
            ),
        )
    }

    @Test
    fun `reserve script resumes directly after card click when selected area has number`() {
        val resumeJs = VodafoneReserveScript.buildReserveNumberJs(
            phoneNumber = "01039992334",
            resumeStage = VodafoneReserveScript.STAGE_AFTER_CARD_CLICKED,
        )
        assertTrue(resumeJs.contains("AFTER_CARD_CLICKED"))
        assertTrue(resumeJs.contains("state.cardClicked = true"))
    }

    @Test
    fun `registry search bar shows live displayed count badge next to clear button`() {
        val base = SpecAnalyzer.analyzeHtml(
            """
            <p>01000007777</p>
            <p>01039991255</p>
            <p>01039991655</p>
            """.trimIndent()
        )
        composeRule.setContent {
            RedCounterTheme {
                RegistryTabScreen(analysisResult = base)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("registry_filter_all_numbers").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("registry_displayed_count_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("registry_search_input").performTextInput("999")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("registry_displayed_count_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("registry_search_clear").assertIsDisplayed()
    }

    @Test
    fun `registry sort bar appears only for all and all-new modes and sorts correctly`() {
        val base = SpecAnalyzer.analyzeHtml(
            """
            <p>01000007777</p>
            <p>01012345678</p>
            <p>01000001111</p>
            <p>01010000000</p>
            """.trimIndent()
        )
        val mixed = base.copy(
            analyzedNumbers = base.analyzedNumbers.map { item ->
                if (item.number == "01012345678" || item.number == "01010000000") {
                    item.copy(acceptanceStatus = com.example.vip.AcceptanceStatus.REJECTED)
                } else {
                    item
                }
            }
        )

        val asc = com.example.ui.vip.sortRegistryNumbers(
            mixed.analyzedNumbers,
            com.example.ui.vip.RegistrySortOrder.ASCENDING,
        ).map { it.number }
        assertEquals(listOf("01000001111", "01000007777", "01010000000", "01012345678"), asc)

        val acceptedFirst = com.example.ui.vip.sortRegistryNumbers(
            mixed.analyzedNumbers,
            com.example.ui.vip.RegistrySortOrder.ACCEPTED_FIRST,
        ).map { it.number }
        assertEquals(listOf("01000001111", "01000007777", "01010000000", "01012345678"), acceptedFirst)

        val rejectedFirst = com.example.ui.vip.sortRegistryNumbers(
            mixed.analyzedNumbers,
            com.example.ui.vip.RegistrySortOrder.REJECTED_FIRST,
        ).map { it.number }
        assertEquals(listOf("01010000000", "01012345678", "01000001111", "01000007777"), rejectedFirst)

        composeRule.setContent {
            RedCounterTheme {
                RegistryTabScreen(
                    analysisResult = mixed,
                    isFirstRunAfterIncrease = true,
                    allAddedAfterIncreaseNumbers = setOf("01000007777", "01012345678"),
                )
            }
        }
        composeRule.waitForIdle()

        // Default on first run after increase is ALL_NEW_NUMBERS => sort bar is visible
        composeRule.onNodeWithTag("registry_sort_bar").assertIsDisplayed()

        // Hidden in ALL_ACCEPTED
        composeRule.onNodeWithTag("registry_filter_all_accepted").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("registry_sort_bar").assertDoesNotExist()

        // Shown in ALL_NUMBERS
        composeRule.onNodeWithTag("registry_filter_all_numbers").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("registry_sort_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("registry_sort_ASCENDING").assertIsDisplayed()
        composeRule.onNodeWithTag("registry_sort_ACCEPTED_FIRST").assertIsDisplayed()
        composeRule.onNodeWithTag("registry_sort_REJECTED_FIRST").assertIsDisplayed().performClick()

        // Shown in ALL_NEW_NUMBERS
        composeRule.onNodeWithTag("registry_filter_all_new_numbers").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("registry_sort_bar").assertIsDisplayed()

        // Hidden in NEW_ACCEPTED
        composeRule.onNodeWithTag("registry_filter_new_only").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("registry_sort_bar").assertDoesNotExist()
    }

    @Test
    fun `computeVaryingDigitIndices highlights exact stepping positions in chains and pairs`() {
        // +100 chain like screenshot: 010 3 999 [16/17/18] 55
        assertEquals(
            setOf(8),
            com.example.ui.vip.computeVaryingDigitIndices(
                listOf("01039991655", "01039991755", "01039991855"),
            ),
        )
        // Carry across tens digit
        assertEquals(
            setOf(7, 8),
            com.example.ui.vip.computeVaryingDigitIndices(
                listOf("01039991955", "01039992055", "01039992155"),
            ),
        )
        // Single number or mismatched lengths produce empty set
        assertTrue(com.example.ui.vip.computeVaryingDigitIndices(listOf("01039991655")).isEmpty())
        assertTrue(com.example.ui.vip.computeVaryingDigitIndices(listOf("01039991655", "123")).isEmpty())
    }

    @Test
    fun `families highlight stepping chip without font size button`() {
        val analysis = SpecAnalyzer.analyzeHtml(
            """
            <p>01039991655</p>
            <p>01039991755</p>
            <p>01039991855</p>
            """.trimIndent()
        )
        composeRule.setContent {
            RedCounterTheme {
                FamiliesTabScreen(analysisResult = analysis)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vip_font_size_button").assertDoesNotExist()
        composeRule.onNodeWithTag("family_scope_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("anatomy_step_chip_01039991655_3"))
        composeRule.onNodeWithTag("anatomy_step_chip_01039991655_3").assertIsDisplayed()
    }
}
