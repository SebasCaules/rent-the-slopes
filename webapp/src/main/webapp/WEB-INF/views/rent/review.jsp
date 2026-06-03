<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="form"   uri="http://www.springframework.org/tags/form" %>

<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <spring:message code="rent.review.title" var="pageTitle"/>
    <c:url var="reviewsCssUrl" value="/css/reviews.css"/>
    <link rel="stylesheet" href="${reviewsCssUrl}"/>
    <%-- publish.css owns .publish-upload* / .publish-field* used by <paw:image-upload> --%>
    <c:url var="publishCssUrl" value="/css/publish.css"/>
    <link rel="stylesheet" href="${publishCssUrl}"/>
    <title><c:out value="${pageTitle}"/> — Rent The Slopes</title>
</head>
<body class="page-bg">

<paw:navbar/>

<spring:message code="rent.review.title"                var="reviewTitle"/>
<spring:message code="rent.review.subtitle"             var="reviewSubtitle"/>
<spring:message code="reviews.form.eyebrow"             var="eyebrowLabel"/>
<spring:message code="reviews.form.recipient"           var="recipientLabel"/>
<spring:message code="reviews.form.rating.label"        var="ratingLabel"/>
<spring:message code="reviews.form.rating.prompt"       var="ratingPrompt"/>
<spring:message code="reviews.form.comment.label"       var="commentLabel"/>
<spring:message code="reviews.form.comment.placeholder" var="commentPlaceholder"/>
<spring:message code="reviews.form.submit"              var="submitLabel"/>
<spring:message code="reviews.form.charCount.suffix"    var="charCountSuffix"/>
<spring:message code="reviews.form.rating.1"            var="rating1Label"/>
<spring:message code="reviews.form.rating.2"            var="rating2Label"/>
<spring:message code="reviews.form.rating.3"            var="rating3Label"/>
<spring:message code="reviews.form.rating.4"            var="rating4Label"/>
<spring:message code="reviews.form.rating.5"            var="rating5Label"/>
<spring:message code="reviews.form.photos.label"        var="photosLabel"/>
<spring:message code="reviews.form.photos.hint"         var="photosHint" arguments="${maxPhotos}"/>
<spring:message code="form.section.images.drag"         var="imgDragText"/>
<spring:message code="form.section.images.browse"       var="imgBrowseText"/>
<spring:message code="form.section.images.formats"      var="imgFormatsText"/>

<c:set var="providerDisplayName" value="${not empty view.providerFullName ? view.providerFullName : recipientLabel}"/>
<c:set var="productTitle" value="${not empty view.product ? view.product.title : null}"/>

<section class="section-secondary review-page" id="reviewPage">

    <%-- atmospheric background: drifting stars + cyan aurora (positions in reviews.css) --%>
    <div class="review-page__bg" aria-hidden="true">
        <div class="review-page__aurora"></div>
        <ul class="review-page__stars">
            <li></li><li></li><li></li><li></li>
            <li></li><li></li><li></li><li></li>
            <li></li><li></li><li></li><li></li>
        </ul>
    </div>

    <div class="container review-page__container">

        <header class="review-page__hero">
            <span class="review-page__eyebrow">
                <span class="review-page__eyebrow-mark" aria-hidden="true"></span>
                <c:out value="${eyebrowLabel}"/>
            </span>
            <paw:h1 text="${reviewTitle}" cssClass="review-page__title mb-1"/>
            <paw:p text="${reviewSubtitle}" color="slate-600" cssClass="review-page__subtitle"/>
        </header>

        <c:url var="reviewSubmitUrl" value="/rents/${rentId}/review"/>
        <form:form modelAttribute="reviewForm"
                   action="${reviewSubmitUrl}"
                   method="post"
                   enctype="multipart/form-data"
                   cssClass="review-card-form"
                   novalidate="novalidate">

            <%-- Recipient strip — feels like an addressed letter --%>
            <div class="review-card-form__recipient" aria-hidden="true">
                <span class="review-card-form__recipient-icon"><i class="bi bi-send-fill"></i></span>
                <span class="review-card-form__recipient-text">
                    <span class="review-card-form__recipient-label"><c:out value="${recipientLabel}"/></span>
                    <span class="review-card-form__recipient-name"><c:out value="${providerDisplayName}"/></span>
                </span>
                <c:if test="${not empty productTitle}">
                    <span class="review-card-form__recipient-product">
                        <i class="bi bi-snow2" aria-hidden="true"></i>
                        <c:out value="${productTitle}"/>
                    </span>
                </c:if>
            </div>

            <%-- Rating constellation --%>
            <div class="review-card-form__section">
                <label class="review-card-form__label" for="star5">
                    <c:out value="${ratingLabel}"/>
                </label>
                <p class="review-card-form__hint" id="ratingPrompt"><c:out value="${ratingPrompt}"/></p>

                <div class="review-constellation" data-rating-feedback>
                    <div class="review-constellation__sky">
                        <div class="review-constellation__stars review-input-stars" role="group" aria-labelledby="ratingPrompt">
                            <c:forEach var="i" begin="1" end="5">
                                <c:set var="ratingValue" value="${6 - i}"/>
                                <form:radiobutton path="rating" id="star${ratingValue}" value="${ratingValue}"
                                                  cssClass="review-input-stars__radio"/>
                                <label for="star${ratingValue}"
                                       class="review-input-stars__label review-constellation__star"
                                       data-rating="${ratingValue}"
                                       aria-label="${ratingValue}">
                                    <i class="bi bi-star-fill"></i>
                                </label>
                            </c:forEach>
                        </div>
                    </div>
                    <span class="review-constellation__readout" data-rating-readout>
                        <span data-default><c:out value="${ratingPrompt}"/></span>
                        <span data-readout-1 hidden><c:out value="${rating1Label}"/></span>
                        <span data-readout-2 hidden><c:out value="${rating2Label}"/></span>
                        <span data-readout-3 hidden><c:out value="${rating3Label}"/></span>
                        <span data-readout-4 hidden><c:out value="${rating4Label}"/></span>
                        <span data-readout-5 hidden><c:out value="${rating5Label}"/></span>
                    </span>
                </div>
                <form:errors path="rating" cssClass="publish-field__error" element="p"/>
            </div>

            <%-- Comment with char counter --%>
            <div class="review-card-form__section">
                <label class="review-card-form__label" for="reviewComment">
                    <c:out value="${commentLabel}"/>
                </label>
                <div class="review-card-form__editor" data-char-wrap="">
                    <form:textarea path="comment"
                                   id="reviewComment"
                                   rows="5"
                                   maxlength="${commentMaxLength}"
                                   cssClass="review-card-form__textarea"
                                   placeholder="${commentPlaceholder}"
                                   data-char-input="true"/>
                    <span class="review-card-form__char-count" data-char-count aria-live="polite">
                        <span data-char-current>0</span>/<span data-char-max>${commentMaxLength}</span>
                        <span class="review-card-form__char-suffix"><c:out value="${charCountSuffix}"/></span>
                    </span>
                </div>
                <form:errors path="comment" cssClass="publish-field__error" element="p"/>
            </div>

            <%-- Optional photos --%>
            <div class="review-card-form__section">
                <label class="review-card-form__label"><c:out value="${photosLabel}"/></label>
                <p class="review-card-form__hint"><c:out value="${photosHint}"/></p>
                <paw:image-upload
                        id="review-images"
                        path="reviewImages"
                        title="${imgDragText}"
                        ctaText="${imgBrowseText}"
                        description="${imgFormatsText}"
                        multiple="true"/>
                <div id="review-image-preview-grid" class="image-preview-grid is-hidden"></div>
            </div>

            <%-- Submit row --%>
            <div class="review-card-form__actions">
                <c:url var="backUrl" value="/rents/${rentId}"/>
                <spring:message code="reviews.form.back" var="reviewBackLabel"/>
                <paw:back-link href="${backUrl}" text="${reviewBackLabel}"/>
                <button type="submit"
                        class="review-card-form__submit"
                        data-submit=""
                        data-no-spinner="">
                    <span class="review-card-form__submit-label"><c:out value="${submitLabel}"/></span>
                    <span class="review-card-form__submit-icon" aria-hidden="true">
                        <i class="bi bi-send-fill"></i>
                    </span>
                </button>
            </div>

        </form:form>

    </div>
</section>

<paw:footer/>

<div id="review-upload-config"
     data-config="<c:out value='${reviewUploadConfigJson}'/>"
     hidden></div>

<c:url var="charCounterJsUrl"   value="/assets/js/char-counter.js"/>
<script src="${charCounterJsUrl}"></script>
<c:url var="uploadHandlerJsUrl" value="/assets/js/upload-handler.js"/>
<script src="${uploadHandlerJsUrl}"></script>
<c:url var="reviewFormJsUrl"    value="/assets/js/review-form.js"/>
<script src="${reviewFormJsUrl}"></script>
</body>
</html>
