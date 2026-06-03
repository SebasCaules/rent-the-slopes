<%@ tag pageEncoding="UTF-8" %>
<%@ attribute name="review"   required="true"  type="java.lang.Object" %>
<%@ attribute name="cssClass" required="false" type="java.lang.String" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt"    uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%-- Format LocalDateTime fields to dd/MM/yyyy --%>
<fmt:parseDate value="${fn:substring(review.createdAt, 0, 10)}" pattern="yyyy-MM-dd" var="rcCreatedAtDate"/>
<fmt:formatDate value="${rcCreatedAtDate}" pattern="dd/MM/yyyy" var="rcCreatedAtText"/>
<c:if test="${not empty review.reply and not empty review.replyCreatedAt}">
    <fmt:parseDate value="${fn:substring(review.replyCreatedAt, 0, 10)}" pattern="yyyy-MM-dd" var="rcReplyCreatedAtDate"/>
    <fmt:formatDate value="${rcReplyCreatedAtDate}" pattern="dd/MM/yyyy" var="rcReplyCreatedAtText"/>
</c:if>

<spring:message code="reviews.photo.alt"
                arguments="${review.reviewer.name}" var="rcPhotoAlt"/>
<spring:message code="manage.review.footer.rating.aria"
                arguments="${review.rating}" var="rcRatingAria"/>
<spring:message code="manage.review.reply.label"  var="rcReplyLabel"/>
<spring:message code="manage.review.reply.posted"
                arguments="${rcReplyCreatedAtText}" var="rcReplyPostedText"/>

<c:set var="rcCardClass" value="review-card"/>
<c:if test="${not empty cssClass}">
    <c:set var="rcCardClass" value="${rcCardClass} ${cssClass}"/>
</c:if>

<div class="${rcCardClass}">

    <div class="review-card__header">
        <div class="review-card__meta">
            <span class="review-card__author">
                <c:out value="${review.reviewer.name}"/>&nbsp;<c:out value="${review.reviewer.surname}"/>
            </span>
            <span class="review-card__date"><c:out value="${rcCreatedAtText}"/></span>
        </div>
        <div class="review-card__rating" role="img" aria-label="${fn:escapeXml(rcRatingAria)}">
            <span class="review-card__rating-score" aria-hidden="true">
                <c:out value="${review.rating}"/><span class="review-card__rating-max">/5</span>
            </span>
            <div class="review-card__stars" aria-hidden="true">
                <c:forEach var="rcStar" begin="1" end="5">
                    <i class="bi ${rcStar le review.rating ? 'bi-star-fill' : 'bi-star'} review-star ${rcStar le review.rating ? 'review-star--filled' : 'review-star--empty'}"></i>
                </c:forEach>
            </div>
        </div>
    </div>

    <c:if test="${not empty review.comment}">
        <p class="review-card__comment"><c:out value="${review.comment}"/></p>
    </c:if>

    <c:if test="${not empty review.imageIds}">
        <div class="review-card__photos" data-review-photos>
            <c:forEach var="rcImgId" items="${review.imageIds}" varStatus="rcLoop">
                <c:url var="rcPhotoUrl" value="/images/${rcImgId}"/>
                <button type="button"
                        class="review-card__photo-btn"
                        data-photo-src="${rcPhotoUrl}"
                        data-photo-index="${rcLoop.index}"
                        aria-label="${fn:escapeXml(rcPhotoAlt)}">
                    <img src="${rcPhotoUrl}"
                         class="review-card__photo"
                         loading="lazy"
                         alt="${fn:escapeXml(rcPhotoAlt)}"/>
                </button>
            </c:forEach>
        </div>
    </c:if>

    <c:if test="${not empty review.reply}">
        <div class="review-card__reply">
            <span class="review-card__reply-label">
                <i class="bi bi-reply-fill" aria-hidden="true"></i>
                <c:out value="${rcReplyLabel}"/>
            </span>
            <p class="review-card__reply-text"><c:out value="${review.reply}"/></p>
            <span class="review-card__reply-date"><c:out value="${rcReplyPostedText}"/></span>
        </div>
    </c:if>

</div>
