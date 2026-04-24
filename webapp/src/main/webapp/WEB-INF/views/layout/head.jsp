<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<c:url var="colorsCssUrl" value="/css/colors.css" />
<c:url var="componentsCssUrl" value="/css/components.css" />
<c:url var="faviconUrl" value="/assets/favicon.ico" />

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

<link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/css/bootstrap.min.css" rel="stylesheet" ...>
<link href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.css" rel="stylesheet">
<link rel="stylesheet" href="${colorsCssUrl}" />
<link rel="stylesheet" href="${componentsCssUrl}" />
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
