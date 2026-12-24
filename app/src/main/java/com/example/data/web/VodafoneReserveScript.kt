package com.example.data.web

import org.json.JSONObject

/**
 * Builds JavaScript evaluated inside the live Vodafone eShop WebView to execute the
 * reservation flow:
 * 1. Paste the target phone number into the "الرقم يشمل" search/filter input.
 * 2. Click the matching line chip/card located above the "عدد الخطوط" counter.
 * 3. Wait a short settle delay ([POST_CARD_CLICK_DELAY_MS]) after selecting the line and dynamically
 *    click as soon as "إختر هذا الخط" is enabled.
 * 4. Click the sticky "إختر هذا الخط" button at the bottom of the page.
 * 5. Wait for the "الباقات" page and click "إختار باقة" (preferring RED+ ESSENTIAL).
 * 6. On the "الملخص" page, scroll once to "بتشتري لمين؟" and stop at WAITING_USER_MYSELF
 *    (zero automated clicks/mutations on "لنفسي"). Once the user selects "لنفسي" manually,
 *    [buildDetectMyselfSelectedJs] detects it so [buildFillUserDetailsJs] resumes automatically.
 * 7. [buildFillUserDetailsJs] fills National ID, first name, last name, clicks "التالي",
 *    selects the payment proof option, checks the consent checkbox, and clicks "الذهاب للدفع".
 * 8. [buildCheckoutStepJs] clicks the sticky "المتابعة إلى الدفع" button on the cart page,
 *    then scrolls down on the final checkout page so "اتمام عملية الشراء" sits centered on screen
 *    for the user to tap manually.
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

    /**
     * Lightweight read-only JS check that inspects the Vodafone "الرقم يشمل" search input
     * (including Shadow DOM) so manual phone entry can automatically continue the reservation flow.
     */
    fun buildDetectSearchInputPhoneJs(): String {
        return """
        (function() {
            function queryAllDeep(selector, root) {
                var results = [];
                var visited = [];
                function walk(node) {
                    if (!node || visited.indexOf(node) !== -1) return;
                    visited.push(node);
                    try {
                        if (node.querySelectorAll) {
                            var matched = node.querySelectorAll(selector);
                            for (var i = 0; i < matched.length; i++) results.push(matched[i]);
                            var all = node.querySelectorAll("*");
                            for (var j = 0; j < all.length; j++) {
                                if (all[j].shadowRoot) walk(all[j].shadowRoot);
                            }
                        }
                    } catch (e) {}
                }
                walk(root || document);
                return results;
            }
            function norm(t) {
                return (t || "").replace(/[\u200B-\u200F\u202A-\u202E\u2066-\u2069\uFEFF\u00AD\u0640]/g, "")
                    .replace(/[\u00a0\u2009\u202f]/g, " ")
                    .replace(/\s+/g, " ")
                    .trim();
            }
            function toAsciiDigits(t) {
                return (t || "")
                    .replace(/[٠-٩]/g, function(d) { return String(d.charCodeAt(0) - 1632); })
                    .replace(/[۰-۹]/g, function(d) { return String(d.charCodeAt(0) - 1776); })
                    .replace(/[^\d]/g, "");
            }
            function isVisible(el) {
                if (!el) return false;
                var style = window.getComputedStyle(el);
                if (!style || style.display === "none" || style.visibility === "hidden" || parseFloat(style.opacity || "1") === 0) {
                    return false;
                }
                var rect = el.getBoundingClientRect();
                return rect.width > 0 && rect.height > 0;
            }
            function normArBase(t) {
                return norm(t).toLowerCase()
                    .replace(/[\u064B-\u065F\u0670]/g, "")
                    .replace(/[إأآٱ]/g, "ا")
                    .replace(/ى/g, "ي")
                    .replace(/ة/g, "ه");
            }
            function findSelectedNumberInBox() {
                var headerNodes = queryAllDeep("h1, h2, h3, h4, h5, h6, p, span, div, label, strong");
                var bestHeader = null;
                var bestHeaderArea = Infinity;
                for (var h = 0; h < headerNodes.length; h++) {
                    var hn = headerNodes[h];
                    if (hn.children.length > 3 || !isVisible(hn)) continue;
                    var ht = normArBase(hn.textContent || "");
                    if (!ht || ht.length > 60) continue;
                    if (ht.indexOf("الارقام المختاره") !== -1 ||
                        ht.indexOf("الرقم المختار") !== -1 ||
                        ht.indexOf("selected numbers") !== -1 ||
                        ht.indexOf("selected number") !== -1) {
                        var hr = hn.getBoundingClientRect();
                        var ha = hr.width * hr.height;
                        if (ha > 0 && ha < bestHeaderArea) {
                            bestHeaderArea = ha;
                            bestHeader = hn;
                        }
                    }
                }
                if (!bestHeader) return "";
                var headerTextAscii = norm(bestHeader.textContent || "")
                    .replace(/[٠-٩]/g, function(d) { return String(d.charCodeAt(0) - 1632); })
                    .replace(/[۰-۹]/g, function(d) { return String(d.charCodeAt(0) - 1776); });
                if (/(?:^|\s)0\s*\/\s*\d+/.test(headerTextAscii)) {
                    return "";
                }
                var cur = bestHeader.parentElement;
                for (var depth = 0; cur && cur !== document.body && depth < 4; depth++) {
                    var curText = norm(cur.textContent || "");
                    if (curText.indexOf("عدد الخطوط") !== -1) break;
                    var curAscii = curText
                        .replace(/[٠-٩]/g, function(d) { return String(d.charCodeAt(0) - 1632); })
                        .replace(/[۰-۹]/g, function(d) { return String(d.charCodeAt(0) - 1776); });
                    var matches = curAscii.match(/01\d{9}/g) || [];
                    var unique = [];
                    for (var m = 0; m < matches.length; m++) {
                        if (unique.indexOf(matches[m]) === -1) unique.push(matches[m]);
                    }
                    if (unique.length >= 1 && unique.length <= 4) {
                        return unique[0];
                    }
                    if (unique.length > 4) break;
                    cur = cur.parentElement;
                }
                return "";
            }
            var bodyText = document.body ? (document.body.innerText || document.body.textContent || "") : "";
            if (/بتشتري\s*لم[ي]?ن|who are you buying for/i.test(bodyText)) {
                return JSON.stringify({
                    found: false,
                    digits: "",
                    maxLength: -1,
                    isFocused: false,
                    hasMatchingLine: false,
                    noNumbers: false,
                    counterValue: -1,
                    hasSelectedNumber: false,
                    selectedNumberDigits: ""
                });
            }
            var selectedNumberDigits = findSelectedNumberInBox();
            if (selectedNumberDigits) {
                return JSON.stringify({
                    found: true,
                    digits: "",
                    maxLength: -1,
                    isFocused: false,
                    hasMatchingLine: true,
                    noNumbers: false,
                    counterValue: -1,
                    hasSelectedNumber: true,
                    selectedNumberDigits: selectedNumberDigits
                });
            }
            var inputs = queryAllDeep("input");
            var best = null;
            var bestScore = -1;
            var kwRe = /رقم|يشمل|بحث|ابحث|أبحث|خط|موبايل|010|search|number|phone|mobile|line|msisdn|digit|filter/i;
            for (var i = 0; i < inputs.length; i++) {
                var inp = inputs[i];
                var type = (inp.getAttribute("type") || "text").toLowerCase();
                if (type === "hidden" || type === "checkbox" || type === "radio" || type === "submit" || type === "button" || type === "password" || type === "email" || type === "file") {
                    continue;
                }
                if (inp.disabled || inp.readOnly || !isVisible(inp)) continue;
                var parentText = inp.parentElement ? norm(inp.parentElement.textContent || "").slice(0, 80) : "";
                var meta = norm(
                    (inp.getAttribute("placeholder") || "") + " " +
                    (inp.getAttribute("aria-label") || "") + " " +
                    (inp.getAttribute("name") || "") + " " +
                    (inp.getAttribute("id") || "") + " " +
                    (inp.className || "") + " " +
                    parentText
                );
                var score = 0;
                if (kwRe.test(meta)) score += 60;
                if (inp.closest && inp.closest("vf-lines-pool, #red-panel, #flex-panel, [class*='line'], [class*='search'], [class*='filter']")) score += 45;
                if (type === "tel" || type === "search" || type === "number") score += 25;
                var maxLen = inp.maxLength || -1;
                if (maxLen === 11 || maxLen === 9 || maxLen === 8) score += 25;
                if (score <= 0) {
                    var rect = inp.getBoundingClientRect();
                    if (rect.width >= 100 && type === "text") score += 10;
                }
                if (score > bestScore) {
                    bestScore = score;
                    best = inp;
                }
            }
            if (!best || bestScore < 10) {
                return JSON.stringify({
                    found: false,
                    digits: "",
                    maxLength: -1,
                    isFocused: false,
                    hasMatchingLine: false,
                    noNumbers: false,
                    counterValue: -1,
                    hasSelectedNumber: false,
                    selectedNumberDigits: ""
                });
            }
            var inputDigits = toAsciiDigits(best.value || "");
            function normAr(t) {
                return norm(t).toLowerCase()
                    .replace(/[\u064B-\u065F\u0670]/g, "")
                    .replace(/[إأآٱ]/g, "ا")
                    .replace(/ى/g, "ي")
                    .replace(/ة/g, "ه");
            }
            function toAsciiAll(t) {
                return (t || "")
                    .replace(/[٠-٩]/g, function(d) { return String(d.charCodeAt(0) - 1632); })
                    .replace(/[۰-۹]/g, function(d) { return String(d.charCodeAt(0) - 1776); });
            }
            function isCounterLabel(t) {
                var a = normAr(t);
                if (!a || a.length > 64) return false;
                return a.indexOf("عدد الخطوط") !== -1 || a.indexOf("number of lines") !== -1 || a.indexOf("lines count") !== -1;
            }
            function parseCounterNum(t) {
                var s = toAsciiAll(norm(t));
                var m = s.match(/(\d+)/);
                return m ? parseInt(m[1], 10) : -1;
            }
            function isNoNumbersLabel(t) {
                var a = normAr(t);
                if (!a || a.length > 80) return false;
                return a.indexOf("لا توجد ارقام") !== -1 ||
                    a.indexOf("لا يوجد ارقام") !== -1 ||
                    a.indexOf("لا توجد خطوط") !== -1 ||
                    a.indexOf("لا يوجد خطوط") !== -1 ||
                    a.indexOf("no numbers") !== -1 ||
                    a.indexOf("no lines") !== -1 ||
                    a.indexOf("no results") !== -1;
            }
            function isChooseBtnLabel(t) {
                var a = normAr(t);
                return a.indexOf("اختر هذا الخط") !== -1 || a.indexOf("اختار هذا الخط") !== -1 || a.indexOf("choose this line") !== -1;
            }
            var counterEl = null;
            var counterArea = Infinity;
            var noNumbers = false;
            var scanNodes = queryAllDeep("p, span, div, label, strong, h2, h3, h4, h5");
            for (var s = 0; s < scanNodes.length; s++) {
                var sn = scanNodes[s];
                if (sn.children.length > 4 || !isVisible(sn)) continue;
                var st = norm(sn.textContent || "");
                if (!st) continue;
                if (!noNumbers && isNoNumbersLabel(st)) {
                    noNumbers = true;
                }
                if (isCounterLabel(st)) {
                    var sr = sn.getBoundingClientRect();
                    var sa = sr.width * sr.height;
                    if (sa > 0 && sa < counterArea) {
                        counterArea = sa;
                        counterEl = sn;
                    }
                }
            }
            var counterValue = counterEl ? parseCounterNum(counterEl.textContent || "") : -1;
            var counterRect = counterEl ? counterEl.getBoundingClientRect() : null;
            var hasMatchingLine = false;
            if (inputDigits.length >= 8 && !noNumbers && counterValue !== 0) {
                var short9 = (inputDigits.length === 11 && inputDigits.indexOf("01") === 0) ? inputDigits.slice(2) : inputDigits;
                var short8 = (inputDigits.length === 11 && inputDigits.indexOf("01") === 0) ? inputDigits.slice(3) : inputDigits;
                var lineNodes = queryAllDeep("button, a, label, li, p, span, div, strong");
                for (var k = 0; k < lineNodes.length; k++) {
                    var ln = lineNodes[k];
                    if (ln.tagName === "INPUT" || ln.tagName === "TEXTAREA" || ln.tagName === "SELECT") continue;
                    if (ln.children.length > 4 || !isVisible(ln)) continue;
                    if (ln.closest && ln.closest("input, select, textarea, nav, header, footer")) continue;
                    var lr = norm(ln.textContent || "");
                    if (lr.length < 8 || lr.length > 42) continue;
                    if (isCounterLabel(lr) || isChooseBtnLabel(lr) || isNoNumbersLabel(lr)) continue;
                    var ld = toAsciiDigits(lr);
                    if (ld.length < 8 || ld.length > 13) continue;
                    var matched = ld.indexOf(inputDigits) !== -1 ||
                        (short9.length >= 8 && ld.indexOf(short9) !== -1) ||
                        (short8.length >= 8 && ld.indexOf(short8) !== -1);
                    if (!matched) continue;
                    if (counterRect) {
                        var lRect = ln.getBoundingClientRect();
                        var aboveCounter = lRect.top < counterRect.bottom && lRect.bottom <= counterRect.bottom + 24;
                        if (!aboveCounter) continue;
                    }
                    hasMatchingLine = true;
                    break;
                }
            }
            return JSON.stringify({
                found: true,
                digits: inputDigits,
                maxLength: best.maxLength || -1,
                isFocused: document.activeElement === best,
                hasMatchingLine: hasMatchingLine,
                noNumbers: noNumbers,
                counterValue: counterValue,
                hasSelectedNumber: false,
                selectedNumberDigits: ""
            });
        })();
        """.trimIndent()
    }

    fun buildReserveNumberJs(
        phoneNumber: String,
        attemptNonce: Long = 0L,
        postCardClickDelayMs: Long = POST_CARD_CLICK_DELAY_MS,
        resumeStage: String = STAGE_START,
    ): String {
        val digits = phoneNumber.filter { it.isDigit() }
        val short9Digits = if (digits.length == 11 && digits.startsWith("01")) digits.substring(2) else digits
        val short8Digits = if (digits.length == 11 && digits.startsWith("01")) digits.substring(3) else digits
        val escapedDigits = JSONObject.quote(digits)
        val escapedShort9Digits = JSONObject.quote(short9Digits)
        val escapedShort8Digits = JSONObject.quote(short8Digits)
        val attemptKey = JSONObject.quote("${digits}_$attemptNonce")
        val escapedResumeStage = JSONObject.quote(resumeStage)
        val delayMs = postCardClickDelayMs.coerceAtLeast(0L)

        return """
        (function() {
            var fullNum = $escapedDigits;
            var short9 = $escapedShort9Digits;
            var short8 = $escapedShort8Digits;
            var attemptKey = $attemptKey;
            var resumeStage = $escapedResumeStage;
            var requiredDelayMs = $delayMs;

            if (!fullNum) {
                return JSON.stringify({
                    status: "INVALID_NUMBER",
                    inputFilled: false,
                    cardClicked: false,
                    buttonClicked: false,
                    planClicked: false,
                    myselfSelected: false,
                    remainingMs: 0,
                    detail: ""
                });
            }

            if (!window.__vfReserveStates) {
                window.__vfReserveStates = {};
            }
            if (!window.__vfReserveStates[attemptKey]) {
                window.__vfReserveStates[attemptKey] = {
                    inputFilled: false,
                    cardClicked: false,
                    cardClickedAt: 0,
                    buttonClicked: false,
                    planClicked: false,
                    whoScrolledIntoView: false,
                    scrollDownCount: 0,
                    bottomBtnRetries: 0,
                    planBtnRetries: 0,
                    lineCardRetries: 0,
                    myselfSelected: false
                };
            }
            var state = window.__vfReserveStates[attemptKey];

            if (resumeStage === "AFTER_CARD_CLICKED") {
                state.inputFilled = true;
                state.cardClicked = true;
                state.cardClickedAt = Date.now() - requiredDelayMs;
            }
            if (resumeStage === "AFTER_LINE_CHOSEN" || resumeStage === "AFTER_PLAN_CHOSEN") {
                state.inputFilled = true;
                state.cardClicked = true;
                state.buttonClicked = true;
            }
            if (resumeStage === "AFTER_PLAN_CHOSEN") {
                state.planClicked = true;
            }

            function queryAllDeep(selector, root) {
                var results = [];
                var visited = [];
                function walk(node) {
                    if (!node || visited.indexOf(node) !== -1) return;
                    visited.push(node);
                    try {
                        if (node.querySelectorAll) {
                            var matched = node.querySelectorAll(selector);
                            for (var i = 0; i < matched.length; i++) {
                                results.push(matched[i]);
                            }
                            var all = node.querySelectorAll("*");
                            for (var j = 0; j < all.length; j++) {
                                var child = all[j];
                                if (child.shadowRoot) {
                                    walk(child.shadowRoot);
                                }
                                if (child.tagName === "IFRAME") {
                                    try {
                                        if (child.contentDocument) walk(child.contentDocument);
                                    } catch (e) {}
                                }
                            }
                        }
                    } catch (e) {}
                }
                walk(root || document);
                return results;
            }

            function norm(t) {
                return (t || "")
                    .replace(/[\u200B-\u200F\u202A-\u202E\u2066-\u2069\uFEFF\u00AD\u0640]/g, "")
                    .replace(/[\u064B-\u065F\u0670]/g, "")
                    .replace(/[\u00a0\u2009\u202f]/g, " ")
                    .replace(/\s+/g, " ")
                    .trim();
            }

            function normArabic(t) {
                return norm(t)
                    .toLowerCase()
                    .replace(/[إأآٱ]/g, "ا")
                    .replace(/ى/g, "ي")
                    .replace(/ة/g, "ه");
            }

            function digitsOnly(t) {
                return (t || "").replace(/[^\d]/g, "");
            }

            function isVisible(el) {
                if (!el) return false;
                var style = window.getComputedStyle(el);
                if (!style || style.display === "none" || style.visibility === "hidden" || parseFloat(style.opacity || "1") === 0) {
                    return false;
                }
                var rect = el.getBoundingClientRect();
                return rect.width > 0 && rect.height > 0;
            }

            function isVisibleAllowZeroOpacity(el) {
                if (!el) return false;
                var style = window.getComputedStyle(el);
                if (!style || style.display === "none" || style.visibility === "hidden") {
                    return false;
                }
                var rect = el.getBoundingClientRect();
                return rect.width > 0 && rect.height > 0;
            }

            function isDisabled(el, ignorePointerEvents) {
                if (!el) return true;
                if (el.disabled === true) return true;
                var ariaDis = (el.getAttribute("aria-disabled") || "").toLowerCase();
                if (ariaDis === "true") return true;
                var cls = typeof el.className === "string" ? el.className : "";
                if (/\bdisabled\b/i.test(cls)) return true;
                if (!ignorePointerEvents) {
                    var style = window.getComputedStyle(el);
                    if (style && style.pointerEvents === "none") return true;
                }
                return false;
            }

            function getViewportTapPoint(el) {
                if (!el) return null;
                try {
                    var rect = el.getBoundingClientRect();
                    if (rect.width <= 0 || rect.height <= 0) return null;
                    var cx = rect.left + rect.width / 2;
                    var cy = rect.top + rect.height / 2;
                    // Accumulate offsets if element lives inside same-origin iframe(s)
                    var curWin = el.ownerDocument ? el.ownerDocument.defaultView : window;
                    for (var f = 0; curWin && curWin !== window && f < 4; f++) {
                        var fe = curWin.frameElement;
                        if (!fe) break;
                        var fr = fe.getBoundingClientRect();
                        cx += fr.left;
                        cy += fr.top;
                        curWin = fe.ownerDocument ? fe.ownerDocument.defaultView : null;
                    }
                    var vv = window.visualViewport;
                    var vw = (vv && vv.width > 0) ? vv.width : (window.innerWidth || document.documentElement.clientWidth || 0);
                    var vh = (vv && vv.height > 0) ? vv.height : (window.innerHeight || document.documentElement.clientHeight || 0);
                    if (vv) {
                        cx -= (vv.offsetLeft || 0);
                        cy -= (vv.offsetTop || 0);
                    }
                    if (vw <= 0 || vh <= 0) return null;
                    if (cx < 0 || cx > vw || cy < 0 || cy > vh) return null;
                    return {
                        x: Math.round(cx),
                        y: Math.round(cy),
                        vw: Math.round(vw),
                        vh: Math.round(vh)
                    };
                } catch (e) {
                    return null;
                }
            }

            function makeResponse(status, remainingMs, detail, tapPoint) {
                return JSON.stringify({
                    status: status,
                    inputFilled: state.inputFilled,
                    cardClicked: state.cardClicked,
                    buttonClicked: state.buttonClicked,
                    planClicked: state.planClicked,
                    myselfSelected: state.myselfSelected,
                    remainingMs: remainingMs || 0,
                    detail: detail || "",
                    needsRealTap: !!tapPoint,
                    tapX: tapPoint ? tapPoint.x : -1,
                    tapY: tapPoint ? tapPoint.y : -1,
                    viewportW: tapPoint ? tapPoint.vw : 0,
                    viewportH: tapPoint ? tapPoint.vh : 0
                });
            }

            function matchesTargetNumber(textDigits) {
                if (!textDigits) return false;
                if (textDigits.indexOf(fullNum) !== -1) return true;
                if (short9.length >= 8 && textDigits.indexOf(short9) !== -1) return true;
                if (short8.length >= 8 && textDigits.indexOf(short8) !== -1) return true;
                return false;
            }

            function isValueAlreadyTarget(currentDigits) {
                if (!currentDigits) return false;
                if (currentDigits === fullNum) return true;
                if (short9.length >= 8 && currentDigits === short9) return true;
                if (short8.length >= 8 && currentDigits === short8) return true;
                if (currentDigits.length >= 8 && fullNum.length >= currentDigits.length && fullNum.slice(-currentDigits.length) === currentDigits) {
                    return true;
                }
                return false;
            }

            function isChooseLineText(rawText) {
                var t = normArabic(rawText);
                if (!t || t.length > 48) return false;
                return t.indexOf("اختر هذا الخط") !== -1 ||
                    t.indexOf("اختيار هذا الخط") !== -1 ||
                    t.indexOf("اختار هذا الخط") !== -1 ||
                    t.indexOf("اختر الخط") !== -1 ||
                    t.indexOf("choose this line") !== -1 ||
                    t.indexOf("select this line") !== -1 ||
                    t.indexOf("choose this number") !== -1 ||
                    t.indexOf("select this number") !== -1;
            }

            function isChoosePlanText(rawText) {
                var t = normArabic(rawText);
                if (!t || t.length > 40) return false;
                return t.indexOf("اختار باقه") !== -1 ||
                    t.indexOf("اختر باقه") !== -1 ||
                    t.indexOf("اختيار باقه") !== -1 ||
                    t.indexOf("اختار الباقه") !== -1 ||
                    t.indexOf("اختر الباقه") !== -1 ||
                    t.indexOf("choose plan") !== -1 ||
                    t.indexOf("select plan") !== -1 ||
                    t.indexOf("choose package") !== -1 ||
                    t.indexOf("select package") !== -1;
            }

            function isBuyingForWhoText(rawText) {
                var t = normArabic(rawText);
                if (!t || t.length > 64) return false;
                return t.indexOf("بتشتري لمين") !== -1 ||
                    t.indexOf("بتشتري لمن") !== -1 ||
                    t.indexOf("who are you buying for") !== -1;
            }

            function isMyselfOptionText(rawText) {
                var t = normArabic(rawText);
                if (!t || t.length > 42) return false;
                if (t.indexOf("بتشتري لمين") !== -1 ||
                    t.indexOf("لغيري") !== -1 ||
                    t.indexOf("لشخص اخر") !== -1 ||
                    t.indexOf("someone else") !== -1 ||
                    t.indexOf("for other") !== -1 ||
                    t.indexOf("لطفل") !== -1 ||
                    t.indexOf("لحد تاني") !== -1 ||
                    t.indexOf("هديه") !== -1 ||
                    t.indexOf("gift") !== -1) {
                    return false;
                }
                return t === "لنفسي" ||
                    t === "نفسي" ||
                    t === "myself" ||
                    t === "self" ||
                    t === "for myself" ||
                    t === "for me" ||
                    t.indexOf("لنفسي") !== -1 ||
                    t.indexOf("for myself") !== -1;
            }

            function isMyselfOptionValue(rawVal) {
                var v = (rawVal || "").toLowerCase().trim();
                return v === "myself" || v === "self" || v === "me" || v === "for_myself" || v === "formyself" || v === "for-myself" || v === "own";
            }

            function isSelectPlaceholderText(rawText) {
                var t = normArabic(rawText);
                if (!t || t.length > 20) return false;
                return t === "اختر" || t === "اختار" || t === "select" || t === "choose";
            }

            function isCounterText(rawText) {
                var t = normArabic(rawText);
                if (!t || t.length > 64) return false;
                return t.indexOf("عدد الخطوط") !== -1 ||
                    t.indexOf("number of lines") !== -1 ||
                    t.indexOf("lines count") !== -1;
            }

            function parseCounterCount(rawText) {
                var s = norm(rawText)
                    .replace(/[٠-٩]/g, function(d) { return String(d.charCodeAt(0) - 1632); })
                    .replace(/[۰-۹]/g, function(d) { return String(d.charCodeAt(0) - 1776); });
                var m = s.match(/(\d+)/);
                return m ? parseInt(m[1], 10) : -1;
            }

            function isNoNumbersText(rawText) {
                var t = normArabic(rawText);
                if (!t || t.length > 80) return false;
                return t.indexOf("لا توجد ارقام") !== -1 ||
                    t.indexOf("لا يوجد ارقام") !== -1 ||
                    t.indexOf("لا توجد خطوط") !== -1 ||
                    t.indexOf("لا يوجد خطوط") !== -1 ||
                    t.indexOf("no numbers") !== -1 ||
                    t.indexOf("no lines") !== -1 ||
                    t.indexOf("no results") !== -1;
            }

            function isFixedOrSticky(el) {
                var cur = el;
                for (var i = 0; cur && cur !== document.body && i < 5; i++) {
                    var pos = (window.getComputedStyle(cur).position || "").toLowerCase();
                    if (pos === "fixed" || pos === "sticky") return true;
                    cur = cur.parentElement;
                }
                return false;
            }

            function dispatchSimpleClick(el) {
                if (!el) return false;
                try {
                    el.click();
                    return true;
                } catch (e) {}
                try {
                    el.dispatchEvent(new MouseEvent("click", { bubbles: true, cancelable: true, composed: true, view: window }));
                    return true;
                } catch (e) {}
                return false;
            }

            function dispatchTapClick(el, shouldScroll, shouldFocus) {
                if (!el) return false;
                if (shouldScroll) {
                    try { el.scrollIntoView({ behavior: "auto", block: "center" }); } catch (e) {}
                }
                if (shouldFocus !== false) {
                    try { el.focus(); } catch (e) {}
                }
                try {
                    if (typeof TouchEvent === "function" && typeof Touch === "function") {
                        var tr = el.getBoundingClientRect();
                        var touch = new Touch({
                            identifier: Date.now() % 100000,
                            target: el,
                            clientX: tr.left + tr.width / 2,
                            clientY: tr.top + tr.height / 2,
                            pageX: tr.left + tr.width / 2,
                            pageY: tr.top + tr.height / 2
                        });
                        el.dispatchEvent(new TouchEvent("touchstart", { bubbles: true, cancelable: true, composed: true, touches: [touch], targetTouches: [touch], changedTouches: [touch] }));
                        el.dispatchEvent(new TouchEvent("touchend", { bubbles: true, cancelable: true, composed: true, touches: [], targetTouches: [], changedTouches: [touch] }));
                    }
                } catch (e) {}
                try {
                    if (typeof PointerEvent === "function") {
                        el.dispatchEvent(new PointerEvent("pointerdown", { bubbles: true, cancelable: true, composed: true, view: window }));
                    }
                } catch (e) {}
                try {
                    el.dispatchEvent(new MouseEvent("mousedown", { bubbles: true, cancelable: true, composed: true, view: window }));
                } catch (e) {}
                try {
                    if (typeof PointerEvent === "function") {
                        el.dispatchEvent(new PointerEvent("pointerup", { bubbles: true, cancelable: true, composed: true, view: window }));
                    }
                } catch (e) {}
                try {
                    el.dispatchEvent(new MouseEvent("mouseup", { bubbles: true, cancelable: true, composed: true, view: window }));
                } catch (e) {}
                return dispatchSimpleClick(el);
            }

            function setFrameworkValue(proto, el, val) {
                var prevVal = el.value;
                var setter = Object.getOwnPropertyDescriptor(proto, "value");
                if (setter && setter.set) {
                    setter.set.call(el, val);
                } else {
                    el.value = val;
                }
                try {
                    if (el._valueTracker && typeof el._valueTracker.setValue === "function") {
                        el._valueTracker.setValue(prevVal);
                    }
                } catch (e) {}
            }

            function setNativeInputValue(input, val) {
                setFrameworkValue(window.HTMLInputElement.prototype, input, val);
                input.dispatchEvent(new Event("focus", { bubbles: true, composed: true }));
                input.dispatchEvent(new Event("input", { bubbles: true, composed: true }));
                input.dispatchEvent(new Event("change", { bubbles: true, composed: true }));
                input.dispatchEvent(new KeyboardEvent("keydown", { key: "Enter", code: "Enter", keyCode: 13, which: 13, bubbles: true, composed: true }));
                input.dispatchEvent(new KeyboardEvent("keyup", { key: "Enter", code: "Enter", keyCode: 13, which: 13, bubbles: true, composed: true }));
            }

            function findBestSearchInput() {
                var inputs = queryAllDeep("input");
                var best = null;
                var bestScore = -1;
                var kwRe = /رقم|يشمل|بحث|ابحث|أبحث|خط|موبايل|010|search|number|phone|mobile|line|msisdn|digit|filter/i;

                for (var i = 0; i < inputs.length; i++) {
                    var inp = inputs[i];
                    var type = (inp.getAttribute("type") || "text").toLowerCase();
                    if (type === "hidden" || type === "checkbox" || type === "radio" || type === "submit" || type === "button" || type === "password" || type === "email" || type === "file") {
                        continue;
                    }
                    if (inp.disabled || inp.readOnly || !isVisible(inp)) continue;

                    var parentText = inp.parentElement ? norm(inp.parentElement.textContent || "").slice(0, 80) : "";
                    var meta = norm(
                        (inp.getAttribute("placeholder") || "") + " " +
                        (inp.getAttribute("aria-label") || "") + " " +
                        (inp.getAttribute("name") || "") + " " +
                        (inp.getAttribute("id") || "") + " " +
                        (inp.className || "") + " " +
                        parentText
                    );
                    var score = 0;
                    if (kwRe.test(meta)) score += 60;
                    if (inp.closest && inp.closest("vf-lines-pool, #red-panel, #flex-panel, [class*='line'], [class*='search'], [class*='filter']")) score += 45;
                    if (type === "tel" || type === "search" || type === "number") score += 25;
                    var maxLen = inp.maxLength || -1;
                    if (maxLen === 11 || maxLen === 9 || maxLen === 8) score += 25;
                    if (score <= 0) {
                        var rect = inp.getBoundingClientRect();
                        if (rect.width >= 100 && type === "text") score += 10;
                    }
                    if (score > bestScore) {
                        bestScore = score;
                        best = inp;
                    }
                }
                return bestScore >= 10 ? best : null;
            }

            function findCounterElement() {
                var nodes = queryAllDeep("p, span, div, label, strong, h2, h3, h4, h5");
                var best = null;
                var bestArea = Infinity;
                for (var i = 0; i < nodes.length; i++) {
                    var el = nodes[i];
                    if (el.children.length > 4 || !isVisible(el)) continue;
                    var raw = norm(el.textContent || "");
                    if (!isCounterText(raw)) continue;
                    var rect = el.getBoundingClientRect();
                    var area = rect.width * rect.height;
                    if (area > 0 && area < bestArea) {
                        bestArea = area;
                        best = el;
                    }
                }
                return best;
            }

            function countDistinctPhoneNumbers(el) {
                var text = el ? (el.textContent || "") : "";
                var matches = text.match(/01[0125]\d{8}/g);
                if (!matches) return 0;
                var seen = {};
                var count = 0;
                for (var i = 0; i < matches.length; i++) {
                    if (!seen[matches[i]]) {
                        seen[matches[i]] = true;
                        count++;
                    }
                }
                return count;
            }

            function resolveClickableLineChip(textEl) {
                if (!textEl) return null;
                var clickableRe = /\b(chip|card|sim|line|number|item|option|pill|selectable)\b/i;
                var best = textEl;
                var cur = textEl;
                for (var depth = 0; cur && cur !== document.body && cur !== document.documentElement && depth < 5; depth++) {
                    if (cur.tagName === "VF-LINES-POOL" || cur.tagName === "FORM" || cur.tagName === "MAIN") break;
                    if (cur.querySelector && cur.querySelector("input[type='text'], input[type='tel'], input[type='search'], input[type='number'], input:not([type])")) break;
                    if (isCounterText(cur.textContent || "")) break;
                    if (countDistinctPhoneNumbers(cur) > 1) break;

                    var tag = cur.tagName;
                    var role = (cur.getAttribute("role") || "").toLowerCase();
                    var cls = typeof cur.className === "string" ? cur.className : "";
                    var cursor = (window.getComputedStyle(cur).cursor || "").toLowerCase();
                    var hasTab = cur.hasAttribute("tabindex");

                    if (tag === "BUTTON" || tag === "A" || tag === "LABEL" || tag === "LI" ||
                        role === "button" || role === "radio" || role === "option" ||
                        hasTab || cursor === "pointer" || clickableRe.test(cls)) {
                        best = cur;
                        if (tag === "BUTTON" || tag === "A" || tag === "LABEL" || role === "button" || role === "radio") {
                            break;
                        }
                    }
                    cur = cur.parentElement;
                }
                return best;
            }

            function getLineAvailabilityState() {
                var counterEl = findCounterElement();
                var counterValue = counterEl ? parseCounterCount(counterEl.textContent || "") : -1;
                var noNumbers = false;
                var nodes = queryAllDeep("p, span, div, label, strong, h2, h3, h4, h5");
                for (var i = 0; i < nodes.length; i++) {
                    var el = nodes[i];
                    if (el.children.length > 4 || !isVisible(el)) continue;
                    var raw = norm(el.textContent || "");
                    if (raw && isNoNumbersText(raw)) {
                        noNumbers = true;
                        break;
                    }
                }
                return { counterEl: counterEl, counterValue: counterValue, noNumbers: noNumbers };
            }

            function findLineChipAboveCounter() {
                var avail = getLineAvailabilityState();
                if (avail.noNumbers || avail.counterValue === 0) {
                    return null;
                }
                var counterEl = avail.counterEl;
                var counterRect = counterEl ? counterEl.getBoundingClientRect() : null;
                var nodes = queryAllDeep("button, a, label, li, p, span, div, strong");
                var bestEl = null;
                var bestScore = -1e9;

                for (var i = 0; i < nodes.length; i++) {
                    var el = nodes[i];
                    if (el.tagName === "INPUT" || el.tagName === "TEXTAREA" || el.tagName === "SELECT") continue;
                    if (el.children.length > 4 || !isVisible(el)) continue;
                    if (el.closest && el.closest("input, select, textarea, nav, header, footer")) continue;

                    var raw = norm(el.textContent || "");
                    if (raw.length < 8 || raw.length > 42) continue;
                    if (isCounterText(raw) || isChooseLineText(raw) || isNoNumbersText(raw)) continue;

                    var d = digitsOnly(raw);
                    if (d.length < 8 || d.length > 13) continue;
                    if (!matchesTargetNumber(d)) continue;

                    var rect = el.getBoundingClientRect();
                    var score = 0;
                    if (d === fullNum) score += 200;
                    else if (d.indexOf(fullNum) !== -1) score += 160;
                    else score += 100;

                    if (el.closest && el.closest("vf-lines-pool")) score += 80;
                    if (el.tagName === "BUTTON" || el.tagName === "LABEL" || el.getAttribute("role") === "button") score += 40;

                    if (counterRect) {
                        var isAboveCounter = rect.top < counterRect.bottom && rect.bottom <= counterRect.bottom + 24;
                        if (isAboveCounter) {
                            var gap = Math.max(0, counterRect.top - rect.bottom);
                            score += 500 - Math.min(gap, 400);
                        } else {
                            continue;
                        }
                    }

                    if (score > bestScore) {
                        bestScore = score;
                        bestEl = el;
                    }
                }
                if (!bestEl || bestScore < 0) return null;
                return resolveClickableLineChip(bestEl);
            }

            function findBottomChooseButton() {
                var candidates = queryAllDeep("button, a, [role='button'], input[type='button'], input[type='submit'], [class*='btn'], [class*='button']");
                var viewportH = window.innerHeight || document.documentElement.clientHeight || 800;
                var best = null;
                var bestScore = -1e9;

                for (var i = 0; i < candidates.length; i++) {
                    var el = candidates[i];
                    if (!isVisible(el) || isDisabled(el, false)) continue;
                    var label = el.tagName === "INPUT" ? (el.value || "") : (el.textContent || el.innerText || el.getAttribute("aria-label") || "");
                    if (!isChooseLineText(label)) continue;

                    var rect = el.getBoundingClientRect();
                    var normalizedLabel = normArabic(label);
                    var score = 0;
                    if (isFixedOrSticky(el)) score += 250;
                    if (rect.bottom >= viewportH * 0.55) score += 150;
                    if (normalizedLabel === "اختر هذا الخط") score += 60;
                    if (el.tagName === "BUTTON") score += 30;
                    score += Math.min(rect.bottom, 2000) / 20;

                    if (score > bestScore) {
                        bestScore = score;
                        best = el;
                    }
                }
                return best;
            }

            function countPlanButtonsInside(el) {
                if (!el || !el.querySelectorAll) return 0;
                var btns = el.querySelectorAll("button, a, [role='button']");
                var c = 0;
                for (var i = 0; i < btns.length; i++) {
                    if (isChoosePlanText(btns[i].textContent || btns[i].innerText || "")) c++;
                }
                return c;
            }

            function findBestChoosePlanButton() {
                var candidates = queryAllDeep("button, a, [role='button'], input[type='button'], input[type='submit'], [class*='btn'], [class*='button']");
                var best = null;
                var bestScore = -1e9;

                for (var i = 0; i < candidates.length; i++) {
                    var el = candidates[i];
                    if (!isVisible(el) || isDisabled(el, false)) continue;
                    var label = el.tagName === "INPUT" ? (el.value || "") : (el.textContent || el.innerText || el.getAttribute("aria-label") || "");
                    if (!isChoosePlanText(label)) continue;

                    var score = 100 - Math.min(i, 40);
                    if (el.tagName === "BUTTON") score += 40;
                    var cur = el.parentElement;
                    for (var depth = 0; cur && cur !== document.body && depth < 7; depth++) {
                        if (countPlanButtonsInside(cur) > 1) break;
                        var cardText = normArabic(cur.textContent || "");
                        if (cardText.indexOf("red+ essential") !== -1 ||
                            cardText.indexOf("red essential+") !== -1 ||
                            cardText.indexOf("red essential") !== -1) {
                            score += 300;
                            break;
                        }
                        if (cardText.indexOf("369") !== -1 && cardText.indexOf("288") !== -1) {
                            score += 220;
                            break;
                        }
                        cur = cur.parentElement;
                    }
                    if (score > bestScore) {
                        bestScore = score;
                        best = el;
                    }
                }
                return best;
            }

            function findBuyingForWhoLabel() {
                var nodes = queryAllDeep("h1, h2, h3, h4, h5, h6, p, span, div, label, strong");
                var best = null;
                var bestArea = Infinity;
                for (var i = 0; i < nodes.length; i++) {
                    var el = nodes[i];
                    if (el.children.length > 4 || !isVisible(el)) continue;
                    if (!isBuyingForWhoText(el.textContent || "")) continue;
                    var rect = el.getBoundingClientRect();
                    var area = rect.width * rect.height;
                    if (area > 0 && area < bestArea) {
                        bestArea = area;
                        best = el;
                    }
                }
                return best;
            }

            function findBuyingForWhoCard(labelEl) {
                if (!labelEl) return null;
                var cur = labelEl.parentElement;
                var best = labelEl.parentElement;
                for (var depth = 0; cur && cur !== document.body && depth < 5; depth++) {
                    var text = normArabic(cur.textContent || "");
                    if (text.indexOf("خطه الاسعار") !== -1 || text.indexOf("ارقام red family") !== -1 || text.indexOf("ادخل الرقم القومي") !== -1) {
                        break;
                    }
                    best = cur;
                    if (cur.querySelector && cur.querySelector("select, [role='combobox'], [aria-haspopup], button, [class*='select'], [class*='dropdown']")) {
                        break;
                    }
                    cur = cur.parentElement;
                }
                return best;
            }

            // Includes hidden/opacity-0 styled <select> elements so we NEVER accidentally open an unclickable native Android picker!
            function findAnyNativeSelectForMyself(labelEl, cardEl) {
                var scopes = [];
                if (cardEl) scopes.push(cardEl);
                scopes.push(document);
                var labelRect = labelEl ? labelEl.getBoundingClientRect() : null;
                for (var s = 0; s < scopes.length; s++) {
                    var selects = queryAllDeep("select", scopes[s]);
                    for (var i = 0; i < selects.length; i++) {
                        var sel = selects[i];
                        if (sel.disabled) continue;
                        if (s === 1 && labelRect) {
                            var r = sel.getBoundingClientRect();
                            if (r.width > 0 && r.height > 0 && (r.top < labelRect.top - 40 || r.top > labelRect.bottom + 260)) {
                                continue;
                            }
                        }
                        var opts = sel.options || [];
                        for (var o = 0; o < opts.length; o++) {
                            var optLabel = opts[o].text || opts[o].label || opts[o].textContent || "";
                            if (isMyselfOptionText(optLabel) || isMyselfOptionValue(opts[o].value)) {
                                return sel;
                            }
                        }
                    }
                }
                return null;
            }

            function resolveDropdownWrapper(el, labelEl) {
                if (!el) return null;
                var best = el;
                var cur = el;
                for (var depth = 0; cur && cur !== document.body && depth < 5; depth++) {
                    if (cur === labelEl || isBuyingForWhoText(cur.textContent || "")) break;
                    var tag = cur.tagName;
                    var role = (cur.getAttribute("role") || "").toLowerCase();
                    var cls = typeof cur.className === "string" ? cur.className : "";
                    var cursor = (window.getComputedStyle(cur).cursor || "").toLowerCase();
                    if (tag === "BUTTON" || tag === "SELECT" || role === "combobox" || role === "button" ||
                        cur.hasAttribute("aria-haspopup") || cur.hasAttribute("tabindex") ||
                        /\b(select|dropdown|picker|trigger|input|field|box)\b/i.test(cls) ||
                        cursor === "pointer") {
                        best = cur;
                        if (tag === "BUTTON" || tag === "SELECT" || role === "combobox" || cur.hasAttribute("aria-haspopup")) {
                            break;
                        }
                    }
                    cur = cur.parentElement;
                }
                return best;
            }

            function findCustomDropdownUnderLabel(labelEl, cardEl) {
                var labelRect = labelEl ? labelEl.getBoundingClientRect() : null;
                var scope = cardEl || document;
                var nodes = queryAllDeep("button, [role='combobox'], [role='listbox'], [role='button'], [aria-haspopup], [aria-controls], [aria-owns], mat-select, ng-select, p-dropdown, vf-dropdown, vf-select, input, a, div, span, p, label", scope);
                var best = null;
                var bestScore = -1e9;

                for (var i = 0; i < nodes.length; i++) {
                    var el = nodes[i];
                    if (el === labelEl || (labelEl && labelEl.contains(el))) continue;
                    var elTag = el.tagName || "";
                    var elRole = (el.getAttribute("role") || "").toLowerCase();
                    if (elTag === "LABEL" || elTag === "LI" ||
                        elRole === "radio" || elRole === "option" || elRole === "menuitem" || elRole === "tab" ||
                        (elTag === "INPUT" && (el.type === "radio" || el.type === "checkbox"))) {
                        continue;
                    }
                    if (el.children.length > 6 || !isVisible(el) || isDisabled(el, true)) continue;
                    if (elTag === "INPUT" && el.readOnly !== true && (el.type === "text" || el.type === "tel" || el.type === "number")) {
                        continue;
                    }
                    var raw = norm(elTag === "INPUT" ? (el.value || el.placeholder || "") : (el.textContent || el.innerText || ""));
                    var normText = normArabic(raw);
                    if (isBuyingForWhoText(raw) || isChooseLineText(raw) || isChoosePlanText(raw)) continue;
                    if (normText === "اضف" || normText === "تغيير" || normText === "تعديل") continue;

                    var rect = el.getBoundingClientRect();
                    if (labelRect) {
                        var isBelow = rect.top >= labelRect.top - 10 && rect.top <= labelRect.bottom + 240;
                        if (!isBelow && !cardEl) continue;
                    }

                    var isPlaceholder = isSelectPlaceholderText(raw);
                    var isControl = elTag === "BUTTON" || elTag === "MAT-SELECT" || elTag === "NG-SELECT" || elTag === "P-DROPDOWN" ||
                        elTag === "VF-DROPDOWN" || elTag === "VF-SELECT" ||
                        elRole === "combobox" || el.hasAttribute("aria-haspopup") ||
                        el.hasAttribute("aria-controls") || el.hasAttribute("aria-owns") ||
                        /\b(select|dropdown|picker)\b/i.test(typeof el.className === "string" ? el.className : "") ||
                        /who|buy|myself|owner/.test((el.getAttribute("data-testid") || "").toLowerCase());
                    // Only treat "لنفسي" as an already-selected value on an actual dropdown/select control (never on a bare radio label or option)
                    var isAlreadyMyself = isMyselfOptionText(raw) && isControl;

                    if (!isPlaceholder && !isAlreadyMyself && !isControl) continue;

                    var score = 0;
                    if (isPlaceholder) score += 260;
                    if (isAlreadyMyself) score += 220;
                    if (isControl) score += 130;
                    if (labelRect) {
                        var dy = Math.abs(rect.top - labelRect.bottom);
                        score += Math.max(0, 120 - dy);
                    }
                    if (score > bestScore) {
                        bestScore = score;
                        best = el;
                    }
                }
                return {
                    rawText: best ? norm(best.tagName === "INPUT" ? (best.value || "") : (best.textContent || best.innerText || "")) : "",
                    el: best
                };
            }

            function isMyselfConfirmedInDom(whoLabel, whoCard) {
                var sel = findAnyNativeSelectForMyself(whoLabel, whoCard);
                if (sel && sel.selectedIndex >= 0 && sel.options && sel.options[sel.selectedIndex]) {
                    var selectedText = sel.options[sel.selectedIndex].text || sel.options[sel.selectedIndex].label || sel.options[sel.selectedIndex].textContent || "";
                    if (isMyselfOptionText(selectedText) || isMyselfOptionValue(sel.options[sel.selectedIndex].value)) {
                        return true;
                    }
                }
                var info = findCustomDropdownUnderLabel(whoLabel, whoCard);
                if (info.rawText && isMyselfOptionText(info.rawText)) {
                    return true;
                }
                var nidInputs = queryAllDeep("input");
                for (var i = 0; i < nidInputs.length; i++) {
                    var inp = nidInputs[i];
                    if (!isVisible(inp) || inp.disabled) continue;
                    var meta = normArabic((inp.getAttribute("placeholder") || "") + " " + (inp.getAttribute("aria-label") || "") + " " + (inp.getAttribute("name") || "") + " " + (inp.getAttribute("id") || ""));
                    if (inp.maxLength === 14 || meta.indexOf("الرقم القومي") !== -1 || meta.indexOf("national") !== -1) {
                        if (!info.rawText || !isSelectPlaceholderText(info.rawText)) {
                            return true;
                        }
                    }
                }
                var radios = queryAllDeep("input[type='radio'], [role='radio'], [aria-pressed='true']");
                for (var r = 0; r < radios.length; r++) {
                    var rad = radios[r];
                    var checked = rad.checked === true ||
                        (rad.getAttribute("aria-checked") || "").toLowerCase() === "true" ||
                        (rad.getAttribute("aria-pressed") || "").toLowerCase() === "true";
                    if (!checked) continue;
                    var rText = norm(rad.textContent || "");
                    if (!rText && rad.parentElement) rText = norm(rad.parentElement.textContent || "");
                    if (isMyselfOptionText(rText)) return true;
                }
                var bodyText = normArabic(document.body ? (document.body.innerText || document.body.textContent || "") : "");
                if (bodyText.indexOf("ادخل الرقم القومي") !== -1 && (!info.rawText || !isSelectPlaceholderText(info.rawText))) {
                    return true;
                }
                return false;
            }

            if (state.myselfSelected) {
                return makeResponse("DONE", 0, "already_done");
            }

            // Step 1: Paste the number into the dedicated search/filter input once per attempt
            if (!state.inputFilled) {
                var input = findBestSearchInput();
                if (!input) {
                    return makeResponse("WAITING_PAGE", 0, "waiting_input");
                }
                var expectedValue = fullNum;
                if (input.maxLength === 8) {
                    expectedValue = short8;
                } else if (input.maxLength === 9) {
                    expectedValue = short9;
                }
                var currentDigits = digitsOnly(input.value || "");
                var alreadyFilled = isValueAlreadyTarget(currentDigits);
                state.inputFilled = true;
                if (!alreadyFilled) {
                    try { input.scrollIntoView({ behavior: "auto", block: "center" }); } catch (e) {}
                    try { input.focus(); } catch (e) {}
                    setNativeInputValue(input, expectedValue);
                    var wrapper = input.parentElement;
                    if (wrapper) {
                        var nearbyBtns = wrapper.querySelectorAll("button, [role='button']");
                        for (var b = 0; b < nearbyBtns.length; b++) {
                            var nb = nearbyBtns[b];
                            if (isDisabled(nb, false) || !isVisible(nb)) continue;
                            var nbText = norm(nb.textContent || nb.getAttribute("aria-label") || "");
                            if (!isChooseLineText(nbText) && /بحث|search|go|apply|تطبيق|ابحث/i.test(nbText)) {
                                dispatchTapClick(nb, false, true);
                                break;
                            }
                        }
                    }
                    return makeResponse("INPUT_FILLED_WAITING_CARD", 0, "input_filled");
                }
            }

            // Step 2: Click the line chip/card located above the "عدد الخطوط" counter
            if (!state.cardClicked) {
                var lineChip = findLineChipAboveCounter();
                if (!lineChip) {
                    var availNow = getLineAvailabilityState();
                    if (availNow.noNumbers || availNow.counterValue === 0) {
                        return makeResponse("LINE_NOT_FOUND", 0, availNow.noNumbers ? "no_numbers_text" : "counter_zero");
                    }
                    return makeResponse("INPUT_FILLED_WAITING_CARD", 0, "waiting_line_card");
                }
                var tappedCard = dispatchTapClick(lineChip, true, true);
                if (!tappedCard) {
                    return makeResponse("INPUT_FILLED_WAITING_CARD", 0, "line_card_click_failed", getViewportTapPoint(lineChip));
                }
                state.cardClicked = true;
                state.cardClickedAt = Date.now();
                return makeResponse("CARD_CLICKED_WAITING_DELAY", requiredDelayMs, "card_clicked");
            }

            // Step 3: Short settle delay after clicking the line chip, then click as soon as enabled
            if (!state.buttonClicked) {
                var elapsedMs = Date.now() - state.cardClickedAt;
                if (elapsedMs < requiredDelayMs) {
                    return makeResponse("CARD_CLICKED_WAITING_DELAY", Math.max(0, requiredDelayMs - elapsedMs), "waiting_post_card_delay");
                }

                // Step 4: Click the "إختر هذا الخط" button anchored at the bottom of the page
                var bottomBtn = findBottomChooseButton();
                if (!bottomBtn) {
                    state.bottomBtnRetries++;
                    if (state.bottomBtnRetries === 4 || state.bottomBtnRetries === 8) {
                        var retryChip = findLineChipAboveCounter();
                        if (retryChip) {
                            dispatchTapClick(retryChip, true, true);
                            return makeResponse("WAITING_BOTTOM_BUTTON", 0, "retry_line_chip", getViewportTapPoint(retryChip));
                        }
                    }
                    return makeResponse("WAITING_BOTTOM_BUTTON", 0, "waiting_bottom_choose_button");
                }
                var clickedBottom = dispatchTapClick(bottomBtn, !isFixedOrSticky(bottomBtn), true);
                if (!clickedBottom) {
                    return makeResponse("WAITING_BOTTOM_BUTTON", 0, "bottom_choose_click_failed", getViewportTapPoint(bottomBtn));
                }
                state.buttonClicked = true;
                return makeResponse("LINE_CHOSEN_WAITING_PLAN", 0, "bottom_choose_clicked");
            }

            // Step 5: Wait for the "الباقات" page and click "إختار باقة"
            if (!state.planClicked) {
                if (findBuyingForWhoLabel()) {
                    state.planClicked = true;
                } else {
                    var planBtn = findBestChoosePlanButton();
                    if (!planBtn) {
                        return makeResponse("WAITING_PLAN_BUTTON", 0, "waiting_plan_button");
                    }
                    var clickedPlan = dispatchTapClick(planBtn, true, true);
                    if (!clickedPlan) {
                        return makeResponse("WAITING_PLAN_BUTTON", 0, "plan_button_click_failed", getViewportTapPoint(planBtn));
                    }
                    state.planClicked = true;
                    return makeResponse("PLAN_CLICKED_WAITING_SUMMARY", 0, "plan_clicked");
                }
            }

            // Step 6: On the summary page, scroll once to "بتشتري لمين؟" and stop for the user
            // to select "لنفسي" manually. Resume automatically once DOM confirms the selection.
            var whoLabel = findBuyingForWhoLabel();
            if (!whoLabel) {
                if (state.scrollDownCount < 8) {
                    state.scrollDownCount++;
                    window.scrollBy(0, 480);
                }
                return makeResponse("WAITING_BUYING_FOR_WHO", 0, "waiting_buying_for_who");
            }

            if (!state.whoScrolledIntoView) {
                state.whoScrolledIntoView = true;
                try { whoLabel.scrollIntoView({ behavior: "auto", block: "center" }); } catch (e) {}
            }
            var whoCard = findBuyingForWhoCard(whoLabel);

            // Confirm immediately if the user already selected "لنفسي" (or NID field is visible)
            if (isMyselfConfirmedInDom(whoLabel, whoCard)) {
                state.myselfSelected = true;
                return makeResponse("MYSELF_SELECTED", 0, "myself_confirmed");
            }

            // Never click or mutate "لنفسي" automatically — wait for the user's tap.
            return makeResponse("WAITING_USER_MYSELF", 0, "awaiting_manual_myself");
        })();
        """.trimIndent()
    }

    /**
     * Strictly read-only JS check that detects whether the user has manually selected "لنفسي"
     * on the Vodafone summary page without clicking, mutating, or scrolling anything.
     */
    fun buildDetectMyselfSelectedJs(): String {
        return """
        (function() {
            function queryAllDeep(selector, root) {
                var results = [];
                var visited = [];
                function walk(node) {
                    if (!node || visited.indexOf(node) !== -1) return;
                    visited.push(node);
                    try {
                        if (node.querySelectorAll) {
                            var matched = node.querySelectorAll(selector);
                            for (var i = 0; i < matched.length; i++) results.push(matched[i]);
                            var all = node.querySelectorAll("*");
                            for (var j = 0; j < all.length; j++) {
                                var child = all[j];
                                if (child.shadowRoot) walk(child.shadowRoot);
                                if (child.tagName === "IFRAME") {
                                    try {
                                        if (child.contentDocument) walk(child.contentDocument);
                                    } catch (e) {}
                                }
                            }
                        }
                    } catch (e) {}
                }
                walk(root || document);
                return results;
            }
            function norm(t) {
                return (t || "")
                    .replace(/[\u200B-\u200F\u202A-\u202E\u2066-\u2069\uFEFF\u00AD\u0640]/g, "")
                    .replace(/[\u064B-\u065F\u0670]/g, "")
                    .replace(/[\u00a0\u2009\u202f]/g, " ")
                    .replace(/\s+/g, " ")
                    .trim();
            }
            function normArabic(t) {
                return norm(t).toLowerCase()
                    .replace(/[إأآٱ]/g, "ا")
                    .replace(/ى/g, "ي")
                    .replace(/ة/g, "ه");
            }
            function isVisible(el) {
                if (!el) return false;
                var style = window.getComputedStyle(el);
                if (!style || style.display === "none" || style.visibility === "hidden" || parseFloat(style.opacity || "1") === 0) {
                    return false;
                }
                var rect = el.getBoundingClientRect();
                return rect.width > 0 && rect.height > 0;
            }
            function isBuyingForWhoText(rawText) {
                var t = normArabic(rawText);
                if (!t || t.length > 64) return false;
                return t.indexOf("بتشتري لمين") !== -1 ||
                    t.indexOf("بتشتري لمن") !== -1 ||
                    t.indexOf("who are you buying for") !== -1;
            }
            function isMyselfOptionText(rawText) {
                var t = normArabic(rawText);
                if (!t || t.length > 42) return false;
                if (t.indexOf("بتشتري لمين") !== -1 ||
                    t.indexOf("لغيري") !== -1 ||
                    t.indexOf("لشخص اخر") !== -1 ||
                    t.indexOf("someone else") !== -1 ||
                    t.indexOf("for other") !== -1 ||
                    t.indexOf("لطفل") !== -1 ||
                    t.indexOf("لحد تاني") !== -1 ||
                    t.indexOf("هديه") !== -1 ||
                    t.indexOf("gift") !== -1) {
                    return false;
                }
                return t === "لنفسي" ||
                    t === "نفسي" ||
                    t === "myself" ||
                    t === "self" ||
                    t === "for myself" ||
                    t === "for me" ||
                    t.indexOf("لنفسي") !== -1 ||
                    t.indexOf("for myself") !== -1;
            }
            function isMyselfOptionValue(rawVal) {
                var v = (rawVal || "").toLowerCase().trim();
                return v === "myself" || v === "self" || v === "me" || v === "for_myself" || v === "formyself" || v === "for-myself" || v === "own";
            }
            function isSelectPlaceholderText(rawText) {
                var t = normArabic(rawText);
                if (!t || t.length > 20) return false;
                return t === "اختر" || t === "اختار" || t === "select" || t === "choose";
            }
            function findBuyingForWhoLabel() {
                var nodes = queryAllDeep("h1, h2, h3, h4, h5, h6, p, span, div, label, strong");
                var best = null;
                var bestArea = Infinity;
                for (var i = 0; i < nodes.length; i++) {
                    var el = nodes[i];
                    if (el.children.length > 4 || !isVisible(el)) continue;
                    if (!isBuyingForWhoText(el.textContent || "")) continue;
                    var rect = el.getBoundingClientRect();
                    var area = rect.width * rect.height;
                    if (area > 0 && area < bestArea) {
                        bestArea = area;
                        best = el;
                    }
                }
                return best;
            }
            function findBuyingForWhoCard(labelEl) {
                if (!labelEl) return null;
                var cur = labelEl.parentElement;
                var best = labelEl.parentElement;
                for (var depth = 0; cur && cur !== document.body && depth < 5; depth++) {
                    var text = normArabic(cur.textContent || "");
                    if (text.indexOf("خطه الاسعار") !== -1 || text.indexOf("ارقام red family") !== -1 || text.indexOf("ادخل الرقم القومي") !== -1) {
                        break;
                    }
                    best = cur;
                    if (cur.querySelector && cur.querySelector("select, [role='combobox'], [aria-haspopup], button, [class*='select'], [class*='dropdown']")) {
                        break;
                    }
                    cur = cur.parentElement;
                }
                return best;
            }
            function findAnyNativeSelectForMyself(labelEl, cardEl) {
                var scopes = [];
                if (cardEl) scopes.push(cardEl);
                scopes.push(document);
                var labelRect = labelEl ? labelEl.getBoundingClientRect() : null;
                for (var s = 0; s < scopes.length; s++) {
                    var selects = queryAllDeep("select", scopes[s]);
                    for (var i = 0; i < selects.length; i++) {
                        var sel = selects[i];
                        if (sel.disabled) continue;
                        if (s === 1 && labelRect) {
                            var r = sel.getBoundingClientRect();
                            if (r.width > 0 && r.height > 0 && (r.top < labelRect.top - 40 || r.top > labelRect.bottom + 260)) {
                                continue;
                            }
                        }
                        var opts = sel.options || [];
                        for (var o = 0; o < opts.length; o++) {
                            var optLabel = opts[o].text || opts[o].label || opts[o].textContent || "";
                            if (isMyselfOptionText(optLabel) || isMyselfOptionValue(opts[o].value)) {
                                return sel;
                            }
                        }
                    }
                }
                return null;
            }
            function findCustomDropdownText(labelEl, cardEl) {
                var labelRect = labelEl ? labelEl.getBoundingClientRect() : null;
                var scope = cardEl || document;
                var nodes = queryAllDeep("button, [role='combobox'], [role='listbox'], [role='button'], [aria-haspopup], [aria-controls], [aria-owns], mat-select, ng-select, p-dropdown, vf-dropdown, vf-select, input, a, div, span, p, label", scope);
                var best = null;
                var bestScore = -1e9;
                for (var i = 0; i < nodes.length; i++) {
                    var el = nodes[i];
                    if (el === labelEl || (labelEl && labelEl.contains(el))) continue;
                    var elTag = el.tagName || "";
                    var elRole = (el.getAttribute("role") || "").toLowerCase();
                    if (elTag === "LABEL" || elTag === "LI" ||
                        elRole === "radio" || elRole === "option" || elRole === "menuitem" || elRole === "tab" ||
                        (elTag === "INPUT" && (el.type === "radio" || el.type === "checkbox"))) {
                        continue;
                    }
                    if (el.children.length > 6 || !isVisible(el)) continue;
                    var raw = norm(elTag === "INPUT" ? (el.value || el.placeholder || "") : (el.textContent || el.innerText || ""));
                    if (isBuyingForWhoText(raw)) continue;
                    var rect = el.getBoundingClientRect();
                    if (labelRect && !cardEl) {
                        var isBelow = rect.top >= labelRect.top - 10 && rect.top <= labelRect.bottom + 240;
                        if (!isBelow) continue;
                    }
                    var isPlaceholder = isSelectPlaceholderText(raw);
                    var isControl = elTag === "BUTTON" || elTag === "MAT-SELECT" || elTag === "NG-SELECT" || elTag === "P-DROPDOWN" ||
                        elTag === "VF-DROPDOWN" || elTag === "VF-SELECT" ||
                        elRole === "combobox" || el.hasAttribute("aria-haspopup") ||
                        el.hasAttribute("aria-controls") || el.hasAttribute("aria-owns") ||
                        /\b(select|dropdown|picker)\b/i.test(typeof el.className === "string" ? el.className : "");
                    var isAlreadyMyself = isMyselfOptionText(raw) && isControl;
                    if (!isPlaceholder && !isAlreadyMyself && !isControl) continue;
                    var score = 0;
                    if (isPlaceholder) score += 260;
                    if (isAlreadyMyself) score += 220;
                    if (isControl) score += 130;
                    if (labelRect) score += Math.max(0, 120 - Math.abs(rect.top - labelRect.bottom));
                    if (score > bestScore) {
                        bestScore = score;
                        best = raw;
                    }
                }
                return best || "";
            }
            function isMyselfConfirmedInDom() {
                var whoLabel = findBuyingForWhoLabel();
                var whoCard = findBuyingForWhoCard(whoLabel);
                var sel = findAnyNativeSelectForMyself(whoLabel, whoCard);
                if (sel && sel.selectedIndex >= 0 && sel.options && sel.options[sel.selectedIndex]) {
                    var selectedText = sel.options[sel.selectedIndex].text || sel.options[sel.selectedIndex].label || sel.options[sel.selectedIndex].textContent || "";
                    if (isMyselfOptionText(selectedText) || isMyselfOptionValue(sel.options[sel.selectedIndex].value)) {
                        return true;
                    }
                }
                var dropdownText = findCustomDropdownText(whoLabel, whoCard);
                if (dropdownText && isMyselfOptionText(dropdownText)) {
                    return true;
                }
                var nidInputs = queryAllDeep("input");
                for (var i = 0; i < nidInputs.length; i++) {
                    var inp = nidInputs[i];
                    if (!isVisible(inp) || inp.disabled) continue;
                    var meta = normArabic((inp.getAttribute("placeholder") || "") + " " + (inp.getAttribute("aria-label") || "") + " " + (inp.getAttribute("name") || "") + " " + (inp.getAttribute("id") || ""));
                    if (inp.maxLength === 14 || meta.indexOf("الرقم القومي") !== -1 || meta.indexOf("national") !== -1) {
                        if (!dropdownText || !isSelectPlaceholderText(dropdownText)) {
                            return true;
                        }
                    }
                }
                var radios = queryAllDeep("input[type='radio'], [role='radio'], [aria-pressed='true']");
                for (var r = 0; r < radios.length; r++) {
                    var rad = radios[r];
                    var checked = rad.checked === true ||
                        (rad.getAttribute("aria-checked") || "").toLowerCase() === "true" ||
                        (rad.getAttribute("aria-pressed") || "").toLowerCase() === "true";
                    if (!checked) continue;
                    var rText = norm(rad.textContent || "");
                    if (!rText && rad.parentElement) rText = norm(rad.parentElement.textContent || "");
                    if (isMyselfOptionText(rText)) return true;
                }
                var bodyText = normArabic(document.body ? (document.body.innerText || document.body.textContent || "") : "");
                if (bodyText.indexOf("ادخل الرقم القومي") !== -1 && (!dropdownText || !isSelectPlaceholderText(dropdownText))) {
                    return true;
                }
                return false;
            }
            return JSON.stringify({ selected: isMyselfConfirmedInDom() });
        })();
        """.trimIndent()
    }

    /**
     * Continues the reservation journey after "الذهاب للدفع" is clicked:
     * - [CHECKOUT_PHASE_CART_PROCEED]: waits for the sticky "المتابعة إلى الدفع" button on the
     *   shopping cart page and clicks it automatically.
     * - [CHECKOUT_PHASE_CENTER_COMPLETE_PURCHASE]: waits for the final checkout page to render
     *   "اتمام عملية الشراء" / "إتمام عملية الشراء", scrolls down smoothly, and centers that button
     *   vertically in the viewport WITHOUT clicking it so the user places the final tap.
     */
    fun buildCheckoutStepJs(phase: String): String {
        val escapedPhase = JSONObject.quote(phase)
        return """
        (function() {
            var phase = $escapedPhase;

            function queryAllDeep(selector, root) {
                var results = [];
                var visited = [];
                function walk(node) {
                    if (!node || visited.indexOf(node) !== -1) return;
                    visited.push(node);
                    try {
                        if (node.querySelectorAll) {
                            var matched = node.querySelectorAll(selector);
                            for (var i = 0; i < matched.length; i++) results.push(matched[i]);
                            var all = node.querySelectorAll("*");
                            for (var j = 0; j < all.length; j++) {
                                var child = all[j];
                                if (child.shadowRoot) walk(child.shadowRoot);
                                if (child.tagName === "IFRAME") {
                                    try {
                                        if (child.contentDocument) walk(child.contentDocument);
                                    } catch (e) {}
                                }
                            }
                        }
                    } catch (e) {}
                }
                walk(root || document);
                return results;
            }

            function norm(t) {
                return (t || "")
                    .replace(/[\u200B-\u200F\u202A-\u202E\u2066-\u2069\uFEFF\u00AD\u0640]/g, "")
                    .replace(/[\u064B-\u065F\u0670]/g, "")
                    .replace(/[\u00a0\u2009\u202f]/g, " ")
                    .replace(/\s+/g, " ")
                    .trim();
            }

            function normArabic(t) {
                return norm(t).toLowerCase()
                    .replace(/[إأآٱ]/g, "ا")
                    .replace(/ى/g, "ي")
                    .replace(/ة/g, "ه");
            }

            function isVisible(el) {
                if (!el) return false;
                var style = window.getComputedStyle(el);
                if (!style || style.display === "none" || style.visibility === "hidden" || parseFloat(style.opacity || "1") === 0) {
                    return false;
                }
                var rect = el.getBoundingClientRect();
                return rect.width > 0 && rect.height > 0;
            }

            function isDisabled(el) {
                if (!el) return true;
                if (el.disabled === true) return true;
                if ((el.getAttribute("aria-disabled") || "").toLowerCase() === "true") return true;
                var cls = typeof el.className === "string" ? el.className : "";
                if (/\bdisabled\b/i.test(cls)) return true;
                var style = window.getComputedStyle(el);
                if (style && style.pointerEvents === "none") return true;
                return false;
            }

            function isFixedOrSticky(el) {
                var cur = el;
                for (var i = 0; cur && cur !== document.body && i < 6; i++) {
                    var pos = (window.getComputedStyle(cur).position || "").toLowerCase();
                    if (pos === "fixed" || pos === "sticky") return true;
                    cur = cur.parentElement;
                }
                return false;
            }

            function dispatchTapClick(el, shouldScroll) {
                if (!el) return false;
                if (shouldScroll) {
                    try { el.scrollIntoView({ behavior: "auto", block: "center" }); } catch (e) {}
                }
                try {
                    if (typeof PointerEvent === "function") {
                        el.dispatchEvent(new PointerEvent("pointerdown", { bubbles: true, cancelable: true, composed: true, view: window }));
                    }
                } catch (e) {}
                try { el.dispatchEvent(new MouseEvent("mousedown", { bubbles: true, cancelable: true, composed: true, view: window })); } catch (e) {}
                try {
                    if (typeof PointerEvent === "function") {
                        el.dispatchEvent(new PointerEvent("pointerup", { bubbles: true, cancelable: true, composed: true, view: window }));
                    }
                } catch (e) {}
                try { el.dispatchEvent(new MouseEvent("mouseup", { bubbles: true, cancelable: true, composed: true, view: window })); } catch (e) {}
                try {
                    el.click();
                    return true;
                } catch (e) {}
                try {
                    el.dispatchEvent(new MouseEvent("click", { bubbles: true, cancelable: true, composed: true, view: window }));
                    return true;
                } catch (e) {}
                return false;
            }

            function getLabel(el) {
                return el.tagName === "INPUT"
                    ? (el.value || "")
                    : (el.textContent || el.innerText || el.getAttribute("aria-label") || "");
            }

            function isProceedToCheckoutText(rawText) {
                var t = normArabic(rawText);
                if (!t || t.length > 64) return false;
                if (t.indexOf("الذهاب للدفع") !== -1 || t.indexOf("سله المشتريات") !== -1) {
                    return false;
                }
                return t === "المتابعه الي الدفع" ||
                    t.indexOf("المتابعه الي الدفع") !== -1 ||
                    t.indexOf("متابعه الي الدفع") !== -1 ||
                    t.indexOf("المتابعه للدفع") !== -1 ||
                    t.indexOf("proceed to checkout") !== -1 ||
                    t.indexOf("proceed to payment") !== -1 ||
                    t.indexOf("continue to checkout") !== -1 ||
                    t.indexOf("continue to payment") !== -1;
            }

            function isCompletePurchaseText(rawText) {
                var t = normArabic(rawText);
                if (!t || t.length > 64) return false;
                return t === "اتمام عمليه الشراء" ||
                    t.indexOf("اتمام عمليه الشراء") !== -1 ||
                    t.indexOf("اتمام الشراء") !== -1 ||
                    t.indexOf("اكمال عمليه الشراء") !== -1 ||
                    t.indexOf("تاكيد عمليه الشراء") !== -1 ||
                    t.indexOf("complete purchase") !== -1 ||
                    t.indexOf("place order") !== -1 ||
                    t.indexOf("complete order") !== -1;
            }

            function findProceedToCheckoutButton() {
                var candidates = queryAllDeep("button, a, [role='button'], input[type='button'], input[type='submit']");
                var viewportH = window.innerHeight || document.documentElement.clientHeight || 800;
                var best = null;
                var bestScore = -1e9;
                for (var i = 0; i < candidates.length; i++) {
                    var el = candidates[i];
                    if (!isVisible(el) || isDisabled(el)) continue;
                    var raw = getLabel(el);
                    if (!isProceedToCheckoutText(raw)) continue;
                    var t = normArabic(raw);
                    var rect = el.getBoundingClientRect();
                    var score = 100;
                    if (t === "المتابعه الي الدفع") score += 200;
                    if (el.tagName === "BUTTON") score += 50;
                    if (isFixedOrSticky(el)) score += 220;
                    if (rect.bottom >= viewportH * 0.55) score += 120;
                    score += Math.min(Math.max(rect.bottom, 0), 2000) / 40;
                    if (score > bestScore) {
                        bestScore = score;
                        best = el;
                    }
                }
                return best;
            }

            function findCompletePurchaseButton() {
                var candidates = queryAllDeep("button, a, [role='button'], input[type='button'], input[type='submit']");
                var best = null;
                var bestScore = -1e9;
                for (var i = 0; i < candidates.length; i++) {
                    var el = candidates[i];
                    if (!isVisible(el)) continue;
                    var raw = getLabel(el);
                    if (!isCompletePurchaseText(raw)) continue;
                    var t = normArabic(raw);
                    var score = 100;
                    if (t === "اتمام عمليه الشراء") score += 240;
                    if (el.tagName === "BUTTON") score += 80;
                    if (!isDisabled(el)) score += 40;
                    var rect = el.getBoundingClientRect();
                    score += Math.min(Math.max(rect.width, 0), 600) / 10;
                    if (score > bestScore) {
                        bestScore = score;
                        best = el;
                    }
                }
                return best;
            }

            if (phase === "CART_PROCEED") {
                var proceedBtn = findProceedToCheckoutButton();
                if (proceedBtn) {
                    var clicked = dispatchTapClick(proceedBtn, !isFixedOrSticky(proceedBtn));
                    return JSON.stringify({
                        status: clicked ? "CART_PROCEED_CLICKED" : "WAITING_CART_BUTTON",
                        found: true
                    });
                }
                var earlyCompleteBtn = findCompletePurchaseButton();
                if (earlyCompleteBtn) {
                    return JSON.stringify({
                        status: "COMPLETE_PURCHASE_VISIBLE",
                        found: true
                    });
                }
                return JSON.stringify({
                    status: "WAITING_CART_BUTTON",
                    found: false
                });
            }

            if (phase === "CENTER_COMPLETE_PURCHASE") {
                var completeBtn = findCompletePurchaseButton();
                if (!completeBtn) {
                    if (!findProceedToCheckoutButton()) {
                        try {
                            var maxH = Math.max(
                                document.body ? document.body.scrollHeight : 0,
                                document.documentElement ? document.documentElement.scrollHeight : 0
                            );
                            if (maxH > 0) window.scrollTo(0, maxH);
                        } catch (e) {}
                    }
                    return JSON.stringify({
                        status: "WAITING_COMPLETE_PURCHASE",
                        found: false
                    });
                }

                // Never click "اتمام عملية الشراء" — only scroll it cleanly into the vertical center.
                try {
                    completeBtn.scrollIntoView({ behavior: "auto", block: "center" });
                } catch (e) {}
                var deltaPx = 0;
                try {
                    var rect = completeBtn.getBoundingClientRect();
                    var vv = window.visualViewport;
                    var vh = (vv && vv.height > 0) ? vv.height : (window.innerHeight || document.documentElement.clientHeight || 0);
                    if (vh > 0) {
                        deltaPx = (rect.top + rect.height / 2) - (vh / 2);
                        if (Math.abs(deltaPx) > 6) {
                            window.scrollBy(0, deltaPx);
                        }
                    }
                } catch (e) {}
                return JSON.stringify({
                    status: "COMPLETE_PURCHASE_CENTERED",
                    found: true,
                    deltaPx: Math.round(deltaPx)
                });
            }

            return JSON.stringify({ status: "UNKNOWN_PHASE", found: false });
        })();
        """.trimIndent()
    }

    fun buildFillUserDetailsJs(
        nationalId: String,
        firstName: String,
        lastName: String,
        paymentProofOption: String = "DOCUMENTS",
        attemptNonce: Long = 0L,
        preNextClickDelayMs: Long = PRE_NEXT_CLICK_DELAY_MS,
    ): String {
        val escapedNationalId = JSONObject.quote(nationalId.filter { it.isDigit() })
        val escapedFirstName = JSONObject.quote(firstName.trim())
        val escapedLastName = JSONObject.quote(lastName.trim())
        val normalizedOption = if (paymentProofOption.equals("DEPOSIT", ignoreCase = true)) "DEPOSIT" else "DOCUMENTS"
        val escapedOption = JSONObject.quote(normalizedOption)
        val escapedStateKey = JSONObject.quote("fill_${attemptNonce}")
        val nextDelayMs = preNextClickDelayMs.coerceAtLeast(0L)

        return """
        (function() {
            var nationalId = $escapedNationalId;
            var firstName = $escapedFirstName;
            var lastName = $escapedLastName;
            var paymentOption = $escapedOption;
            var stateKey = $escapedStateKey;
            var preNextDelayMs = $nextDelayMs;

            if (!window.__vfFillStates) {
                window.__vfFillStates = {};
            }
            if (!window.__vfFillStates[stateKey]) {
                window.__vfFillStates[stateKey] = {
                    nationalIdFilled: false,
                    firstNameFilled: false,
                    lastNameFilled: false,
                    fieldsFilledAt: 0,
                    nextClicked: false,
                    nextClickedAt: 0,
                    paymentClicked: false,
                    paymentSelected: false,
                    consentClicked: false,
                    consentChecked: false,
                    consentScrollCount: 0,
                    goToPaymentClicked: false,
                    scrollDownCount: 0
                };
            }
            var state = window.__vfFillStates[stateKey];

            function queryAllDeep(selector, root) {
                var results = [];
                var visited = [];
                function walk(node) {
                    if (!node || visited.indexOf(node) !== -1) return;
                    visited.push(node);
                    try {
                        if (node.querySelectorAll) {
                            var matched = node.querySelectorAll(selector);
                            for (var i = 0; i < matched.length; i++) results.push(matched[i]);
                            var all = node.querySelectorAll("*");
                            for (var j = 0; j < all.length; j++) {
                                if (all[j].shadowRoot) walk(all[j].shadowRoot);
                            }
                        }
                    } catch (e) {}
                }
                walk(root || document);
                return results;
            }

            function norm(t) {
                return (t || "")
                    .replace(/[\u200B-\u200F\u202A-\u202E\u2066-\u2069\uFEFF\u00AD\u0640]/g, "")
                    .replace(/[\u064B-\u065F\u0670]/g, "")
                    .replace(/[\u00a0\u2009\u202f]/g, " ")
                    .replace(/\s+/g, " ")
                    .trim();
            }

            function normArabic(t) {
                return norm(t)
                    .toLowerCase()
                    .replace(/[إأآٱ]/g, "ا")
                    .replace(/ى/g, "ي")
                    .replace(/ة/g, "ه");
            }

            function isVisible(el) {
                if (!el) return false;
                var style = window.getComputedStyle(el);
                if (!style || style.display === "none" || style.visibility === "hidden" || parseFloat(style.opacity || "1") === 0) {
                    return false;
                }
                var rect = el.getBoundingClientRect();
                return rect.width > 0 && rect.height > 0;
            }

            function isVisibleAllowZeroOpacity(el) {
                if (!el) return false;
                var style = window.getComputedStyle(el);
                if (!style || style.display === "none" || style.visibility === "hidden") {
                    return false;
                }
                var rect = el.getBoundingClientRect();
                return rect.width > 0 && rect.height > 0;
            }

            function isDisabled(el) {
                if (!el) return true;
                if (el.disabled === true) return true;
                if ((el.getAttribute("aria-disabled") || "").toLowerCase() === "true") return true;
                var cls = typeof el.className === "string" ? el.className : "";
                if (/\bdisabled\b/i.test(cls)) return true;
                return false;
            }

            function isUsableInput(el) {
                if (!el || el.disabled || el.readOnly) return false;
                var type = (el.getAttribute("type") || "text").toLowerCase();
                if (type === "hidden" || type === "checkbox" || type === "radio" || type === "submit" ||
                    type === "button" || type === "password" || type === "file" || type === "email" || type === "search") {
                    return false;
                }
                return isVisible(el);
            }

            function getInputMeta(el) {
                var parts = [
                    el.getAttribute("placeholder") || "",
                    el.getAttribute("aria-label") || "",
                    el.getAttribute("name") || "",
                    el.getAttribute("id") || "",
                    el.className || ""
                ];
                if (el.id) {
                    try {
                        var lbl = document.querySelector("label[for='" + el.id + "']");
                        if (lbl) parts.push(lbl.textContent || "");
                    } catch (e) {}
                }
                var p = el.parentElement;
                for (var d = 0; p && d < 2; d++) {
                    var t = norm(p.textContent || "");
                    if (t.length <= 80) parts.push(t);
                    p = p.parentElement;
                }
                return normArabic(parts.join(" "));
            }

            function setNativeValue(el, value) {
                var proto = el.tagName === "TEXTAREA" ? window.HTMLTextAreaElement.prototype : window.HTMLInputElement.prototype;
                var prevVal = el.value;
                var setter = Object.getOwnPropertyDescriptor(proto, "value");
                try { el.scrollIntoView({ behavior: "auto", block: "center" }); } catch (e) {}
                try { el.focus(); } catch (e) {}
                if (setter && setter.set) {
                    setter.set.call(el, value);
                } else {
                    el.value = value;
                }
                try {
                    if (el._valueTracker && typeof el._valueTracker.setValue === "function") {
                        el._valueTracker.setValue(prevVal);
                    }
                } catch (e) {}
                el.dispatchEvent(new Event("input", { bubbles: true, composed: true }));
                el.dispatchEvent(new Event("change", { bubbles: true, composed: true }));
                el.dispatchEvent(new Event("blur", { bubbles: true, composed: true }));
            }

            function dispatchTapClick(el, shouldScroll) {
                if (!el) return false;
                if (shouldScroll) {
                    try { el.scrollIntoView({ behavior: "auto", block: "center" }); } catch (e) {}
                }
                try {
                    if (typeof PointerEvent === "function") {
                        el.dispatchEvent(new PointerEvent("pointerdown", { bubbles: true, cancelable: true, composed: true, view: window }));
                    }
                } catch (e) {}
                try { el.dispatchEvent(new MouseEvent("mousedown", { bubbles: true, cancelable: true, composed: true, view: window })); } catch (e) {}
                try {
                    if (typeof PointerEvent === "function") {
                        el.dispatchEvent(new PointerEvent("pointerup", { bubbles: true, cancelable: true, composed: true, view: window }));
                    }
                } catch (e) {}
                try { el.dispatchEvent(new MouseEvent("mouseup", { bubbles: true, cancelable: true, composed: true, view: window })); } catch (e) {}
                try {
                    el.click();
                    return true;
                } catch (e) {}
                try {
                    el.dispatchEvent(new MouseEvent("click", { bubbles: true, cancelable: true, composed: true, view: window }));
                    return true;
                } catch (e) {}
                return false;
            }

            function makeResponse(status) {
                var allFilled = (!nationalId || state.nationalIdFilled) &&
                    (!firstName || state.firstNameFilled) &&
                    (!lastName || state.lastNameFilled);
                return JSON.stringify({
                    status: status,
                    nationalIdFilled: state.nationalIdFilled,
                    firstNameFilled: state.firstNameFilled,
                    lastNameFilled: state.lastNameFilled,
                    allFilled: allFilled,
                    nextClicked: state.nextClicked,
                    paymentSelected: state.paymentSelected,
                    consentChecked: state.consentChecked,
                    goToPaymentClicked: state.goToPaymentClicked
                });
            }

            function isPaymentHeadingText(rawText) {
                var t = normArabic(rawText);
                return t.indexOf("اثباتات القدره") !== -1 ||
                    t.indexOf("القدره علي الدفع الشهري") !== -1 ||
                    (t.indexOf("بيانات دعم الدفع") !== -1 && t.indexOf("اختار واحد") !== -1);
            }

            function isPaymentSectionOpen() {
                var bodyText = normArabic(document.body ? (document.body.innerText || document.body.textContent || "") : "");
                if (bodyText.indexOf("تقديم احد المستندات") !== -1 || bodyText.indexOf("دفع مبلغ التامين") !== -1) {
                    return true;
                }
                return isPaymentHeadingText(bodyText);
            }

            function matchesTargetPaymentText(rawText) {
                var t = normArabic(rawText);
                if (!t || t.length > 320) return false;
                if (paymentOption === "DEPOSIT") {
                    if (t.indexOf("تقديم احد المستندات") !== -1) return false;
                    return t.indexOf("دفع مبلغ التامين") !== -1 ||
                        (t.indexOf("مبلغ التامين") !== -1 && t.indexOf("250") !== -1);
                } else {
                    if (t.indexOf("دفع مبلغ التامين") !== -1) return false;
                    return t.indexOf("تقديم احد المستندات") !== -1 ||
                        t.indexOf("رخصه السياره") !== -1 ||
                        t.indexOf("بطاقه عضويه النادي") !== -1;
                }
            }

            function findNextButton() {
                var candidates = queryAllDeep("button, a, [role='button'], input[type='button'], input[type='submit']");
                var best = null;
                var bestScore = -1e9;
                for (var i = 0; i < candidates.length; i++) {
                    var el = candidates[i];
                    if (!isVisible(el) || isDisabled(el)) continue;
                    var raw = el.tagName === "INPUT" ? (el.value || "") : (el.textContent || el.innerText || el.getAttribute("aria-label") || "");
                    var t = normArabic(raw);
                    if (t !== "التالي" && t !== "next" && t !== "continue") continue;

                    var score = 100;
                    if (t === "التالي") score += 120;
                    if (el.tagName === "BUTTON") score += 40;
                    var p = el.parentElement;
                    for (var d = 0; p && p !== document.body && d < 5; d++) {
                        var pt = normArabic(p.textContent || "");
                        if (pt.indexOf("رقم قومي ساريه") !== -1 ||
                            pt.indexOf("المستندات التاليه") !== -1 ||
                            pt.indexOf("استلام الشريحه") !== -1) {
                            score += 220;
                            break;
                        }
                        if (pt.indexOf("بيانات دعم الدفع") !== -1) {
                            score += 80;
                        }
                        p = p.parentElement;
                    }
                    if (score > bestScore) {
                        bestScore = score;
                        best = el;
                    }
                }
                return best;
            }

            function findLabelTextForRadio(radioEl) {
                if (!radioEl) return "";
                var parts = [];
                if (radioEl.id) {
                    try {
                        var lbl = document.querySelector("label[for='" + radioEl.id + "']");
                        if (lbl) parts.push(lbl.textContent || lbl.innerText || "");
                    } catch (e) {}
                }
                var ariaLbl = radioEl.getAttribute("aria-label") || "";
                if (ariaLbl) parts.push(ariaLbl);
                var p = radioEl.parentElement;
                for (var d = 0; p && p !== document.body && d < 4; d++) {
                    var txt = norm(p.textContent || p.innerText || "");
                    if (txt.length > 0 && txt.length <= 320) {
                        parts.push(txt);
                        // Stop once we have enough text identifying one option without grabbing both options
                        var nt = normArabic(txt);
                        var hasDocs = nt.indexOf("تقديم احد المستندات") !== -1;
                        var hasDep = nt.indexOf("دفع مبلغ التامين") !== -1;
                        if (hasDocs !== hasDep) {
                            return txt;
                        }
                        if (hasDocs && hasDep) break;
                    }
                    p = p.parentElement;
                }
                return parts.join(" ");
            }

            function findTargetPaymentRadioControl() {
                // 1. Direct scan of native radios and ARIA radios (including opacity:0 styled radios)
                var radios = queryAllDeep("input[type='radio'], [role='radio']");
                for (var i = 0; i < radios.length; i++) {
                    var r = radios[i];
                    if (r.disabled || !isVisibleAllowZeroOpacity(r)) continue;
                    var assocText = findLabelTextForRadio(r);
                    if (matchesTargetPaymentText(assocText)) {
                        return { radio: r, clickTarget: r };
                    }
                }

                // 2. Fallback: find the matching option text node and inspect its wrapper for a radio or clickable row
                var textNodes = queryAllDeep("label, p, span, div, li");
                var bestEl = null;
                var bestArea = Infinity;
                for (var j = 0; j < textNodes.length; j++) {
                    var el = textNodes[j];
                    if (el.children.length > 5 || !isVisible(el)) continue;
                    var raw = norm(el.textContent || el.innerText || "");
                    if (!matchesTargetPaymentText(raw)) continue;
                    var rect = el.getBoundingClientRect();
                    var area = rect.width * rect.height;
                    if (area > 0 && area < bestArea) {
                        bestArea = area;
                        bestEl = el;
                    }
                }
                if (!bestEl) return null;

                var cur = bestEl;
                for (var depth = 0; cur && cur !== document.body && depth < 5; depth++) {
                    var innerRadio = cur.querySelector ? cur.querySelector("input[type='radio'], [role='radio']") : null;
                    if (innerRadio) {
                        return { radio: innerRadio, clickTarget: cur };
                    }
                    var ct = normArabic(cur.textContent || "");
                    if (ct.indexOf("تقديم احد المستندات") !== -1 && ct.indexOf("دفع مبلغ التامين") !== -1) {
                        break;
                    }
                    if (cur.tagName === "LABEL" || cur.getAttribute("role") === "radio") {
                        return { radio: cur, clickTarget: cur };
                    }
                    cur = cur.parentElement;
                }
                return { radio: null, clickTarget: bestEl };
            }

            function isRadioChecked(target) {
                if (!target) return false;
                var r = target.radio;
                if (r) {
                    if (r.tagName === "INPUT" && r.checked === true) return true;
                    if ((r.getAttribute("aria-checked") || "").toLowerCase() === "true") return true;
                    var cls = typeof r.className === "string" ? r.className : "";
                    if (/\b(checked|selected|active)\b/i.test(cls)) return true;
                }
                var c = target.clickTarget;
                if (c) {
                    if ((c.getAttribute("aria-checked") || "").toLowerCase() === "true") return true;
                    var cCls = typeof c.className === "string" ? c.className : "";
                    if (/\b(checked|selected|active)\b/i.test(cCls)) return true;
                }
                return false;
            }

            function isConsentText(rawText) {
                var t = normArabic(rawText);
                if (!t) return false;
                return t.indexOf("اقر علي مشاركه بياناتي") !== -1 ||
                    t.indexOf("لتاكيد الهويه") !== -1 ||
                    (t.indexOf("اشعار الخصوصيه") !== -1 && t.indexOf("الشروط والاحكام") !== -1) ||
                    (t.indexOf("مشاركه بياناتي") !== -1 && (t.indexOf("فوداوفن") !== -1 || t.indexOf("فودافون") !== -1));
            }

            function isGoToPaymentText(rawText) {
                var t = normArabic(rawText);
                if (!t) return false;
                return t === "الذهاب للدفع" ||
                    t.indexOf("الذهاب للدفع") !== -1 ||
                    t === "go to checkout" ||
                    t === "proceed to checkout" ||
                    t === "go to payment" ||
                    t === "proceed to payment";
            }

            function findLabelTextForCheckbox(boxEl) {
                if (!boxEl) return "";
                var parts = [];
                if (boxEl.id) {
                    try {
                        var lbl = document.querySelector("label[for='" + boxEl.id + "']");
                        if (lbl) parts.push(lbl.textContent || lbl.innerText || "");
                    } catch (e) {}
                }
                var ariaLbl = boxEl.getAttribute("aria-label") || "";
                if (ariaLbl) parts.push(ariaLbl);
                var p = boxEl.parentElement;
                for (var d = 0; p && p !== document.body && d < 4; d++) {
                    var txt = norm(p.textContent || p.innerText || "");
                    if (txt.length > 0 && txt.length <= 650) {
                        parts.push(txt);
                        if (isConsentText(txt)) {
                            return txt;
                        }
                    }
                    p = p.parentElement;
                }
                return parts.join(" ");
            }

            function findGoToPaymentButton() {
                var candidates = queryAllDeep("button, a, [role='button'], input[type='button'], input[type='submit']");
                var best = null;
                var bestScore = -1e9;
                for (var i = 0; i < candidates.length; i++) {
                    var el = candidates[i];
                    if (!isVisible(el) || isDisabled(el)) continue;
                    var raw = el.tagName === "INPUT" ? (el.value || "") : (el.textContent || el.innerText || el.getAttribute("aria-label") || "");
                    if (!isGoToPaymentText(raw)) continue;
                    var t = normArabic(raw);
                    var score = 100;
                    if (t === "الذهاب للدفع") score += 200;
                    if (el.tagName === "BUTTON") score += 50;
                    var rect = el.getBoundingClientRect();
                    score += Math.min(Math.max(rect.bottom, 0), 2000) / 40;
                    if (score > bestScore) {
                        bestScore = score;
                        best = el;
                    }
                }
                return best;
            }

            function findConsentCheckboxControl() {
                // 1. Direct scan of native checkboxes and ARIA checkboxes (including opacity:0 styled inputs)
                var boxes = queryAllDeep("input[type='checkbox'], [role='checkbox']");
                for (var i = 0; i < boxes.length; i++) {
                    var b = boxes[i];
                    if (b.disabled || !isVisibleAllowZeroOpacity(b)) continue;
                    var assocText = findLabelTextForCheckbox(b);
                    if (isConsentText(assocText)) {
                        return { box: b, clickTarget: b };
                    }
                }

                // 2. Fallback: find smallest consent text block and inspect ancestors for a checkbox control
                var textNodes = queryAllDeep("label, p, span, div");
                var bestEl = null;
                var bestArea = Infinity;
                for (var j = 0; j < textNodes.length; j++) {
                    var el = textNodes[j];
                    if (el.children.length > 6 || !isVisible(el)) continue;
                    var raw = norm(el.textContent || el.innerText || "");
                    if (raw.length > 650 || !isConsentText(raw)) continue;
                    var rect = el.getBoundingClientRect();
                    var area = rect.width * rect.height;
                    if (area > 0 && area < bestArea) {
                        bestArea = area;
                        bestEl = el;
                    }
                }
                if (bestEl) {
                    var cur = bestEl;
                    for (var depth = 0; cur && cur !== document.body && depth < 5; depth++) {
                        var innerBox = cur.querySelector ? cur.querySelector("input[type='checkbox'], [role='checkbox']") : null;
                        if (innerBox && !innerBox.disabled) {
                            return { box: innerBox, clickTarget: innerBox };
                        }
                        if (cur.tagName === "LABEL" && cur.getAttribute("for")) {
                            var linked = document.getElementById(cur.getAttribute("for"));
                            if (linked && !linked.disabled) {
                                return { box: linked, clickTarget: linked };
                            }
                        }
                        cur = cur.parentElement;
                    }
                }

                // 3. Last fallback: find the single checkbox sitting right above "الذهاب للدفع"
                var payBtn = findGoToPaymentButton();
                if (payBtn) {
                    var container = payBtn.parentElement;
                    for (var cd = 0; container && container !== document.body && cd < 4; cd++) {
                        var nearby = container.querySelectorAll ? container.querySelectorAll("input[type='checkbox'], [role='checkbox']") : [];
                        if (nearby.length === 1 && !nearby[0].disabled) {
                            return { box: nearby[0], clickTarget: nearby[0] };
                        }
                        if (nearby.length > 1) break;
                        container = container.parentElement;
                    }
                }
                return null;
            }

            function isCheckboxChecked(target) {
                if (!target) return false;
                var b = target.box;
                if (b) {
                    if (b.tagName === "INPUT" && b.checked === true) return true;
                    if ((b.getAttribute("aria-checked") || "").toLowerCase() === "true") return true;
                    var cls = typeof b.className === "string" ? b.className : "";
                    if (/\b(checked|selected|active)\b/i.test(cls)) return true;
                }
                var c = target.clickTarget;
                if (c) {
                    if ((c.getAttribute("aria-checked") || "").toLowerCase() === "true") return true;
                    var cCls = typeof c.className === "string" ? c.className : "";
                    if (/\b(checked|selected|active)\b/i.test(cCls)) return true;
                }
                return false;
            }

            if (state.goToPaymentClicked) {
                return makeResponse("DONE");
            }

            // Step 1: Fill National ID, First Name, Last Name (skip if payment section is already open)
            if (!state.nextClicked && !isPaymentSectionOpen()) {
                var inputs = queryAllDeep("input, textarea").filter(isUsableInput);
                var nidInput = null;
                var firstInput = null;
                var lastInput = null;

                for (var i = 0; i < inputs.length; i++) {
                    var el = inputs[i];
                    var meta = getInputMeta(el);
                    if (meta.indexOf("المصنع") !== -1 || meta.indexOf("factory") !== -1 || meta.indexOf("serial") !== -1) {
                        continue;
                    }
                    if (!nidInput && (
                        meta.indexOf("الرقم القومي") !== -1 ||
                        meta.indexOf("رقم البطاقه") !== -1 ||
                        meta.indexOf("national") !== -1 ||
                        meta.indexOf("idnumber") !== -1 ||
                        meta.indexOf("id_number") !== -1 ||
                        /\bnid\b/.test(meta) ||
                        el.maxLength === 14
                    )) {
                        nidInput = el;
                        continue;
                    }
                    if (!firstInput && (
                        meta.indexOf("الاسم الاول") !== -1 ||
                        meta.indexOf("اسمك الاول") !== -1 ||
                        meta.indexOf("first name") !== -1 ||
                        meta.indexOf("firstname") !== -1 ||
                        meta.indexOf("first_name") !== -1 ||
                        /\bfname\b/.test(meta)
                    )) {
                        firstInput = el;
                        continue;
                    }
                    if (!lastInput && (
                        meta.indexOf("الاسم الاخير") !== -1 ||
                        meta.indexOf("اسم العائله") !== -1 ||
                        meta.indexOf("اللقب") !== -1 ||
                        meta.indexOf("last name") !== -1 ||
                        meta.indexOf("lastname") !== -1 ||
                        meta.indexOf("last_name") !== -1 ||
                        meta.indexOf("surname") !== -1 ||
                        meta.indexOf("familyname") !== -1 ||
                        /\blname\b/.test(meta)
                    )) {
                        lastInput = el;
                    }
                }

                if (nidInput && nationalId) {
                    if ((nidInput.value || "").replace(/[^\d]/g, "") !== nationalId) {
                        setNativeValue(nidInput, nationalId);
                    }
                    state.nationalIdFilled = true;
                }
                if (firstInput && firstName) {
                    if (norm(firstInput.value || "") !== norm(firstName)) {
                        setNativeValue(firstInput, firstName);
                    }
                    state.firstNameFilled = true;
                }
                if (lastInput && lastName) {
                    if (norm(lastInput.value || "") !== norm(lastName)) {
                        setNativeValue(lastInput, lastName);
                    }
                    state.lastNameFilled = true;
                }

                var allFilled = (!nationalId || state.nationalIdFilled) &&
                    (!firstName || state.firstNameFilled) &&
                    (!lastName || state.lastNameFilled);
                if (!allFilled) {
                    if (state.scrollDownCount < 5) {
                        state.scrollDownCount++;
                        window.scrollBy(0, 480);
                    }
                    return makeResponse("WAITING_FIELDS");
                }

                // Step 2: Do NOT scroll down — wait briefly after filling data, then click "التالى"
                if (state.fieldsFilledAt === 0) {
                    state.fieldsFilledAt = Date.now();
                    return makeResponse("FIELDS_FILLED_WAITING_NEXT");
                }
                if (Date.now() - state.fieldsFilledAt < preNextDelayMs) {
                    return makeResponse("FIELDS_FILLED_WAITING_NEXT");
                }

                var nextBtn = findNextButton();
                if (!nextBtn) {
                    return makeResponse("FIELDS_FILLED_WAITING_NEXT");
                }
                dispatchTapClick(nextBtn, false);
                state.nextClicked = true;
                state.nextClickedAt = Date.now();
                return makeResponse("NEXT_CLICKED_WAITING_PAYMENT");
            } else {
                state.nationalIdFilled = true;
                state.firstNameFilled = true;
                state.lastNameFilled = true;
                state.nextClicked = true;
            }

            // Step 3: Wait for "بيانات دعم الدفع" page/section to open and check the matching option
            if (!state.paymentSelected) {
                if (!isPaymentSectionOpen()) {
                    return makeResponse("WAITING_PAYMENT_SECTION");
                }

                var target = findTargetPaymentRadioControl();
                if (!target) {
                    return makeResponse("WAITING_PAYMENT_SECTION");
                }

                if (isRadioChecked(target)) {
                    state.paymentSelected = true;
                } else if (!state.paymentClicked) {
                    try { (target.clickTarget || target.radio).scrollIntoView({ behavior: "auto", block: "center" }); } catch (e) {}
                    if (target.radio && target.radio.tagName === "INPUT" && target.radio.type === "radio") {
                        try {
                            var chkSetter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, "checked");
                            if (chkSetter && chkSetter.set) {
                                chkSetter.set.call(target.radio, true);
                            } else {
                                target.radio.checked = true;
                            }
                        } catch (e) {
                            target.radio.checked = true;
                        }
                        target.radio.dispatchEvent(new Event("input", { bubbles: true, composed: true }));
                        target.radio.dispatchEvent(new Event("change", { bubbles: true, composed: true }));
                        dispatchTapClick(target.radio, false);
                        if (!target.radio.checked && target.clickTarget && target.clickTarget !== target.radio) {
                            dispatchTapClick(target.clickTarget, false);
                        }
                    } else {
                        dispatchTapClick(target.clickTarget || target.radio, false);
                    }
                    state.paymentClicked = true;
                    return makeResponse("VERIFYING_PAYMENT_OPTION");
                } else {
                    // Retry click once more if still unchecked
                    dispatchTapClick(target.clickTarget || target.radio, false);
                    return makeResponse("VERIFYING_PAYMENT_OPTION");
                }
            }

            // Step 4: Check the data-sharing consent checkbox ("أقر على مشاركة بياناتي مع فوداوفن...")
            if (!state.consentChecked) {
                var consentTarget = findConsentCheckboxControl();
                if (!consentTarget) {
                    if (state.consentScrollCount < 6) {
                        state.consentScrollCount++;
                        window.scrollBy(0, 480);
                    }
                    return makeResponse("WAITING_CONSENT_CHECKBOX");
                }

                if (isCheckboxChecked(consentTarget)) {
                    state.consentChecked = true;
                } else {
                    try { (consentTarget.box || consentTarget.clickTarget).scrollIntoView({ behavior: "auto", block: "center" }); } catch (e) {}
                    // Click first so native checkbox toggle doesn't flip a pre-set checked=true back to false
                    dispatchTapClick(consentTarget.box || consentTarget.clickTarget, false);
                    if (consentTarget.box && consentTarget.box.tagName === "INPUT" && consentTarget.box.type === "checkbox" && !consentTarget.box.checked) {
                        try {
                            var cbSetter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, "checked");
                            if (cbSetter && cbSetter.set) {
                                cbSetter.set.call(consentTarget.box, true);
                            } else {
                                consentTarget.box.checked = true;
                            }
                        } catch (e) {
                            consentTarget.box.checked = true;
                        }
                        consentTarget.box.dispatchEvent(new Event("input", { bubbles: true, composed: true }));
                        consentTarget.box.dispatchEvent(new Event("change", { bubbles: true, composed: true }));
                    }
                    state.consentClicked = true;
                    return makeResponse("VERIFYING_CONSENT_CHECKBOX");
                }
            }

            // Step 5: Click the "الذهاب للدفع" button at the bottom of the page
            var goToPayBtn = findGoToPaymentButton();
            if (!goToPayBtn) {
                if (state.consentScrollCount < 8) {
                    state.consentScrollCount++;
                    window.scrollBy(0, 480);
                }
                return makeResponse("WAITING_GO_TO_PAYMENT");
            }
            dispatchTapClick(goToPayBtn, true);
            state.goToPaymentClicked = true;
            return makeResponse("DONE");
        })();
        """.trimIndent()
    }
}
