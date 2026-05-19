<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<!DOCTYPE html>
<html>
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <title><spring:message code="productStats.title"/> — Rent The Slopes</title>
</head>

<body class="page-bg">

<paw:navbar />

<section class="section-secondary">
    <div class="container">

        <spring:message code="productStats.title"           var="pageTitle"/>
        <spring:message code="productStats.subtitle.for"    arguments="${stats.productTitle}" var="subtitle"/>
        <spring:message code="productStats.noData"          var="noDataText"/>
        <spring:message code="productStats.empty.value"     var="emptyVal"/>

        <%-- ============================ HEADER ============================ --%>
        <div class="mb-4">
            <paw:h1 cssClass="mb-2"><c:out value="${pageTitle}"/></paw:h1>
            <paw:p text="${subtitle}" />
        </div>

        <%-- ============================ BIG-NUMBER CARDS ============================ --%>
        <section class="stats-section">
            <div class="row g-3">

                <c:set var="conversionDisplay">
                    <c:choose>
                        <c:when test="${not empty stats.conversionRate}">
                            <c:out value="${stats.conversionRate}"/>
                        </c:when>
                        <c:otherwise><c:out value="${emptyVal}"/></c:otherwise>
                    </c:choose>
                </c:set>

                <div class="col-6 col-md-3">
                    <spring:message code="productStats.card.totalRents" var="lblTotalRents"/>
                    <paw:stat-card label="${lblTotalRents}"
                                   value="${stats.approvedRents}"
                                   icon="bi-bag-check"/>
                </div>

                <div class="col-6 col-md-3">
                    <spring:message code="productStats.card.revenue" var="lblRevenue"/>
                    <c:set var="revenueDisplay" value="${stats.currency.symbol} ${stats.totalRevenue}"/>
                    <paw:stat-card label="${lblRevenue}"
                                   value="${revenueDisplay}"
                                   icon="bi-currency-dollar"/>
                </div>

                <div class="col-6 col-md-3">
                    <spring:message code="productStats.card.totalViews" var="lblTotalViews"/>
                    <paw:stat-card label="${lblTotalViews}"
                                   value="${stats.totalViews}"
                                   icon="bi-eye"/>
                </div>

                <div class="col-6 col-md-3">
                    <spring:message code="productStats.card.identifiedViewers" var="lblIdentified"/>
                    <paw:stat-card label="${lblIdentified}"
                                   value="${stats.identifiedViewers}"
                                   icon="bi-person-check"/>
                </div>

                <div class="col-6 col-md-3">
                    <spring:message code="productStats.card.conversion" var="lblConversion"/>
                    <paw:stat-card label="${lblConversion}"
                                   value="${conversionDisplay}"
                                   icon="bi-graph-up"/>
                </div>

                <div class="col-6 col-md-3">
                    <spring:message code="productStats.card.avgDuration" var="lblAvgDuration"/>
                    <c:set var="avgDurationDisplay">
                        <c:choose>
                            <c:when test="${not empty stats.averageRentDurationDays}">
                                <c:out value="${stats.averageRentDurationDays}"/>
                            </c:when>
                            <c:otherwise><c:out value="${emptyVal}"/></c:otherwise>
                        </c:choose>
                    </c:set>
                    <paw:stat-card label="${lblAvgDuration}"
                                   value="${avgDurationDisplay}"
                                   icon="bi-calendar-range"/>
                </div>

                <div class="col-6 col-md-3">
                    <spring:message code="productStats.card.repeatRenters" var="lblRepeat"/>
                    <paw:stat-card label="${lblRepeat}"
                                   value="${stats.repeatRenters}"
                                   icon="bi-arrow-repeat"/>
                </div>

                <div class="col-6 col-md-3">
                    <spring:message code="productStats.card.reviewCount" var="lblReviewCount"/>
                    <paw:stat-card label="${lblReviewCount}"
                                   value="${stats.reviewCount}"
                                   icon="bi-chat-square-text"/>
                </div>
            </div>
        </section>

        <%-- ============================ RENT STATUS DOUGHNUT ============================ --%>
        <section class="stats-section">
            <spring:message code="productStats.chart.rentStatus" var="doughnutTitle"/>
            <paw:h2 text="${doughnutTitle}" cssClass="mb-3"/>

            <c:choose>
                <c:when test="${stats.totalRents == 0}">
                    <p class="stats-section__empty"><c:out value="${noDataText}"/></p>
                </c:when>
                <c:otherwise>
                    <%-- circumference = 2 * PI * 40 ≈ 251.33 (service uses radius 40) --%>
                    <svg width="220" height="220" viewBox="0 0 100 100" role="img"
                         aria-label="${doughnutTitle}">
                        <c:forEach var="slice" items="${stats.rentStatusSlices}">
                            <circle cx="50" cy="50" r="40"
                                    fill="none"
                                    stroke-width="20"
                                    class="<c:out value='${slice.cssClass}'/>"
                                    stroke-dasharray="${slice.dashLength} ${251.33 - slice.dashLength}"
                                    stroke-dashoffset="${slice.dashOffset}"/>
                        </c:forEach>
                    </svg>

                    <ul class="doughnut-legend">
                        <c:forEach var="slice" items="${stats.rentStatusSlices}">
                            <c:set var="swatchClass" value="doughnut-legend__swatch"/>
                            <c:choose>
                                <c:when test="${slice.cssClass == 'doughnut-slice--active'}">
                                    <c:set var="swatchClass" value="doughnut-legend__swatch doughnut-legend__swatch--active"/>
                                </c:when>
                                <c:when test="${slice.cssClass == 'doughnut-slice--finished'}">
                                    <c:set var="swatchClass" value="doughnut-legend__swatch doughnut-legend__swatch--finished"/>
                                </c:when>
                                <c:when test="${slice.cssClass == 'doughnut-slice--expired'}">
                                    <c:set var="swatchClass" value="doughnut-legend__swatch doughnut-legend__swatch--expired"/>
                                </c:when>
                                <c:when test="${slice.cssClass == 'doughnut-slice--rejected'}">
                                    <c:set var="swatchClass" value="doughnut-legend__swatch doughnut-legend__swatch--rejected"/>
                                </c:when>
                            </c:choose>
                            <li class="doughnut-legend__item">
                                <span class="${swatchClass}" aria-hidden="true"></span>
                                <c:out value="${slice.label}"/>:
                                <c:out value="${slice.count}"/>
                                (<c:out value="${slice.percent}"/>%)
                            </li>
                        </c:forEach>
                    </ul>
                </c:otherwise>
            </c:choose>
        </section>

        <%-- ============================ VIEWS OVER TIME ============================ --%>
        <section class="stats-section">
            <spring:message code="productStats.chart.viewsByMonth" var="viewsTitle"/>
            <paw:h2 text="${viewsTitle}" cssClass="mb-3"/>

            <c:choose>
                <c:when test="${stats.totalViews == 0}">
                    <p class="stats-section__empty"><c:out value="${noDataText}"/></p>
                </c:when>
                <c:otherwise>
                    <svg class="stats-chart" width="480" height="220" viewBox="0 0 480 220"
                         role="img" aria-label="${viewsTitle}">
                        <c:set var="barWidth"    value="30"/>
                        <c:set var="chartHeight" value="180"/>
                        <c:set var="idx"         value="0"/>
                        <c:forEach var="mv" items="${stats.viewsLast12Months}">
                            <c:set var="x"    value="${idx * 40 + 5}"/>
                            <c:set var="barH" value="${mv.barHeightPercent * chartHeight / 100}"/>
                            <c:set var="y"    value="${chartHeight - barH}"/>
                            <g>
                                <title><spring:message code="productStats.tooltip.month"
                                       arguments="${mv.month},${mv.value}"/></title>
                                <rect class="stats-bar" x="${x}" y="${y}"
                                      width="${barWidth}" height="${barH}"/>
                            </g>
                            <text x="${x + barWidth/2}" y="${chartHeight + 15}"
                                  text-anchor="middle" font-size="9">
                                <c:out value="${fn:substring(mv.month.month, 0, 3)}"/>
                            </text>
                            <c:set var="idx" value="${idx + 1}"/>
                        </c:forEach>
                    </svg>
                </c:otherwise>
            </c:choose>
        </section>

        <%-- ============================ REVENUE OVER TIME ============================ --%>
        <section class="stats-section">
            <spring:message code="productStats.chart.revenueByMonth" var="revTitle"/>
            <paw:h2 text="${revTitle}" cssClass="mb-3"/>

            <c:choose>
                <c:when test="${stats.totalRevenue == 0}">
                    <p class="stats-section__empty"><c:out value="${noDataText}"/></p>
                </c:when>
                <c:otherwise>
                    <svg class="stats-chart" width="480" height="220" viewBox="0 0 480 220"
                         role="img" aria-label="${revTitle}">
                        <c:set var="barWidth"    value="30"/>
                        <c:set var="chartHeight" value="180"/>
                        <c:set var="idx"         value="0"/>
                        <c:forEach var="mv" items="${stats.revenueLast12Months}">
                            <c:set var="x"    value="${idx * 40 + 5}"/>
                            <c:set var="barH" value="${mv.barHeightPercent * chartHeight / 100}"/>
                            <c:set var="y"    value="${chartHeight - barH}"/>
                            <c:set var="tooltipValue" value="${stats.currency.symbol} ${mv.value}"/>
                            <g>
                                <title><spring:message code="productStats.tooltip.month"
                                       arguments="${mv.month},${tooltipValue}"/></title>
                                <rect class="stats-bar" x="${x}" y="${y}"
                                      width="${barWidth}" height="${barH}"/>
                            </g>
                            <text x="${x + barWidth/2}" y="${chartHeight + 15}"
                                  text-anchor="middle" font-size="9">
                                <c:out value="${fn:substring(mv.month.month, 0, 3)}"/>
                            </text>
                            <c:set var="idx" value="${idx + 1}"/>
                        </c:forEach>
                    </svg>
                </c:otherwise>
            </c:choose>
        </section>

        <%-- ============================ CALENDAR HEATMAP ============================ --%>
        <section class="stats-section">
            <spring:message code="productStats.heatmap.title" var="heatTitle"/>
            <paw:h2 text="${heatTitle}" cssClass="mb-3"/>

            <div class="calendar-heatmap">
                <c:forEach var="m" items="${months}">
                    <c:set var="cellClass"
                           value="${stats.monthsWithRentsThisYear.contains(m) ? 'calendar-cell calendar-cell--active' : 'calendar-cell'}"/>
                    <div class="${cellClass}">
                        <c:out value="${m}"/>
                    </div>
                </c:forEach>
            </div>
        </section>

        <%-- ============================ REVIEWS & LOYALTY FOOTER ============================ --%>
        <section class="stats-section">
            <spring:message code="productStats.section.reviews" var="reviewsTitle"/>
            <paw:h2 text="${reviewsTitle}" cssClass="mb-3"/>

            <div class="row g-3">
                <div class="col-6 col-md-4">
                    <spring:message code="productStats.card.avgRating" var="lblAvgRating"/>
                    <c:set var="avgRatingDisplay">
                        <c:choose>
                            <c:when test="${not empty stats.averageRating}">
                                <c:out value="${stats.averageRating}"/>
                            </c:when>
                            <c:otherwise><c:out value="${emptyVal}"/></c:otherwise>
                        </c:choose>
                    </c:set>
                    <paw:stat-card label="${lblAvgRating}"
                                   value="${avgRatingDisplay}"
                                   icon="bi-star-fill"/>
                </div>

                <div class="col-6 col-md-4">
                    <paw:stat-card label="${lblReviewCount}"
                                   value="${stats.reviewCount}"
                                   icon="bi-chat-square-text"/>
                </div>

                <div class="col-6 col-md-4">
                    <paw:stat-card label="${lblRepeat}"
                                   value="${stats.repeatRenters}"
                                   icon="bi-arrow-repeat"/>
                </div>
            </div>
        </section>

    </div>
</section>

<paw:footer></paw:footer>
</body>
</html>
