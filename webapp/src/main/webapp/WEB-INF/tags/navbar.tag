<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="sec" uri="http://www.springframework.org/security/tags" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>

<c:set var="ctx" value="${pageContext.request.contextPath}" />
<c:set var="uri" value="${not empty requestScope['javax.servlet.forward.request_uri']
    ? requestScope['javax.servlet.forward.request_uri']
    : pageContext.request.requestURI}" />

<c:set var="homeClass" value="nav-link" />
<c:if test="${uri eq '/' or uri eq ctx or uri eq ctx.concat('/')}">
    <c:set var="homeClass" value="nav-link active" />
</c:if>

<c:set var="catalogClass" value="nav-link" />
<c:if test="${uri eq '/catalog' or uri eq ctx.concat('/catalog') or uri.contains('/catalog/')}">
    <c:set var="catalogClass" value="nav-link active" />
</c:if>

<c:set var="publishClass" value="nav-link" />
<c:if test="${uri eq '/publish' or uri eq ctx.concat('/publish') or uri.contains('/publish/')}">
    <c:set var="publishClass" value="nav-link active" />
</c:if>

<c:url var="homeUrl" value="/" />
<c:url var="catalogUrl" value="/catalog" />
<c:url var="logoUrl" value="/assets/images/logo.png" />
<c:url var="publishUrl" value="/publish"/>

<spring:message code="navbar.logoAlt" var="navLogoAlt"/>
<spring:message code="navbar.menu.toggle" var="navMenuToggle"/>
<spring:message code="navbar.avatar.alt" var="navAvatarAlt"/>
<spring:message code="navbar.notification.dot" var="navDotAriaAny"/>
<spring:message code="navbar.notification.profile" var="navDotAriaProfile"/>
<spring:message code="navbar.notification.myListings" var="navDotAriaMyListings"/>
<spring:message code="navbar.notification.myRentals" var="navDotAriaMyRentals"/>
<spring:message code="navbar.notification.requests" var="navDotAriaRequests"/>
<spring:message code="navbar.notification.admin" var="navDotAriaAdmin"/>

<nav class="navbar navbar-expand-lg fixed-top">
    <div class="container-fluid navbar-container">
        <a class="navbar-brand" href="${homeUrl}">
            <img src="${logoUrl}"
                 class="navbar-logo"
                 alt="${navLogoAlt}">
            <span class="navbar-text">
                <span class="navbar-title">RENT THE SLOPES</span>
                <spring:message code="navbar.tagline" var="navTagline"/>
                <span class="navbar-subtitle"><c:out value="${navTagline}"/></span>
            </span>
        </a>

        <button class="navbar-toggler" type="button"
                data-bs-toggle="collapse"
                data-bs-target="#navbarSupportedContent"
                aria-controls="navbarSupportedContent"
                aria-expanded="false"
                aria-label="${navMenuToggle}">
            <span class="navbar-toggler-icon"></span>
        </button>

        <div class="collapse navbar-collapse" id="navbarSupportedContent">
            <ul class="navbar-nav ms-auto mb-2 mb-lg-0">
                <li class="nav-item">
                    <a class="${homeClass}" href="${homeUrl}"><spring:message code="navbar.home"/></a>
                </li>
                <li class="nav-item">
                    <a class="${catalogClass}" href="${catalogUrl}"><spring:message code="navbar.catalog"/></a>
                </li>
                <li class="nav-item">
                    <a class="${publishClass}" href="${publishUrl}"><spring:message code="navbar.publish"/></a>
                </li>
            </ul>
            <ul class="navbar-nav ms-2 mb-2 mb-lg-0 align-items-center">
                <li class="nav-item d-flex align-items-center">
                    <t:lang-toggle />
                </li>
                <li class="nav-item d-flex align-items-center">
                    <t:theme-toggle />
                </li>
                <c:choose>
                    <c:when test="${not empty loggedUser}">
                        <c:url var="profileUrl" value="/profile"/>
                        <c:url var="myListingsUrl" value="/my-listings"/>
                        <c:url var="myRentsUrl" value="/dashboard/my-rents"/>
                        <c:url var="myProductsRentsUrl" value="/dashboard/my-products-rents"/>
                        <c:url var="favoritesUrl" value="/favorites"/>
                        <c:url var="myHistoryUrl" value="/my-history"/>
                        <c:url var="logoutUrl" value="/logout"/>

                        <c:set var="profileDropdownClass" value="nav-link dropdown-toggle navbar-profile" />
                        <c:if test="${uri eq '/profile' or uri eq ctx.concat('/profile') or uri.contains('/profile/')
                                    or uri.contains('/my-listings') or uri.contains('/my-rentals') or uri.contains('/my-requests')}">
                            <c:set var="profileDropdownClass" value="nav-link dropdown-toggle navbar-profile active" />
                        </c:if>

                        <li class="nav-item dropdown">
                            <a class="${profileDropdownClass}"
                               href="#"
                               id="navbarProfileDropdown"
                               role="button"
                               data-bs-toggle="dropdown"
                               aria-expanded="false">
                                <span class="navbar-profile__avatar-wrap">
                                    <span class="navbar-profile__avatar">
                                        <c:choose>
                                            <c:when test="${loggedUser.profilePictureId != null}">
                                                <c:url var="navbarAvatarUrl" value="/images/${loggedUser.profilePictureId}" />
                                                <img src="${navbarAvatarUrl}" alt="${navAvatarAlt}" class="navbar-profile__avatar-img" />
                                            </c:when>
                                            <c:otherwise>
                                                <i class="bi bi-person-fill"></i>
                                            </c:otherwise>
                                        </c:choose>
                                    </span>
                                    <t:notification-dot show="${navbarCounters.anyPending}"
                                                        ariaLabel="${navDotAriaAny}" />
                                </span>
                                <span class="navbar-profile__name"><c:out value="${loggedUser.name}" /></span>
                            </a>
                            <ul class="dropdown-menu dropdown-menu-end navbar-profile-menu" aria-labelledby="navbarProfileDropdown">
                                <li class="navbar-profile-menu__header">
                                    <span class="navbar-profile-menu__fullname">
                                        <c:out value="${loggedUser.name}" />&nbsp;<c:out value="${loggedUser.surname}" />
                                    </span>
                                    <span class="navbar-profile-menu__email">
                                        <c:out value="${loggedUser.email}" />
                                    </span>
                                </li>
                                <li><hr class="dropdown-divider" /></li>
                                <li>
                                    <a class="dropdown-item navbar-profile-menu__item" href="${profileUrl}">
                                        <span class="icon-with-dot">
                                            <i class="bi bi-person-circle"></i>
                                            <t:notification-dot show="${navbarCounters.profilePending}"
                                                                ariaLabel="${navDotAriaProfile}"
                                                                variant="inline" />
                                        </span>
                                        <span><spring:message code="navbar.profile"/></span>
                                    </a>
                                </li>
                                <li>
                                    <a class="dropdown-item navbar-profile-menu__item" href="${myListingsUrl}">
                                        <span class="icon-with-dot">
                                            <i class="bi bi-bag-check"></i>
                                            <t:notification-dot show="${navbarCounters.listingsPending}"
                                                                ariaLabel="${navDotAriaMyListings}"
                                                                variant="inline" />
                                        </span>
                                        <span><spring:message code="navbar.myListings"/></span>
                                    </a>
                                </li>
                                <li>
                                    <a class="dropdown-item navbar-profile-menu__item" href="${myRentsUrl}">
                                        <span class="icon-with-dot">
                                            <i class="bi bi-box-arrow-down"></i>
                                            <t:notification-dot show="${navbarCounters.renterPending}"
                                                                ariaLabel="${navDotAriaMyRentals}"
                                                                variant="inline" />
                                        </span>
                                        <span><spring:message code="navbar.myRentals"/></span>
                                    </a>
                                </li>
                                <li>
                                    <a class="dropdown-item navbar-profile-menu__item" href="${myProductsRentsUrl}">
                                        <span class="icon-with-dot">
                                            <i class="bi bi-inbox"></i>
                                            <t:notification-dot show="${navbarCounters.providerPending}"
                                                                ariaLabel="${navDotAriaRequests}"
                                                                variant="inline" />
                                        </span>
                                        <span><spring:message code="navbar.requests"/></span>
                                    </a>
                                </li>
                                <li>
                                    <a class="dropdown-item navbar-profile-menu__item" href="${favoritesUrl}">
                                        <i class="bi bi-heart"></i>
                                        <span><spring:message code="navbar.favorites"/></span>
                                    </a>
                                </li>
                                <li>
                                    <a class="dropdown-item navbar-profile-menu__item" href="${myHistoryUrl}">
                                        <i class="bi bi-clock-history"></i>
                                        <span><spring:message code="navbar.myHistory"/></span>
                                    </a>
                                </li>
                                <sec:authorize access="hasRole('ADMIN')">
                                    <li><hr class="dropdown-divider" /></li>
                                    <li>
                                        <c:url var="adminUrl" value="/admin/users"/>
                                        <a class="dropdown-item navbar-profile-menu__item" href="${adminUrl}">
                                            <span class="icon-with-dot">
                                                <i class="bi bi-shield-lock"></i>
                                                <t:notification-dot show="${navbarCounters.adminPending}"
                                                                    ariaLabel="${navDotAriaAdmin}"
                                                                    variant="inline" />
                                            </span>
                                            <span><spring:message code="navbar.admin"/></span>
                                        </a>
                                    </li>
                                </sec:authorize>
                                <li><hr class="dropdown-divider" /></li>
                                <li>
                                    <form action="${logoutUrl}" method="post" class="navbar-profile-menu__logout-form">
                                        <button type="submit" class="dropdown-item navbar-profile-menu__item navbar-profile-menu__item--danger">
                                            <i class="bi bi-box-arrow-right"></i>
                                            <span><spring:message code="navbar.logout" /></span>
                                        </button>
                                    </form>
                                </li>
                            </ul>
                        </li>
                    </c:when>
                    <c:otherwise>
                        <li class="nav-item">
                            <c:url var="navLoginUrl" value="/login"/>
                            <a class="btn btn-custom btn-primary-custom btn-sm-custom" href="${navLoginUrl}">
                                <spring:message code="navbar.login" />
                            </a>
                        </li>
                    </c:otherwise>
                </c:choose>
            </ul>
        </div>
    </div>
</nav>
