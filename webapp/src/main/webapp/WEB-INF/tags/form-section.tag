<%@ tag language="java" pageEncoding="UTF-8" body-content="scriptless" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<%@ attribute name="title" required="true" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="description" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="cssClass" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="bodyClass" required="false" type="java.lang.String" rtexprvalue="true" %>

<c:set var="sectionClass" value="publish-section surface-card" />
<c:if test="${not empty cssClass}">
    <c:set var="sectionClass" value="${sectionClass} ${cssClass}" />
</c:if>

<c:set var="contentClass" value="publish-section__body" />
<c:if test="${not empty bodyClass}">
    <c:set var="contentClass" value="${contentClass} ${bodyClass}" />
</c:if>

<section class="${sectionClass}">
    <header class="publish-section__header">
        <h2 class="text text-h3 publish-section__title">
            <c:out value="${title}" />
        </h2>
        <c:if test="${not empty description}">
            <p class="text text-body text-color-slate-600 publish-section__description">
                <c:out value="${description}" />
            </p>
        </c:if>
    </header>

    <div class="${contentClass}">
        <jsp:doBody />
    </div>
</section>
