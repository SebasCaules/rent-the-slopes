<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ attribute name="id" required="true" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="modelAttribute" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="path" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="label" required="true" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="options" required="false" type="java.lang.Object" rtexprvalue="true" %>
<%@ attribute name="placeholder" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="disabled" required="false" type="java.lang.Boolean" rtexprvalue="true" %>
<%@ attribute name="required" required="false" type="java.lang.Boolean" rtexprvalue="true" %>
<%@ attribute name="cssClass" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="selectCssClass" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="msgKeyPrefix" required="false" type="java.lang.String" rtexprvalue="true" %>
<%-- optionMsgPrefix: like msgKeyPrefix but resolves the label via ${optionMsgPrefix}.${opt}
     (the enum's name() via toString) instead of ${opt.slug}. Use for enums whose i18n keys
     are keyed by name() — e.g. report.reason.<NAME>, report.resolution.action.<NAME>. --%>
<%@ attribute name="optionMsgPrefix" required="false" type="java.lang.String" rtexprvalue="true" %>
<%-- Plain HTML mode (no Spring form binding) — used when optionsMap is provided --%>
<%@ attribute name="name" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="selected" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="optionsMap" required="false" type="java.lang.Object" rtexprvalue="true" %>

<c:set var="safeId" value="${fn:escapeXml(id)}" />
<c:if test="${required eq true}">
    <spring:message code="form.required.sr" var="requiredSrLabel" />
</c:if>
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
    <c:when test="${not empty optionsMap}">
        <div class="${wrapperClass}">
            <label class="form-label publish-field__label" for="${safeId}">
                <c:out value="${label}" /><c:if test="${required eq true}"><span class="publish-field__required" aria-hidden="true">*</span><span class="visually-hidden"><c:out value="${requiredSrLabel}" /></span></c:if>
            </label>

            <div class="publish-select">
                <select id="${safeId}"
                        <c:if test="${not empty name}">name="${fn:escapeXml(name)}"</c:if>
                        class="${controlClass}"
                        <c:if test="${disabled eq true}">disabled</c:if>>
                    <c:if test="${not empty placeholder}">
                        <option value=""><c:out value="${placeholder}" /></option>
                    </c:if>
                    <c:forEach var="entry" items="${optionsMap}">
                        <option value="${fn:escapeXml(entry.key)}"
                                <c:if test="${entry.key eq selected}">selected</c:if>>
                            <spring:message code="${entry.value}" text="${entry.value}" />
                        </option>
                    </c:forEach>
                </select>

                <span class="publish-select__icon" aria-hidden="true">
                    <i class="bi bi-chevron-down"></i>
                </span>
            </div>
        </div>
    </c:when>
    <c:when test="${not empty modelAttribute}">
        <spring:nestedPath path="${modelAttribute}">
            <div class="${wrapperClass}">
                <form:label path="${path}" cssClass="form-label publish-field__label" for="${safeId}">
                    <c:out value="${label}" /><c:if test="${required eq true}"><span class="publish-field__required" aria-hidden="true">*</span><span class="visually-hidden"><c:out value="${requiredSrLabel}" /></span></c:if>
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
                            <c:when test="${not empty optionMsgPrefix}">
                                <c:forEach var="opt" items="${options}">
                                    <form:option value="${opt}"><spring:message code="${optionMsgPrefix}.${opt}"/></form:option>
                                </c:forEach>
                            </c:when>
                            <c:when test="${not empty msgKeyPrefix}">
                                <c:forEach var="opt" items="${options}">
                                    <form:option value="${opt.name()}"><spring:message code="${msgKeyPrefix}.${opt.slug}"/></form:option>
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
                <c:out value="${label}" /><c:if test="${required eq true}"><span class="publish-field__required" aria-hidden="true">*</span><span class="visually-hidden"><c:out value="${requiredSrLabel}" /></span></c:if>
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
                        <c:when test="${not empty optionMsgPrefix}">
                            <c:forEach var="opt" items="${options}">
                                <form:option value="${opt}"><spring:message code="${optionMsgPrefix}.${opt}"/></form:option>
                            </c:forEach>
                        </c:when>
                        <c:when test="${not empty msgKeyPrefix}">
                            <c:forEach var="opt" items="${options}">
                                <form:option value="${opt.name()}"><spring:message code="${msgKeyPrefix}.${opt.slug}"/></form:option>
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
    </c:otherwise>
</c:choose>
