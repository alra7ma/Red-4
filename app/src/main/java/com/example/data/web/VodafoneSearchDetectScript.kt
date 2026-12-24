package com.example.data.web

/**
 * Read-only DOM detection scripts for the Vodafone eShop reservation flow.
 */
internal object VodafoneSearchDetectScript {

    /**
     * Lightweight read-only JS check that inspects the Vodafone "الرقم يشمل" search input
     * (including Shadow DOM) so manual phone entry can automatically continue the reservation flow.
     */
    fun buildDetectSearchInputPhoneJs(): String {
        return """
        (function() {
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
            var bodyText = document.body ? (document.body.textContent || "") : "";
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

    /**
     * Strictly read-only JS check that detects whether the user has manually selected "لنفسي"
     * on the Vodafone summary page without clicking, mutating, or scrolling anything.
     */
    fun buildDetectMyselfSelectedJs(): String {
        return """
        (function() {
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
                var bodyText = normArabic(document.body ? (document.body.textContent || "") : "");
                if (bodyText.indexOf("ادخل الرقم القومي") !== -1 && (!dropdownText || !isSelectPlaceholderText(dropdownText))) {
                    return true;
                }
                return false;
            }
            return JSON.stringify({ selected: isMyselfConfirmedInDom() });
        })();
        """.trimIndent()
    }
}
