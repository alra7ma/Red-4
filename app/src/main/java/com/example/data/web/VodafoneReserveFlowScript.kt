package com.example.data.web

import org.json.JSONObject

/**
 * Builds JavaScript that searches for a target number, selects the line chip,
 * clicks "إختر هذا الخط", selects a plan, and pauses at "لنفسي".
 */
internal object VodafoneReserveFlowScript {

    fun buildReserveNumberJs(
        phoneNumber: String,
        attemptNonce: Long = 0L,
        postCardClickDelayMs: Long = VodafoneReserveScript.POST_CARD_CLICK_DELAY_MS,
        resumeStage: String = VodafoneReserveScript.STAGE_START,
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

            var SKIP_SHADOW_TAGS = { SCRIPT:1, STYLE:1, SVG:1, PATH:1, CIRCLE:1, RECT:1, LINE:1, POLYLINE:1, POLYGON:1, G:1, IMG:1, BR:1, HR:1, INPUT:1, OPTION:1, META:1, LINK:1, NOSCRIPT:1 };
            function queryAllDeep(selector, root) {
                var results = [];
                var visited = typeof Set === "function" ? new Set() : null;
                var visitedArr = visited ? null : [];
                function hasVisited(n) { return visited ? visited.has(n) : visitedArr.indexOf(n) !== -1; }
                function markVisited(n) { if (visited) visited.add(n); else visitedArr.push(n); }
                function walk(node) {
                    if (!node || hasVisited(node)) return;
                    markVisited(node);
                    try {
                        if (node.querySelectorAll) {
                            var matched = node.querySelectorAll(selector);
                            for (var i = 0; i < matched.length; i++) {
                                results.push(matched[i]);
                            }
                            var all = node.getElementsByTagName ? node.getElementsByTagName("*") : node.querySelectorAll("*");
                            for (var j = 0; j < all.length; j++) {
                                var child = all[j];
                                if (SKIP_SHADOW_TAGS[child.tagName]) continue;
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
                var bodyText = normArabic(document.body ? (document.body.textContent || "") : "");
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
}
