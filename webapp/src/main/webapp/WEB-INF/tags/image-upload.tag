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
<%@ attribute name="ctaNewLine" required="false" type="java.lang.Boolean" rtexprvalue="true" %>

<c:set var="inputId" value="${not empty id ? id : 'publish-images'}" />
<c:set var="safeInputId" value="${fn:escapeXml(inputId)}" />
<c:set var="safeAccept" value="${fn:escapeXml(not empty accept ? accept : 'image/png,image/jpeg')}" />

<c:set var="inputClass" value="publish-upload__input" />
<c:set var="inputErrorClass" value="publish-upload__input publish-upload__input--error" />

<c:choose>
    <c:when test="${not empty modelAttribute}">
        <spring:nestedPath path="${modelAttribute}">
            <spring:bind path="${path}">
                <c:set var="shellHasError" value="${status.error}" />
            </spring:bind>
            <div class="publish-field">
                <div class="publish-upload-shell${shellHasError ? ' publish-upload-shell--error' : ''}">
                    <label class="publish-upload" for="${safeInputId}" data-upload-root="true">
                        <form:input
                            path="${path}"
                            id="${safeInputId}"
                            type="file"
                            cssClass="${inputClass}"
                            cssErrorClass="${inputErrorClass}"
                            accept="${safeAccept}"
                            multiple="${multiple ne false}" />

                        <span class="publish-upload__icon" aria-hidden="true">
                            <i class="bi bi-upload"></i>
                        </span>

                        <span class="text text-h4 publish-upload__title">
                            <c:out value="${title}" /><c:if test="${not empty ctaText}"><c:choose><c:when test="${ctaNewLine}"><br/></c:when><c:otherwise> </c:otherwise></c:choose><span class="publish-upload__link"><c:out value="${ctaText}" /></span></c:if>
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

                        <spring:message code="imageUpload.none" var="uploadNoneMsg"/>
                        <span class="text text-meta text-color-slate-600 publish-upload__summary" data-upload-summary="true">
                            <c:out value="${uploadNoneMsg}"/>
                        </span>
                    </label>
                </div>
                <form:errors path="${path}" cssClass="publish-field__error publish-field__error--upload" element="p" />
                <span class="publish-field__error publish-field__error--upload is-hidden" data-size-error="true"></span>
            </div>
        </spring:nestedPath>
    </c:when>
    <c:otherwise>
        <spring:bind path="${path}">
            <c:set var="shellHasError" value="${status.error}" />
        </spring:bind>
        <div class="publish-field">
            <div class="publish-upload-shell${shellHasError ? ' publish-upload-shell--error' : ''}">
                <label class="publish-upload" for="${safeInputId}" data-upload-root="true">
                    <form:input
                        path="${path}"
                        id="${safeInputId}"
                        type="file"
                        cssClass="${inputClass}"
                        cssErrorClass="${inputErrorClass}"
                        accept="${safeAccept}"
                        multiple="${multiple ne false}" />

                    <span class="publish-upload__icon" aria-hidden="true">
                        <i class="bi bi-upload"></i>
                    </span>

                    <span class="text text-h4 publish-upload__title">
                        <c:out value="${title}" /><c:if test="${not empty ctaText}"><c:choose><c:when test="${ctaNewLine}"><br/></c:when><c:otherwise> </c:otherwise></c:choose><span class="publish-upload__link"><c:out value="${ctaText}" /></span></c:if>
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

                    <spring:message code="imageUpload.none" var="imageUploadNone"/>
                    <span class="text text-meta text-color-slate-600 publish-upload__summary" data-upload-summary="true">
                        <c:out value="${imageUploadNone}"/>
                    </span>
                </label>
            </div>
            <form:errors path="${path}" cssClass="publish-field__error publish-field__error--upload" element="p" />
            <span class="publish-field__error publish-field__error--upload is-hidden" data-size-error="true"></span>
        </div>
    </c:otherwise>
</c:choose>
