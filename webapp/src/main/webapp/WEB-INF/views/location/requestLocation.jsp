<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="form"   uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<spring:message code="location.request.title"       var="pageTitle"/>
<spring:message code="location.request.subtitle"    var="pageSubtitle"/>
<spring:message code="location.request.label.name"  var="labelName"/>
<spring:message code="location.request.label.region" var="labelRegion"/>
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

                    <div class="publish-field">
                        <form:label path="cityName" cssClass="form-label publish-field__label" for="requestLocationCity">
                            <c:out value="${labelName}"/>
                        </form:label>
                        <div class="publish-field__char-wrap" data-char-wrap="">
                            <form:input path="cityName" id="requestLocationCity"
                                        cssClass="form-control publish-field__control"
                                        cssErrorClass="form-control publish-field__control publish-field__control--error"
                                        maxlength="100"
                                        autocomplete="off"
                                        data-char-input="true"/>
                            <span class="publish-field__char-count" data-char-count aria-live="polite">
                                <span data-char-current>0</span>/<span data-char-max>100</span>
                            </span>
                        </div>
                        <form:errors path="cityName" cssClass="publish-field__error" element="p"/>
                    </div>

                    <div class="publish-field">
                        <form:label path="countryRegion" cssClass="form-label publish-field__label" for="requestLocationRegion">
                            <c:out value="${labelRegion}"/>
                        </form:label>
                        <div class="publish-field__char-wrap" data-char-wrap="">
                            <form:input path="countryRegion" id="requestLocationRegion"
                                        cssClass="form-control publish-field__control"
                                        cssErrorClass="form-control publish-field__control publish-field__control--error"
                                        maxlength="100"
                                        autocomplete="off"
                                        data-char-input="true"/>
                            <span class="publish-field__char-count" data-char-count aria-live="polite">
                                <span data-char-current>0</span>/<span data-char-max>100</span>
                            </span>
                        </div>
                        <form:errors path="countryRegion" cssClass="publish-field__error" element="p"/>
                    </div>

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
