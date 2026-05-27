<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>

<%--
    Canonical user avatar — image when a profile-picture id is available,
    bi-person-fill placeholder otherwise.

    The shell class is opt-in via `cssClass` so the call-site keeps control of
    sizing and positioning (the existing CSS rules — .admin-user-avatar,
    .admin-leaderboard__avatar, .admin-reports-modal__item-avatar, .navbar-profile__avatar,
    .profile-avatar — are all distinct visually). The tag standardises the
    "image-or-placeholder" branching and the BEM-suffix conventions.

    Attributes:
      pictureId    — Long, optional. Image id resolved against /images/{id}.
      alt          — optional alt text (escaped). Defaults to "".
      shellClass   — class on the outer span (e.g. "admin-user-avatar",
                     "admin-leaderboard__avatar", "admin-reports-modal__item-avatar").
                     Required: every existing call-site has a specific BEM class.
      imgClass     — optional class for the <img>. If null, defaults to
                     "${shellClass}__img" (matches the existing convention).
      placeholderModifier — optional modifier appended to shellClass when there is no image
                            (e.g. "--placeholder" → "admin-leaderboard__avatar--placeholder").
                            Some call-sites use a modifier suffix on the placeholder; others
                            don't. Defaults to "" (no extra class).
      placeholderIcon — optional Bootstrap icon class (defaults to "bi-person-fill").
--%>

<%@ attribute name="pictureId"           required="false" type="java.lang.Long"    %>
<%@ attribute name="alt"                 required="false" type="java.lang.String"  %>
<%@ attribute name="shellClass"          required="true"  type="java.lang.String"  %>
<%@ attribute name="imgClass"            required="false" type="java.lang.String"  %>
<%@ attribute name="placeholderModifier" required="false" type="java.lang.String"  %>
<%@ attribute name="placeholderIcon"     required="false" type="java.lang.String"  %>

<c:set var="resolvedShell" value="${shellClass}" />
<c:set var="resolvedImgClass" value="${not empty imgClass ? imgClass : shellClass.concat('__img')}" />
<c:set var="resolvedIcon" value="${not empty placeholderIcon ? placeholderIcon : 'bi-person-fill'}" />
<c:set var="resolvedAlt" value="${not empty alt ? alt : ''}" />

<c:choose>
    <c:when test="${not empty pictureId}">
        <c:url var="userAvatarSrc" value="/images/${pictureId}" />
        <img src="${userAvatarSrc}"
             alt="<c:out value='${resolvedAlt}'/>"
             class="${resolvedImgClass}" />
    </c:when>
    <c:otherwise>
        <c:set var="placeholderShell" value="${resolvedShell}" />
        <c:if test="${not empty placeholderModifier}">
            <c:set var="placeholderShell" value="${resolvedShell} ${resolvedShell.concat(placeholderModifier)}" />
        </c:if>
        <span class="${placeholderShell}" aria-hidden="true">
            <i class="bi ${fn:escapeXml(resolvedIcon)}"></i>
        </span>
    </c:otherwise>
</c:choose>
