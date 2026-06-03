<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<c:url var="profileCssUrl" value="/css/profile.css" />
<c:url var="photoActionUrl" value="/profile/photo" />
<c:url var="passwordActionUrl" value="/profile/password" />
<c:url var="nameActionUrl" value="/profile/name" />
<c:url var="surnameActionUrl" value="/profile/surname" />
<c:url var="addressActionUrl" value="/profile/address" />
<c:url var="availabilityActionUrl" value="/profile/availability" />
<c:url var="cbuActionUrl" value="/profile/cbu" />
<c:url var="deactivateActionUrl" value="/profile/deactivate" />

<spring:message code="profile.title" var="pageTitle" />
<spring:message code="profile.subtitle" var="pageSubtitle" />
<spring:message code="profile.photo.change" var="photoChangeLabel" />
<spring:message code="profile.address.placeholder" var="addressPlaceholder" />
<spring:message code="profile.cbu.placeholder" var="cbuPlaceholder" />
<spring:message code="profile.password.current" var="cpwCurrentLabel" />
<spring:message code="profile.password.new" var="cpwNewLabel" />
<spring:message code="profile.password.confirm" var="cpwConfirmLabel" />
<spring:message code="profile.photo.alt.current" var="photoAltCurrent" />
<spring:message code="profile.photo.alt.modalCurrent" var="photoAltModalCurrent" />
<spring:message code="profile.photo.alt.preview" var="photoAltPreview" />
<spring:message code="profile.action.edit" var="actionEdit" />
<spring:message code="profile.action.cancel" var="actionCancel" />
<spring:message code="profile.action.confirm" var="actionConfirm" />
<spring:message code="profile.availability.drag.hour" var="dragHour" />
<spring:message code="profile.availability.drag.minute" var="dragMinute" />
<spring:message code="profile.availability.drag.period" var="dragPeriod" />
<spring:message code="confirm.close" var="confirmClose" />

<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <title><c:out value="${pageTitle}" /> — Rent The Slopes</title>
    <c:url var="publishCssUrl" value="/css/publish.css"/>
    <link rel="stylesheet" href="${publishCssUrl}" />
    <link rel="stylesheet" href="${profileCssUrl}" />
</head>
<body class="page-bg publish-page">

<paw:navbar />

<section class="section-secondary">

    <div class="container">

        <main class="publish-layout">

        <c:if test="${photoSuccess}">
            <span class="d-none rts-flash" data-type="success"><spring:message code="profile.flash.photoUpdated" /></span>
        </c:if>
        <c:if test="${passwordSuccess}">
            <span class="d-none rts-flash" data-type="success"><spring:message code="profile.flash.passwordUpdated" /></span>
        </c:if>
        <c:if test="${nameSuccess}">
            <span class="d-none rts-flash" data-type="success"><spring:message code="profile.flash.nameUpdated" /></span>
        </c:if>
        <c:if test="${surnameSuccess}">
            <span class="d-none rts-flash" data-type="success"><spring:message code="profile.flash.surnameUpdated" /></span>
        </c:if>
        <c:if test="${addressSuccess}">
            <span class="d-none rts-flash" data-type="success"><spring:message code="profile.flash.addressUpdated" /></span>
        </c:if>
        <c:if test="${availabilitySuccess}">
            <span class="d-none rts-flash" data-type="success"><spring:message code="profile.flash.availabilityUpdated" /></span>
        </c:if>
        <c:if test="${cbuSuccess}">
            <span class="d-none rts-flash" data-type="success"><spring:message code="profile.flash.cbuUpdated" /></span>
        </c:if>

        <div class="publish-form">

            <div>
                <paw:h1 text="${pageTitle}" cssClass="publish-hero__title mb-2" />
            </div>

            <c:set var="addressMissing"      value="${missingPublishAddress}" />
            <c:set var="availabilityMissing" value="${missingPublishAvailability}" />
            <c:set var="cbuMissing"          value="${missingPublishCbu}" />

            <c:if test="${publishIntent}">
                <div class="profile-publish-banner surface-card" role="status" data-publish-banner>
                    <div class="profile-publish-banner__icon" aria-hidden="true">
                        <i class="bi bi-info-circle-fill"></i>
                    </div>
                    <div class="profile-publish-banner__body">
                        <div class="profile-publish-banner__title">
                            <spring:message code="profile.publishGate.banner.title" />
                        </div>
                        <p class="profile-publish-banner__text mb-0">
                            <spring:message code="profile.publishGate.banner.subtitle" />
                        </p>
                    </div>
                </div>
            </c:if>

            <%-- ===== HEADER CARD ===== --%>
            <section class="publish-section surface-card profile-identity-card">
                <div class="profile-header">
                    <button type="button"
                            class="profile-avatar"
                            data-bs-toggle="modal"
                            data-bs-target="#profilePhotoModal"
                            aria-label="${photoChangeLabel}">
                        <c:choose>
                            <c:when test="${not empty loggedUser.profilePicture}">
                                <c:url var="avatarUrl" value="/images/${loggedUser.profilePicture.id}" />
                                <img src="${avatarUrl}" alt="${photoAltCurrent}" />
                            </c:when>
                            <c:otherwise>
                                <i class="bi bi-person-fill profile-avatar__placeholder"></i>
                            </c:otherwise>
                        </c:choose>
                        <span class="profile-avatar__overlay"><i class="bi bi-pencil-fill"></i></span>
                    </button>

                    <div class="profile-identity">
                        <div class="profile-identity__name">
                            <spring:message code="profile.identity.fullName" htmlEscape="true">
                                <spring:argument value="${loggedUser.name}" />
                                <spring:argument value="${loggedUser.surname}" />
                            </spring:message>
                        </div>
                        <div class="profile-identity__email">
                            <i class="bi bi-envelope me-1"></i><c:out value="${loggedUser.email}" />
                        </div>
                    </div>

                    <button type="button"
                            class="btn btn-custom btn-outline-custom btn-md-custom profile-password-btn"
                            data-bs-toggle="modal"
                            data-bs-target="#profilePasswordModal">
                        <i class="bi bi-key-fill"></i>
                        <spring:message code="profile.header.changePassword" />
                    </button>
                </div>
            </section>

            <%-- Helpers: detect whether each inline form has errors (to auto-open it in edit mode) --%>
            <c:set var="nameHasErrors"         value="${requestScope['org.springframework.validation.BindingResult.updateNameForm'].errorCount > 0}" />
            <c:set var="surnameHasErrors"      value="${requestScope['org.springframework.validation.BindingResult.updateSurnameForm'].errorCount > 0}" />
            <c:set var="addressHasErrors"      value="${requestScope['org.springframework.validation.BindingResult.updateAddressForm'].errorCount > 0}" />
            <c:set var="availabilityHasErrors" value="${requestScope['org.springframework.validation.BindingResult.updateAvailabilityForm'].errorCount > 0}" />
            <c:set var="cbuHasErrors"          value="${requestScope['org.springframework.validation.BindingResult.updateCbuForm'].errorCount > 0}" />

            <spring:message code="profile.personal.title"       var="personalTitle" />
            <spring:message code="profile.personal.description" var="personalDescription" />
            <spring:message code="profile.address.title"        var="addressTitle" />
            <spring:message code="profile.address.description"  var="addressDescription" />
            <spring:message code="profile.availability.title"   var="availabilityTitle" />
            <spring:message code="profile.availability.description" var="availabilityDescription" />
            <spring:message code="profile.cbu.title"            var="cbuTitle" />
            <spring:message code="profile.cbu.description"      var="cbuDescription" />

            <%-- ===== INFO PERSONAL ===== --%>
            <paw:form-section title="${personalTitle}" description="${personalDescription}">
                <div class="profile-field">
                    <div class="profile-field__body">
                        <div class="profile-field__label"><spring:message code="profile.personal.name" /></div>
                        <form:form modelAttribute="updateNameForm" action="${nameActionUrl}" method="post"
                                   cssClass="profile-inline-form${nameHasErrors ? ' is-editing' : ''}"
                                   data-inline-form="name" novalidate="novalidate">
                            <div class="profile-inline-field">
                                <form:input path="name" cssClass="form-control publish-field__control" readonly="${not nameHasErrors}" maxlength="80" data-original-value="${fn:escapeXml(loggedUser.name)}" />
                                <div class="profile-inline-form__actions">
                                    <button type="button" class="profile-icon-btn profile-icon-btn--edit" data-inline-action="edit" aria-label="${actionEdit}"><i class="bi bi-pencil"></i></button>
                                    <button type="button" class="profile-icon-btn profile-icon-btn--cancel" data-inline-action="cancel" aria-label="${actionCancel}"><i class="bi bi-x-lg"></i></button>
                                    <button type="submit" class="profile-icon-btn profile-icon-btn--confirm" aria-label="${actionConfirm}"><i class="bi bi-check-lg"></i></button>
                                </div>
                            </div>
                            <form:errors path="name" cssClass="profile-field__error" element="p" />
                        </form:form>
                    </div>
                </div>

                <div class="profile-field">
                    <div class="profile-field__body">
                        <div class="profile-field__label"><spring:message code="profile.personal.surname" /></div>
                        <form:form modelAttribute="updateSurnameForm" action="${surnameActionUrl}" method="post"
                                   cssClass="profile-inline-form${surnameHasErrors ? ' is-editing' : ''}"
                                   data-inline-form="surname" novalidate="novalidate">
                            <div class="profile-inline-field">
                                <form:input path="surname" cssClass="form-control publish-field__control" readonly="${not surnameHasErrors}" maxlength="80" data-original-value="${fn:escapeXml(loggedUser.surname)}" />
                                <div class="profile-inline-form__actions">
                                    <button type="button" class="profile-icon-btn profile-icon-btn--edit" data-inline-action="edit" aria-label="${actionEdit}"><i class="bi bi-pencil"></i></button>
                                    <button type="button" class="profile-icon-btn profile-icon-btn--cancel" data-inline-action="cancel" aria-label="${actionCancel}"><i class="bi bi-x-lg"></i></button>
                                    <button type="submit" class="profile-icon-btn profile-icon-btn--confirm" aria-label="${actionConfirm}"><i class="bi bi-check-lg"></i></button>
                                </div>
                            </div>
                            <form:errors path="surname" cssClass="profile-field__error" element="p" />
                        </form:form>
                    </div>
                </div>
            </paw:form-section>

            <%-- ===== DIRECCIÓN ===== --%>
            <c:set var="addressSectionClass" value="${addressMissing ? 'profile-section--needs-attention' : ''}" />
            <paw:form-section title="${addressTitle}" description="${addressDescription}" cssClass="${addressSectionClass}">
                <c:if test="${addressMissing}">
                    <div class="profile-publish-flag" data-publish-prereq="ADDRESS">
                        <i class="bi bi-exclamation-circle-fill"></i>
                        <span><spring:message code="profile.publishGate.flag.required" /></span>
                    </div>
                </c:if>
                <div class="profile-field">
                    <div class="profile-field__body">
                        <div class="profile-field__label"><spring:message code="profile.address.label" /></div>
                        <form:form modelAttribute="updateAddressForm" action="${addressActionUrl}" method="post"
                                   cssClass="profile-inline-form${addressHasErrors ? ' is-editing' : ''}"
                                   data-inline-form="address" novalidate="novalidate">
                            <div class="profile-inline-field">
                                <form:input path="address" cssClass="form-control publish-field__control" readonly="${not addressHasErrors}"
                                            maxlength="200"
                                            data-original-value="${fn:escapeXml(loggedUser.address)}"
                                            placeholder="${addressPlaceholder}" />
                                <div class="profile-inline-form__actions">
                                    <button type="button" class="profile-icon-btn profile-icon-btn--edit" data-inline-action="edit" aria-label="${actionEdit}"><i class="bi bi-pencil"></i></button>
                                    <button type="button" class="profile-icon-btn profile-icon-btn--cancel" data-inline-action="cancel" aria-label="${actionCancel}"><i class="bi bi-x-lg"></i></button>
                                    <button type="submit" class="profile-icon-btn profile-icon-btn--confirm" aria-label="${actionConfirm}"><i class="bi bi-check-lg"></i></button>
                                </div>
                            </div>
                            <form:errors path="address" cssClass="profile-field__error" element="p" />
                        </form:form>
                    </div>
                </div>
            </paw:form-section>

            <%-- ===== DISPONIBILIDAD ===== --%>
            <c:set var="availabilitySectionClass" value="${availabilityMissing ? 'profile-section--needs-attention' : ''}" />
            <paw:form-section title="${availabilityTitle}" description="${availabilityDescription}" cssClass="${availabilitySectionClass}">
                <c:if test="${availabilityMissing}">
                    <div class="profile-publish-flag" data-publish-prereq="AVAILABILITY">
                        <i class="bi bi-exclamation-circle-fill"></i>
                        <span><spring:message code="profile.publishGate.flag.required" /></span>
                    </div>
                </c:if>
                <div class="profile-field">
                    <div class="profile-field__body">
                        <div class="profile-field__label"><spring:message code="profile.availability.label" /></div>
                        <c:set var="hasAvailability" value="${not empty loggedUser.availabilityFrom and not empty loggedUser.availabilityTo}" />
                        <spring:message code="profile.availability.from.label" var="availabilityFromLabel" />
                        <spring:message code="profile.availability.to.label" var="availabilityToLabel" />
                        <form:form modelAttribute="updateAvailabilityForm" action="${availabilityActionUrl}" method="post"
                                   cssClass="profile-inline-form${availabilityHasErrors ? ' is-editing' : ''}"
                                   data-inline-form="availability" novalidate="novalidate">
                        <div class="profile-time-range">

                            <div class="profile-time-range__group">
                                <span class="profile-time-range__caption"><c:out value="${availabilityFromLabel}" /></span>
                                <div class="profile-time-wheel" data-time-wheel data-wheel-id="from" data-has-time="${hasAvailability}">

                                    <div class="profile-tw-drum" data-drum="hour">
                                        <button type="button" class="profile-tw-drum__btn profile-tw-drum__btn--up" tabindex="-1" aria-hidden="true"><i class="bi bi-chevron-up"></i></button>
                                        <div class="profile-tw-drum__face" title="${dragHour}">
                                            <div class="profile-tw-drum__strip">
                                                <span class="profile-tw-drum__ghost" data-ghost="prev"></span>
                                                <span class="profile-tw-drum__val"></span>
                                                <span class="profile-tw-drum__ghost" data-ghost="next"></span>
                                            </div>
                                        </div>
                                        <button type="button" class="profile-tw-drum__btn profile-tw-drum__btn--down" tabindex="-1" aria-hidden="true"><i class="bi bi-chevron-down"></i></button>
                                    </div>

                                    <span class="profile-time-wheel__separator">:</span>

                                    <div class="profile-tw-drum" data-drum="minute">
                                        <button type="button" class="profile-tw-drum__btn profile-tw-drum__btn--up" tabindex="-1" aria-hidden="true"><i class="bi bi-chevron-up"></i></button>
                                        <div class="profile-tw-drum__face" title="${dragMinute}">
                                            <div class="profile-tw-drum__strip">
                                                <span class="profile-tw-drum__ghost" data-ghost="prev"></span>
                                                <span class="profile-tw-drum__val"></span>
                                                <span class="profile-tw-drum__ghost" data-ghost="next"></span>
                                            </div>
                                        </div>
                                        <button type="button" class="profile-tw-drum__btn profile-tw-drum__btn--down" tabindex="-1" aria-hidden="true"><i class="bi bi-chevron-down"></i></button>
                                    </div>

                                    <div class="profile-tw-drum profile-tw-drum--period" data-drum="period">
                                        <button type="button" class="profile-tw-drum__btn profile-tw-drum__btn--up" tabindex="-1" aria-hidden="true"><i class="bi bi-chevron-up"></i></button>
                                        <div class="profile-tw-drum__face" title="${dragPeriod}">
                                            <div class="profile-tw-drum__strip">
                                                <span class="profile-tw-drum__ghost" data-ghost="prev"></span>
                                                <span class="profile-tw-drum__val"></span>
                                                <span class="profile-tw-drum__ghost" data-ghost="next"></span>
                                            </div>
                                        </div>
                                        <button type="button" class="profile-tw-drum__btn profile-tw-drum__btn--down" tabindex="-1" aria-hidden="true"><i class="bi bi-chevron-down"></i></button>
                                    </div>

                                    <form:select path="periodFrom" cssClass="profile-tw-select" disabled="${not availabilityHasErrors}" data-wheel-field="period">
                                        <form:option value="AM">AM</form:option>
                                        <form:option value="PM">PM</form:option>
                                    </form:select>
                                    <form:select path="hourFrom" cssClass="profile-tw-select" disabled="${not availabilityHasErrors}" data-wheel-field="hour">
                                        <c:forEach var="h" begin="1" end="12">
                                            <form:option value="${h}">${h}</form:option>
                                        </c:forEach>
                                    </form:select>
                                    <form:select path="minuteFrom" cssClass="profile-tw-select" disabled="${not availabilityHasErrors}" data-wheel-field="minute">
                                        <c:forEach var="m" begin="0" end="59">
                                            <fmt:formatNumber var="mm" value="${m}" minIntegerDigits="2" />
                                            <form:option value="${m}">${mm}</form:option>
                                        </c:forEach>
                                    </form:select>
                                </div>
                            </div>

                            <div class="profile-time-range__divider" aria-hidden="true">
                                <span class="profile-time-range__caption">&nbsp;</span>
                                <span class="profile-time-range__arrow">→</span>
                            </div>

                            <div class="profile-time-range__group">
                                <span class="profile-time-range__caption"><c:out value="${availabilityToLabel}" /></span>
                                <div class="profile-time-wheel" data-time-wheel data-wheel-id="to" data-has-time="${hasAvailability}">

                                    <div class="profile-tw-drum" data-drum="hour">
                                        <button type="button" class="profile-tw-drum__btn profile-tw-drum__btn--up" tabindex="-1" aria-hidden="true"><i class="bi bi-chevron-up"></i></button>
                                        <div class="profile-tw-drum__face" title="${dragHour}">
                                            <div class="profile-tw-drum__strip">
                                                <span class="profile-tw-drum__ghost" data-ghost="prev"></span>
                                                <span class="profile-tw-drum__val"></span>
                                                <span class="profile-tw-drum__ghost" data-ghost="next"></span>
                                            </div>
                                        </div>
                                        <button type="button" class="profile-tw-drum__btn profile-tw-drum__btn--down" tabindex="-1" aria-hidden="true"><i class="bi bi-chevron-down"></i></button>
                                    </div>

                                    <span class="profile-time-wheel__separator">:</span>

                                    <div class="profile-tw-drum" data-drum="minute">
                                        <button type="button" class="profile-tw-drum__btn profile-tw-drum__btn--up" tabindex="-1" aria-hidden="true"><i class="bi bi-chevron-up"></i></button>
                                        <div class="profile-tw-drum__face" title="${dragMinute}">
                                            <div class="profile-tw-drum__strip">
                                                <span class="profile-tw-drum__ghost" data-ghost="prev"></span>
                                                <span class="profile-tw-drum__val"></span>
                                                <span class="profile-tw-drum__ghost" data-ghost="next"></span>
                                            </div>
                                        </div>
                                        <button type="button" class="profile-tw-drum__btn profile-tw-drum__btn--down" tabindex="-1" aria-hidden="true"><i class="bi bi-chevron-down"></i></button>
                                    </div>

                                    <div class="profile-tw-drum profile-tw-drum--period" data-drum="period">
                                        <button type="button" class="profile-tw-drum__btn profile-tw-drum__btn--up" tabindex="-1" aria-hidden="true"><i class="bi bi-chevron-up"></i></button>
                                        <div class="profile-tw-drum__face" title="${dragPeriod}">
                                            <div class="profile-tw-drum__strip">
                                                <span class="profile-tw-drum__ghost" data-ghost="prev"></span>
                                                <span class="profile-tw-drum__val"></span>
                                                <span class="profile-tw-drum__ghost" data-ghost="next"></span>
                                            </div>
                                        </div>
                                        <button type="button" class="profile-tw-drum__btn profile-tw-drum__btn--down" tabindex="-1" aria-hidden="true"><i class="bi bi-chevron-down"></i></button>
                                    </div>

                                    <form:select path="periodTo" cssClass="profile-tw-select" disabled="${not availabilityHasErrors}" data-wheel-field="period">
                                        <form:option value="AM">AM</form:option>
                                        <form:option value="PM">PM</form:option>
                                    </form:select>
                                    <form:select path="hourTo" cssClass="profile-tw-select" disabled="${not availabilityHasErrors}" data-wheel-field="hour">
                                        <c:forEach var="h" begin="1" end="12">
                                            <form:option value="${h}">${h}</form:option>
                                        </c:forEach>
                                    </form:select>
                                    <form:select path="minuteTo" cssClass="profile-tw-select" disabled="${not availabilityHasErrors}" data-wheel-field="minute">
                                        <c:forEach var="m" begin="0" end="59">
                                            <fmt:formatNumber var="mm" value="${m}" minIntegerDigits="2" />
                                            <form:option value="${m}">${mm}</form:option>
                                        </c:forEach>
                                    </form:select>
                                </div>
                            </div>
                        </div>

                        <div class="profile-inline-form__actions ms-2">
                            <button type="button" class="profile-icon-btn profile-icon-btn--edit" data-inline-action="edit" aria-label="${actionEdit}"><i class="bi bi-pencil"></i></button>
                            <button type="button" class="profile-icon-btn profile-icon-btn--cancel" data-inline-action="cancel" aria-label="${actionCancel}"><i class="bi bi-x-lg"></i></button>
                            <button type="submit" class="profile-icon-btn profile-icon-btn--confirm" aria-label="${actionConfirm}"><i class="bi bi-check-lg"></i></button>
                        </div>
                        <form:errors path="hourFrom"   cssClass="profile-field__error" element="p" />
                        <form:errors path="minuteFrom" cssClass="profile-field__error" element="p" />
                        <form:errors path="periodFrom" cssClass="profile-field__error" element="p" />
                        <form:errors path="hourTo"   cssClass="profile-field__error" element="p" />
                        <form:errors path="minuteTo" cssClass="profile-field__error" element="p" />
                        <form:errors path="periodTo" cssClass="profile-field__error" element="p" />
                    </form:form>
                </div>
            </div>
            </paw:form-section>

            <%-- ===== CBU ===== --%>
            <c:set var="cbuSectionClass" value="${cbuMissing ? 'profile-section--needs-attention' : ''}" />
            <paw:form-section title="${cbuTitle}" description="${cbuDescription}" cssClass="${cbuSectionClass}">
                <c:if test="${cbuMissing}">
                    <div class="profile-publish-flag" data-publish-prereq="CBU">
                        <i class="bi bi-exclamation-circle-fill"></i>
                        <span><spring:message code="profile.publishGate.flag.required" /></span>
                    </div>
                </c:if>
                <div class="profile-field">
                    <div class="profile-field__body">
                        <div class="profile-field__label"><spring:message code="profile.cbu.label" /></div>
                        <form:form modelAttribute="updateCbuForm" action="${cbuActionUrl}" method="post"
                                   cssClass="profile-inline-form${cbuHasErrors ? ' is-editing' : ''}"
                                   data-inline-form="cbu" novalidate="novalidate">
                            <div class="profile-inline-field">
                                <form:input path="cbu" cssClass="form-control publish-field__control" readonly="${not cbuHasErrors}"
                                            data-original-value="${fn:escapeXml(loggedUser.cbu)}"
                                            placeholder="${cbuPlaceholder}"
                                            inputmode="numeric" maxlength="22" pattern="\d{22}"
                                            oninput="this.value=this.value.replace(/\D/g,'')" />
                                <div class="profile-inline-form__actions">
                                    <button type="button" class="profile-icon-btn profile-icon-btn--edit" data-inline-action="edit" aria-label="${actionEdit}"><i class="bi bi-pencil"></i></button>
                                    <button type="button" class="profile-icon-btn profile-icon-btn--cancel" data-inline-action="cancel" aria-label="${actionCancel}"><i class="bi bi-x-lg"></i></button>
                                    <button type="submit" class="profile-icon-btn profile-icon-btn--confirm" aria-label="${actionConfirm}"><i class="bi bi-check-lg"></i></button>
                                </div>
                            </div>
                            <form:errors path="cbu" cssClass="profile-field__error" element="p" />
                        </form:form>
                    </div>
                </div>
            </paw:form-section>

            <%-- ===== DANGER ZONE: self-service account soft delete (PAW20-219) ===== --%>
            <spring:message code="profile.dangerZone.title"       var="dangerZoneTitle" />
            <spring:message code="profile.deactivate.help"        var="deactivateHelp" />
            <paw:form-section title="${dangerZoneTitle}" description="${deactivateHelp}" cssClass="profile-danger-zone">
                <c:choose>
                    <c:when test="${hasActiveRents}">
                        <div class="profile-danger-zone__note">
                            <i class="bi bi-exclamation-triangle" aria-hidden="true"></i>
                            <span><spring:message code="profile.deactivate.blocked.activeRents" /></span>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <form:form modelAttribute="selfDeactivateForm" action="${deactivateActionUrl}" method="post"
                                   id="deactivate-account-form" novalidate="novalidate">
                            <spring:message code="profile.deactivate.cta" var="deactivateCtaLabel" />
                            <button type="button" class="btn btn-custom btn-danger-custom btn-md-custom"
                                    data-deactivate-trigger="true">
                                <i class="bi bi-person-x" aria-hidden="true"></i>
                                <c:out value="${deactivateCtaLabel}" />
                            </button>
                        </form:form>
                    </c:otherwise>
                </c:choose>
            </paw:form-section>

        </div>

        </main>
    </div>
</section>

<%-- Confirmation modal for the terminal account-deactivation action. --%>
<spring:message code="profile.deactivate.modal.title"   var="deactivateModalTitle" />
<spring:message code="profile.deactivate.modal.body"    var="deactivateModalBody" />
<spring:message code="profile.deactivate.modal.confirm" var="deactivateModalConfirm" />
<spring:message code="profile.deactivate.modal.cancel"  var="deactivateModalCancel" />
<span id="deactivate-confirm-body-text" class="visually-hidden"><c:out value="${deactivateModalBody}" /></span>
<paw:confirm-modal modalId="deactivate-account-confirm-modal"
                   title="${deactivateModalTitle}"
                   confirmText="${deactivateModalConfirm}"
                   cancelText="${deactivateModalCancel}" />

<c:url var="profileDeactivateJsUrl" value="/assets/js/profile-deactivate.js" />
<script src="${profileDeactivateJsUrl}"></script>

<%-- ===== MODAL: FOTO DE PERFIL ===== --%>
<c:set var="pictureBindingResult" value="${requestScope['org.springframework.validation.BindingResult.updatePictureForm']}" />
<c:set var="pictureHasErrors" value="${pictureBindingResult != null and pictureBindingResult.errorCount > 0}" />

<div class="modal fade profile-modal" id="profilePhotoModal" tabindex="-1" aria-labelledby="profilePhotoModalLabel" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg rounded-4">
            <form:form modelAttribute="updatePictureForm" action="${photoActionUrl}" method="post" enctype="multipart/form-data" id="profilePhotoForm" novalidate="novalidate">
                <div class="modal-header border-0 pb-0">
                    <h5 class="modal-title" id="profilePhotoModalLabel"><spring:message code="profile.photo.modal.title" /></h5>
                    <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="${confirmClose}"></button>
                </div>
                <div class="modal-body">
                    <div class="profile-modal__preview" id="profilePhotoPreview" data-preview-alt="${fn:escapeXml(photoAltPreview)}">
                        <c:choose>
                            <c:when test="${not empty loggedUser.profilePicture}">
                                <c:url var="avatarUrlModal" value="/images/${loggedUser.profilePicture.id}" />
                                <img src="${avatarUrlModal}" alt="${photoAltModalCurrent}" />
                            </c:when>
                            <c:otherwise>
                                <i class="bi bi-person-fill"></i>
                            </c:otherwise>
                        </c:choose>
                    </div>

                    <label for="profilePhotoInput" class="profile-upload-zone mb-2">
                        <i class="bi bi-cloud-arrow-up-fill profile-upload-zone__icon"></i>
                        <p class="profile-upload-zone__text">
                            <strong><spring:message code="profile.photo.choose" /></strong><br>
                            <span><spring:message code="profile.photo.hint" /></span>
                        </p>
                        <form:input path="picture" type="file" cssClass="form-control profile-upload-zone__input" accept="image/png,image/jpeg" id="profilePhotoInput" />
                        <form:errors path="picture" cssClass="profile-field__error" element="p" />
                    </label>

                    <div class="profile-upload-progress" id="profileUploadProgress">
                        <div class="profile-upload-progress__bar" id="profileUploadProgressBar"></div>
                    </div>
                </div>
                <div class="modal-footer border-0">
                    <button type="button" class="btn btn-custom btn-secondary-custom btn-md-custom" data-bs-dismiss="modal">
                        <spring:message code="profile.modal.cancel" />
                    </button>
                    <button type="submit" class="btn btn-custom btn-primary-custom btn-md-custom" id="profilePhotoSubmit">
                        <spring:message code="profile.modal.save" />
                    </button>
                </div>
            </form:form>
        </div>
    </div>
</div>

<%-- ===== MODAL: CAMBIAR CONTRASEÑA ===== --%>
<c:set var="passwordBindingResult" value="${requestScope['org.springframework.validation.BindingResult.changePasswordForm']}" />
<c:set var="passwordHasErrors" value="${passwordBindingResult != null and passwordBindingResult.errorCount > 0}" />

<div class="modal fade profile-modal" id="profilePasswordModal" tabindex="-1" aria-labelledby="profilePasswordModalLabel" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg rounded-4">
            <form:form modelAttribute="changePasswordForm" action="${passwordActionUrl}" method="post" novalidate="novalidate">
                <div class="modal-header border-0 pb-0">
                    <h5 class="modal-title" id="profilePasswordModalLabel"><spring:message code="profile.password.modal.title" /></h5>
                    <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="${confirmClose}"></button>
                </div>
                <div class="modal-body">
                    <paw:text-input id="cpw-current" path="currentPassword" label="${cpwCurrentLabel}" type="password" />
                    <paw:text-input id="cpw-new" path="newPassword" label="${cpwNewLabel}" type="password" passwordRules="${true}" maxlength="${100}" />
                    <paw:text-input id="cpw-confirm" path="confirmPassword" label="${cpwConfirmLabel}" type="password" matchInput="cpw-new" maxlength="${100}" />
                </div>
                <div class="modal-footer border-0">
                    <button type="button" class="btn btn-custom btn-secondary-custom btn-md-custom" data-bs-dismiss="modal">
                        <spring:message code="profile.modal.cancel" />
                    </button>
                    <button type="submit" class="btn btn-custom btn-primary-custom btn-md-custom">
                        <spring:message code="profile.modal.save" />
                    </button>
                </div>
            </form:form>
        </div>
    </div>
</div>

<script>
    (function () {
        // Inline edit toggle
        document.querySelectorAll('[data-inline-form]').forEach(function (formEl) {
            var inputs = formEl.querySelectorAll('input, select');
            var editBtn = formEl.querySelector('[data-inline-action="edit"]');
            var cancelBtn = formEl.querySelector('[data-inline-action="cancel"]');

            if (editBtn) {
                editBtn.addEventListener('click', function () {
                    formEl.classList.add('is-editing');
                    inputs.forEach(function (el) {
                        if (el.tagName === 'INPUT') {
                            el.removeAttribute('readonly');
                        } else if (el.tagName === 'SELECT') {
                            el.removeAttribute('disabled');
                        }
                        if (!el.hasAttribute('data-original-value')) {
                            el.setAttribute('data-original-value', el.value);
                        }
                    });
                    var firstInput = formEl.querySelector('input:not([type="hidden"]), select');
                    if (firstInput) firstInput.focus();
                });
            }

            if (cancelBtn) {
                cancelBtn.addEventListener('click', function () {
                    inputs.forEach(function (el) {
                        if (el.hasAttribute('data-original-value')) {
                            el.value = el.getAttribute('data-original-value');
                        }
                        if (el.tagName === 'INPUT') {
                            el.setAttribute('readonly', 'readonly');
                        } else if (el.tagName === 'SELECT') {
                            el.setAttribute('disabled', 'disabled');
                        }
                    });
                    formEl.classList.remove('is-editing');
                });
            }
        });

        // Photo preview
        var photoInput = document.getElementById('profilePhotoInput');
        var photoPreview = document.getElementById('profilePhotoPreview');
        if (photoInput && photoPreview) {
            photoInput.addEventListener('change', function () {
                var file = photoInput.files && photoInput.files[0];
                if (!file) return;
                var reader = new FileReader();
                reader.onload = function (e) {
                    var img = document.createElement('img');
                    img.src = e.target.result;
                    img.alt = photoPreview.dataset.previewAlt || '';
                    photoPreview.innerHTML = '';
                    photoPreview.appendChild(img);
                };
                reader.readAsDataURL(file);
            });
        }

        // Photo upload progress bar (visual)
        var photoForm = document.getElementById('profilePhotoForm');
        var progress = document.getElementById('profileUploadProgress');
        var progressBar = document.getElementById('profileUploadProgressBar');
        var submitBtn = document.getElementById('profilePhotoSubmit');
        if (photoForm && progress && progressBar && submitBtn) {
            photoForm.addEventListener('submit', function () {
                if (!photoInput || !photoInput.files || !photoInput.files[0]) return;
                submitBtn.disabled = true;
                progress.classList.add('is-active');
                var w = 0;
                var iv = setInterval(function () {
                    w = Math.min(90, w + 8);
                    progressBar.style.width = w + '%';
                    if (w >= 90) clearInterval(iv);
                }, 120);
            });
        }

        // Re-open modal if server-side validation errors came back via flash
        <c:if test="${pictureHasErrors}">
            new bootstrap.Modal(document.getElementById('profilePhotoModal')).show();
        </c:if>
        <c:if test="${passwordHasErrors}">
            new bootstrap.Modal(document.getElementById('profilePasswordModal')).show();
        </c:if>

        // When the user is redirected from the publish flow, scroll to the first missing
        // prerequisite and open its inline editor automatically.
        <c:if test="${publishIntent}">
            (function () {
                var first = document.querySelector('[data-publish-prereq]');
                if (!first) return;
                var section = first.closest('.publish-section');
                if (!section) return;

                section.scrollIntoView({ behavior: 'smooth', block: 'center' });

                var inlineForm = section.querySelector('[data-inline-form]');
                if (inlineForm) {
                    var editBtn = inlineForm.querySelector('[data-inline-action="edit"]');
                    if (editBtn) {
                        // Wait one tick so the scroll settles before focusing the field.
                        setTimeout(function () { editBtn.click(); }, 350);
                    }
                }
            }());
        </c:if>
    }());

    // ===== TIME WHEEL DRUMS =====
    (function () {
        var allWheels = Array.prototype.slice.call(document.querySelectorAll('[data-time-wheel]'));
        if (!allWheels.length) return;

        function pad(n) { return String(n).padStart(2, '0'); }

        function readSelects(wheelEl) {
            return {
                h: parseInt(wheelEl.querySelector('[data-wheel-field="hour"]').value, 10),
                m: parseInt(wheelEl.querySelector('[data-wheel-field="minute"]').value, 10),
                p: wheelEl.querySelector('[data-wheel-field="period"]').value
            };
        }

        function toMinutes(h12, m, p) {
            var h = h12 % 12;
            if (p === 'PM') h += 12;
            return h * 60 + m;
        }

        function pairedWheel(wheelEl) {
            var id = wheelEl.dataset.wheelId;
            if (id !== 'from' && id !== 'to') return null;
            var otherId = id === 'from' ? 'to' : 'from';
            return document.querySelector('[data-time-wheel][data-wheel-id="' + otherId + '"]');
        }

        // Compute the candidate state of the wheel after stepping `field` by `dir`.
        // Hour wraps 12-hour-clock style (period flips at the 11/12 boundary).
        // Minute is bounded. Period is bounded.
        function computeCandidate(wheelEl, field, dir) {
            var s = readSelects(wheelEl);
            if (field === 'period') {
                if (s.p === 'AM' && dir > 0) return { h: s.h, m: s.m, p: 'PM' };
                if (s.p === 'PM' && dir < 0) return { h: s.h, m: s.m, p: 'AM' };
                return null;
            }
            if (field === 'hour') {
                var h24 = (s.h % 12) + (s.p === 'PM' ? 12 : 0);
                var newH24 = ((h24 + dir) % 24 + 24) % 24;
                var h12 = (newH24 % 12 === 0) ? 12 : (newH24 % 12);
                var p = newH24 < 12 ? 'AM' : 'PM';
                return { h: h12, m: s.m, p: p };
            }
            if (field === 'minute') {
                var nm = s.m + dir;
                if (nm < 0 || nm > 59) return null;
                return { h: s.h, m: nm, p: s.p };
            }
            return null;
        }

        function constraintOk(wheelEl, candidate) {
            var other = pairedWheel(wheelEl);
            if (!other) return true;
            var candMin = toMinutes(candidate.h, candidate.m, candidate.p);
            var o = readSelects(other);
            var otherMin = toMinutes(o.h, o.m, o.p);
            return wheelEl.dataset.wheelId === 'from' ? candMin < otherMin : candMin > otherMin;
        }

        function applyState(wheelEl, state) {
            wheelEl.querySelector('[data-wheel-field="hour"]').value = state.h;
            wheelEl.querySelector('[data-wheel-field="minute"]').value = state.m;
            wheelEl.querySelector('[data-wheel-field="period"]').value = state.p;
        }

        function initWheel(wheelEl) {
            var hasTime = wheelEl.dataset.hasTime === 'true';
            var originalHasTime = hasTime;

            var selectH = wheelEl.querySelector('[data-wheel-field="hour"]');
            var selectM = wheelEl.querySelector('[data-wheel-field="minute"]');
            var selectP = wheelEl.querySelector('[data-wheel-field="period"]');
            var inlineForm = wheelEl.closest('[data-inline-form]');

            var savedH, savedM, savedP;
            var DRAG_PX = 18;

            function renderDrum(field) {
                var drum = wheelEl.querySelector('[data-drum="' + field + '"]');
                if (!drum) return;
                var valEl  = drum.querySelector('.profile-tw-drum__val');
                var prevEl = drum.querySelector('[data-ghost="prev"]');
                var nextEl = drum.querySelector('[data-ghost="next"]');
                if (!valEl) return;

                if (field === 'period') {
                    var cur = selectP.value;
                    valEl.textContent = cur;
                    valEl.classList.remove('profile-tw-drum__val--null');
                    var prevC = computeCandidate(wheelEl, 'period', -1);
                    var nextC = computeCandidate(wheelEl, 'period', 1);
                    if (prevEl) prevEl.textContent = (prevC && constraintOk(wheelEl, prevC)) ? prevC.p : '';
                    if (nextEl) nextEl.textContent = (nextC && constraintOk(wheelEl, nextC)) ? nextC.p : '';
                    return;
                }

                var isNull = !hasTime;
                var sel = field === 'hour' ? selectH : selectM;
                var curVal = isNull ? null : parseInt(sel.value, 10);
                var curTxt = isNull ? '--' : (field === 'minute' ? pad(curVal) : String(curVal));
                valEl.textContent = curTxt;
                valEl.classList.toggle('profile-tw-drum__val--null', isNull);
                if (isNull) {
                    if (prevEl) prevEl.textContent = '';
                    if (nextEl) nextEl.textContent = '';
                    return;
                }
                var prevC2 = computeCandidate(wheelEl, field, -1);
                var nextC2 = computeCandidate(wheelEl, field, 1);
                var prevOk = prevC2 && constraintOk(wheelEl, prevC2);
                var nextOk = nextC2 && constraintOk(wheelEl, nextC2);
                if (prevEl) prevEl.textContent = prevOk ? (field === 'minute' ? pad(prevC2.m) : String(prevC2.h)) : '';
                if (nextEl) nextEl.textContent = nextOk ? (field === 'minute' ? pad(nextC2.m) : String(nextC2.h)) : '';
            }

            function animateDrum(field, dir) {
                if (dir === 0) return;
                var drum = wheelEl.querySelector('[data-drum="' + field + '"]');
                if (!drum) return;
                var strip = drum.querySelector('.profile-tw-drum__strip');
                if (!strip) return;
                strip.classList.remove('anim-up', 'anim-down');
                void strip.offsetWidth;
                strip.classList.add(dir > 0 ? 'anim-up' : 'anim-down');
            }

            function renderAll() {
                renderDrum('hour');
                renderDrum('minute');
                renderDrum('period');
            }

            wheelEl.__rerender = renderAll;

            function step(field, dir) {
                var cand = computeCandidate(wheelEl, field, dir);
                if (!cand) return;
                if (!constraintOk(wheelEl, cand)) return;
                applyState(wheelEl, cand);
                hasTime = true;
                renderAll();
                animateDrum(field, dir);
                if (field === 'hour') animateDrum('period', dir);
                var other = pairedWheel(wheelEl);
                if (other && other.__rerender) other.__rerender();
            }

            ['hour', 'minute', 'period'].forEach(function (field) {
                var drum = wheelEl.querySelector('[data-drum="' + field + '"]');
                if (!drum) return;
                var face = drum.querySelector('.profile-tw-drum__face');
                var dragState = null;

                drum.querySelector('.profile-tw-drum__btn--up').addEventListener('click', function () { step(field, 1); });
                drum.querySelector('.profile-tw-drum__btn--down').addEventListener('click', function () { step(field, -1); });

                face.addEventListener('pointerdown', function (e) {
                    if (!inlineForm || !inlineForm.classList.contains('is-editing')) return;
                    e.preventDefault();
                    dragState = { lastY: e.clientY, accum: 0 };
                    face.setPointerCapture(e.pointerId);
                    face.classList.add('is-dragging');
                });

                face.addEventListener('pointermove', function (e) {
                    if (!dragState) return;
                    var dy = e.clientY - dragState.lastY;
                    dragState.lastY = e.clientY;
                    dragState.accum += dy;
                    while (dragState.accum >= DRAG_PX)  { step(field, -1); dragState.accum -= DRAG_PX; }
                    while (dragState.accum <= -DRAG_PX) { step(field,  1); dragState.accum += DRAG_PX; }
                });

                ['pointerup', 'pointercancel'].forEach(function (evt) {
                    face.addEventListener(evt, function () {
                        dragState = null;
                        face.classList.remove('is-dragging');
                    });
                });
            });

            if (inlineForm) {
                var editBtn   = inlineForm.querySelector('[data-inline-action="edit"]');
                var cancelBtn = inlineForm.querySelector('[data-inline-action="cancel"]');
                if (editBtn) {
                    editBtn.addEventListener('click', function () {
                        savedH = selectH.value;
                        savedM = selectM.value;
                        savedP = selectP ? selectP.value : 'AM';
                    });
                }
                if (cancelBtn) {
                    cancelBtn.addEventListener('click', function () {
                        hasTime = originalHasTime;
                        if (savedH !== undefined) selectH.value = savedH;
                        if (savedM !== undefined) selectM.value = savedM;
                        if (savedP !== undefined && selectP) selectP.value = savedP;
                        setTimeout(function () {
                            renderAll();
                            var other = pairedWheel(wheelEl);
                            if (other && other.__rerender) other.__rerender();
                        }, 0);
                    });
                }
            }

            renderAll();
        }

        allWheels.forEach(initWheel);
    }());
</script>

<paw:footer></paw:footer>

</body>
</html>
