<%@ tag language="java" pageEncoding="UTF-8" body-content="scriptless" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ attribute name="action" required="false" type="java.lang.String" %>
<%@ attribute name="searchValue" required="false" type="java.lang.String" %>

<c:url var="defaultCatalogUrl" value="/catalog" />
<c:set var="resolvedAction" value="${empty action ? defaultCatalogUrl : action}" />
<spring:message code="search.placeholder" var="searchPlaceholder" />
<spring:message code="search.btn" var="searchBtnText" />

<form class="d-flex align-items-center gap-3 search-bar" role="search" method="get" action="${resolvedAction}">
    <jsp:doBody />

    <span class="search-bar__icon" aria-hidden="true">
        <i class="bi bi-search"></i>
    </span>

    <input
            class="search-bar__input border-0 bg-transparent search-bar__input"
            type="search"
            name="search"
            value="${fn:escapeXml(searchValue)}"
            placeholder="${searchPlaceholder}"
            aria-label="${searchPlaceholder}"
    />

        <paw:button text="${searchBtnText}" variant="primary" size="md" type="submit" />
</form>