<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<spring:message code="navbar.theme.toggle"   var="toggleLabel"/>
<spring:message code="navbar.theme.tip.light" var="tipLight"/>
<spring:message code="navbar.theme.tip.dark"  var="tipDark"/>

<button type="button"
        class="theme-toggle"
        id="themeToggleBtn"
        role="switch"
        aria-checked="false"
        aria-label="${toggleLabel}"
        data-tip-light="${tipLight}"
        data-tip-dark="${tipDark}">
    <span class="theme-toggle__track">
        <%-- Snow particles — visible in light mode, right side of track --%>
        <span class="theme-toggle__snow">
            <span class="theme-toggle__flake"></span>
            <span class="theme-toggle__flake"></span>
            <span class="theme-toggle__flake"></span>
        </span>
        <%-- Stars — visible in dark mode, left side of track --%>
        <span class="theme-toggle__stars">
            <span class="theme-toggle__star"></span>
            <span class="theme-toggle__star"></span>
            <span class="theme-toggle__star"></span>
        </span>
        <span class="theme-toggle__thumb">
            <i class="bi bi-sun-fill theme-toggle__icon theme-toggle__icon--light"></i>
            <i class="bi bi-moon-stars-fill theme-toggle__icon theme-toggle__icon--dark"></i>
        </span>
    </span>
</button>
