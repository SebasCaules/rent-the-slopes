<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%-- Atributos que el tag espera recibir --%>
<%@ attribute name="rentData" required="true" type="ar.edu.itba.paw.services.dto.RentData" %>
<%@ attribute name="role" required="true" type="java.lang.String" %>
<%@ attribute name="reviewableRentIds" required="false" type="java.util.Set" %>

<spring:message code="rentCard.from"      var="rcFrom"/>
<spring:message code="rentCard.to"        var="rcTo"/>
<spring:message code="rentCard.rentedBy"  var="rcRentedBy"/>
<spring:message code="rentCard.owner"     var="rcOwner"/>
<spring:message code="rentCard.reject"    var="rcReject"/>
<spring:message code="rentCard.accept"    var="rcAccept"/>
<spring:message code="rentCard.bookAgain" var="rcBookAgain"/>
<spring:message code="rentCard.menuAria" var="rcMenuAria"/>
<spring:message code="rentCard.cta.uploadPayment" var="rcCtaUpload"/>
<spring:message code="rentCard.cta.reviewPayment" var="rcCtaReview"/>
<spring:message code="rentCard.cta.leaveReview"   var="rcCtaLeaveReview"/>
<spring:message code="rentCard.cta.confirmReturn" var="rcCtaConfirmReturn"/>
<spring:message code="rentCard.info.awaitingResponse" var="rcInfoLabel"/>
<spring:message code="rentCard.info.awaitingApproval" var="rcInfoAwaitApproval"/>
<spring:message code="rentCard.info.awaitingPayment"  var="rcInfoAwaitPayment"/>
<spring:message code="rentCard.info.paymentInReview"  var="rcInfoPaymentReview"/>
<spring:message code="rentCard.info.iconAria"         var="rcInfoIconAria"/>
<spring:message code="productCard.prev"   var="rcPrevText"/>
<spring:message code="productCard.next"   var="rcNextText"/>

<%-- Formateadores de fecha --%>
<fmt:parseDate value="${rentData.rentFrom}" pattern="yyyy-MM-dd" var="parsedFrom" type="date" />
<fmt:parseDate value="${rentData.rentTo}" pattern="yyyy-MM-dd" var="parsedTo" type="date" />
<fmt:formatDate value="${parsedFrom}" pattern="dd/MM/yy" var="formattedFrom"/>
<fmt:formatDate value="${parsedTo}" pattern="dd/MM/yy" var="formattedTo"/>

<c:set var="rentImages" value="${rentData.productImageIds}" />
<c:set var="hasMultiple" value="${not empty rentImages and fn:length(rentImages) gt 1}" />
<%-- Confirmed-upcoming = pago aceptado pero la fecha de inicio/fin todavía no pasó. --%>
<c:set var="isConfirmedUpcoming" value="${rentData.rentStatus.completed and not rentData.finished}" />
<%-- Terminal = el rent ya no admite acciones (rejected/expired siempre,
     PAYMENT_ACCEPTED solo si la fecha de fin pasó). Controla la visibilidad del kebab. --%>
<c:set var="isTerminal"  value="${rentData.rentStatus.rejected or rentData.rentStatus.expired or rentData.finished}" />
<%-- showBanner = mostrar banner superior. Incluye confirmed-upcoming (con copy distinto). --%>
<c:set var="showBanner"  value="${isTerminal or isConfirmedUpcoming}" />
<c:set var="canReview"   value="${role == 'renter' and rentData.finished and not empty reviewableRentIds and reviewableRentIds.contains(rentData.rentId)}" />

<%-- The host wraps the card AND the kebab as siblings.
     The kebab lives OUTSIDE .product-card on purpose: the card has overflow:hidden +
     hover transform, which would clip the dropdown if it were a descendant. --%>
<div class="rent-card-host">
<div class="product-card">
    <%-- Imagen del Producto --%>
    <a href="<c:url value='/rents/${rentData.rentId}'/>" class="product-card__image-wrapper rent-card__media-link" data-pc-id="rent-${rentData.rentId}">

        <c:choose>
            <c:when test="${not empty rentImages}">
                <c:forEach var="img" items="${rentImages}" varStatus="loop">
                    <c:url var="imgUrl" value="/images/${img}"/>
                    <img class="product-card__image${loop.first ? ' product-card__image--active' : ''}"
                         src="${imgUrl}"
                         alt="${fn:escapeXml(rentData.productTitle)}" />
                </c:forEach>
            </c:when>
            <c:otherwise>
                <c:url var="placeholderUrl" value="/assets/images/product-placeholder.jpg"/>
                <img src="${placeholderUrl}"
                     alt="${fn:escapeXml(rentData.productTitle)}" class="product-card__image product-card__image--active">
            </c:otherwise>
        </c:choose>

        <c:if test="${hasMultiple}">
            <button class="product-card__arrow product-card__arrow--prev"
                    type="button"
                    onclick="pcNav(event,'rent-${rentData.rentId}',-1)"
                    aria-label="${rcPrevText}">
                <i class="bi bi-chevron-left"></i>
            </button>
            <button class="product-card__arrow product-card__arrow--next"
                    type="button"
                    onclick="pcNav(event,'rent-${rentData.rentId}',1)"
                    aria-label="${rcNextText}">
                <i class="bi bi-chevron-right"></i>
            </button>
        </c:if>
    </a>

    <%-- Banner superior. Variantes:
         - confirmed-upcoming (info, calendario): pago aceptado, esperando que llegue la fecha.
         - completed (success, check): el alquiler ya ocurrió.
         - expired (warning, reloj): la reserva caducó por timeout.
         - rejected/cancelled (danger, X): la reserva no se concretó. --%>
    <c:if test="${showBanner}">
        <c:set var="bannerIcon">
            <c:choose>
                <c:when test="${isConfirmedUpcoming}">bi-calendar-check</c:when>
                <c:when test="${rentData.finished}">bi-check2-circle</c:when>
                <c:when test="${rentData.rentStatus.expired}">bi-clock-history</c:when>
                <c:otherwise>bi-x-circle</c:otherwise>
            </c:choose>
        </c:set>
        <c:set var="bannerVariant">
            <c:choose>
                <c:when test="${isConfirmedUpcoming}">info</c:when>
                <c:when test="${rentData.finished}">success</c:when>
                <c:when test="${rentData.rentStatus.expired}">warning</c:when>
                <c:otherwise>danger</c:otherwise>
            </c:choose>
        </c:set>
        <c:choose>
            <c:when test="${isConfirmedUpcoming}">
                <spring:message code="rentCard.outcome.confirmed-upcoming.${role}" var="bannerText"/>
            </c:when>
            <c:otherwise>
                <spring:message code="rentCard.outcome.${rentData.rentStatus.slug}.${role}" var="bannerText"/>
            </c:otherwise>
        </c:choose>
        <div class="rent-card__banner rent-card__banner--${bannerVariant}" role="status">
            <i class="bi ${bannerIcon}" aria-hidden="true"></i>
            <span class="rent-card__banner-text"><c:out value="${bannerText}"/></span>
        </div>
    </c:if>

    <div class="product-card__body">
        <%-- Título del Producto --%>
        <h3 class="product-card__title">
            <a href="<c:url value='/rents/${rentData.rentId}'/>" class="rent-card__title-link rent-card__stretched-link"><c:out value="${rentData.productTitle}" /></a>
        </h3>

        <%-- Período de la reserva --%>
        <p class="product-card__subtitle">
            <c:out value="${rcFrom}"/>&nbsp;<strong><c:out value="${formattedFrom}" /></strong>&nbsp;<c:out value="${rcTo}"/>&nbsp;<strong><c:out value="${formattedTo}" /></strong>
            <br>
            <c:choose>
                <c:when test="${role == 'provider'}">
                    <c:out value="${rcRentedBy}"/>&nbsp;<strong><c:out value="${rentData.otherUser}" /></strong>
                </c:when>
                <c:otherwise>
                    <c:out value="${rcOwner}"/>&nbsp;<strong><c:out value="${rentData.otherUser}" /></strong>
                </c:otherwise>
            </c:choose>
        </p>

        <div class="rent-card__total-row">
            <div class="product-card__footer">
                <span class="product-card__location">
                    <span class="product-card__location-icon" aria-hidden="true">
                        <svg viewBox="0 0 24 24" width="14" height="14" fill="none" xmlns="http://www.w3.org/2000/svg" role="img" focusable="false">
                            <path d="M12 21C15.9 16.2 18 13.2 18 10.5C18 7.46243 15.5376 5 12.5 5C9.46243 5 7 7.46243 7 10.5C7 13.2 9.1 16.2 13 21" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>
                            <circle cx="12.5" cy="10.5" r="2" fill="currentColor"/>
                        </svg>
                    </span>
                    <c:out value="${rentData.location.name}" />
                </span>
                <%-- Precio Total --%>
                <spring:message code="currency.symbol.${rentData.currency.slug}" var="rentCardCurrencySym"/>
                <paw:rent-total-price amount="${rentData.priceAtRentTime}" currencySymbol="${rentCardCurrencySym}" cssClass="product-card__price" />
            </div>

            <%-- Sección de Acciones — varía según rol y estado de la reserva --%>
            <c:set var="status"   value="${rentData.rentStatus.name()}" />
            <c:url   var="rentUrl" value="/rents/${rentData.rentId}" />

            <div class="rent-card__action">
                <c:choose>
                    <%-- Provider: aceptar / rechazar la solicitud --%>
                    <c:when test="${role == 'provider' and status == 'PENDING'}">
                        <div class="rent-card__action-pair">
                            <form action="<c:url value='/rents/${rentData.rentId}/respond'/>" method="post"
                                  onsubmit="this.querySelector('[type=submit]').disabled=true">
                                <input type="hidden" name="accepted" value="false"/>
                                <paw:button text="${rcReject}" variant="danger-soft" type="submit" cssClass="w-100"></paw:button>
                            </form>
                            <form action="<c:url value='/rents/${rentData.rentId}/respond'/>" method="post"
                                  onsubmit="this.querySelector('[type=submit]').disabled=true">
                                <input type="hidden" name="accepted" value="true"/>
                                <paw:button text="${rcAccept}" variant="primary" type="submit" cssClass="w-100"></paw:button>
                            </form>
                        </div>
                    </c:when>

                    <%-- Provider: revisar comprobante de pago --%>
                    <c:when test="${role == 'provider' and status == 'PAYMENT_PENDING'}">
                        <a href="${rentUrl}" class="rent-card__total-link">
                            <paw:button text="${rcCtaReview}" variant="primary" cssClass="w-100"></paw:button>
                        </a>
                    </c:when>

                    <%-- Provider: confirmar que recibió el producto de vuelta --%>
                    <c:when test="${role == 'provider' and status == 'RETURN_PENDING'}">
                        <a href="${rentUrl}" class="rent-card__total-link">
                            <paw:button text="${rcCtaConfirmReturn}" variant="primary" cssClass="w-100"></paw:button>
                        </a>
                    </c:when>

                    <%-- Provider: esperando que el renter mande el comprobante --%>
                    <c:when test="${role == 'provider' and status == 'APPROVED'}">
                        <div class="rent-card__info" role="status">
                            <span class="rent-card__info-text"><c:out value="${rcInfoLabel}"/></span>
                            <button type="button"
                                    class="rent-card__info-icon"
                                    data-bs-toggle="tooltip"
                                    data-bs-placement="top"
                                    title="${fn:escapeXml(rcInfoAwaitPayment)}"
                                    aria-label="${rcInfoIconAria}">
                                <i class="bi bi-info-circle" aria-hidden="true"></i>
                            </button>
                        </div>
                    </c:when>

                    <%-- Renter: subir comprobante --%>
                    <c:when test="${role == 'renter' and status == 'APPROVED'}">
                        <a href="${rentUrl}" class="rent-card__total-link">
                            <paw:button text="${rcCtaUpload}" variant="primary" cssClass="w-100"></paw:button>
                        </a>
                    </c:when>

                    <%-- Renter: esperando aprobación del dueño --%>
                    <c:when test="${role == 'renter' and status == 'PENDING'}">
                        <div class="rent-card__info" role="status">
                            <span class="rent-card__info-text"><c:out value="${rcInfoLabel}"/></span>
                            <button type="button"
                                    class="rent-card__info-icon"
                                    data-bs-toggle="tooltip"
                                    data-bs-placement="top"
                                    title="${fn:escapeXml(rcInfoAwaitApproval)}"
                                    aria-label="${rcInfoIconAria}">
                                <i class="bi bi-info-circle" aria-hidden="true"></i>
                            </button>
                        </div>
                    </c:when>

                    <%-- Renter: comprobante en revisión --%>
                    <c:when test="${role == 'renter' and status == 'PAYMENT_PENDING'}">
                        <div class="rent-card__info" role="status">
                            <span class="rent-card__info-text"><c:out value="${rcInfoLabel}"/></span>
                            <button type="button"
                                    class="rent-card__info-icon"
                                    data-bs-toggle="tooltip"
                                    data-bs-placement="top"
                                    title="${fn:escapeXml(rcInfoPaymentReview)}"
                                    aria-label="${rcInfoIconAria}">
                                <i class="bi bi-info-circle" aria-hidden="true"></i>
                            </button>
                        </div>
                    </c:when>

                    <%-- Renter: reserva finalizada y elegible para reseña --%>
                    <c:when test="${canReview}">
                        <a href="<c:url value='/rents/${rentData.rentId}/review'/>" class="rent-card__total-link">
                            <paw:button text="${rcCtaLeaveReview}" variant="primary" cssClass="w-100"></paw:button>
                        </a>
                    </c:when>

                    <%-- Estados con banner (terminal o confirmed-upcoming): el banner superior
                         ya comunica el estado — sin acción al pie. --%>
                </c:choose>
            </div>
        </div>
    </div>
</div>
<%-- /.product-card --%>

    <%-- Kebab menu (sibling of .product-card; visible only on renter terminal) --%>
    <c:if test="${role == 'renter' and isTerminal}">
        <div class="rent-card-host__kebab dropdown">
            <button type="button"
                    class="product-card__kebab-btn"
                    data-bs-toggle="dropdown"
                    aria-expanded="false"
                    aria-label="${rcMenuAria}">
                <i class="bi bi-three-dots-vertical" aria-hidden="true"></i>
            </button>
            <ul class="dropdown-menu dropdown-menu-end product-card__kebab-menu">
                <li>
                    <a class="dropdown-item" href="<c:url value='/products/${rentData.productId}'/>">
                        <i class="bi bi-arrow-clockwise" aria-hidden="true"></i>
                        <c:out value="${rcBookAgain}"/>
                    </a>
                </li>
            </ul>
        </div>
    </c:if>
</div>
<%-- /.rent-card-host --%>

<script>
(function () {
    if (window.__pcNavInit) return;
    window.__pcNavInit = true;
    window.pcNav = function (e, cardId, dir) {
        e.preventDefault();
        e.stopPropagation();
        var wrapper = document.querySelector('[data-pc-id="' + cardId + '"]');
        if (!wrapper) return;
        var imgs = wrapper.querySelectorAll('.product-card__image');
        if (imgs.length < 2) return;
        var active = wrapper.querySelector('.product-card__image--active');
        var idx = Array.prototype.indexOf.call(imgs, active);
        var next = (idx + dir + imgs.length) % imgs.length;
        active.classList.remove('product-card__image--active');
        imgs[next].classList.add('product-card__image--active');
    };
}());
</script>
