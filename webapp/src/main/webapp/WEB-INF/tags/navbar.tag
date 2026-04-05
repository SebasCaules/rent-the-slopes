<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<c:set var="ctx" value="${pageContext.request.contextPath}" />
<c:set var="uri" value="${not empty requestScope['javax.servlet.forward.request_uri']
    ? requestScope['javax.servlet.forward.request_uri']
    : pageContext.request.requestURI}" />

<c:set var="homeClass" value="nav-link" />
<c:if test="${uri eq '/' or uri eq ctx or uri eq ctx.concat('/')}">
    <c:set var="homeClass" value="nav-link active" />
</c:if>

<c:set var="catalogClass" value="nav-link" />
<c:if test="${uri eq '/catalog' or uri eq ctx.concat('/catalog') or uri.contains('/catalog/')}">
    <c:set var="catalogClass" value="nav-link active" />
</c:if>

<c:set var="publishClass" value="nav-link" />
<c:if test="${uri eq '/publish' or uri eq ctx.concat('/publish') or uri.contains('/publish/')}">
    <c:set var="publishClass" value="nav-link active" />
</c:if>

<c:url var="homeUrl" value="/" />
<c:url var="catalogUrl" value="/catalog" />
<c:url var="logoUrl" value="/assets/images/logo.png" />
<c:url var="publishUrl" value="/publish"/>

<nav class="navbar navbar-expand-lg bg-white sticky-top">
    <div class="container-fluid navbar-container">
        <a class="navbar-brand" href="${homeUrl}">
            <img src="${logoUrl}"
                 class="navbar-logo"
                 alt="Logo">
            <div class="navbar-text">
                <span class="navbar-title">RENT THE SLOPES</span>
                <span class="navbar-subtitle">PREMIUM SKI GEAR</span>
            </div>
        </a>

        <button class="navbar-toggler" type="button"
                data-bs-toggle="collapse"
                data-bs-target="#navbarSupportedContent"
                aria-controls="navbarSupportedContent"
                aria-expanded="false"
                aria-label="Toggle navigation">
            <span class="navbar-toggler-icon"></span>
        </button>

        <div class="collapse navbar-collapse" id="navbarSupportedContent">
            <ul class="navbar-nav ms-auto mb-2 mb-lg-0">
                <li class="nav-item">
                    <a class="${homeClass}" href="${homeUrl}">Inicio</a>
                </li>
<%--                <li class="nav-item">--%>
<%--                    <a class="${catalogClass}" href="${catalogUrl}">Catálogo</a>--%>
<%--                </li>--%>
                <li class="nav-item">
                    <a class="${publishClass}" href="${publishUrl}">Publicar</a>
                </li>
            </ul>
        </div>
    </div>
</nav>
