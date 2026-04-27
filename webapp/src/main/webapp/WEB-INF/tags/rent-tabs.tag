<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ attribute name="mainTabs"      required="true"  type="java.util.List" %>
<%@ attribute name="filterOptions" required="true"  type="java.util.List" %>
<%@ attribute name="activeTab"     required="true"  type="java.lang.String" %>
<%@ attribute name="baseHref"      required="true"  type="java.lang.String" %>

<paw:tabs items="${mainTabs}" size="md" ariaLabel="Rent dashboard tabs" />

<spring:message code="dashboard.filter.label" var="filterLabel" />

<div class="paw-tabs__filter">
    <form method="get" action="${baseHref}" class="paw-tabs__filter-form">
        <input type="hidden" name="tab" value="${activeTab}" />
        <label for="paw-tabs-filter-select" class="paw-tabs__filter-label">
            <c:out value="${filterLabel}" />
        </label>
        <select id="paw-tabs-filter-select"
                name="filter"
                class="form-select form-select-sm paw-tabs__filter-select"
                onchange="this.form.submit()">
            <c:forEach var="opt" items="${filterOptions}">
                <option value="<c:out value='${opt.value}'/>" <c:if test="${opt.selected}">selected</c:if>>
                    <spring:message code="${opt.labelCode}" />
                </option>
            </c:forEach>
        </select>
        <noscript><button type="submit" class="btn btn-sm btn-secondary"><spring:message code="dashboard.filter.apply" /></button></noscript>
    </form>
</div>
