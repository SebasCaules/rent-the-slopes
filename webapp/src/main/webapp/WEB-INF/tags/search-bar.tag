<%@ tag language="java" pageEncoding="UTF-8" body-content="scriptless" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<%@ attribute name="action" required="false" type="java.lang.String" %>
<%@ attribute name="searchValue" required="false" type="java.lang.String" %>

<c:set var="resolvedAction" value="${empty action ? '/catalog' : action}" />

<form class="d-flex align-items-center gap-3 search-bar" role="search" method="get" action="${resolvedAction}">
    <jsp:doBody />

    <span class="search-bar__icon" aria-hidden="true">
        <i class="bi bi-search"></i>
    </span>

    <input
            class="search-bar__input border-0 bg-transparent search-bar__input"
            type="search"
            name="search"
            value="${searchValue}"
            placeholder="Buscar equipo de ski, snowboard..."
            aria-label="Buscar"
    />

    <paw:button text="Buscar" variant="primary" size="md" type="submit" />
</form>