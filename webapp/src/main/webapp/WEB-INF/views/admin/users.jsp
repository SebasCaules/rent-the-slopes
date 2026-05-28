<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="form"   uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<spring:message code="admin.users.title"                var="pageTitle"/>
<spring:message code="admin.users.subtitle"             var="pageSubtitle"/>
<spring:message code="admin.users.search.placeholder"   var="searchPlaceholder"/>
<spring:message code="admin.users.search.button"        var="searchButton"/>
<spring:message code="admin.users.empty"                       var="emptyLabel"/>
<spring:message code="admin.users.empty.title"                 var="emptyTitle"/>
<spring:message code="admin.users.empty.description"           var="emptyDescription"/>
<spring:message code="admin.users.empty.searched.description"  arguments="${query}" var="emptySearchedDescription"/>
<spring:message code="admin.users.action.demote"        var="demoteLabel"/>
<spring:message code="admin.users.action.resetPassword" var="resetPasswordLabel"/>
<spring:message code="admin.users.column.status"        var="statusColumnLabel"/>
<spring:message code="admin.users.status.active"        var="statusActiveLabel"/>
<spring:message code="admin.users.status.disabled"      var="statusDisabledLabel"/>
<spring:message code="admin.users.action.deactivate"    var="deactivateLabel"/>
<spring:message code="admin.users.action.reactivate"    var="reactivateLabel"/>
<spring:message code="admin.users.deactivate.modal.title"  var="deactivateModalTitle"/>
<spring:message code="admin.users.deactivate.modal.reason.label"       var="deactivateReasonLabel"/>
<spring:message code="admin.users.deactivate.modal.reason.placeholder" var="deactivateReasonPlaceholder"/>
<spring:message code="admin.users.deactivate.modal.confirm" var="deactivateConfirmLabel"/>
<spring:message code="admin.users.deactivate.modal.cancel"  var="deactivateCancelLabel"/>
<spring:message code="confirm.close"                       var="closeLabel"/>
<spring:message code="admin.users.invite.placeholder"   var="invitePlaceholder"/>
<spring:message code="admin.users.invite.button"        var="inviteButton"/>
<spring:message code="admin.users.invite.panel.title"   var="invitePanelTitle"/>
<spring:message code="admin.users.invite.panel.subtitle" var="invitePanelSubtitle"/>
<spring:message code="admin.users.list.title"           var="listPanelTitle"/>
<spring:message code="admin.users.list.subtitle"        var="listPanelSubtitle"/>
<spring:message code="admin.users.search.label"         var="searchPanelTitle"/>
<spring:message code="admin.panel.count.aria"           var="panelCountAria"/>

<!DOCTYPE html>
<html>
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <c:url var="adminCssUrl" value="/css/admin.css" />
    <link rel="stylesheet" href="${adminCssUrl}" />
    <title><c:out value="${pageTitle}"/> — Rent The Slopes</title>
</head>
<body class="page-bg">

<paw:navbar />

<c:if test="${not empty adminPasswordResetSentForUserId}">
    <span class="d-none rts-flash" data-type="success">
        <spring:message code="admin.users.flash.passwordResetSent" arguments="${adminPasswordResetSentForUserId}"/>
    </span>
</c:if>
<c:if test="${not empty adminInvitePromotedEmail}">
    <span class="d-none rts-flash" data-type="success">
        <spring:message code="admin.users.invite.flash.promoted" arguments="${adminInvitePromotedEmail}"/>
    </span>
</c:if>
<c:if test="${not empty adminInviteInvitedEmail}">
    <span class="d-none rts-flash" data-type="success">
        <spring:message code="admin.users.invite.flash.invited" arguments="${adminInviteInvitedEmail}"/>
    </span>
</c:if>
<c:if test="${not empty adminInviteAlreadyEmail}">
    <span class="d-none rts-flash" data-type="info">
        <spring:message code="admin.users.invite.flash.already" arguments="${adminInviteAlreadyEmail}"/>
    </span>
</c:if>
<c:if test="${not empty adminUserDeactivatedId}">
    <span class="d-none rts-flash" data-type="success">
        <spring:message code="admin.users.deactivate.flash.success" arguments="${adminUserDeactivatedId}"/>
    </span>
</c:if>
<c:if test="${not empty adminUserReactivatedId}">
    <span class="d-none rts-flash" data-type="success">
        <spring:message code="admin.users.reactivate.flash.success" arguments="${adminUserReactivatedId}"/>
    </span>
</c:if>
<c:if test="${not empty adminDeactivateValidationError}">
    <span class="d-none rts-flash" data-type="error">
        <spring:message code="admin.users.deactivate.flash.validation"/>
    </span>
</c:if>

<section class="section-secondary">
    <div class="container">

        <header class="admin-header">
            <paw:h1 cssClass="publish-hero__title mb-2"><c:out value="${pageTitle}"/></paw:h1>
            <p class="admin-header__subtitle"><c:out value="${pageSubtitle}"/></p>
        </header>

        <paw:admin-tabs active="users"/>

        <%-- =========== Invite admin panel =========== --%>
        <c:url var="inviteAdminUrl" value="/admin/users/invite-admin"/>
        <section class="admin-panel" aria-labelledby="adminUsersInviteTitle">
            <header class="admin-panel__header">
                <div class="admin-panel__heading">
                    <span class="admin-panel__icon" aria-hidden="true">
                        <i class="bi bi-envelope-plus"></i>
                    </span>
                    <div class="admin-panel__title-wrap">
                        <h2 id="adminUsersInviteTitle" class="admin-panel__title">
                            <c:out value="${invitePanelTitle}"/>
                        </h2>
                        <p class="admin-panel__subtitle"><c:out value="${invitePanelSubtitle}"/></p>
                    </div>
                </div>
            </header>
            <div class="admin-panel__body admin-panel__body--padded">
                <c:set var="inviteToolbarErrorClass" value=""/>
                <spring:hasBindErrors name="inviteAdminForm">
                    <c:set var="inviteToolbarErrorClass" value=" admin-toolbar--error"/>
                </spring:hasBindErrors>
                <form:form modelAttribute="inviteAdminForm" action="${inviteAdminUrl}" method="post"
                           cssClass="admin-toolbar${inviteToolbarErrorClass}"
                           autocomplete="off">
                    <span class="admin-toolbar__icon" aria-hidden="true">
                        <i class="bi bi-envelope-plus"></i>
                    </span>
                    <label for="inviteAdminEmail" class="visually-hidden">
                        <c:out value="${invitePlaceholder}"/>
                    </label>
                    <form:input path="email"
                                id="inviteAdminEmail"
                                type="email"
                                placeholder="${invitePlaceholder}"
                                cssClass="admin-toolbar__input"
                                cssErrorClass="admin-toolbar__input admin-toolbar__input--error"
                                maxlength="255"
                                autocomplete="off"
                                spellcheck="false"/>
                    <paw:button text="${inviteButton}" variant="primary" size="md" type="submit"/>
                    <spring:hasBindErrors name="inviteAdminForm">
                        <c:if test="${errors.hasFieldErrors('email')}">
                            <p class="admin-toolbar__error" role="alert">
                                <i class="bi bi-exclamation-circle" aria-hidden="true"></i>
                                <span>
                                    <c:forEach var="err" items="${errors.getFieldErrors('email')}" varStatus="loop">
                                        <spring:message message="${err}"/><c:if test="${!loop.last}"> · </c:if>
                                    </c:forEach>
                                </span>
                            </p>
                        </c:if>
                    </spring:hasBindErrors>
                </form:form>
            </div>
        </section>

        <%-- =========== Search panel =========== --%>
        <c:url var="searchUrl" value="/admin/users"/>
        <section class="admin-panel" aria-labelledby="adminUsersSearchTitle">
            <header class="admin-panel__header">
                <div class="admin-panel__heading">
                    <span class="admin-panel__icon" aria-hidden="true">
                        <i class="bi bi-search"></i>
                    </span>
                    <div class="admin-panel__title-wrap">
                        <h2 id="adminUsersSearchTitle" class="admin-panel__title">
                            <c:out value="${searchPanelTitle}"/>
                        </h2>
                    </div>
                </div>
            </header>
            <div class="admin-panel__body admin-panel__body--padded">
                <form action="${searchUrl}" method="get" role="search" class="admin-toolbar" autocomplete="off">
                    <span class="admin-toolbar__icon" aria-hidden="true">
                        <i class="bi bi-search"></i>
                    </span>
                    <label for="adminUserQuery" class="visually-hidden">
                        <c:out value="${searchPlaceholder}"/>
                    </label>
                    <input id="adminUserQuery"
                           type="search"
                           name="query"
                           value="<c:out value='${query}'/>"
                           placeholder="<c:out value='${searchPlaceholder}'/>"
                           aria-label="<c:out value='${searchPlaceholder}'/>"
                           maxlength="200"
                           autocomplete="off"
                           spellcheck="false"
                           class="admin-toolbar__input"/>
                    <paw:button text="${searchButton}" variant="primary" size="md" type="submit"/>
                </form>
            </div>
        </section>

        <%-- =========== Users list panel =========== --%>
        <section class="admin-panel" aria-labelledby="adminUsersListTitle">
            <header class="admin-panel__header">
                <div class="admin-panel__heading">
                    <span class="admin-panel__icon" aria-hidden="true">
                        <i class="bi bi-people"></i>
                    </span>
                    <div class="admin-panel__title-wrap">
                        <h2 id="adminUsersListTitle" class="admin-panel__title">
                            <c:out value="${listPanelTitle}"/>
                        </h2>
                        <p class="admin-panel__subtitle"><c:out value="${listPanelSubtitle}"/></p>
                    </div>
                </div>
                <span class="admin-panel__count" aria-label="${panelCountAria}">
                    <c:out value="${usersPage.totalCount}"/>
                </span>
            </header>
            <div class="admin-panel__body">
        <c:choose>
            <c:when test="${empty usersPage.content}">
                <c:choose>
                    <c:when test="${not empty query}">
                        <spring:message code="admin.users.empty.searched.title" var="searchedEmptyTitle"/>
                        <spring:message code="admin.users.empty.cta" var="emptyCtaLabel"/>
                        <div class="admin-empty admin-empty--inline">
                            <div class="admin-empty__icon" aria-hidden="true">
                                <i class="bi bi-funnel"></i>
                            </div>
                            <paw:h3 cssClass="admin-empty__title"><c:out value="${searchedEmptyTitle}"/></paw:h3>
                            <p class="admin-empty__description"><c:out value="${emptySearchedDescription}"/></p>
                            <div class="admin-empty__cta">
                                <paw:button text="${emptyCtaLabel}" variant="primary" size="md" href="${searchUrl}"/>
                            </div>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <div class="admin-empty admin-empty--inline">
                            <div class="admin-empty__icon" aria-hidden="true">
                                <i class="bi bi-people"></i>
                            </div>
                            <paw:h3 cssClass="admin-empty__title"><c:out value="${emptyTitle}"/></paw:h3>
                            <p class="admin-empty__description"><c:out value="${emptyDescription}"/></p>
                        </div>
                    </c:otherwise>
                </c:choose>
            </c:when>
            <c:otherwise>
                <div class="admin-table-wrap admin-table-wrap--users">
                    <table class="admin-table admin-table--users">
                        <thead>
                        <tr>
                            <th class="admin-table__cell-id"><spring:message code="admin.users.column.id"/></th>
                            <th class="admin-table__cell-avatar-col" aria-label="<spring:message code='admin.users.column.avatar'/>"></th>
                            <th><spring:message code="admin.users.column.email"/></th>
                            <th><spring:message code="admin.users.column.name"/></th>
                            <th><spring:message code="admin.users.column.role"/></th>
                            <th><c:out value="${statusColumnLabel}"/></th>
                            <th class="admin-table__cell-actions"><spring:message code="admin.users.column.actions"/></th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="u" items="${usersPage.content}">
                            <c:set var="isAdmin" value="${adminUserIds.contains(u.id)}"/>
                            <tr>
                                <td class="admin-table__cell-id">#<c:out value="${u.id}"/></td>
                                <td class="admin-table__cell-avatar-col">
                                    <span class="admin-user-avatar">
                                        <c:choose>
                                            <c:when test="${not empty profilePictureByUserId[u.id]}">
                                                <c:url var="userAvatarUrl" value="/images/${profilePictureByUserId[u.id]}"/>
                                                <spring:message code="admin.users.avatar.alt" arguments="${u.email}" var="userAvatarAlt"/>
                                                <img src="${userAvatarUrl}" alt="${userAvatarAlt}" class="admin-user-avatar__img"/>
                                            </c:when>
                                            <c:otherwise>
                                                <i class="bi bi-person-fill" aria-hidden="true"></i>
                                            </c:otherwise>
                                        </c:choose>
                                    </span>
                                </td>
                                <td class="admin-table__cell-email"><c:out value="${u.email}"/></td>
                                <td class="admin-table__cell-name">
                                    <c:out value="${u.name}"/>&nbsp;<c:out value="${u.surname}"/>
                                </td>
                                <td class="admin-table__cell-role">
                                    <c:choose>
                                        <c:when test="${isAdmin}">
                                            <span class="admin-role-badge admin-role-badge--admin">
                                                <i class="bi bi-shield-fill-check" aria-hidden="true"></i>
                                                <spring:message code="admin.users.role.admin"/>
                                            </span>
                                        </c:when>
                                        <c:otherwise>
                                            <span class="admin-role-badge admin-role-badge--user">
                                                <i class="bi bi-person-fill" aria-hidden="true"></i>
                                                <spring:message code="admin.users.role.user"/>
                                            </span>
                                        </c:otherwise>
                                    </c:choose>
                                </td>
                                <td class="admin-table__cell-status">
                                    <c:choose>
                                        <c:when test="${u.enabled}">
                                            <span class="admin-role-badge admin-role-badge--active">
                                                <i class="bi bi-check-circle-fill" aria-hidden="true"></i>
                                                <c:out value="${statusActiveLabel}"/>
                                            </span>
                                        </c:when>
                                        <c:otherwise>
                                            <span class="admin-role-badge admin-role-badge--disabled">
                                                <i class="bi bi-slash-circle-fill" aria-hidden="true"></i>
                                                <c:out value="${statusDisabledLabel}"/>
                                            </span>
                                        </c:otherwise>
                                    </c:choose>
                                </td>
                                <td class="admin-table__cell-actions">
                                    <div class="admin-table__actions">
                                        <div class="admin-table__actions-slot admin-table__actions-slot--reset">
                                            <c:url var="resetUrl" value="/admin/users/${u.id}/reset-password"/>
                                            <form action="${resetUrl}" method="post" class="admin-table__action-form">
                                                <paw:button text="${resetPasswordLabel}" variant="secondary" size="sm" type="submit"/>
                                            </form>
                                        </div>
                                        <div class="admin-table__actions-slot admin-table__actions-slot--trailing">
                                            <c:choose>
                                                <c:when test="${isAdmin and u.id != loggedUser.id}">
                                                    <c:url var="demoteUrl" value="/admin/users/${u.id}/demote"/>
                                                    <form action="${demoteUrl}" method="post" class="admin-table__action-form">
                                                        <paw:button text="${demoteLabel}" variant="danger-soft" size="sm" type="submit"/>
                                                    </form>
                                                </c:when>
                                                <c:when test="${u.id != loggedUser.id and not isAdmin}">
                                                    <c:choose>
                                                        <c:when test="${u.enabled}">
                                                            <button type="button"
                                                                    class="btn btn-custom btn-danger-soft-custom btn-sm-custom"
                                                                    data-bs-toggle="modal"
                                                                    data-bs-target="#deactivateUserModal"
                                                                    data-user-id="<c:out value='${u.id}'/>"
                                                                    data-user-email="<c:out value='${u.email}'/>">
                                                                <c:out value="${deactivateLabel}"/>
                                                            </button>
                                                        </c:when>
                                                        <c:otherwise>
                                                            <c:url var="reactivateUrl" value="/admin/users/${u.id}/reactivate"/>
                                                            <form action="${reactivateUrl}" method="post" class="admin-table__action-form">
                                                                <paw:button text="${reactivateLabel}" variant="success-soft" size="sm" type="submit"/>
                                                            </form>
                                                        </c:otherwise>
                                                    </c:choose>
                                                </c:when>
                                            </c:choose>
                                        </div>
                                    </div>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>

            </c:otherwise>
        </c:choose>
            </div>
        </section>

        <c:if test="${not empty usersPage.content and usersPage.totalPages gt 1}">
            <c:url var="adminUsersUrl" value="/admin/users">
                <c:if test="${not empty query}">
                    <c:param name="query" value="${query}"/>
                </c:if>
            </c:url>
            <paw:pagination currentPage="${usersPage.pageNumber}"
                            totalPages="${usersPage.totalPages}"
                            baseUrl="${adminUsersUrl}?"/>
        </c:if>

    </div>
</section>

<%-- Deactivate user modal --%>
<div class="modal fade" id="deactivateUserModal" tabindex="-1"
     aria-labelledby="deactivateUserModalLabel" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg rounded-4">
            <form:form modelAttribute="deactivateUserForm" method="post"
                       action="" id="deactivateUserForm" cssClass="m-0">
                <button type="button" class="btn-close position-absolute modal-close-corner"
                        data-bs-dismiss="modal" aria-label="${closeLabel}"></button>
                <div class="px-4 pt-4 pb-2">
                    <h5 class="fw-bold mb-3" id="deactivateUserModalLabel">
                        <c:out value="${deactivateModalTitle}"/>
                    </h5>
                    <p class="text-muted small mb-3" id="deactivateUserModalIntro"></p>
                    <div class="publish-field mb-2">
                        <label for="deactivateReasonField" class="publish-field__label">
                            <c:out value="${deactivateReasonLabel}"/>
                        </label>
                        <form:textarea path="reason"
                                       id="deactivateReasonField"
                                       cssClass="publish-field__control"
                                       rows="3"
                                       maxlength="500"
                                       placeholder="${deactivateReasonPlaceholder}"/>
                        <form:errors path="reason" cssClass="publish-field__error" element="p"/>
                    </div>
                </div>
                <div class="d-flex justify-content-end gap-2 px-4 pb-4">
                    <button type="button" class="btn btn-custom btn-secondary-custom btn-md-custom"
                            data-bs-dismiss="modal">
                        <c:out value="${deactivateCancelLabel}"/>
                    </button>
                    <button type="submit" class="btn btn-custom btn-danger-custom btn-md-custom">
                        <c:out value="${deactivateConfirmLabel}"/>
                    </button>
                </div>
            </form:form>
        </div>
    </div>
</div>

<c:url var="deactivateBaseUrl" value="/admin/users/"/>
<spring:message code="admin.users.deactivate.modal.intro" arguments="__USERID__" var="deactivateIntroTemplate"/>
<script>
    (function () {
        var modal = document.getElementById('deactivateUserModal');
        if (!modal) return;
        var form = document.getElementById('deactivateUserForm');
        var introEl = document.getElementById('deactivateUserModalIntro');
        var baseUrl = '<c:out value="${deactivateBaseUrl}"/>';
        var introTemplate = '<c:out value="${deactivateIntroTemplate}" escapeXml="true"/>';
        modal.addEventListener('show.bs.modal', function (event) {
            var btn = event.relatedTarget;
            if (!btn) return;
            var userId = btn.getAttribute('data-user-id') || '';
            if (form) form.action = baseUrl + encodeURIComponent(userId) + '/deactivate';
            if (introEl) introEl.textContent = introTemplate.replace('__USERID__', userId);
        });
    })();
</script>

<paw:footer></paw:footer>
</body>
</html>
