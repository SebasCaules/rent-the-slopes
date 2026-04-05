<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ attribute name="id" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="modelAttribute" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="path" required="true" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="title" required="true" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="description" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="ctaText" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="hintText" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="accept" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="multiple" required="false" type="java.lang.Boolean" rtexprvalue="true" %>

<c:set var="inputId" value="${not empty id ? id : 'publish-images'}" />
<c:set var="safeInputId" value="${fn:escapeXml(inputId)}" />
<c:set var="safeAccept" value="${fn:escapeXml(not empty accept ? accept : 'image/png,image/jpeg')}" />

<c:choose>
    <c:when test="${not empty modelAttribute}">
        <spring:nestedPath path="${modelAttribute}">
            <label class="publish-upload" for="${safeInputId}" data-upload-root="true">
                <form:input
                    path="${path}"
                    id="${safeInputId}"
                    type="file"
                    cssClass="publish-upload__input"
                    cssErrorClass="publish-upload__input"
                    accept="${safeAccept}"
                    multiple="${multiple ne false}" />

                <span class="publish-upload__icon" aria-hidden="true">
                    <i class="bi bi-upload"></i>
                </span>

                <span class="text text-h4 publish-upload__title">
                    <c:out value="${title}" />
                    <c:if test="${not empty ctaText}">
                        <span class="publish-upload__link">
                            <c:out value="${ctaText}" />
                        </span>
                    </c:if>
                </span>

                <c:if test="${not empty description}">
                    <span class="text text-body text-color-slate-600 publish-upload__description">
                        <c:out value="${description}" />
                    </span>
                </c:if>

                <c:if test="${not empty hintText}">
                    <span class="text text-meta text-color-slate-500 publish-upload__hint" data-upload-hint="true">
                        <c:out value="${hintText}" />
                    </span>
                </c:if>

                <span class="text text-meta text-color-slate-600 publish-upload__summary" data-upload-summary="true">
                    No seleccionaste imágenes todavía.
                </span>
            </label>

            <form:errors path="${path}" cssClass="publish-field__error publish-field__error--upload" element="p" />
        </spring:nestedPath>
    </c:when>
    <c:otherwise>
        <label class="publish-upload" for="${safeInputId}" data-upload-root="true">
            <form:input
                path="${path}"
                id="${safeInputId}"
                type="file"
                cssClass="publish-upload__input"
                cssErrorClass="publish-upload__input"
                accept="${safeAccept}"
                multiple="${multiple ne false}" />

            <span class="publish-upload__icon" aria-hidden="true">
                <i class="bi bi-upload"></i>
            </span>

            <span class="text text-h4 publish-upload__title">
                <c:out value="${title}" />
                <c:if test="${not empty ctaText}">
                    <span class="publish-upload__link">
                        <c:out value="${ctaText}" />
                    </span>
                </c:if>
            </span>

            <c:if test="${not empty description}">
                <span class="text text-body text-color-slate-600 publish-upload__description">
                    <c:out value="${description}" />
                </span>
            </c:if>

            <c:if test="${not empty hintText}">
                <span class="text text-meta text-color-slate-500 publish-upload__hint" data-upload-hint="true">
                    <c:out value="${hintText}" />
                </span>
            </c:if>

            <span class="text text-meta text-color-slate-600 publish-upload__summary" data-upload-summary="true">
                No seleccionaste imágenes todavía.
            </span>
        </label>

        <form:errors path="${path}" cssClass="publish-field__error publish-field__error--upload" element="p" />
    </c:otherwise>
</c:choose>
