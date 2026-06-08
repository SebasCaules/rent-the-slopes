<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>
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
<spring:message code="admin.users.action.resetPassword" var="resetPasswordLabel"/>
<spring:message code="admin.users.column.status"        var="statusColumnLabel"/>
<spring:message code="admin.users.status.active"        var="statusActiveLabel"/>
<spring:message code="admin.users.status.disabled"      var="statusDisabledLabel"/>
<spring:message code="admin.users.role.modal.cancel"        var="roleModalCancel"/>
<spring:message code="admin.users.role.modal.disabled.aria" var="roleDisabledAria"/>
<spring:message code="admin.users.deactivate.modal.reason.help"     var="deactivateReasonHelp"/>
<spring:message code="admin.users.deactivate.modal.reason.optional"  var="deactivateReasonOptional"/>
<spring:message code="form.charCount.suffix"                         var="charCountSuffix"/>
<spring:message code="admin.users.deactivate.modal.title"  var="deactivateModalTitle"/>
<spring:message code="admin.users.deactivate.modal.reason.label"       var="deactivateReasonLabel"/>
<spring:message code="admin.users.deactivate.modal.reason.placeholder" var="deactivateReasonPlaceholder"/>
<spring:message code="admin.users.deactivate.modal.confirm" var="deactivateConfirmLabel"/>
<spring:message code="admin.users.deactivate.modal.cancel"  var="deactivateCancelLabel"/>
<spring:message code="confirm.close"                       var="closeLabel"/>
<spring:message code="admin.users.invite.placeholder"   var="invitePlaceholder"/><spring:message code="admin.users.invite.button"        var="inviteButton"/>
<spring:message code="admin.users.invite.panel.title"   var="invitePanelTitle"/>
<spring:message code="admin.users.invite.panel.subtitle" var="invitePanelSubtitle"/>
<spring:message code="admin.users.list.title"           var="listPanelTitle"/>
<spring:message code="admin.users.list.subtitle"        var="listPanelSubtitle"/>
<spring:message code="admin.users.search.label"         var="searchPanelTitle"/>
<spring:message code="admin.panel.count.aria"           var="panelCountAria"/>

<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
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

<section class="section-secondary">
    <div class="container">

        <paw:page-header
                title="${pageTitle}"
                subtitle="${pageSubtitle}"
                cssClass="admin-header"/>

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
                           autocomplete="off" novalidate="novalidate">
                    <%-- Preserve the search/page context across an invite-admin validation error.
                         The controller reads query+page as @RequestParam and re-renders buildUsersView
                         with them; without these hidden fields a failed invite would drop the admin's
                         current search/page back to query="" / page 1. --%>
                    <input type="hidden" name="query" value="<c:out value='${query}'/>"/>
                    <input type="hidden" name="page" value="${usersPage.pageNumber}"/>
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
                        <paw:empty-state icon="bi-funnel"
                                         title="${searchedEmptyTitle}"
                                         description="${emptySearchedDescription}"
                                         ctaText="${emptyCtaLabel}"
                                         ctaHref="${searchUrl}"
                                         compact="true"/>
                    </c:when>
                    <c:otherwise>
                        <paw:empty-state icon="bi-people"
                                         title="${emptyTitle}"
                                         description="${emptyDescription}"
                                         compact="true"/>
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
                            <c:set var="isSelf" value="${u.id == loggedUser.id}"/>
                            <c:set var="rowStateClass" value=""/>
                            <c:if test="${not u.enabled}">
                                <c:set var="rowStateClass" value="${rowStateClass} admin-row--disabled"/>
                            </c:if>
                            <%-- Flag the acting admin's own row: same visual treatment as disabled rows. --%>
                            <c:if test="${isSelf}">
                                <c:set var="rowStateClass" value="${rowStateClass} admin-row--self admin-row--disabled"/>
                            </c:if>
                            <tr class="admin-row${rowStateClass}">
                                <td class="admin-table__cell-id">#<c:out value="${u.id}"/></td>
                                <td class="admin-table__cell-avatar-col">
                                    <span class="admin-user-avatar">
                                        <c:choose>
                                            <c:when test="${not empty profilePictureByUserId[u.id]}">
                                                <c:url var="userAvatarUrl" value="/images/${profilePictureByUserId[u.id]}"/>
                                                <spring:message code="admin.users.avatar.alt" arguments="${fn:escapeXml(u.email)}" var="userAvatarAlt"/>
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
                                    <c:if test="${isSelf}">
                                        <spring:message code="admin.users.self.badge" var="selfBadgeText"/>
                                        <span class="admin-self-badge" aria-label="${selfBadgeText}">
                                            (<c:out value="${selfBadgeText}"/>)
                                        </span>
                                    </c:if>
                                </td>
                                <td class="admin-table__cell-role">
                                    <c:choose>
                                        <c:when test="${isAdmin}">
                                            <c:set var="roleBadgeClass" value="admin-role-badge--admin"/>
                                            <c:set var="roleBadgeIcon" value="bi-shield-fill-check"/>
                                            <spring:message code="admin.users.role.admin" var="roleBadgeText"/>
                                        </c:when>
                                        <c:otherwise>
                                            <c:set var="roleBadgeClass" value="admin-role-badge--user"/>
                                            <c:set var="roleBadgeIcon" value="bi-person-fill"/>
                                            <spring:message code="admin.users.role.user" var="roleBadgeText"/>
                                        </c:otherwise>
                                    </c:choose>
                                    <%-- The role chip IS the promote/demote control. Three states share one
                                         box (identical type + size — the only differences are the trailing
                                         affordance glyph, the cursor and the tooltip):
                                         · Active + not self → interactive: trailing chevron, opens the
                                           manage-role modal on click.
                                         · Disabled account → locked: trailing padlock; the role can't change
                                           until the account is reactivated (promoteToAdmin rejects disabled
                                           accounts). Tooltip explains why.
                                         · Self (acting admin) → disabled: same chip as interactive (chevron)
                                           but wrapped in admin-table__action-disabled so it's visually muted
                                           and unclickable. Tooltip explains why. --%>
                                    <c:choose>
                                        <c:when test="${u.enabled and u.id != loggedUser.id}">
                                            <spring:message code="admin.users.role.manage.aria" arguments="${fn:escapeXml(u.email)}" var="manageRoleAria"/>
                                            <button type="button"
                                                    class="admin-role-badge ${roleBadgeClass} admin-role-badge--interactive"
                                                    data-bs-toggle="modal"
                                                    data-bs-target="#manageRoleModal"
                                                    data-user-id="<c:out value='${u.id}'/>"
                                                    data-user-email="<c:out value='${u.email}'/>"
                                                    data-is-admin="${isAdmin}"
                                                    title="${manageRoleAria}"
                                                    aria-label="${manageRoleAria}">
                                                <i class="bi ${roleBadgeIcon}" aria-hidden="true"></i>
                                                <c:out value="${roleBadgeText}"/>
                                                <i class="bi bi-chevron-down admin-role-badge__affordance" aria-hidden="true"></i>
                                            </button>
                                        </c:when>
                                        <c:when test="${not u.enabled}">
                                            <span class="admin-role-badge ${roleBadgeClass} admin-role-badge--locked"
                                                  aria-disabled="true"
                                                  title="${roleDisabledAria}">
                                                <i class="bi ${roleBadgeIcon}" aria-hidden="true"></i>
                                                <c:out value="${roleBadgeText}"/>
                                                <i class="bi bi-lock-fill admin-role-badge__affordance" aria-hidden="true"></i>
                                            </span>
                                        </c:when>
                                        <c:otherwise>
                                            <spring:message code="admin.users.role.self.aria" var="roleSelfAria"/>
                                            <span class="admin-role-badge ${roleBadgeClass} admin-role-badge--locked"
                                                  aria-disabled="true"
                                                  title="${roleSelfAria}">
                                                <i class="bi ${roleBadgeIcon}" aria-hidden="true"></i>
                                                <c:out value="${roleBadgeText}"/>
                                                <i class="bi bi-lock-fill admin-role-badge__affordance" aria-hidden="true"></i>
                                            </span>
                                        </c:otherwise>
                                    </c:choose>
                                </td>
                                <td class="admin-table__cell-status">
                                    <%-- The status chip IS the deactivate/reactivate control — the mirror of
                                         the role chip. Same three-state grammar:
                                         · Active + not self → interactive: chevron, opens the deactivate modal.
                                         · Disabled + not self → interactive: chevron, opens the reactivate modal.
                                         · Self → disabled: same interactive chip but wrapped in
                                           admin-table__action-disabled; visually muted and unclickable. --%>
                                    <c:choose>
                                        <c:when test="${u.enabled and u.id != loggedUser.id}">
                                            <spring:message code="admin.users.status.deactivate.aria" var="deactivateStatusAria"/>
                                            <button type="button"
                                                    class="admin-role-badge admin-role-badge--active admin-role-badge--interactive"
                                                    data-bs-toggle="modal"
                                                    data-bs-target="#deactivateUserModal"
                                                    data-user-id="<c:out value='${u.id}'/>"
                                                    data-user-email="<c:out value='${u.email}'/>"
                                                    title="${deactivateStatusAria}"
                                                    aria-label="${deactivateStatusAria}">
                                                <i class="bi bi-check-circle-fill" aria-hidden="true"></i>
                                                <c:out value="${statusActiveLabel}"/>
                                                <i class="bi bi-chevron-down admin-role-badge__affordance" aria-hidden="true"></i>
                                            </button>
                                        </c:when>
                                        <c:when test="${not u.enabled and u.id != loggedUser.id}">
                                            <spring:message code="admin.users.status.reactivate.aria" var="reactivateStatusAria"/>
                                            <button type="button"
                                                    class="admin-role-badge admin-role-badge--disabled admin-role-badge--interactive"
                                                    data-bs-toggle="modal"
                                                    data-bs-target="#reactivateUserModal"
                                                    data-user-id="<c:out value='${u.id}'/>"
                                                    data-user-email="<c:out value='${u.email}'/>"
                                                    title="${reactivateStatusAria}"
                                                    aria-label="${reactivateStatusAria}">
                                                <i class="bi bi-slash-circle-fill" aria-hidden="true"></i>
                                                <c:out value="${statusDisabledLabel}"/>
                                                <i class="bi bi-chevron-down admin-role-badge__affordance" aria-hidden="true"></i>
                                            </button>
                                            <%-- Sub-text under the chip: distinguish a voluntary self-deactivation
                                                 (SELF, user can restore it) from an admin ban (ADMIN, only an admin
                                                 reactivates). deactivationSource may be null for legacy rows. --%>
                                            <c:if test="${not empty u.deactivationSource}">
                                                <c:choose>
                                                    <c:when test="${u.deactivationSource == 'SELF'}">
                                                        <spring:message code="admin.users.status.disabled.source.self" var="disabledSourceText"/>
                                                    </c:when>
                                                    <c:otherwise>
                                                        <spring:message code="admin.users.status.disabled.source.admin" var="disabledSourceText"/>
                                                    </c:otherwise>
                                                </c:choose>
                                                <span class="admin-status-source"><c:out value="${disabledSourceText}"/></span>
                                            </c:if>
                                        </c:when>
                                        <c:otherwise>
                                            <spring:message code="admin.users.status.self.aria" var="statusSelfAria"/>
                                            <span class="admin-role-badge admin-role-badge--active admin-role-badge--locked"
                                                  aria-disabled="true"
                                                  title="${statusSelfAria}">
                                                <i class="bi bi-check-circle-fill" aria-hidden="true"></i>
                                                <c:out value="${statusActiveLabel}"/>
                                                <i class="bi bi-lock-fill admin-role-badge__affordance" aria-hidden="true"></i>
                                            </span>
                                        </c:otherwise>
                                    </c:choose>
                                </td>
                                <td class="admin-table__cell-actions">
                                    <div class="admin-table__actions">
                                        <%-- State changes now live in the chips: the role chip drives
                                             promote/demote and the status chip drives deactivate/reactivate.
                                             The actions column keeps only the utility action that is NOT a
                                             state toggle — reset password — and only for active accounts
                                             (disabled users can't log in, so there is nothing to reset). --%>
                                        <c:if test="${u.enabled}">
                                            <c:choose>
                                                <c:when test="${not isSelf}">
                                                    <%-- Reset password opens a confirmation modal (mirrors the
                                                         deactivate/reactivate chips) explaining that the user gets
                                                         a non-mandatory "reset your password" email. The form
                                                         action is built from data-user-id on show. --%>
                                                    <spring:message code="admin.users.action.resetPassword" var="resetPasswordAria"/>
                                                    <button type="button"
                                                            class="btn btn-custom btn-outline-custom btn-sm-custom"
                                                            data-bs-toggle="modal"
                                                            data-bs-target="#resetPasswordModal"
                                                            data-user-id="<c:out value='${u.id}'/>"
                                                            data-user-email="<c:out value='${u.email}'/>"
                                                            aria-label="${resetPasswordAria}">
                                                        <c:out value="${resetPasswordLabel}"/>
                                                    </button>
                                                </c:when>
                                                <c:otherwise>
                                                    <spring:message code="admin.users.action.resetPassword.self.aria" var="resetSelfAria"/>
                                                    <span class="admin-table__action-disabled" title="${resetSelfAria}" aria-disabled="true">
                                                        <paw:button text="${resetPasswordLabel}" variant="outline" size="sm" type="button" disabled="true"/>
                                                    </span>
                                                </c:otherwise>
                                            </c:choose>
                                        </c:if>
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
                            baseUrl="${adminUsersUrl}"/>
        </c:if>

    </div>
</section>

<%-- Deactivate user modal — feedback-modal layout (icon + centered title + body)
     wrapping a form. The reason field is OPTIONAL: the label says so and a small
     helper line explains where the value goes. The email of the target user is
     rendered inside the body as a pill so the admin always sees who they're
     acting on. The intro is static (the email pill identifies the target), so it
     renders directly into the body — no JS injection, which keeps apostrophes in
     translated copy intact. --%>
<spring:message code="admin.users.deactivate.modal.intro" var="deactivateIntroText"/>
<div class="modal fade" id="deactivateUserModal" tabindex="-1"
     aria-labelledby="deactivateUserModalLabel" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg rounded-4 position-relative">
            <%-- action is normally set by JS from the clicked status chip's data-user-id. On a server
                 re-render after a validation error there is no clicked chip, so the controller forwards
                 deactivateTargetUserId and we wire the action (and re-open the modal) server-side. --%>
            <c:set var="deactivateFormAction" value=""/>
            <c:if test="${not empty deactivateTargetUserId}">
                <c:url var="deactivateFormAction" value="/admin/users/${deactivateTargetUserId}/deactivate"/>
            </c:if>
            <form:form modelAttribute="deactivateUserForm" method="post"
                       action="${deactivateFormAction}" id="deactivateUserForm" cssClass="m-0" novalidate="novalidate">
                <%-- Preserve the search/page context across a deactivate validation error (the controller
                     reads query+page as @RequestParam and re-renders buildUsersView with them). --%>
                <input type="hidden" name="query" value="<c:out value='${query}'/>"/>
                <input type="hidden" name="page" value="${usersPage.pageNumber}"/>
                <button type="button" class="btn-close position-absolute modal-close-corner"
                        data-bs-dismiss="modal" aria-label="${closeLabel}"></button>

                <div class="px-4 pt-4 pb-0 text-center">
                    <div class="feedback-modal__icon feedback-modal__icon--danger mb-3">
                        <i class="bi bi-slash-circle-fill feedback-modal__icon-glyph feedback-modal__icon-glyph--danger" aria-hidden="true"></i>
                    </div>
                    <h5 class="fw-bold mb-0 feedback-modal__title" id="deactivateUserModalLabel">
                        <c:out value="${deactivateModalTitle}"/>
                    </h5>
                </div>

                <div class="px-4 pt-3 pb-1 text-center">
                    <p class="feedback-modal__body mb-2"><c:out value="${deactivateIntroText}"/></p>
                    <span class="admin-modal__email" id="deactivateUserModalEmail"><c:out value="${deactivateTargetEmail}"/></span>
                </div>

                <div class="px-4 pt-3 pb-2">
                    <div class="admin-modal__field">
                        <label for="deactivateReasonField" class="admin-modal__label">
                            <c:out value="${deactivateReasonLabel}"/>
                            <span class="admin-modal__label-optional"><c:out value="${deactivateReasonOptional}"/></span>
                        </label>
                        <div class="admin-modal__editor" data-char-wrap="">
                            <form:textarea path="reason"
                                           id="deactivateReasonField"
                                           cssClass="admin-modal__textarea"
                                           rows="3"
                                           maxlength="500"
                                           placeholder="${deactivateReasonPlaceholder}"
                                           data-char-input="true"/>
                            <span class="admin-modal__char-count" data-char-count aria-live="polite">
                                <span data-char-current>0</span>/<span data-char-max>500</span>
                                <span class="admin-modal__char-suffix"><c:out value="${charCountSuffix}"/></span>
                            </span>
                        </div>
                        <p class="admin-modal__help">
                            <i class="bi bi-info-circle" aria-hidden="true"></i>
                            <c:out value="${deactivateReasonHelp}"/>
                        </p>
                        <form:errors path="reason" cssClass="admin-modal__error" element="p"/>
                    </div>
                </div>

                <div class="d-flex justify-content-center gap-2 px-4 pb-4 pt-2">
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

<script>
    (function () {
        var modal = document.getElementById('deactivateUserModal');
        if (!modal) return;
        var form = document.getElementById('deactivateUserForm');
        var emailEl = document.getElementById('deactivateUserModalEmail');
        var baseUrl = '<c:url value="/admin/users/"/>';
        modal.addEventListener('show.bs.modal', function (event) {
            var btn = event.relatedTarget;
            if (!btn) return;
            var userId = btn.getAttribute('data-user-id') || '';
            var email = btn.getAttribute('data-user-email') || '';
            if (form) form.action = baseUrl + encodeURIComponent(userId) + '/deactivate';
            if (emailEl) emailEl.textContent = email;
        });
        <%-- A validation error re-rendered the page server-side (action + email already wired by the
             controller via deactivateTargetUserId). Re-open the modal so the field error is visible. --%>
        <spring:hasBindErrors name="deactivateUserForm">
        if (window.bootstrap && bootstrap.Modal) {
            bootstrap.Modal.getOrCreateInstance(modal).show();
        }
        </spring:hasBindErrors>
    })();
</script>

<%-- Manage admin role modal — feedback-modal layout. Two states share the
     same shell: GRANT (cyan accent icon + "Grant admin" CTA, posts to /promote)
     vs REVOKE (danger icon + "Remove admin" CTA, posts to /demote). The texts
     travel as data-* attributes (c:out-escaped) so locales with apostrophes
     survive into JS intact; the form action is built from data-base-url +
     userId + /promote|/demote. --%>
<spring:message code="admin.users.role.modal.grant.title"   var="roleGrantTitle"/>
<spring:message code="admin.users.role.modal.revoke.title"  var="roleRevokeTitle"/>
<spring:message code="admin.users.role.modal.grant.body"    var="roleGrantBody"/>
<spring:message code="admin.users.role.modal.revoke.body"   var="roleRevokeBody"/>
<spring:message code="admin.users.role.modal.grant.confirm" var="roleGrantConfirm"/>
<spring:message code="admin.users.action.demote"            var="roleRevokeConfirm"/>
<div class="modal fade" id="manageRoleModal" tabindex="-1"
     aria-labelledby="manageRoleModalLabel" aria-hidden="true"
     data-base-url="<c:url value='/admin/users/'/>"
     data-grant-title="<c:out value='${roleGrantTitle}'/>"
     data-revoke-title="<c:out value='${roleRevokeTitle}'/>"
     data-grant-body="<c:out value='${roleGrantBody}'/>"
     data-revoke-body="<c:out value='${roleRevokeBody}'/>"
     data-grant-confirm="<c:out value='${roleGrantConfirm}'/>"
     data-revoke-confirm="<c:out value='${roleRevokeConfirm}'/>">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg rounded-4 position-relative">
            <form method="post" action="" id="manageRoleForm" class="m-0">
                <button type="button" class="btn-close position-absolute modal-close-corner"
                        data-bs-dismiss="modal" aria-label="${closeLabel}"></button>

                <div class="px-4 pt-4 pb-0 text-center">
                    <%-- Icon container toggles success/danger variant via JS; glyph element is
                         swapped between bi-shield-fill-check and bi-shield-slash-fill. --%>
                    <div class="feedback-modal__icon mb-3" id="manageRoleModalIcon">
                        <i class="feedback-modal__icon-glyph" id="manageRoleModalGlyph" aria-hidden="true"></i>
                    </div>
                    <h5 class="fw-bold mb-0 feedback-modal__title" id="manageRoleModalLabel"></h5>
                </div>

                <div class="px-4 pt-3 pb-1 text-center">
                    <p class="feedback-modal__body mb-2" id="manageRoleModalBody"></p>
                    <span class="admin-modal__email" id="manageRoleModalEmail"></span>
                </div>

                <div class="d-flex justify-content-center gap-2 px-4 pb-4 pt-3">
                    <button type="button" class="btn btn-custom btn-secondary-custom btn-md-custom"
                            data-bs-dismiss="modal">
                        <c:out value="${roleModalCancel}"/>
                    </button>
                    <button type="submit" id="manageRoleConfirmBtn"
                            class="btn btn-custom btn-md-custom"></button>
                </div>
            </form>
        </div>
    </div>
</div>

<script>
    (function () {
        var modal = document.getElementById('manageRoleModal');
        if (!modal) return;
        var form = document.getElementById('manageRoleForm');
        var iconEl = document.getElementById('manageRoleModalIcon');
        var glyphEl = document.getElementById('manageRoleModalGlyph');
        var titleEl = document.getElementById('manageRoleModalLabel');
        var bodyEl = document.getElementById('manageRoleModalBody');
        var emailEl = document.getElementById('manageRoleModalEmail');
        var confirmBtn = document.getElementById('manageRoleConfirmBtn');
        var baseUrl = modal.getAttribute('data-base-url');
        var grantTitle = modal.getAttribute('data-grant-title');
        var revokeTitle = modal.getAttribute('data-revoke-title');
        var grantBody = modal.getAttribute('data-grant-body');
        var revokeBody = modal.getAttribute('data-revoke-body');
        var grantConfirm = modal.getAttribute('data-grant-confirm');
        var revokeConfirm = modal.getAttribute('data-revoke-confirm');
        modal.addEventListener('show.bs.modal', function (event) {
            var btn = event.relatedTarget;
            if (!btn) return;
            var userId = btn.getAttribute('data-user-id') || '';
            var email = btn.getAttribute('data-user-email') || '';
            var isAdmin = btn.getAttribute('data-is-admin') === 'true';
            form.action = baseUrl + encodeURIComponent(userId) + (isAdmin ? '/demote' : '/promote');
            if (titleEl) titleEl.textContent = isAdmin ? revokeTitle : grantTitle;
            if (bodyEl)  bodyEl.textContent  = isAdmin ? revokeBody  : grantBody;
            if (emailEl) emailEl.textContent = email;
            if (iconEl) {
                iconEl.classList.toggle('feedback-modal__icon--danger', isAdmin);
                iconEl.classList.toggle('feedback-modal__icon--success', !isAdmin);
            }
            if (glyphEl) {
                glyphEl.className = 'bi feedback-modal__icon-glyph '
                    + (isAdmin ? 'bi-shield-slash-fill feedback-modal__icon-glyph--danger'
                               : 'bi-shield-fill-check');
            }
            if (confirmBtn) {
                confirmBtn.textContent = isAdmin ? revokeConfirm : grantConfirm;
                /* Grant uses the page's primary accent (cyan), not green — it's a
                   constructive primary action, consistent with reactivate. */
                confirmBtn.classList.toggle('btn-danger-custom', isAdmin);
                confirmBtn.classList.toggle('btn-primary-custom', !isAdmin);
            }
        });
    })();
</script>

<%-- Reactivate user modal — the success-accent mirror of the deactivate modal:
     same feedback-modal shell + email pill, no reason field. Opened from the
     "Desactivado" status chip; the form action is built from data-user-id on
     show. The intro renders statically (apostrophe-safe in translated copy). --%>
<spring:message code="admin.users.reactivate.confirm.title" var="reactivateModalTitle"/>
<spring:message code="admin.users.reactivate.confirm.confirm" var="reactivateConfirmLabel"/>
<spring:message code="admin.users.reactivate.confirm.cancel"  var="reactivateCancelLabel"/>
<spring:message code="admin.users.reactivate.modal.intro"     var="reactivateIntroText"/>
<div class="modal fade" id="reactivateUserModal" tabindex="-1"
     aria-labelledby="reactivateUserModalLabel" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg rounded-4 position-relative">
            <form method="post" action="" id="reactivateUserForm" class="m-0">
                <button type="button" class="btn-close position-absolute modal-close-corner"
                        data-bs-dismiss="modal" aria-label="${closeLabel}"></button>

                <div class="px-4 pt-4 pb-0 text-center">
                    <div class="feedback-modal__icon feedback-modal__icon--success mb-3">
                        <i class="bi bi-check-circle-fill feedback-modal__icon-glyph" aria-hidden="true"></i>
                    </div>
                    <h5 class="fw-bold mb-0 feedback-modal__title" id="reactivateUserModalLabel">
                        <c:out value="${reactivateModalTitle}"/>
                    </h5>
                </div>

                <div class="px-4 pt-3 pb-1 text-center">
                    <p class="feedback-modal__body mb-2"><c:out value="${reactivateIntroText}"/></p>
                    <span class="admin-modal__email" id="reactivateUserModalEmail"></span>
                </div>

                <div class="d-flex justify-content-center gap-2 px-4 pb-4 pt-3">
                    <button type="button" class="btn btn-custom btn-secondary-custom btn-md-custom"
                            data-bs-dismiss="modal">
                        <c:out value="${reactivateCancelLabel}"/>
                    </button>
                    <button type="submit" class="btn btn-custom btn-primary-custom btn-md-custom">
                        <c:out value="${reactivateConfirmLabel}"/>
                    </button>
                </div>
            </form>
        </div>
    </div>
</div>

<script>
    (function () {
        var modal = document.getElementById('reactivateUserModal');
        if (!modal) return;
        var form = document.getElementById('reactivateUserForm');
        var emailEl = document.getElementById('reactivateUserModalEmail');
        var baseUrl = '<c:url value="/admin/users/"/>';
        modal.addEventListener('show.bs.modal', function (event) {
            var btn = event.relatedTarget;
            if (!btn) return;
            var userId = btn.getAttribute('data-user-id') || '';
            var email = btn.getAttribute('data-user-email') || '';
            if (form) form.action = baseUrl + encodeURIComponent(userId) + '/reactivate';
            if (emailEl) emailEl.textContent = email;
        });
    })();
</script>

<%-- Reset password modal — the accent-success mirror of the reactivate modal:
     same feedback-modal shell + email pill, no extra fields. Opened from the
     "Reset password" action button. The intro explains that the target user
     gets a (non-mandatory) "reset your password" email; the form action is
     built from data-user-id on show. The intro renders statically
     (apostrophe-safe in translated copy). --%>
<spring:message code="admin.users.reset.confirm.title" var="resetModalTitle"/>
<spring:message code="admin.users.reset.confirm.confirm" var="resetConfirmLabel"/>
<spring:message code="admin.users.reset.confirm.cancel"  var="resetCancelLabel"/>
<spring:message code="admin.users.reset.modal.intro"     var="resetIntroText"/>
<div class="modal fade" id="resetPasswordModal" tabindex="-1"
     aria-labelledby="resetPasswordModalLabel" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg rounded-4 position-relative">
            <form method="post" action="" id="resetPasswordForm" class="m-0">
                <button type="button" class="btn-close position-absolute modal-close-corner"
                        data-bs-dismiss="modal" aria-label="${closeLabel}"></button>

                <div class="px-4 pt-4 pb-0 text-center">
                    <div class="feedback-modal__icon feedback-modal__icon--success mb-3">
                        <i class="bi bi-key-fill feedback-modal__icon-glyph" aria-hidden="true"></i>
                    </div>
                    <h5 class="fw-bold mb-0 feedback-modal__title" id="resetPasswordModalLabel">
                        <c:out value="${resetModalTitle}"/>
                    </h5>
                </div>

                <div class="px-4 pt-3 pb-1 text-center">
                    <p class="feedback-modal__body mb-2"><c:out value="${resetIntroText}"/></p>
                    <span class="admin-modal__email" id="resetPasswordModalEmail"></span>
                </div>

                <div class="d-flex justify-content-center gap-2 px-4 pb-4 pt-3">
                    <button type="button" class="btn btn-custom btn-secondary-custom btn-md-custom"
                            data-bs-dismiss="modal">
                        <c:out value="${resetCancelLabel}"/>
                    </button>
                    <button type="submit" class="btn btn-custom btn-primary-custom btn-md-custom">
                        <c:out value="${resetConfirmLabel}"/>
                    </button>
                </div>
            </form>
        </div>
    </div>
</div>

<script>
    (function () {
        var modal = document.getElementById('resetPasswordModal');
        if (!modal) return;
        var form = document.getElementById('resetPasswordForm');
        var emailEl = document.getElementById('resetPasswordModalEmail');
        var baseUrl = '<c:url value="/admin/users/"/>';
        modal.addEventListener('show.bs.modal', function (event) {
            var btn = event.relatedTarget;
            if (!btn) return;
            var userId = btn.getAttribute('data-user-id') || '';
            var email = btn.getAttribute('data-user-email') || '';
            if (form) form.action = baseUrl + encodeURIComponent(userId) + '/reset-password';
            if (emailEl) emailEl.textContent = email;
        });
    })();
</script>

<script>
    /* Upgrade the native `title` on every role/status chip to a styled Bootstrap
       tooltip so each chip explains what a click does — or why it can't be
       clicked. Interactive chips also carry data-bs-toggle="modal"; initialising
       the tooltip programmatically (not via data-bs-toggle="tooltip") lets both
       behaviours live on the same element without conflicting. */
    (function () {
        if (!window.bootstrap || !bootstrap.Tooltip) return;
        document.querySelectorAll('.admin-role-badge[title]').forEach(function (el) {
            var tip = new bootstrap.Tooltip(el, {
                container: 'body',
                customClass: 'admin-chip-tooltip',
                /* hover only — not focus: clicking a chip opens a modal and we
                   don't want the hint clinging to the button afterwards. */
                trigger: 'hover',
                delay: { show: 350, hide: 0 },
                offset: [0, 8]
            });
            /* Dismiss the instant the chip is clicked so it never overlaps the
               opening modal. */
            el.addEventListener('click', function () { tip.hide(); });
        });
    })();
</script>

<paw:footer></paw:footer>
</body>
</html>
