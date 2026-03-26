<%@ tag language="java" pageEncoding="UTF-8" %>
<%@ attribute name="label" required="false" %>
<%@ attribute name="placeholder" required="false" %>
<%@ attribute name="value" required="false" %>
<%@ attribute name="name" required="false" %>
<%@ attribute name="id" required="false" %>
<%@ attribute name="type" required="false" %>
<%@ attribute name="disabled" required="false" type="java.lang.Boolean" %>
<%@ attribute name="required" required="false" type="java.lang.Boolean" %>
<%@ attribute name="error" required="false" %>
<%@ attribute name="helpText" required="false" %>
<%@ attribute name="size" required="false" %>
<%@ attribute name="variant" required="false" %>
<%@ attribute name="cssClass" required="false" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>

<c:set var="inputType" value="${not empty type ? type : 'text'}" />
<c:set var="inputSize" value="${not empty size ? size : 'md'}" />
<c:set var="inputVariant" value="${not empty variant ? variant : 'default'}" />
<c:set var="inputDisabled" value="${disabled ne null ? disabled : false}" />
<c:set var="inputRequired" value="${required ne null ? required : false}" />
<c:set var="inputError" value="${not empty error ? error : ''}" />
<c:set var="inputHelp" value="${not empty helpText ? helpText : ''}" />
<c:set var="extraClass" value="${not empty cssClass ? cssClass : ''}" />
<c:set var="inputId" value="${not empty id ? id : (not empty name ? name : '')}" />
<c:set var="wrapperClasses"
       value="input-wrapper input-${inputSize} input-${inputVariant} ${not empty inputError ? 'input-invalid' : ''} ${inputDisabled ? 'input-disabled' : ''} ${extraClass}" />
<c:set var="describedBy" value="" />
<c:if test="${not empty inputId && not empty inputError}">
    <c:set var="describedBy" value="${inputId}-error" />
</c:if>
<c:if test="${not empty inputId && empty inputError && not empty inputHelp}">
    <c:set var="describedBy" value="${inputId}-help" />
</c:if>

<div class="${wrapperClasses}">
    <c:if test="${not empty label}">
        <label class="input-label" <c:if test="${not empty inputId}">for="${fn:escapeXml(inputId)}"</c:if>>
            <c:out value="${label}" />
            <c:if test="${inputRequired}">
                <span class="input-required" aria-hidden="true">*</span>
            </c:if>
        </label>
    </c:if>

    <input
        class="input-field"
        type="${fn:escapeXml(inputType)}"
        <c:if test="${not empty inputId}">id="${fn:escapeXml(inputId)}"</c:if>
        <c:if test="${not empty name}">name="${fn:escapeXml(name)}"</c:if>
        <c:if test="${not empty placeholder}">placeholder="${fn:escapeXml(placeholder)}"</c:if>
        <c:if test="${not empty value}">value="${fn:escapeXml(value)}"</c:if>
        <c:if test="${inputDisabled}">disabled="disabled"</c:if>
        <c:if test="${inputRequired}">required="required"</c:if>
        <c:if test="${not empty inputError}">aria-invalid="true"</c:if>
        <c:if test="${not empty describedBy}">aria-describedby="${fn:escapeXml(describedBy)}"</c:if>
    />

    <c:if test="${not empty inputHelp}">
        <small class="input-help" <c:if test="${not empty inputId}">id="${fn:escapeXml(inputId)}-help"</c:if>>
            <c:out value="${inputHelp}" />
        </small>
    </c:if>

    <c:if test="${not empty inputError}">
        <small class="input-error" role="alert" <c:if test="${not empty inputId}">id="${fn:escapeXml(inputId)}-error"</c:if>>
            <c:out value="${inputError}" />
        </small>
    </c:if>
</div>