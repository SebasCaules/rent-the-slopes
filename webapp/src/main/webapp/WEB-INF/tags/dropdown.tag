<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ attribute name="id" required="true" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="modelAttribute" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="path" required="true" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="label" required="true" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="options" required="true" type="java.lang.Object" rtexprvalue="true" %>
<%@ attribute name="placeholder" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="disabled" required="false" type="java.lang.Boolean" rtexprvalue="true" %>
<%@ attribute name="cssClass" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="selectCssClass" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="msgKeyPrefix" required="false" type="java.lang.String" rtexprvalue="true" %>

<c:set var="safeId" value="${fn:escapeXml(id)}" />
<c:set var="wrapperClass" value="publish-field" />
<c:if test="${not empty cssClass}">
    <c:set var="wrapperClass" value="${wrapperClass} ${cssClass}" />
</c:if>

<c:set var="controlClass" value="form-select publish-field__control" />
<c:if test="${not empty selectCssClass}">
    <c:set var="controlClass" value="${controlClass} ${selectCssClass}" />
</c:if>
<c:set var="errorControlClass" value="${controlClass} publish-field__control--error" />

<c:choose>
    <c:when test="${not empty modelAttribute}">
        <spring:nestedPath path="${modelAttribute}">
            <div class="${wrapperClass}">
                <form:label path="${path}" cssClass="form-label publish-field__label" for="${safeId}">
                    <c:out value="${label}" />
                </form:label>

                <div class="publish-select">
                    <form:select
                        path="${path}"
                        id="${safeId}"
                        cssClass="${controlClass}"
                        cssErrorClass="${errorControlClass}"
                        disabled="${disabled eq true}">
                        <c:if test="${not empty placeholder}">
                            <form:option value="" label="${placeholder}" />
                        </c:if>
                        <c:choose>
                            <c:when test="${not empty msgKeyPrefix}">
                                <c:forEach var="opt" items="${options}">
                                    <form:option value="${opt.name()}"><spring:message code="${msgKeyPrefix}.${opt.slug}" text="${opt.displayName}"/></form:option>
                                </c:forEach>
                            </c:when>
                            <c:otherwise>
                                <form:options items="${options}" />
                            </c:otherwise>
                        </c:choose>
                    </form:select>

                    <span class="publish-select__icon" aria-hidden="true">
                        <i class="bi bi-chevron-down"></i>
                    </span>
                </div>

                <form:errors path="${path}" cssClass="publish-field__error" element="p" />
            </div>
        </spring:nestedPath>
    </c:when>
    <c:otherwise>
        <div class="${wrapperClass}">
            <form:label path="${path}" cssClass="form-label publish-field__label" for="${safeId}">
                <c:out value="${label}" />
            </form:label>

            <div class="publish-select">
                <form:select
                    path="${path}"
                    id="${safeId}"
                    cssClass="${controlClass}"
                    cssErrorClass="${errorControlClass}"
                    disabled="${disabled eq true}">
                    <c:if test="${not empty placeholder}">
                        <form:option value="" label="${placeholder}" />
                    </c:if>
                    <form:options items="${options}" />
                </form:select>

                <span class="publish-select__icon" aria-hidden="true">
                    <i class="bi bi-chevron-down"></i>
                </span>
            </div>

            <form:errors path="${path}" cssClass="publish-field__error" element="p" />
        </div>
    </c:otherwise>
</c:choose>
