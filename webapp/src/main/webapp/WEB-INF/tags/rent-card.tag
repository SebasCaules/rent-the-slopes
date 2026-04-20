<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%-- Atributos que el tag espera recibir --%>
<%@ attribute name="rentData" required="true" type="ar.edu.itba.paw.webapp.dto.RentData" %>
<%@ attribute name="role" required="true" type="java.lang.String" %>

<%-- Formateadores de fecha y moneda --%>
<fmt:setLocale value="es_AR"/>

<fmt:parseDate value="${rentData.rentFrom}" pattern="yyyy-MM-dd" var="parsedFrom" type="date" />
<fmt:parseDate value="${rentData.rentTo}" pattern="yyyy-MM-dd" var="parsedTo" type="date" />
<fmt:formatDate value="${parsedFrom}" pattern="dd/MM/yy" var="formattedFrom"/>
<fmt:formatDate value="${parsedTo}" pattern="dd/MM/yy" var="formattedTo"/>

<div class="product-card">
    <%-- Imagen del Producto --%>
    <a href="<c:url value='/products/${rentData.productId}'/>" class="product-card__image-wrapper" style="display: block; position: relative;">

        <%-- Badge del estado sobre la imagen (arriba a la izquierda) --%>
        <paw:rent-status-badge status="${rentData.rentStatus}" />

        <c:choose>
            <c:when test="${not empty rentData.productImageId}">
                <img src="${pageContext.request.contextPath}/images/${rentData.productImageId}" alt="${rentData.productTitle}" class="product-card__image product-card__image--active">
            </c:when>
            <c:otherwise>
                <img src="${pageContext.request.contextPath}/assets/images/product-placeholder.jpg" alt="${rentData.productTitle}" class="product-card__image product-card__image--active">
            </c:otherwise>
        </c:choose>
    </a>

    <div class="product-card__body">
        <%-- Título del Producto --%>
        <h3 class="product-card__title">
            <a href="<c:url value='/products/${rentData.productId}'/>" style="text-decoration: none; color: inherit;">${rentData.productTitle}</a>
        </h3>

        <%-- Período de la reserva --%>
        <p class="product-card__subtitle">
            Desde el <strong>${formattedFrom}</strong> al <strong>${formattedTo}</strong>
            <br>
            <c:choose>
                <c:when test="${role == 'provider'}">
                    Reservado por: <strong>${rentData.otherUser}</strong>
                </c:when>
                <c:otherwise>
                    Dueño: <strong>${rentData.otherUser}</strong>
                </c:otherwise>
            </c:choose>
        </p>

        <div class="product-card__footer">
            <%-- Precio Total --%>
            <paw:rent-total-price amount="${rentData.priceAtRentTime}" currencySymbol="$" cssClass="product-card__price" />
        </div>

        <%-- Sección de Acciones --%>
        <c:choose>
            <c:when test="${role == 'provider' && rentData.rentStatus.name() == 'PENDING'}">
                <div class="rent-actions">
                    <div style="display: flex; gap: 1.5rem; margin-top: 1rem;">
                        <form action="<c:url value='/rents/${rentData.rentId}/reject'/>" method="post" style="flex: 1;">
                            <paw:button text="Rechazar" variant="danger-soft"></paw:button>
                        </form>
                        <form action="<c:url value='/rents/${rentData.rentId}/approve'/>" method="post" style="flex: 1;">
                            <paw:button text="Aceptar" variant="success-soft"></paw:button>
                        </form>
                    </div>
                </div>
            </c:when>
            <c:when test="${role == 'renter'}">
                <div style="margin-top: 1rem;">
                    <a href="<c:url value='/products/${rentData.productId}'/>" style="text-decoration: none; display: block;">
                        <paw:button text="Reservar de nuevo" cssClass="w-100"></paw:button>
                    </a>
                </div>
            </c:when>
        </c:choose>
    </div>
</div>
