<%@ tag language="java" pageEncoding="UTF-8" body-content="scriptless" trimDirectiveWhitespaces="true" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<%@ attribute name="title" required="true" type="java.lang.String" %>
<%@ attribute name="sectionId" required="true" type="java.lang.String" %>
<%@ attribute name="expanded" required="false" type="java.lang.Boolean" %>
<%@ attribute name="cssClass" required="false" type="java.lang.String" %>

<c:set var="isExpanded" value="${expanded eq true}" />
<c:set var="collapseId" value="filter-section-${sectionId}" />

<c:set var="containerClass" value="filter-section" />
<c:if test="${not empty cssClass}">
	<c:set var="containerClass" value="${containerClass} ${cssClass}" />
</c:if>

<c:set var="collapseClass" value="collapse" />
<c:if test="${isExpanded}">
	<c:set var="collapseClass" value="collapse show" />
</c:if>

<div class="${containerClass}">
	<button
		type="button"
		class="filter-section__toggle"
		data-bs-toggle="collapse"
		data-bs-target="#${collapseId}"
		aria-expanded="${isExpanded}"
		aria-controls="${collapseId}">
		<span class="filter-section__title">
			<c:out value="${title}" />
		</span>
		<span class="filter-section__chevron" aria-hidden="true"><i class="bi bi-chevron-down"></i></span>
	</button>

	<div id="${collapseId}" class="${collapseClass}">
		<div class="filter-section__content">
			<jsp:doBody />
		</div>
	</div>
</div>
