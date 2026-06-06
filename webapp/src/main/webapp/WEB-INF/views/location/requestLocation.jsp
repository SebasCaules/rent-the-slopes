<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="form"   uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<spring:message code="location.request.title"       var="pageTitle"/>
<spring:message code="location.request.subtitle"    var="pageSubtitle"/>
<spring:message code="location.request.label.name"  var="labelName"/>
<spring:message code="location.request.label.region" var="labelRegion"/>
<spring:message code="location.request.city.placeholder"   var="cityPlaceholder"/>
<spring:message code="location.request.region.placeholder" var="regionPlaceholder"/>
<spring:message code="location.request.btn.submit"  var="btnSubmit"/>
<spring:message code="location.request.btn.cancel"  var="btnCancel"/>

<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <c:url var="publishCssUrl" value="/css/publish.css"/>
    <link rel="stylesheet" href="${publishCssUrl}"/>
    <title><c:out value="${pageTitle}"/> — Rent The Slopes</title>
</head>
<body class="page-bg publish-page">

<paw:navbar/>

<section class="section-secondary">
    <div class="container">

    <div class="text-center">
        <paw:h1 text="${pageTitle}" cssClass="publish-hero__title"/>
        <paw:p text="${pageSubtitle}" color="slate-600" cssClass="mb-4"/>
    </div>

    <main class="publish-layout">

        <c:if test="${not empty locationRequested}">
            <span class="d-none rts-flash" data-type="success">
                <spring:message code="location.request.flash.success"/>
            </span>
        </c:if>

        <c:url var="requestActionUrl" value="/locations/request"/>
        <form:form modelAttribute="requestLocationForm" action="${requestActionUrl}" method="post"
                   cssClass="publish-form" autocomplete="off" novalidate="novalidate">

            <paw:form-section title="${pageTitle}">
                <div class="publish-grid publish-grid--single">

                    <paw:text-input id="requestLocationCity" path="cityName"
                                    label="${labelName}" placeholder="${cityPlaceholder}"
                                    maxlength="100" autocomplete="off"/>

                    <paw:text-input id="requestLocationRegion" path="countryRegion"
                                    label="${labelRegion}" placeholder="${regionPlaceholder}"
                                    maxlength="100" autocomplete="off"/>

                </div>
            </paw:form-section>

            <div class="publish-actions">
                <c:url var="cancelUrl" value="/catalog"/>
                <paw:button text="${btnCancel}" variant="outline" size="lg"
                            iconClass="bi-arrow-left"
                            cssClass="publish-actions__button publish-actions__button--secondary"
                            href="${cancelUrl}"/>
                <paw:button text="${btnSubmit}" variant="primary" size="lg" type="submit"
                            cssClass="publish-actions__button publish-actions__button--primary"/>
            </div>

        </form:form>
    </main>
    </div>
</section>

<paw:footer/>
</body>
</html>
