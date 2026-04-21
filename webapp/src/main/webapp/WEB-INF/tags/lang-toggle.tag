<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<spring:message code="navbar.lang.toggle"   var="toggleAriaLabel"/>
<spring:message code="navbar.lang.tip.toEn" var="tipToEn"/>
<spring:message code="navbar.lang.tip.toEs" var="tipToEs"/>

<button type="button"
        class="lang-toggle"
        id="langToggleBtn"
        aria-label="${toggleAriaLabel}"
        data-tip-to-en="${tipToEn}"
        data-tip-to-es="${tipToEs}">
    <span class="lang-toggle__track">
        <i class="bi bi-globe2 lang-toggle__globe" aria-hidden="true"></i>
        <span class="lang-toggle__label">ES</span>
    </span>
</button>

<script>
(function () {
    if (window.__langToggleInit) return;
    window.__langToggleInit = true;

    function getCookie(name) {
        var match = document.cookie.match(new RegExp('(?:^|; )' + name + '=([^;]*)'));
        return match ? decodeURIComponent(match[1]) : null;
    }

    function navigate(lang) {
        var url = new URL(window.location.href);
        url.searchParams.set('lang', lang);
        window.location.replace(url.toString());
    }

    var btn = document.getElementById('langToggleBtn');
    if (!btn) return;

    var label = btn.querySelector('.lang-toggle__label');

    function init() {
        var current = getCookie('lang') || 'es';
        label.textContent = current.toUpperCase();
        var tipAttr = current === 'es' ? 'data-tip-to-en' : 'data-tip-to-es';
        btn.setAttribute('data-tip', btn.getAttribute(tipAttr));
    }

    init();

    btn.addEventListener('click', function () {
        var curr = getCookie('lang') || 'es';
        var next = curr === 'es' ? 'en' : 'es';
        btn.classList.add('lang-toggle--animate');
        var navigated = false;
        function doNavigate() {
            if (navigated) return;
            navigated = true;
            navigate(next);
        }
        btn.addEventListener('animationend', function handler() {
            btn.removeEventListener('animationend', handler);
            doNavigate();
        });
        setTimeout(doNavigate, 400);
    });
}());
</script>
