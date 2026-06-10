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
<c:url var="pickupSpotAddActionUrl" value="/profile/pickup-spots" />
<c:url var="cbuActionUrl" value="/profile/cbu" />
<c:url var="deactivateActionUrl" value="/profile/deactivate" />

<spring:message code="profile.title" var="pageTitle" />
<spring:message code="profile.subtitle" var="pageSubtitle" />
<spring:message code="profile.photo.change" var="photoChangeLabel" />
<spring:message code="profile.cbu.placeholder" var="cbuPlaceholder" />
<spring:message code="profile.password.current" var="cpwCurrentLabel" />
<spring:message code="profile.password.new" var="cpwNewLabel" />
<spring:message code="profile.password.confirm" var="cpwConfirmLabel" />
<spring:message code="profile.photo.alt.current" var="photoAltCurrent" />
<spring:message code="profile.photo.alt.modalCurrent" var="photoAltModalCurrent" />
<spring:message code="profile.photo.alt.preview" var="photoAltPreview" />
<spring:message code="validation.profile.picture.size" var="photoSizeErrorMsg" />
<spring:message code="profile.action.edit" var="actionEdit" />
<spring:message code="profile.action.cancel" var="actionCancel" />
<spring:message code="profile.action.confirm" var="actionConfirm" />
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
        <c:if test="${pickupSpotAdded}">
            <span class="d-none rts-flash" data-type="success"><spring:message code="profile.flash.pickupSpotAdded" /></span>
        </c:if>
        <c:if test="${pickupSpotUpdated}">
            <span class="d-none rts-flash" data-type="success"><spring:message code="profile.flash.pickupSpotUpdated" /></span>
        </c:if>
        <c:if test="${pickupSpotRemoved}">
            <span class="d-none rts-flash" data-type="success"><spring:message code="profile.flash.pickupSpotRemoved" /></span>
        </c:if>
        <c:if test="${pickupSpotInUse}">
            <span class="d-none rts-flash" data-type="error"><spring:message code="profile.pickupSpots.inUse" /></span>
        </c:if>
        <c:if test="${pickupSpotEditError}">
            <span class="d-none rts-flash" data-type="error"><spring:message code="profile.flash.pickupSpotEditError" /></span>
        </c:if>
        <c:if test="${cbuSuccess}">
            <span class="d-none rts-flash" data-type="success"><spring:message code="profile.flash.cbuUpdated" /></span>
        </c:if>

        <div class="publish-form">

            <div>
                <paw:h1 text="${pageTitle}" cssClass="publish-hero__title mb-2" />
            </div>

            <c:set var="pickupSpotsMissing" value="${missingPublishPickupSpots}" />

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
                            <c:when test="${loggedUser.profilePictureId != null}">
                                <c:url var="avatarUrl" value="/images/${loggedUser.profilePictureId}" />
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
            <c:set var="cbuHasErrors"          value="${requestScope['org.springframework.validation.BindingResult.updateCbuForm'].errorCount > 0}" />

            <spring:message code="profile.personal.title"       var="personalTitle" />
            <spring:message code="profile.personal.description" var="personalDescription" />
            <spring:message code="profile.pickupSpots.title"       var="pickupSpotsTitle" />
            <spring:message code="profile.pickupSpots.description" var="pickupSpotsDescription" />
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

            <%-- ===== PUNTOS DE RETIRO (catálogo del usuario) ===== --%>
            <c:set var="pickupSpotsSectionClass" value="${pickupSpotsMissing ? 'profile-section--needs-attention' : ''}" />
            <spring:message code="profile.pickupSpots.add"    var="pickupSpotAddLabel" />
            <spring:message code="profile.pickupSpots.edit"   var="pickupSpotEditLabel" />
            <spring:message code="profile.pickupSpots.remove" var="pickupSpotRemoveLabel" />
            <spring:message code="profile.pickupSpots.empty"  var="pickupSpotsEmptyLabel" />
            <%-- Declared at top level so they're visible both in the form-section body (add card) and
                 the per-spot edit modals below. --%>
            <spring:message code="profile.pickupSpots.description.label" var="spotDescLabel" />
            <spring:message code="product.pickupSpots.descPlaceholder" var="spotDescPlaceholder" />
            <spring:message code="NotBlank" var="spotDescRequired" />
            <spring:message code="profile.pickupSpots.from.label" var="spotFromLabel" />
            <spring:message code="profile.pickupSpots.to.label" var="spotToLabel" />
            <spring:message code="profile.modal.cancel" var="modalCancel" />
            <spring:message code="profile.modal.save" var="modalSave" />
            <c:set var="pickupSpotAddBindingResult" value="${requestScope['org.springframework.validation.BindingResult.pickupSpotForm']}" />
            <c:set var="pickupSpotAddHasErrors" value="${pickupSpotAddError or (pickupSpotAddBindingResult != null and pickupSpotAddBindingResult.errorCount > 0)}" />
            <paw:form-section title="${pickupSpotsTitle}" description="${pickupSpotsDescription}" cssClass="${pickupSpotsSectionClass}">
                <c:if test="${pickupSpotsMissing}">
                    <div class="profile-publish-flag" data-publish-prereq="PICKUP_SPOTS">
                        <i class="bi bi-exclamation-circle-fill"></i>
                        <span><spring:message code="profile.publishGate.flag.required" /></span>
                    </div>
                </c:if>

                <c:choose>
                    <c:when test="${empty pickupSpots}">
                        <p class="pickup-spot-list__empty"><c:out value="${pickupSpotsEmptyLabel}" /></p>
                    </c:when>
                    <c:otherwise>
                        <ul class="pickup-spot-list">
                            <c:forEach var="spot" items="${pickupSpots}">
                                <li class="pickup-spot-list__item">
                                    <div class="pickup-spot-list__info">
                                        <span class="pickup-spot-list__desc"><c:out value="${spot.description}" /></span>
                                        <span class="pickup-spot-list__schedule">
                                            <i class="bi bi-clock" aria-hidden="true"></i>
                                            <spring:message code="product.pickupSpots.schedule">
                                                <spring:argument value="${spot.availabilityFrom}" />
                                                <spring:argument value="${spot.availabilityTo}" />
                                            </spring:message>
                                        </span>
                                    </div>
                                    <div class="pickup-spot-list__actions">
                                        <button type="button" class="profile-icon-btn profile-icon-btn--edit"
                                                data-bs-toggle="modal" data-bs-target="#pickupSpotEditModal-${spot.id}"
                                                aria-label="${pickupSpotEditLabel}" title="${pickupSpotEditLabel}"><i class="bi bi-pencil"></i></button>
                                        <c:url var="spotDeleteUrl" value="/profile/pickup-spots/${spot.id}/delete" />
                                        <form action="${spotDeleteUrl}" method="post" id="pickup-spot-delete-${spot.id}" class="pickup-spot-delete-form">
                                            <button type="button" class="profile-icon-btn profile-icon-btn--cancel"
                                                    data-spot-delete
                                                    data-spot-id="${spot.id}"
                                                    data-spot-desc="${fn:escapeXml(spot.description)}"
                                                    aria-label="${pickupSpotRemoveLabel}" title="${pickupSpotRemoveLabel}"><i class="bi bi-trash"></i></button>
                                        </form>
                                    </div>
                                </li>
                            </c:forEach>
                        </ul>
                    </c:otherwise>
                </c:choose>

                <%-- Inline "add pickup spot" — same look/interaction as the new-spot row on publish/edit:
                     the button reveals a card with description + slot-machine time pickers. --%>
                <button type="button" id="pickup-spot-add-toggle"
                        class="btn btn-custom btn-outline-custom btn-md-custom mt-3${pickupSpotAddHasErrors ? ' d-none' : ''}">
                    <i class="bi bi-plus-lg"></i> <c:out value="${pickupSpotAddLabel}" />
                </button>

                <form:form modelAttribute="pickupSpotForm" action="${pickupSpotAddActionUrl}" method="post"
                           id="pickup-spot-add-card"
                           cssClass="new-spot-row mt-3${pickupSpotAddHasErrors ? '' : ' d-none'}"
                           novalidate="novalidate">
                    <form:input path="description" id="ps-add-desc" maxlength="200"
                                cssClass="form-control publish-field__control new-spot-row__desc"
                                cssErrorClass="form-control publish-field__control publish-field__control--error new-spot-row__desc"
                                placeholder="${spotDescPlaceholder}" />
                    <form:errors path="description" cssClass="publish-field__error" element="p" />
                    <div class="new-spot-row__bottom">
                        <div class="profile-time-range" data-time-wheel-group>
                            <div class="profile-time-range__group">
                                <span class="profile-time-range__caption"><c:out value="${spotFromLabel}" /></span>
                                <paw:time-wheel wheelId="from" mode="time-input" hasTime="${not empty pickupSpotForm.availabilityFrom}">
                                    <form:input path="availabilityFrom" id="ps-add-from" type="time" cssClass="profile-tw-select"
                                                data-wheel-time-input="true" aria-label="${spotFromLabel}" />
                                </paw:time-wheel>
                            </div>
                            <div class="profile-time-range__divider" aria-hidden="true">
                                <span class="profile-time-range__caption">&nbsp;</span>
                                <span class="profile-time-range__arrow">→</span>
                            </div>
                            <div class="profile-time-range__group">
                                <span class="profile-time-range__caption"><c:out value="${spotToLabel}" /></span>
                                <paw:time-wheel wheelId="to" mode="time-input" hasTime="${not empty pickupSpotForm.availabilityTo}">
                                    <form:input path="availabilityTo" id="ps-add-to" type="time" cssClass="profile-tw-select"
                                                data-wheel-time-input="true" aria-label="${spotToLabel}" />
                                </paw:time-wheel>
                            </div>
                        </div>
                        <div class="new-spot-row__actions">
                            <button type="button" class="btn btn-custom btn-secondary-custom btn-md-custom" id="pickup-spot-add-cancel"><c:out value="${modalCancel}" /></button>
                            <button type="submit" class="btn btn-custom btn-primary-custom btn-md-custom"><c:out value="${modalSave}" /></button>
                        </div>
                    </div>
                    <form:errors path="availabilityFrom" cssClass="publish-field__error" element="p" />
                    <form:errors path="availabilityTo" cssClass="publish-field__error" element="p" />
                </form:form>
            </paw:form-section>

            <%-- ===== CBU (optional; only needed when a publication offers bank transfer) ===== --%>
            <paw:form-section title="${cbuTitle}" description="${cbuDescription}">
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

<%-- ===== MODALES: PUNTOS DE RETIRO (edición / borrado) ===== --%>
<%-- (El alta es una tarjeta inline en la sección de arriba, igual que publish/edit — sin modal.) --%>
<spring:message code="profile.pickupSpots.edit" var="pickupSpotEditTitle" />

<%-- Edit pickup spot — one modal per spot, pre-filled with the server values so each time-wheel
     initialises with the right value (a shared JS-populated modal can't drive the wheel). Plain
     <form> (CSRF disabled); validation errors come back as a flash. --%>
<c:forEach var="spot" items="${pickupSpots}">
    <c:url var="spotEditUrl" value="/profile/pickup-spots/${spot.id}/edit" />
    <div class="modal fade profile-modal" id="pickupSpotEditModal-${spot.id}" tabindex="-1" aria-hidden="true">
        <div class="modal-dialog modal-dialog-centered">
            <div class="modal-content border-0 shadow-lg rounded-4">
                <form action="${spotEditUrl}" method="post" novalidate="novalidate" data-pickup-spot-edit-form>
                    <div class="modal-header border-0 pb-0">
                        <h5 class="modal-title"><c:out value="${pickupSpotEditTitle}" /></h5>
                        <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="${confirmClose}"></button>
                    </div>
                    <div class="modal-body">
                        <div class="publish-field">
                            <label class="form-label publish-field__label" for="ps-edit-desc-${spot.id}"><c:out value="${spotDescLabel}" /></label>
                            <input type="text" id="ps-edit-desc-${spot.id}" name="description" maxlength="200"
                                   value="<c:out value='${spot.description}'/>"
                                   placeholder="<c:out value='${spotDescPlaceholder}'/>"
                                   class="form-control publish-field__control" data-pickup-spot-desc />
                            <p class="publish-field__error is-hidden" data-pickup-spot-desc-error><c:out value="${spotDescRequired}" /></p>
                        </div>
                        <div class="profile-time-range mt-3" data-time-wheel-group>
                            <div class="profile-time-range__group">
                                <span class="profile-time-range__caption"><c:out value="${spotFromLabel}" /></span>
                                <paw:time-wheel wheelId="from" mode="time-input" hasTime="${not empty spot.availabilityFrom}">
                                    <input type="time" data-wheel-time-input name="availabilityFrom" value="${spot.availabilityFrom}"
                                           class="profile-tw-select" aria-label="${fn:escapeXml(spotFromLabel)}" />
                                </paw:time-wheel>
                            </div>
                            <div class="profile-time-range__divider" aria-hidden="true">
                                <span class="profile-time-range__caption">&nbsp;</span>
                                <span class="profile-time-range__arrow">→</span>
                            </div>
                            <div class="profile-time-range__group">
                                <span class="profile-time-range__caption"><c:out value="${spotToLabel}" /></span>
                                <paw:time-wheel wheelId="to" mode="time-input" hasTime="${not empty spot.availabilityTo}">
                                    <input type="time" data-wheel-time-input name="availabilityTo" value="${spot.availabilityTo}"
                                           class="profile-tw-select" aria-label="${fn:escapeXml(spotToLabel)}" />
                                </paw:time-wheel>
                            </div>
                        </div>
                    </div>
                    <div class="modal-footer border-0">
                        <button type="button" class="btn btn-custom btn-secondary-custom btn-md-custom" data-bs-dismiss="modal"><c:out value="${modalCancel}" /></button>
                        <button type="submit" class="btn btn-custom btn-primary-custom btn-md-custom"><c:out value="${modalSave}" /></button>
                    </div>
                </form>
            </div>
        </div>
    </div>
</c:forEach>

<%-- Delete confirmation (terminal action — cátedra requires a confirm modal) --%>
<spring:message code="profile.pickupSpots.delete.title"   var="pickupSpotDeleteTitle" />
<spring:message code="profile.pickupSpots.delete.confirm" var="pickupSpotDeleteConfirm" />
<paw:confirm-modal modalId="pickupSpotDeleteModal"
                   title="${pickupSpotDeleteTitle}"
                   confirmText="${pickupSpotDeleteConfirm}"
                   cancelText="${modalCancel}" />

<script>
(function () {
    // Delete confirmation: the trash button picks which hidden per-row form to submit.
    var deleteBodyTemplate = "<spring:message code='profile.pickupSpots.delete.confirmBody' javaScriptEscape='true'/>";
    var delModalEl   = document.getElementById('pickupSpotDeleteModal');
    var delBody      = document.getElementById('pickupSpotDeleteModal-body');
    var delConfirm   = document.getElementById('pickupSpotDeleteModal-confirm-btn');
    var delIconBg    = document.getElementById('pickupSpotDeleteModal-icon-bg');
    var delIconEl    = document.getElementById('pickupSpotDeleteModal-icon');
    var pendingForm  = null;

    // Style the confirm-modal as a destructive action (same convention as the my-listings
    // "delete product" modal). Done once: a bare confirm-modal renders an empty icon circle.
    if (delModalEl) {
        if (delIconBg) delIconBg.classList.add('modal-icon-bg--danger');
        if (delIconEl) delIconEl.className = 'bi bi-trash modal-icon--danger';
        if (delConfirm) {
            delConfirm.classList.remove('btn-primary-custom');
            delConfirm.classList.add('btn-danger-custom');
        }
        // Reuse a single Modal instance — re-instantiating per click stacks backdrops.
        var bsDeleteModal = bootstrap.Modal.getOrCreateInstance(delModalEl);

        document.querySelectorAll('[data-spot-delete]').forEach(function (btn) {
            btn.addEventListener('click', function () {
                pendingForm = document.getElementById('pickup-spot-delete-' + btn.dataset.spotId);
                if (delBody) delBody.textContent = deleteBodyTemplate.replace('{0}', btn.dataset.spotDesc || '');
                bsDeleteModal.show();
            });
        });
        if (delConfirm) {
            delConfirm.addEventListener('click', function () {
                if (pendingForm) pendingForm.submit();
            });
        }
    }

    // Inline "add pickup spot" card: the button reveals it (and hides itself); cancel reverts.
    var addToggle = document.getElementById('pickup-spot-add-toggle');
    var addCard   = document.getElementById('pickup-spot-add-card');
    var addCancel = document.getElementById('pickup-spot-add-cancel');

    function showAddCard() {
        if (addCard) addCard.classList.remove('d-none');
        if (addToggle) addToggle.classList.add('d-none');
        var firstField = addCard ? addCard.querySelector('#ps-add-desc') : null;
        if (firstField) firstField.focus();
    }
    function hideAddCard() {
        if (addCard) addCard.classList.add('d-none');
        if (addToggle) addToggle.classList.remove('d-none');
    }
    if (addToggle) addToggle.addEventListener('click', showAddCard);
    if (addCancel) addCancel.addEventListener('click', hideAddCard);

    // Edit pickup spot: client-side guard so a blank description keeps the modal open with an inline
    // error instead of submitting, closing the modal and bouncing back a generic flash. The server's
    // @Valid on PickupSpotForm stays the authority (backstop if JS is bypassed). Description is the
    // only field that can be empty here — the time-wheel always supplies from/to.
    document.querySelectorAll('[data-pickup-spot-edit-form]').forEach(function (form) {
        var desc  = form.querySelector('[data-pickup-spot-desc]');
        var error = form.querySelector('[data-pickup-spot-desc-error]');
        if (!desc) return;

        form.addEventListener('submit', function (e) {
            if (desc.value.trim() === '') {
                e.preventDefault();
                if (error) error.classList.remove('is-hidden');
                desc.classList.add('publish-field__control--error');
                desc.focus();
            }
        });
        desc.addEventListener('input', function () {
            if (error) error.classList.add('is-hidden');
            desc.classList.remove('publish-field__control--error');
        });
    });
}());
</script>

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
                            <c:when test="${loggedUser.profilePictureId != null}">
                                <c:url var="avatarUrlModal" value="/images/${loggedUser.profilePictureId}" />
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
                    <p id="profilePhotoSizeError" class="profile-field__error is-hidden"><c:out value="${photoSizeErrorMsg}" /></p>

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
                    <paw:text-input id="cpw-current" path="currentPassword" label="${cpwCurrentLabel}" type="password" autocomplete="current-password" />
                    <paw:text-input id="cpw-new" path="newPassword" label="${cpwNewLabel}" type="password" passwordRules="${true}" autocomplete="new-password" maxlength="${100}" />
                    <paw:text-input id="cpw-confirm" path="confirmPassword" label="${cpwConfirmLabel}" type="password" matchInput="cpw-new" autocomplete="new-password" maxlength="${100}" />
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

        // Photo: client-side size guard (first line, mirrors the payment-proof flow) + preview.
        var photoInput = document.getElementById('profilePhotoInput');
        var photoPreview = document.getElementById('profilePhotoPreview');
        var photoSizeError = document.getElementById('profilePhotoSizeError');
        var PHOTO_MAX_SIZE_BYTES = 10 * 1024 * 1024;

        function setPhotoSizeError(show) {
            if (photoSizeError) { photoSizeError.classList.toggle('is-hidden', !show); }
        }

        function isPhotoOversized() {
            var f = photoInput && photoInput.files && photoInput.files[0];
            return !!(f && f.size > PHOTO_MAX_SIZE_BYTES);
        }

        // Save button: disabled unless a valid (present, not too large) photo is selected.
        // Convenience UX only — @ValidProfilePicture is the real gate.
        var submitBtn = document.getElementById('profilePhotoSubmit');
        function updatePhotoSaveButton() {
            var f = photoInput && photoInput.files && photoInput.files[0];
            if (submitBtn) { submitBtn.disabled = !(f && f.size <= PHOTO_MAX_SIZE_BYTES); }
        }
        updatePhotoSaveButton();

        if (photoInput && photoPreview) {
            photoInput.addEventListener('change', function () {
                var file = photoInput.files && photoInput.files[0];
                if (!file) { setPhotoSizeError(false); updatePhotoSaveButton(); return; }
                // Block the too-large file BEFORE the heavy FileReader preview, and clear the
                // selection so it can't be submitted. The server-side @ValidProfilePicture +
                // multipartResolver (→ 413) are the real gates; this is the friendly first line.
                if (file.size > PHOTO_MAX_SIZE_BYTES) {
                    setPhotoSizeError(true);
                    photoInput.value = '';
                    updatePhotoSaveButton();
                    return;
                }
                setPhotoSizeError(false);
                updatePhotoSaveButton();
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
        if (photoForm && progress && progressBar && submitBtn) {
            photoForm.addEventListener('submit', function (e) {
                if (!photoInput || !photoInput.files || !photoInput.files[0]) return;
                if (isPhotoOversized()) {
                    e.preventDefault();
                    setPhotoSizeError(true);
                    return;
                }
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

</script>

<paw:footer></paw:footer>

</body>
</html>
