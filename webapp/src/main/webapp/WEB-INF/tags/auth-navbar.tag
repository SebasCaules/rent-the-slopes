<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>

<c:url var="homeUrl" value="/" />
<c:url var="logoUrl" value="/assets/images/logo.png" />

<spring:message code="navbar.logoAlt" var="authNavLogoAlt"/>

<nav class="navbar navbar-expand-lg fixed-top">
    <div class="container-fluid navbar-container">
        <a class="navbar-brand" href="${homeUrl}">
            <img src="${logoUrl}"
                 class="navbar-logo"
                 alt="${authNavLogoAlt}">
            <div class="navbar-text">
                <span class="navbar-title">RENT THE SLOPES</span>
                <spring:message code="navbar.tagline" var="authNavTagline"/>
                <span class="navbar-subtitle"><c:out value="${authNavTagline}"/></span>
            </div>
        </a>

        <div class="d-flex align-items-center gap-3">
            <t:lang-toggle />
            <a class="auth-navbar__back" href="${homeUrl}">
                <i class="bi bi-arrow-left"></i>
                <span><spring:message code="navbar.back"/></span>
            </a>
        </div>
    </div>
</nav>