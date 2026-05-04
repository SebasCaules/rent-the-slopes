<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="form"   uri="http://www.springframework.org/tags/form" %>

<!DOCTYPE html>
<html lang="es">
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <spring:message code="rent.review.title" var="pageTitle"/>
    <c:url var="reviewsCssUrl" value="/css/reviews.css"/>
    <link rel="stylesheet" href="${reviewsCssUrl}"/>
    <title><c:out value="${pageTitle}"/> — Rent The Slopes</title>
</head>
<body class="page-bg">

<paw:navbar/>

<section class="section-secondary">
    <div class="container">

        <div class="mb-4">
            <spring:message code="rent.review.title"    var="reviewTitle"/>
            <spring:message code="rent.review.subtitle" var="reviewSubtitle"/>
            <paw:h1 text="${reviewTitle}" cssClass="mb-2"/>
            <paw:p text="${reviewSubtitle}" color="slate-600"/>
        </div>

        <spring:message code="reviews.form.rating.label"        var="ratingLabel"/>
        <spring:message code="reviews.form.comment.placeholder" var="commentPlaceholder"/>
        <spring:message code="reviews.form.submit"              var="submitLabel"/>

        <c:url var="reviewSubmitUrl" value="/rents/${rentId}/review"/>
        <form:form modelAttribute="reviewForm" action="${reviewSubmitUrl}" method="post" cssClass="review-form">

            <div class="mb-3">
                <span class="review-form__rating-label me-2"><c:out value="${ratingLabel}"/></span>
                <div class="review-input-stars" role="group">
                    <c:forEach var="i" begin="1" end="5">
                        <c:set var="ratingValue" value="${6 - i}"/>
                        <form:radiobutton path="rating" id="star${ratingValue}" value="${ratingValue}"
                                          cssClass="review-input-stars__radio"/>
                        <label for="star${ratingValue}" class="review-input-stars__label" aria-label="${ratingValue}">
                            <i class="bi bi-star-fill"></i>
                        </label>
                    </c:forEach>
                </div>
                <form:errors path="rating" cssClass="publish-field__error" element="p"/>
            </div>

            <div class="mb-3">
                <form:textarea path="comment" rows="3" maxlength="500" cssClass="form-control"
                               placeholder="${commentPlaceholder}"/>
                <form:errors path="comment" cssClass="publish-field__error" element="p"/>
            </div>

            <button type="submit" class="btn btn-custom btn-primary-custom btn-sm-custom">
                <c:out value="${submitLabel}"/>
            </button>

        </form:form>

    </div>
</section>

<paw:footer/>
<c:url var="reviewFormJsUrl" value="/assets/js/review-form.js"/>
<script src="${reviewFormJsUrl}"></script>
</body>
</html>
