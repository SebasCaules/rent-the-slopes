<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%-- Renders the pickup spot chosen by the renter at rent creation. Shared by both the renter and
     provider action panels so the snapshot is shown identically to both parties. --%>
<%@ attribute name="selectedPickupSpot" required="false" type="ar.edu.itba.paw.models.PickupSpot" %>

<c:if test="${not empty selectedPickupSpot}">
    <spring:message code="manage.selectedPickupSpot.label" var="spotLabel"/>
    <div class="product-pickup-spots w-100 mb-3">
        <span class="product-pickup-spots__label"><c:out value="${spotLabel}"/></span>
        <ul class="product-pickup-spots__list">
            <li class="product-attribute product-pickup-spot">
                <span class="product-attribute__icon" aria-hidden="true">
                    <i class="bi bi-geo-alt-fill"></i>
                </span>
                <span class="product-attribute__text">
                    <span class="product-attribute__value"><c:out value="${selectedPickupSpot.description}"/></span>
                    <c:if test="${not empty selectedPickupSpot.availabilityFrom}">
                        <span class="product-attribute__label product-pickup-spot__schedule">
                            <i class="bi bi-clock" aria-hidden="true"></i>
                            <spring:message code="product.pickupSpots.schedule">
                                <spring:argument value="${selectedPickupSpot.availabilityFrom}"/>
                                <spring:argument value="${selectedPickupSpot.availabilityTo}"/>
                            </spring:message>
                        </span>
                    </c:if>
                </span>
            </li>
        </ul>
    </div>
</c:if>
