<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ attribute name="id" required="true" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="modelAttribute" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="path" required="true" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="label" required="true" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="placeholder" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="type" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="rows" required="false" type="java.lang.Integer" rtexprvalue="true" %>
<%@ attribute name="textarea" required="false" type="java.lang.Boolean" rtexprvalue="true" %>
<%@ attribute name="required" required="false" type="java.lang.Boolean" rtexprvalue="true" %>
<%@ attribute name="disabled" required="false" type="java.lang.Boolean" rtexprvalue="true" %>
<%@ attribute name="readonly" required="false" type="java.lang.Boolean" rtexprvalue="true" %>
<%@ attribute name="cssClass" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="inputCssClass" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="step" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="min" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="autocomplete" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="passwordRules" required="false" type="java.lang.Boolean" rtexprvalue="true" %>
<%@ attribute name="matchInput" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="maxlength" required="false" type="java.lang.Integer" rtexprvalue="true" %>
<%@ attribute name="charCount" required="false" type="java.lang.Boolean" rtexprvalue="true" %>

<c:set var="fieldType" value="${not empty type ? type : 'text'}" />
<%-- A char counter renders whenever maxlength is set. Pass charCount="false" to keep the
     maxlength cap but suppress the counter chip (e.g. login/register identity fields). --%>
<c:set var="showCharCount" value="${not empty maxlength and (empty charCount or charCount)}" />
<c:if test="${textarea eq true and showCharCount}">
    <spring:message code="form.charCount.suffix" var="charCountSuffix" />
</c:if>
<c:if test="${required eq true}">
    <spring:message code="form.required.sr" var="requiredSrLabel" />
</c:if>
<c:set var="safeId" value="${fn:escapeXml(id)}" />
<%-- Do NOT fn:escapeXml the placeholder: the Spring <form:input>/<form:textarea>/<form:password>
     tags below already HTML-escape attribute values, so pre-escaping double-encodes it
     (apostrophes/&/accents render as &#39; / &amp; literally — e.g. the French "s'est"). --%>
<c:set var="safePlaceholder" value="${placeholder}" />
<c:set var="wrapperClass" value="publish-field" />
<c:if test="${not empty cssClass}">
    <c:set var="wrapperClass" value="${wrapperClass} ${cssClass}" />
</c:if>

<c:set var="controlClass" value="form-control publish-field__control" />
<c:if test="${not empty inputCssClass}">
    <c:set var="controlClass" value="${controlClass} ${inputCssClass}" />
</c:if>
<c:set var="errorControlClass" value="${controlClass} publish-field__control--error" />

<c:choose>
    <c:when test="${not empty modelAttribute}">
        <spring:nestedPath path="${modelAttribute}">
            <div class="${wrapperClass}">
                <form:label path="${path}" cssClass="form-label publish-field__label" for="${safeId}">
                    <c:out value="${label}" /><c:if test="${required eq true}"><span class="publish-field__required" aria-hidden="true">*</span><span class="visually-hidden"><c:out value="${requiredSrLabel}" /></span></c:if>
                </form:label>

                <c:choose>
                    <c:when test="${textarea eq true}">
                        <c:choose>
                            <c:when test="${showCharCount}">
                                <div class="publish-field__char-wrap" data-char-wrap="">
                                    <form:textarea
                                        path="${path}"
                                        id="${safeId}"
                                        cssClass="${controlClass}"
                                        cssErrorClass="${errorControlClass}"
                                        rows="${rows != null ? rows : 5}"
                                        maxlength="${maxlength}"
                                        placeholder="${safePlaceholder}"
                                        disabled="${disabled eq true}"
                                        data-char-input="true" />
                                    <span class="publish-field__char-count" data-char-count aria-live="polite">
                                        <span data-char-current>0</span>/<span data-char-max>${maxlength}</span>
                                    </span>
                                </div>
                            </c:when>
                            <c:otherwise>
                                <form:textarea
                                    path="${path}"
                                    id="${safeId}"
                                    cssClass="${controlClass}"
                                    cssErrorClass="${errorControlClass}"
                                    rows="${rows != null ? rows : 5}"
                                    placeholder="${safePlaceholder}"
                                    maxlength="${maxlength}"
                                    disabled="${disabled eq true}" />
                            </c:otherwise>
                        </c:choose>
                    </c:when>
                    <c:when test="${fieldType eq 'password'}">
                        <spring:message code="form.password.show" var="pwShowLabel" />
                        <spring:message code="form.password.hide" var="pwHideLabel" />
                        <div class="publish-field__password" data-password-toggle>
                            <form:password
                                path="${path}"
                                id="${safeId}"
                                cssClass="${controlClass} publish-field__control--password"
                                cssErrorClass="${errorControlClass} publish-field__control--password"
                                placeholder="${safePlaceholder}"
                                disabled="${disabled eq true}"
                                maxlength="${maxlength}"
                                autocomplete="${autocomplete}" />
                            <button type="button"
                                    class="publish-field__password-toggle"
                                    aria-label="${pwShowLabel}"
                                    aria-pressed="false"
                                    tabindex="-1"
                                    data-label-show="${pwShowLabel}"
                                    data-label-hide="${pwHideLabel}">
                                <i class="bi bi-eye" aria-hidden="true"></i>
                            </button>
                        </div>
                        <c:if test="${passwordRules eq true or not empty matchInput}">
                            <spring:message code="form.password.rules.min" var="ruleMinLabel" />
                            <spring:message code="form.password.rules.max" var="ruleMaxLabel" />
                            <spring:message code="form.password.rules.match" var="ruleMatchLabel" />
                            <ul class="publish-field__password-rules" data-password-rules
                                <c:if test="${not empty matchInput}">data-rules-match-input="${fn:escapeXml(matchInput)}"</c:if>>
                                <c:if test="${passwordRules eq true}">
                                    <li class="publish-field__password-rule" data-rule="min" data-rule-min="8">
                                        <i class="bi bi-x-circle-fill" aria-hidden="true"></i>
                                        <span><c:out value="${ruleMinLabel}" /></span>
                                    </li>
                                </c:if>
                                <c:if test="${not empty matchInput}">
                                    <li class="publish-field__password-rule" data-rule="match">
                                        <i class="bi bi-x-circle-fill" aria-hidden="true"></i>
                                        <span><c:out value="${ruleMatchLabel}" /></span>
                                    </li>
                                </c:if>
                            </ul>
                        </c:if>
                    </c:when>
                    <c:when test="${showCharCount and fieldType ne 'number'}">
                        <div class="publish-field__char-wrap publish-field__char-wrap--inline" data-char-wrap="">
                            <form:input
                                path="${path}"
                                id="${safeId}"
                                type="${fieldType}"
                                cssClass="${controlClass}"
                                cssErrorClass="${errorControlClass}"
                                placeholder="${safePlaceholder}"
                                disabled="${disabled eq true}"
                                readonly="${readonly eq true}"
                                step="${step}"
                                min="${min}"
                                maxlength="${maxlength}"
                                data-char-input="true" />
                            <span class="publish-field__char-count" data-char-count aria-live="polite">
                                <span data-char-current>0</span>/<span data-char-max>${maxlength}</span>
                            </span>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <c:choose>
                            <c:when test="${not empty maxlength and fieldType eq 'text'}">
                                <div class="publish-field__char-wrap" data-char-wrap="">
                                    <form:input
                                        path="${path}"
                                        id="${safeId}"
                                        type="${fieldType}"
                                        cssClass="${controlClass}"
                                        cssErrorClass="${errorControlClass}"
                                        placeholder="${safePlaceholder}"
                                        disabled="${disabled eq true}"
                                        readonly="${readonly eq true}"
                                        step="${step}"
                                        min="${min}"
                                        maxlength="${maxlength}"
                                        data-char-input="true" />
                                    <span class="publish-field__char-count" data-char-count aria-live="polite">
                                        <span data-char-current>0</span>/<span data-char-max>${maxlength}</span>
                                    </span>
                                </div>
                            </c:when>
                            <c:otherwise>
                                <form:input
                                    path="${path}"
                                    id="${safeId}"
                                    type="${fieldType}"
                                    cssClass="${controlClass}"
                                    cssErrorClass="${errorControlClass}"
                                    placeholder="${safePlaceholder}"
                                    disabled="${disabled eq true}"
                                    readonly="${readonly eq true}"
                                    step="${step}"
                                    min="${min}"
                                    maxlength="${maxlength}" />
                            </c:otherwise>
                        </c:choose>
                    </c:otherwise>
                </c:choose>

                <form:errors path="${path}" cssClass="publish-field__error" element="p" />
            </div>
        </spring:nestedPath>
    </c:when>
    <c:otherwise>
        <div class="${wrapperClass}">
            <form:label path="${path}" cssClass="form-label publish-field__label" for="${safeId}">
                <c:out value="${label}" /><c:if test="${required eq true}"><span class="publish-field__required" aria-hidden="true">*</span><span class="visually-hidden"><c:out value="${requiredSrLabel}" /></span></c:if>
            </form:label>

            <c:choose>
                <c:when test="${textarea eq true}">
                    <c:choose>
                        <c:when test="${showCharCount}">
                            <div class="publish-field__char-wrap" data-char-wrap="">
                                <form:textarea
                                    path="${path}"
                                    id="${safeId}"
                                    cssClass="${controlClass}"
                                    cssErrorClass="${errorControlClass}"
                                    rows="${rows != null ? rows : 5}"
                                    maxlength="${maxlength}"
                                    placeholder="${safePlaceholder}"
                                    disabled="${disabled eq true}"
                                    data-char-input="true" />
                                <span class="publish-field__char-count" data-char-count aria-live="polite">
                                    <span data-char-current>0</span>/<span data-char-max>${maxlength}</span>
                                </span>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <form:textarea
                                path="${path}"
                                id="${safeId}"
                                cssClass="${controlClass}"
                                cssErrorClass="${errorControlClass}"
                                rows="${rows != null ? rows : 5}"
                                placeholder="${safePlaceholder}"
                                maxlength="${maxlength}"
                                disabled="${disabled eq true}" />
                        </c:otherwise>
                    </c:choose>
                </c:when>
                <c:when test="${fieldType eq 'password'}">
                    <spring:message code="form.password.show" var="pwShowLabel" />
                    <spring:message code="form.password.hide" var="pwHideLabel" />
                    <div class="publish-field__password" data-password-toggle>
                        <form:password
                            path="${path}"
                            id="${safeId}"
                            cssClass="${controlClass} publish-field__control--password"
                            cssErrorClass="${errorControlClass} publish-field__control--password"
                            placeholder="${safePlaceholder}"
                            disabled="${disabled eq true}"
                            maxlength="${maxlength}"
                            autocomplete="${autocomplete}" />
                        <button type="button"
                                class="publish-field__password-toggle"
                                aria-label="${pwShowLabel}"
                                aria-pressed="false"
                                tabindex="-1"
                                data-label-show="${pwShowLabel}"
                                data-label-hide="${pwHideLabel}">
                            <i class="bi bi-eye" aria-hidden="true"></i>
                        </button>
                    </div>
                    <c:if test="${passwordRules eq true or not empty matchInput}">
                        <spring:message code="form.password.rules.min" var="ruleMinLabel" />
                        <spring:message code="form.password.rules.max" var="ruleMaxLabel" />
                        <spring:message code="form.password.rules.match" var="ruleMatchLabel" />
                        <ul class="publish-field__password-rules" data-password-rules
                            <c:if test="${not empty matchInput}">data-rules-match-input="${fn:escapeXml(matchInput)}"</c:if>>
                            <c:if test="${passwordRules eq true}">
                                <li class="publish-field__password-rule" data-rule="min" data-rule-min="8">
                                    <i class="bi bi-x-circle-fill" aria-hidden="true"></i>
                                    <span><c:out value="${ruleMinLabel}" /></span>
                                </li>
                            </c:if>
                            <c:if test="${not empty matchInput}">
                                <li class="publish-field__password-rule" data-rule="match">
                                    <i class="bi bi-x-circle-fill" aria-hidden="true"></i>
                                    <span><c:out value="${ruleMatchLabel}" /></span>
                                </li>
                            </c:if>
                        </ul>
                    </c:if>
                </c:when>
                <c:when test="${showCharCount and fieldType ne 'number'}">
                    <div class="publish-field__char-wrap publish-field__char-wrap--inline" data-char-wrap="">
                        <form:input
                            path="${path}"
                            id="${safeId}"
                            type="${fieldType}"
                            cssClass="${controlClass}"
                            cssErrorClass="${errorControlClass}"
                            placeholder="${safePlaceholder}"
                            disabled="${disabled eq true}"
                            readonly="${readonly eq true}"
                            step="${step}"
                            min="${min}"
                            maxlength="${maxlength}"
                            autocomplete="${not empty autocomplete ? autocomplete : 'on'}"
                            data-char-input="true" />
                        <span class="publish-field__char-count" data-char-count aria-live="polite">
                            <span data-char-current>0</span>/<span data-char-max>${maxlength}</span>
                        </span>
                    </div>
                </c:when>
                <c:otherwise>
                    <c:choose>
                        <c:when test="${not empty maxlength and fieldType eq 'text'}">
                            <div class="publish-field__char-wrap" data-char-wrap="">
                                <form:input
                                    path="${path}"
                                    id="${safeId}"
                                    type="${fieldType}"
                                    cssClass="${controlClass}"
                                    cssErrorClass="${errorControlClass}"
                                    placeholder="${safePlaceholder}"
                                    disabled="${disabled eq true}"
                                    readonly="${readonly eq true}"
                                    step="${step}"
                                    min="${min}"
                                    maxlength="${maxlength}"
                                    autocomplete="${not empty autocomplete ? autocomplete : 'on'}"
                                    data-char-input="true" />
                                <span class="publish-field__char-count" data-char-count aria-live="polite">
                                    <span data-char-current>0</span>/<span data-char-max>${maxlength}</span>
                                </span>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <form:input
                                path="${path}"
                                id="${safeId}"
                                type="${fieldType}"
                                cssClass="${controlClass}"
                                cssErrorClass="${errorControlClass}"
                                placeholder="${safePlaceholder}"
                                disabled="${disabled eq true}"
                                readonly="${readonly eq true}"
                                step="${step}"
                                min="${min}"
                                maxlength="${maxlength}"
                                autocomplete="${not empty autocomplete ? autocomplete : 'on'}" />
                        </c:otherwise>
                    </c:choose>
                </c:otherwise>
            </c:choose>

            <form:errors path="${path}" cssClass="publish-field__error" element="p" />
        </div>
    </c:otherwise>
</c:choose>
