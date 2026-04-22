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

<!DOCTYPE html>
<html>
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <title><c:out value="${pageTitle}" /> — Rent The Slopes</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/styles.css" />
    <link rel="stylesheet" href="${profileCssUrl}" />
</head>
<body class="page-bg publish-page">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js"></script>

<paw:navbar />

<div class="container">

    <section class="section-secondary">

        <main class="publish-layout">

        <c:if test="${photoSuccess}">
            <div class="profile-flash"><i class="bi bi-check-circle"></i><spring:message code="profile.flash.photoUpdated" /></div>
        </c:if>
        <c:if test="${passwordSuccess}">
            <div class="profile-flash"><i class="bi bi-check-circle"></i><spring:message code="profile.flash.passwordUpdated" /></div>
        </c:if>
        <c:if test="${nameSuccess}">
            <div class="profile-flash"><i class="bi bi-check-circle"></i><spring:message code="profile.flash.nameUpdated" /></div>
        </c:if>
        <c:if test="${surnameSuccess}">
            <div class="profile-flash"><i class="bi bi-check-circle"></i><spring:message code="profile.flash.surnameUpdated" /></div>
        </c:if>
        <c:if test="${addressSuccess}">
            <div class="profile-flash"><i class="bi bi-check-circle"></i><spring:message code="profile.flash.addressUpdated" /></div>
        </c:if>
        <c:if test="${availabilitySuccess}">
            <div class="profile-flash"><i class="bi bi-check-circle"></i><spring:message code="profile.flash.availabilityUpdated" /></div>
        </c:if>
        <c:if test="${cbuSuccess}">
            <div class="profile-flash"><i class="bi bi-check-circle"></i><spring:message code="profile.flash.cbuUpdated" /></div>
        </c:if>

        <div class="publish-form">

            <div>
                <paw:h1 text="${pageTitle}" cssClass="publish-hero__title mb-2" />
            </div>

            <%-- ===== HEADER CARD ===== --%>
            <section class="publish-section surface-card profile-identity-card">
                <div class="profile-header">
                    <button type="button"
                            class="profile-avatar"
                            data-bs-toggle="modal"
                            data-bs-target="#profilePhotoModal"
                            aria-label="${photoChangeLabel}">
                        <c:choose>
                            <c:when test="${not empty loggedUser.profilePictureId}">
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
                            <c:out value="${loggedUser.name}" />&nbsp;<c:out value="${loggedUser.surname}" />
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
                                   data-inline-form="name">
                            <div class="profile-inline-field">
                                <form:input path="name" cssClass="form-control publish-field__control" readonly="${not nameHasErrors}" data-original-value="${fn:escapeXml(loggedUser.name)}" />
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
                                   data-inline-form="surname">
                            <div class="profile-inline-field">
                                <form:input path="surname" cssClass="form-control publish-field__control" readonly="${not surnameHasErrors}" data-original-value="${fn:escapeXml(loggedUser.surname)}" />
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
            <paw:form-section title="${addressTitle}" description="${addressDescription}">
                <div class="profile-field">
                    <div class="profile-field__body">
                        <div class="profile-field__label"><spring:message code="profile.address.label" /></div>
                        <form:form modelAttribute="updateAddressForm" action="${addressActionUrl}" method="post"
                                   cssClass="profile-inline-form${addressHasErrors ? ' is-editing' : ''}"
                                   data-inline-form="address">
                            <div class="profile-inline-field">
                                <form:input path="address" cssClass="form-control publish-field__control" readonly="${not addressHasErrors}"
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
            <paw:form-section title="${availabilityTitle}" description="${availabilityDescription}">
                <div class="profile-field">
                    <div class="profile-field__body">
                        <div class="profile-field__label"><spring:message code="profile.availability.label" /></div>
                        <c:set var="hasAvailability" value="${not empty loggedUser.availabilityTime}" />
                        <form:form modelAttribute="updateAvailabilityForm" action="${availabilityActionUrl}" method="post"
                                   cssClass="profile-inline-form${availabilityHasErrors ? ' is-editing' : ''}"
                                   data-inline-form="availability">
                        <div class="profile-time-wheel" data-time-wheel data-has-time="${hasAvailability}">

                            <%-- Drum: Hora --%>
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

                            <%-- Drum: Minuto --%>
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

                            <%-- Drum: Period --%>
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

                            <%-- Selects ocultos para binding Spring MVC --%>
                            <form:select path="period" cssClass="profile-tw-select" disabled="${not availabilityHasErrors}" data-wheel-field="period">
                                <form:option value="AM">AM</form:option>
                                <form:option value="PM">PM</form:option>
                            </form:select>
                            <form:select path="hour" cssClass="profile-tw-select" disabled="${not availabilityHasErrors}" data-wheel-field="hour">
                                <c:forEach var="h" begin="1" end="12">
                                    <form:option value="${h}">${h}</form:option>
                                </c:forEach>
                            </form:select>
                            <form:select path="minute" cssClass="profile-tw-select" disabled="${not availabilityHasErrors}" data-wheel-field="minute">
                                <c:forEach var="m" begin="0" end="59">
                                    <fmt:formatNumber var="mm" value="${m}" minIntegerDigits="2" />
                                    <form:option value="${m}">${mm}</form:option>
                                </c:forEach>
                            </form:select>
                        </div>

                        <div class="profile-inline-form__actions ms-2">
                            <button type="button" class="profile-icon-btn profile-icon-btn--edit" data-inline-action="edit" aria-label="${actionEdit}"><i class="bi bi-pencil"></i></button>
                            <button type="button" class="profile-icon-btn profile-icon-btn--cancel" data-inline-action="cancel" aria-label="${actionCancel}"><i class="bi bi-x-lg"></i></button>
                            <button type="submit" class="profile-icon-btn profile-icon-btn--confirm" aria-label="${actionConfirm}"><i class="bi bi-check-lg"></i></button>
                        </div>
                        <form:errors path="hour"   cssClass="profile-field__error" element="p" />
                        <form:errors path="minute" cssClass="profile-field__error" element="p" />
                        <form:errors path="period" cssClass="profile-field__error" element="p" />
                    </form:form>
                </div>
            </div>
            </paw:form-section>

            <%-- ===== CBU ===== --%>
            <paw:form-section title="${cbuTitle}" description="${cbuDescription}">
                <div class="profile-field">
                    <div class="profile-field__body">
                        <div class="profile-field__label"><spring:message code="profile.cbu.label" /></div>
                        <form:form modelAttribute="updateCbuForm" action="${cbuActionUrl}" method="post"
                                   cssClass="profile-inline-form${cbuHasErrors ? ' is-editing' : ''}"
                                   data-inline-form="cbu">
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

        </div>

        </main>
    </section>
</div>

<%-- ===== MODAL: FOTO DE PERFIL ===== --%>
<c:set var="pictureBindingResult" value="${requestScope['org.springframework.validation.BindingResult.updatePictureForm']}" />
<c:set var="pictureHasErrors" value="${pictureBindingResult != null and pictureBindingResult.errorCount > 0}" />

<div class="modal fade profile-modal" id="profilePhotoModal" tabindex="-1" aria-labelledby="profilePhotoModalLabel" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg rounded-4">
            <form:form modelAttribute="updatePictureForm" action="${photoActionUrl}" method="post" enctype="multipart/form-data" id="profilePhotoForm">
                <div class="modal-header border-0 pb-0">
                    <h5 class="modal-title" id="profilePhotoModalLabel"><spring:message code="profile.photo.modal.title" /></h5>
                    <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
                </div>
                <div class="modal-body">
                    <div class="profile-modal__preview" id="profilePhotoPreview">
                        <c:choose>
                            <c:when test="${not empty loggedUser.profilePictureId}">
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
            <form:form modelAttribute="changePasswordForm" action="${passwordActionUrl}" method="post">
                <div class="modal-header border-0 pb-0">
                    <h5 class="modal-title" id="profilePasswordModalLabel"><spring:message code="profile.password.modal.title" /></h5>
                    <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
                </div>
                <div class="modal-body">
                    <paw:text-input id="cpw-current" path="currentPassword" label="${cpwCurrentLabel}" type="password" />
                    <paw:text-input id="cpw-new" path="newPassword" label="${cpwNewLabel}" type="password" />
                    <paw:text-input id="cpw-confirm" path="confirmPassword" label="${cpwConfirmLabel}" type="password" />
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
                    img.alt = '${fn:escapeXml(photoAltPreview)}';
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
    }());

    // ===== TIME WHEEL DRUMS =====
    (function () {
        var wheelEl = document.querySelector('[data-time-wheel]');
        if (!wheelEl) return;

        var hasTime = wheelEl.dataset.hasTime === 'true';
        var originalHasTime = hasTime;

        var selectH = wheelEl.querySelector('[data-wheel-field="hour"]');
        var selectM = wheelEl.querySelector('[data-wheel-field="minute"]');
        var selectP = wheelEl.querySelector('[data-wheel-field="period"]');
        var inlineForm = wheelEl.closest('[data-inline-form]');

        var savedH, savedM, savedP;
        var DRAG_PX = 18;

        function pad(n) { return String(n).padStart(2, '0'); }

        function renderDrum(field, dir) {
            var drum = wheelEl.querySelector('[data-drum="' + field + '"]');
            if (!drum) return;
            var strip  = drum.querySelector('.profile-tw-drum__strip');
            var valEl  = drum.querySelector('.profile-tw-drum__val');
            var prevEl = drum.querySelector('[data-ghost="prev"]');
            var nextEl = drum.querySelector('[data-ghost="next"]');
            if (!valEl) return;

            if (field === 'period') {
                var cur = selectP ? selectP.value : 'AM';
                valEl.textContent = cur;
                valEl.classList.remove('profile-tw-drum__val--null');
                // Bounded: AM tiene PM debajo, PM tiene AM arriba
                if (prevEl) prevEl.textContent = cur === 'PM' ? 'AM' : '';
                if (nextEl) nextEl.textContent = cur === 'AM' ? 'PM' : '';
            } else {
                var sel = field === 'hour' ? selectH : selectM;
                var min = field === 'hour' ? 1 : 0;
                var max = field === 'hour' ? 12 : 59;
                var isNull = !hasTime;
                var curVal = isNull ? null : parseInt(sel.value, 10);
                var curTxt = isNull ? '--' : (field === 'minute' ? pad(curVal) : String(curVal));
                valEl.textContent = curTxt;
                valEl.classList.toggle('profile-tw-drum__val--null', isNull);
                if (prevEl) prevEl.textContent = (isNull || curVal <= min) ? '' : (field === 'minute' ? pad(curVal - 1) : String(curVal - 1));
                if (nextEl) nextEl.textContent = (isNull || curVal >= max) ? '' : (field === 'minute' ? pad(curVal + 1) : String(curVal + 1));
            }

            // Toda la tira se desliza en la dirección correcta
            if (strip && dir !== 0) {
                strip.classList.remove('anim-up', 'anim-down');
                void strip.offsetWidth;
                strip.classList.add(dir > 0 ? 'anim-up' : 'anim-down');
            }
        }

        function step(field, dir) {
            if (field === 'period') {
                var curP = selectP ? selectP.value : 'AM';
                if (curP === 'AM' && dir < 0) return;
                if (curP === 'PM' && dir > 0) return;
                if (selectP) selectP.value = curP === 'AM' ? 'PM' : 'AM';
                renderDrum('period', dir);
                return;
            }
            var sel = field === 'hour' ? selectH : selectM;
            var min = field === 'hour' ? 1 : 0;
            var max = field === 'hour' ? 12 : 59;
            var cur = parseInt(sel.value, 10);
            var next = cur + dir;
            if (next > max || next < min) return; // acotado, no wrappea
            sel.value = next;
            if (!hasTime) {
                hasTime = true;
                renderDrum(field === 'hour' ? 'minute' : 'hour', 0);
            }
            renderDrum(field, dir);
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
                        renderDrum('hour', 0);
                        renderDrum('minute', 0);
                        renderDrum('period', 0);
                    }, 0);
                });
            }
        }

        renderDrum('hour', 0);
        renderDrum('minute', 0);
        renderDrum('period', 0);
    }());
</script>

<paw:footer></paw:footer>

</body>
</html>
