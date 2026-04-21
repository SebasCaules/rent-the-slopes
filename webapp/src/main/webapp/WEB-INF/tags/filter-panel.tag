<%@ tag language="java" pageEncoding="UTF-8" body-content="scriptless" trimDirectiveWhitespaces="true" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<spring:message code="filter.panel.title" var="defaultFilterTitle"/>

<%@ attribute name="title" required="false" type="java.lang.String" %>
<%@ attribute name="sticky" required="false" type="java.lang.Boolean" %>
<%@ attribute name="cssClass" required="false" type="java.lang.String" %>

<c:set var="panelTitle" value="${empty title ? defaultFilterTitle : title}" />
<c:set var="isSticky" value="${sticky eq true}" />

<c:set var="panelClass" value="card filter-panel surface-card" />
<c:if test="${isSticky}">
	<c:set var="panelClass" value="${panelClass} filter-panel--sticky" />
</c:if>
<c:if test="${not empty cssClass}">
	<c:set var="panelClass" value="${panelClass} ${cssClass}" />
</c:if>

<aside class="${panelClass}">
	<div class="card-body filter-panel__inner">
		<div class="filter-panel__header">
			<span class="filter-panel__icon" aria-hidden="true">
				<svg viewBox="0 0 24 24" width="18" height="18" fill="none" xmlns="http://www.w3.org/2000/svg" role="img" focusable="false">
					<path d="M4 7H20" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/>
					<circle cx="9" cy="7" r="1.7" fill="currentColor"/>
					<path d="M4 12H20" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/>
					<circle cx="15" cy="12" r="1.7" fill="currentColor"/>
					<path d="M4 17H20" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/>
					<circle cx="11.5" cy="17" r="1.7" fill="currentColor"/>
				</svg>
			</span>
			<h2 class="filter-panel__title">
				<c:out value="${panelTitle}" />
			</h2>
		</div>

		<div class="filter-panel__body">
			<jsp:doBody />
		</div>
	</div>
</aside>
