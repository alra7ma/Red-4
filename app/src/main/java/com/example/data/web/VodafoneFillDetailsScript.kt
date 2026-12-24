package com.example.data.web

import org.json.JSONObject

/**
 * Builds JavaScript for filling buyer details (national ID, first/last name),
 * selecting payment proof, checking the consent box, and clicking "الذهاب للدفع".
 */
internal object VodafoneFillDetailsScript {

    fun buildFillUserDetailsJs(
        nationalId: String,
        firstName: String,
        lastName: String,
        paymentProofOption: String = "DOCUMENTS",
        attemptNonce: Long = 0L,
        preNextClickDelayMs: Long = VodafoneReserveScript.PRE_NEXT_CLICK_DELAY_MS,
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
                            for (var i = 0; i < matched.length; i++) results.push(matched[i]);
                            var all = node.getElementsByTagName ? node.getElementsByTagName("*") : node.querySelectorAll("*");
                            for (var j = 0; j < all.length; j++) {
                                var child = all[j];
                                if (SKIP_SHADOW_TAGS[child.tagName]) continue;
                                if (child.shadowRoot) walk(child.shadowRoot);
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
                var bodyText = normArabic(document.body ? (document.body.textContent || "") : "");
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
