<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<c:url var="colorsCssUrl"      value="/css/colors.css" />
<c:url var="baseCssUrl"        value="/css/base.css" />
<c:url var="typographyCssUrl"  value="/css/typography.css" />
<c:url var="buttonsCssUrl"     value="/css/buttons.css" />
<c:url var="formsCssUrl"       value="/css/forms.css" />
<c:url var="calendarCssUrl"      value="/css/calendar.css" />
<c:url var="calendarSharedJsUrl" value="/assets/js/calendar-shared.js" />
<c:url var="filtersCssUrl"     value="/css/filters.css" />
<c:url var="navbarCssUrl"      value="/css/navbar.css" />
<c:url var="cardsCssUrl"       value="/css/cards.css" />
<c:url var="modalsCssUrl"      value="/css/modals.css" />
<c:url var="badgesCssUrl"      value="/css/badges.css" />
<c:url var="paginationCssUrl"  value="/css/pagination.css" />
<c:url var="footerCssUrl"      value="/css/footer.css" />
<c:url var="inlineReplCssUrl"  value="/css/inline-replacements.css" />
<c:url var="toastCssUrl"       value="/css/toast.css" />
<c:url var="timeWheelCssUrl"   value="/css/time-wheel.css" />
<c:url var="timeWheelJsUrl"    value="/assets/js/time-wheel.js" />
<c:url var="expandableTextCssUrl" value="/css/expandable-text.css" />
<c:url var="expandableTextJsUrl"  value="/assets/js/expandable-text.js" />
<c:url var="charCounterJsUrl"     value="/assets/js/char-counter.js" />
<c:url var="clipboardCopyJsUrl"   value="/assets/js/clipboard-copy.js" />
<c:url var="charCounterJsUrl"  value="/assets/js/char-counter.js" />
<c:url var="faviconUrl"        value="/assets/favicon.ico" />

<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<c:if test="${empty metaDescription}">
    <spring:message code="meta.description.default" var="metaDescription"/>
</c:if>
<meta name="description" content="<c:out value='${metaDescription}'/>">
<script>
    (function () {
        try {
            var stored = localStorage.getItem('rts-theme');
            var prefersDark = window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches;
            var theme = stored || (prefersDark ? 'dark' : 'light');
            document.documentElement.setAttribute('data-theme', theme);
            if (!stored) { localStorage.setItem('rts-theme', theme); }
        } catch (e) {}
    }());
</script>

<link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/css/bootstrap.min.css" rel="stylesheet" integrity="sha384-sRIl4kxILFvY47J16cr9ZwB07vP4J8+LH7qKQnuqkuIAvNWLzeN8tE5YBujZqJLB" crossorigin="anonymous">
<link href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.css" rel="stylesheet" integrity="sha384-tViUnnbYAV00FLIhhi3v/dWt3Jxw4gZQcNoSCxCIFNJVCx7/D55/wXsrNIRANwdD" crossorigin="anonymous">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js" integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI" crossorigin="anonymous"></script>
<link rel="stylesheet" href="${colorsCssUrl}" />
<link rel="stylesheet" href="${baseCssUrl}" />
<link rel="stylesheet" href="${typographyCssUrl}" />
<link rel="stylesheet" href="${buttonsCssUrl}" />
<link rel="stylesheet" href="${formsCssUrl}" />
<link rel="stylesheet" href="${calendarCssUrl}" />
<script src="${calendarSharedJsUrl}"></script>
<link rel="stylesheet" href="${filtersCssUrl}" />
<link rel="stylesheet" href="${navbarCssUrl}" />
<link rel="stylesheet" href="${cardsCssUrl}" />
<link rel="stylesheet" href="${modalsCssUrl}" />
<link rel="stylesheet" href="${badgesCssUrl}" />
<link rel="stylesheet" href="${paginationCssUrl}" />
<link rel="stylesheet" href="${footerCssUrl}" />
<link rel="stylesheet" href="${inlineReplCssUrl}" />
<link rel="stylesheet" href="${toastCssUrl}" />
<link rel="stylesheet" href="${timeWheelCssUrl}" />
<script src="${timeWheelJsUrl}" defer></script>
<link rel="stylesheet" href="${expandableTextCssUrl}" />
<script src="${expandableTextJsUrl}" defer></script>
<%-- Textarea char-counter chip (any [data-char-wrap]). Loaded globally + deferred so every
     page/modal with a counted textarea works without a per-page include. Idempotent. --%>
<script src="${charCounterJsUrl}" defer></script>
<%-- HTTP-safe copy-to-clipboard helper (window.pawCopyToClipboard). Loaded
     non-deferred so it is available to inline page scripts and feature JS. --%>
<script src="${clipboardCopyJsUrl}"></script>
<script src="${charCounterJsUrl}" defer></script>
<link rel="icon" href="${faviconUrl}">
<script defer>
    (function () {
        function applyTheme(theme) {
            document.documentElement.setAttribute('data-theme', theme);
            try { localStorage.setItem('rts-theme', theme); } catch (e) {}
            var btn = document.getElementById('themeToggleBtn');
            if (btn) btn.setAttribute('aria-checked', String(theme === 'dark'));
        }
        /* Sync aria-checked on load */
        document.addEventListener('DOMContentLoaded', function () {
            var theme = document.documentElement.getAttribute('data-theme') || 'light';
            var btn = document.getElementById('themeToggleBtn');
            if (btn) btn.setAttribute('aria-checked', String(theme === 'dark'));
        });
        document.addEventListener('click', function (e) {
            var btn = e.target.closest('#themeToggleBtn');
            if (!btn) return;
            e.preventDefault();
            var current = document.documentElement.getAttribute('data-theme') || 'light';
            applyTheme(current === 'dark' ? 'light' : 'dark');
        });
    }());
</script>
<script defer>
    /* ---- FLASH TOAST + AUTO-SPINNER ---- */
    (function () {
        /* Toast system */
        window.showFlashToast = function (msg, type) {
            if (!msg) return;
            /* The container normally lives in footer.tag, but some pages
               (e.g. the auth screens) render without a footer. Create it on
               demand so toasts work app-wide regardless of layout. */
            var container = document.getElementById('rts-toast-container');
            if (!container) {
                container = document.createElement('div');
                container.id = 'rts-toast-container';
                container.setAttribute('aria-live', 'polite');
                container.setAttribute('aria-atomic', 'false');
                document.body.appendChild(container);
            }
            var icons = {
                success: 'bi-check-circle-fill',
                info:    'bi-info-circle-fill',
                error:   'bi-x-circle-fill',
                warning: 'bi-exclamation-triangle-fill'
            };
            var t = type || 'success';
            var toast = document.createElement('div');
            toast.className = 'rts-toast rts-toast--' + t;
            var icon = document.createElement('i');
            icon.className = 'bi ' + (icons[t] || icons.success) + ' rts-toast__icon';
            icon.setAttribute('aria-hidden', 'true');
            var msgEl = document.createElement('span');
            msgEl.className = 'rts-toast__msg';
            msgEl.textContent = msg;
            var closeBtn = document.createElement('button');
            closeBtn.className = 'rts-toast__close';
            closeBtn.setAttribute('aria-label', '<spring:message code="confirm.close" javaScriptEscape="true"/>');
            closeBtn.innerHTML = '\u00d7';
            closeBtn.addEventListener('click', function () { dismiss(toast); });
            toast.appendChild(icon);
            toast.appendChild(msgEl);
            toast.appendChild(closeBtn);
            container.appendChild(toast);
            setTimeout(function () { dismiss(toast); }, 4500);
        };

        function dismiss(toast) {
            if (!toast.parentNode) return;
            toast.classList.add('rts-toast--out');
            setTimeout(function () {
                if (toast.parentNode) toast.parentNode.removeChild(toast);
            }, 280);
        }

        /* Auto-show toasts from server-rendered .rts-flash hidden spans */
        document.addEventListener('DOMContentLoaded', function () {
            document.querySelectorAll('.rts-flash').forEach(function (el) {
                var msg = el.textContent.trim();
                if (msg) window.showFlashToast(msg, el.getAttribute('data-type') || 'success');
            });
        });

        /* Auto-spinner on any form submit (skip icon-only and already-handled buttons) */
        document.addEventListener('submit', function (e) {
            if (e.defaultPrevented) return;
            var form = e.target;
            var btn = form.querySelector(
                'button[type="submit"]:not([data-no-spinner]):not(.profile-icon-btn)'
            );
            if (!btn || btn.disabled) return;
            var loadingText = btn.getAttribute('data-loading-text') || btn.textContent.trim();
            btn.disabled = true;
            btn.innerHTML = '';
            var sp = document.createElement('span');
            sp.className = 'spinner-border spinner-border-sm me-1';
            sp.setAttribute('role', 'status');
            sp.setAttribute('aria-hidden', 'true');
            btn.appendChild(sp);
            btn.appendChild(document.createTextNode('\u00a0' + loadingText));
        });
    }());
</script>
<script defer>
    (function () {
        function toggle(btn) {
            var wrap = btn.closest('[data-password-toggle]');
            if (!wrap) return;
            var input = wrap.querySelector('input');
            var icon = btn.querySelector('i');
            if (!input) return;
            var isPassword = input.type === 'password';
            input.type = isPassword ? 'text' : 'password';
            btn.setAttribute('aria-pressed', String(isPassword));
            var showLabel = btn.getAttribute('data-label-show');
            var hideLabel = btn.getAttribute('data-label-hide');
            if (showLabel && hideLabel) {
                btn.setAttribute('aria-label', isPassword ? hideLabel : showLabel);
            }
            if (icon) {
                icon.classList.toggle('bi-eye', !isPassword);
                icon.classList.toggle('bi-eye-slash', isPassword);
            }
        }
        document.addEventListener('click', function (e) {
            var btn = e.target.closest('.publish-field__password-toggle');
            if (!btn) return;
            e.preventDefault();
            toggle(btn);
        });
    }());
</script>
<script defer>
    /* ---- LIVE PASSWORD RULES CHECKLIST ---- */
    (function () {
        function setMet(item, met) {
            item.classList.toggle('publish-field__password-rule--met', met);
            var icon = item.querySelector('i');
            if (icon) {
                icon.classList.toggle('bi-circle', !met);
                icon.classList.toggle('bi-check-circle-fill', met);
            }
        }

        function evaluate(input, list) {
            var value = input.value || '';
            var rules = list.querySelectorAll('[data-rule]');
            rules.forEach(function (item) {
                var type = item.getAttribute('data-rule');
                var met = false;
                if (type === 'min') {
                    var min = parseInt(item.getAttribute('data-rule-min'), 10) || 0;
                    met = value.length >= min;
                } else if (type === 'max') {
                    var max = parseInt(item.getAttribute('data-rule-max'), 10) || Infinity;
                    met = value.length > 0 && value.length <= max;
                } else if (type === 'match') {
                    var matchId = list.getAttribute('data-rules-match-input');
                    var other = matchId ? document.getElementById(matchId) : null;
                    met = !!(other && value.length > 0 && value === other.value);
                }
                setMet(item, met);
            });
        }

        function init() {
            document.querySelectorAll('[data-password-rules]').forEach(function (list) {
                var wrapper = list.closest('.publish-field');
                if (!wrapper) return;
                var input = wrapper.querySelector('.publish-field__control--password');
                if (!input) return;
                var reveal = function () {
                    list.classList.add('publish-field__password-rules--visible');
                };
                var update = function () {
                    reveal();
                    evaluate(input, list);
                };
                input.addEventListener('focus', reveal);
                input.addEventListener('input', update);
                var matchId = list.getAttribute('data-rules-match-input');
                if (matchId) {
                    var other = document.getElementById(matchId);
                    if (other) other.addEventListener('input', update);
                }
                if (input.value) update();
            });
        }

        if (document.readyState === 'loading') {
            document.addEventListener('DOMContentLoaded', init);
        } else {
            init();
        }
    }());
</script>
