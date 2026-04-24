<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<c:url var="colorsCssUrl"             value="/css/colors.css" />
<c:url var="layoutCssUrl"             value="/css/layout.css" />
<c:url var="typographyCssUrl"         value="/css/typography.css" />
<c:url var="buttonsCssUrl"            value="/css/buttons.css" />
<c:url var="formsCssUrl"              value="/css/forms.css" />
<c:url var="calendarCssUrl"           value="/css/calendar.css" />
<c:url var="filterCssUrl"             value="/css/filter.css" />
<c:url var="navbarCssUrl"             value="/css/navbar.css" />
<c:url var="heroCssUrl"               value="/css/hero.css" />
<c:url var="productCardCssUrl"        value="/css/product-card.css" />
<c:url var="badgesCssUrl"             value="/css/badges.css" />
<c:url var="productDetailCssUrl"      value="/css/product-detail.css" />
<c:url var="locationCardCssUrl"       value="/css/location-card.css" />
<c:url var="imageViewerCssUrl"        value="/css/image-viewer.css" />
<c:url var="modalCssUrl"              value="/css/modal.css" />
<c:url var="publishCssUrl"            value="/css/publish.css" />
<c:url var="footerCssUrl"             value="/css/footer.css" />
<c:url var="themeToggleCssUrl"        value="/css/theme-toggle.css" />
<c:url var="rentCssUrl"               value="/css/rent.css" />
<c:url var="toastCssUrl"              value="/css/toast.css" />
<c:url var="bootstrapOverridesCssUrl" value="/css/bootstrap-overrides.css" />
<c:url var="faviconUrl"               value="/assets/favicon.ico" />

<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<script>
    (function () {
        try {
            var stored = localStorage.getItem('rts-theme');
            var prefersDark = window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches;
            var theme = stored || (prefersDark ? 'dark' : 'light');
            document.documentElement.setAttribute('data-theme', theme);
        } catch (e) {}
    }());
</script>

<link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/css/bootstrap.min.css" rel="stylesheet" integrity="sha384-QWTKZyjpPEjISv5WaRU9OFeRpok6YctnYmDr5pNlyT2bRjXh0JMhjY6hW+ALEwIH" crossorigin="anonymous">
<link href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.css" rel="stylesheet">
<link rel="stylesheet" href="${colorsCssUrl}" />
<link rel="stylesheet" href="${layoutCssUrl}" />
<link rel="stylesheet" href="${typographyCssUrl}" />
<link rel="stylesheet" href="${buttonsCssUrl}" />
<link rel="stylesheet" href="${formsCssUrl}" />
<link rel="stylesheet" href="${calendarCssUrl}" />
<link rel="stylesheet" href="${filterCssUrl}" />
<link rel="stylesheet" href="${navbarCssUrl}" />
<link rel="stylesheet" href="${heroCssUrl}" />
<link rel="stylesheet" href="${productCardCssUrl}" />
<link rel="stylesheet" href="${badgesCssUrl}" />
<link rel="stylesheet" href="${productDetailCssUrl}" />
<link rel="stylesheet" href="${locationCardCssUrl}" />
<link rel="stylesheet" href="${imageViewerCssUrl}" />
<link rel="stylesheet" href="${modalCssUrl}" />
<link rel="stylesheet" href="${publishCssUrl}" />
<link rel="stylesheet" href="${footerCssUrl}" />
<link rel="stylesheet" href="${themeToggleCssUrl}" />
<link rel="stylesheet" href="${rentCssUrl}" />
<link rel="stylesheet" href="${toastCssUrl}" />
<link rel="stylesheet" href="${bootstrapOverridesCssUrl}" />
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
            var container = document.getElementById('rts-toast-container');
            if (!container || !msg) return;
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
            closeBtn.setAttribute('aria-label', 'Cerrar');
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
