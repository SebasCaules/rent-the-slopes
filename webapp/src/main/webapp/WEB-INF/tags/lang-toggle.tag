<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c"  uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<spring:message code="navbar.lang.toggle" var="toggleAriaLabel"/>

<%-- Supported languages. Add a new "code:Native name" entry (and a messages_xx.properties) to extend.
     Flags are mapped per code below — keep that switch in sync when adding a new language. --%>
<c:set var="supportedLangs" value="es:Español,en:English,fr:Français"/>

<div class="lang-toggle" id="langToggleRoot">
    <button type="button"
            class="lang-toggle__trigger"
            id="langToggleBtn"
            aria-haspopup="listbox"
            aria-expanded="false"
            aria-label="${toggleAriaLabel}">
        <span class="lang-toggle__track">
            <i class="bi bi-globe2 lang-toggle__globe" aria-hidden="true"></i>
            <span class="lang-toggle__label" data-lang-label>ES</span>
            <i class="bi bi-chevron-down lang-toggle__chevron" aria-hidden="true"></i>
        </span>
    </button>

    <ul class="lang-menu" role="listbox" aria-labelledby="langToggleBtn" hidden>
        <c:forTokens var="entry" items="${supportedLangs}" delims=",">
            <c:set var="code"       value="${fn:substringBefore(entry, ':')}"/>
            <c:set var="nativeName" value="${fn:substringAfter(entry, ':')}"/>
            <c:choose>
                <c:when test="${code eq 'es'}"><c:set var="flag" value="🇦🇷"/></c:when>
                <c:when test="${code eq 'en'}"><c:set var="flag" value="🇺🇸"/></c:when>
                <c:when test="${code eq 'fr'}"><c:set var="flag" value="🇫🇷"/></c:when>
                <c:otherwise><c:set var="flag" value="🏳️"/></c:otherwise>
            </c:choose>
            <li>
                <button type="button"
                        class="lang-menu__item"
                        role="option"
                        data-lang="${code}"
                        data-flag="${flag}">
                    <span class="lang-menu__flag" aria-hidden="true"><c:out value="${flag}"/></span>
                    <span class="lang-menu__code"><c:out value="${fn:toUpperCase(code)}" /></span>
                    <span class="lang-menu__native"><c:out value="${nativeName}"/></span>
                    <i class="bi bi-check2 lang-menu__check" aria-hidden="true"></i>
                </button>
            </li>
        </c:forTokens>
    </ul>
</div>

<script>
(function () {
    if (window.__langToggleInit) return;
    window.__langToggleInit = true;

    function getCookie(name) {
        var match = document.cookie.match(new RegExp('(?:^|; )' + name + '=([^;]*)'));
        return match ? decodeURIComponent(match[1]) : null;
    }

    var root  = document.getElementById('langToggleRoot');
    if (!root) return;
    var btn   = root.querySelector('#langToggleBtn');
    var menu  = root.querySelector('.lang-menu');
    var items = Array.prototype.slice.call(menu.querySelectorAll('.lang-menu__item'));
    var label = btn.querySelector('[data-lang-label]');

    var current = (getCookie('lang') || 'es').toLowerCase();
    var known   = items.map(function (i) { return i.getAttribute('data-lang'); });
    if (known.indexOf(current) === -1) current = known[0] || 'es';

    label.textContent = current.toUpperCase();
    items.forEach(function (item) {
        var selected = item.getAttribute('data-lang') === current;
        item.setAttribute('aria-selected', selected ? 'true' : 'false');
        item.classList.toggle('lang-menu__item--active', selected);
    });

    function open() {
        menu.hidden = false;
        root.classList.add('lang-toggle--open');
        btn.setAttribute('aria-expanded', 'true');
        var active = items.filter(function (i) {
            return i.getAttribute('data-lang') === current;
        })[0] || items[0];
        if (active) active.focus();
    }

    function close() {
        menu.hidden = true;
        root.classList.remove('lang-toggle--open');
        btn.setAttribute('aria-expanded', 'false');
    }

    btn.addEventListener('click', function (e) {
        e.stopPropagation();
        if (menu.hidden) open(); else close();
    });

    items.forEach(function (item, idx) {
        item.addEventListener('click', function () {
            var lang = item.getAttribute('data-lang');

            // Play the selection burst on the chosen flag, then navigate once
            // the bounce has had time to read.
            item.classList.add('lang-menu__item--picked');

            var url = new URL(window.location.href);
            url.searchParams.set('lang', lang);
            setTimeout(function () {
                window.location.replace(url.toString());
            }, 380);
        });
        item.addEventListener('keydown', function (e) {
            if (e.key === 'ArrowDown') {
                e.preventDefault();
                (items[idx + 1] || items[0]).focus();
            } else if (e.key === 'ArrowUp') {
                e.preventDefault();
                (items[idx - 1] || items[items.length - 1]).focus();
            } else if (e.key === 'Home') {
                e.preventDefault();
                items[0].focus();
            } else if (e.key === 'End') {
                e.preventDefault();
                items[items.length - 1].focus();
            }
        });
    });

    document.addEventListener('click', function (e) {
        if (!menu.hidden && !root.contains(e.target)) close();
    });

    document.addEventListener('keydown', function (e) {
        if (e.key === 'Escape' && !menu.hidden) {
            close();
            btn.focus();
        }
    });
}());
</script>
