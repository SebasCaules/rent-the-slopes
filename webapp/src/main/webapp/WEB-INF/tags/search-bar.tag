<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<spring:message code="search.placeholder" var="searchPlaceholder"/>
<spring:message code="search.btn"         var="searchBtnText"/>

<form class="d-flex align-items-center gap-3 search-bar" role="search">
    <span class="search-bar__icon" aria-hidden="true">
        <i class="bi bi-search"></i>
    </span>

    <input
            class="search-bar__input border-0 bg-transparent search-bar__input"
            type="search"
            placeholder="${searchPlaceholder}"
            aria-label="${searchPlaceholder}"
    />

    <paw:button text="${searchBtnText}" variant="primary" size="md" type="submit" />


</form>
