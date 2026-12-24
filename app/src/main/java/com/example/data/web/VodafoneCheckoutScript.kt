package com.example.data.web

import org.json.JSONObject

/**
 * Builds JavaScript for advancing from the shopping cart ("المتابعة إلى الدفع")
 * and centering "اتمام عملية الشراء" vertically without clicking it.
 */
internal object VodafoneCheckoutScript {

    /**
     * Continues the reservation journey after "الذهاب للدفع" is clicked:
     * - [VodafoneReserveScript.CHECKOUT_PHASE_CART_PROCEED]: waits for the sticky "المتابعة إلى الدفع" button on the
     *   shopping cart page and clicks it automatically.
     * - [VodafoneReserveScript.CHECKOUT_PHASE_CENTER_COMPLETE_PURCHASE]: waits for the final checkout page to render
     *   "اتمام عملية الشراء" / "إتمام عملية الشراء", scrolls down smoothly, and centers that button
     *   vertically in the viewport WITHOUT clicking it so the user places the final tap.
     */
    fun buildCheckoutStepJs(phase: String): String {
        val escapedPhase = JSONObject.quote(phase)
        return """
        (function() {
            var phase = $escapedPhase;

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
}
