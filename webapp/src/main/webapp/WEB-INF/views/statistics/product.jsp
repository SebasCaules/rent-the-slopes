<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="fmt"    uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <c:url var="statsCssUrl" value="/css/stats.css" />
    <link rel="stylesheet" href="${statsCssUrl}" />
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

        <%-- Tooltip explanations — one per unique metric --%>
        <spring:message code="productStats.card.totalRents.explain"        var="explTotalRents"/>
        <spring:message code="productStats.card.revenue.explain"           var="explRevenue"/>
        <spring:message code="productStats.card.totalViews.explain"        var="explTotalViews"/>
        <spring:message code="productStats.card.identifiedViewers.explain" var="explIdentified"/>
        <spring:message code="productStats.card.conversion.explain"        var="explConversion"/>
        <spring:message code="productStats.card.avgDuration.explain"       var="explAvgDuration"/>
        <spring:message code="productStats.card.repeatRenters.explain"     var="explRepeat"/>
        <spring:message code="productStats.card.reviewCount.explain"       var="explReviewCount"/>
        <spring:message code="productStats.card.avgRating.explain"         var="explAvgRating"/>

        <%-- ============================ HEADER ============================ --%>
        <c:url var="backUrl" value="/products/${stats.productId}"/>
        <spring:message code="productStats.back.toProduct" var="statsBackLabel"/>
        <paw:page-header title="${pageTitle}"
                         subtitle="${subtitle}"
                         backHref="${backUrl}"
                         backText="${statsBackLabel}"
                         cssClass="stats-hero stats-hero--animate"
                         titleCssClass="stats-hero__title mb-2"
                         subtitleCssClass="text text-subtitle"/>

        <%-- ============================ BIG-NUMBER CARDS ============================ --%>
        <section class="stats-section stats-reveal">
            <div class="row g-3 stats-cards-grid">

                <c:set var="conversionDisplay">
                    <c:choose>
                        <c:when test="${not empty stats.conversionRate}">
                            <fmt:formatNumber value="${stats.conversionRate}" type="percent" maxFractionDigits="2" minFractionDigits="2"/>
                        </c:when>
                        <c:otherwise><c:out value="${emptyVal}"/></c:otherwise>
                    </c:choose>
                </c:set>

                <div class="col-6 col-md-3">
                    <spring:message code="productStats.card.totalRents" var="lblTotalRents"/>
                    <paw:stat-card label="${lblTotalRents}"
                                   value="${stats.approvedRents}"
                                   numeric="true"
                                   icon="bi-bag-check"
                                   explanation="${explTotalRents}"/>
                </div>

                <div class="col-6 col-md-3">
                    <spring:message code="productStats.card.revenue" var="lblRevenue"/>
                    <fmt:formatNumber value="${stats.totalRevenue}" maxFractionDigits="2" minFractionDigits="2" var="totalRevenueFormatted"/>
                    <c:set var="revenueDisplay" value="${stats.currency.symbol} ${totalRevenueFormatted}"/>
                    <paw:stat-card label="${lblRevenue}"
                                   value="${revenueDisplay}"
                                   icon="bi-currency-dollar"
                                   explanation="${explRevenue}"/>
                </div>

                <div class="col-6 col-md-3">
                    <spring:message code="productStats.card.totalViews" var="lblTotalViews"/>
                    <paw:stat-card label="${lblTotalViews}"
                                   value="${stats.totalViews}"
                                   numeric="true"
                                   icon="bi-eye"
                                   explanation="${explTotalViews}"/>
                </div>

                <div class="col-6 col-md-3">
                    <spring:message code="productStats.card.identifiedViewers" var="lblIdentified"/>
                    <paw:stat-card label="${lblIdentified}"
                                   value="${stats.identifiedViewers}"
                                   numeric="true"
                                   icon="bi-person-check"
                                   explanation="${explIdentified}"/>
                </div>

                <div class="col-6 col-md-3">
                    <spring:message code="productStats.card.conversion" var="lblConversion"/>
                    <paw:stat-card label="${lblConversion}"
                                   value="${conversionDisplay}"
                                   icon="bi-graph-up"
                                   explanation="${explConversion}"/>
                </div>

                <div class="col-6 col-md-3">
                    <spring:message code="productStats.card.avgDuration" var="lblAvgDuration"/>
                    <c:set var="avgDurationDisplay">
                        <c:choose>
                            <c:when test="${not empty stats.averageRentDurationDays}">
                                <fmt:formatNumber value="${stats.averageRentDurationDays}" maxFractionDigits="2" minFractionDigits="2"/>
                            </c:when>
                            <c:otherwise><c:out value="${emptyVal}"/></c:otherwise>
                        </c:choose>
                    </c:set>
                    <paw:stat-card label="${lblAvgDuration}"
                                   value="${avgDurationDisplay}"
                                   icon="bi-calendar-range"
                                   explanation="${explAvgDuration}"/>
                </div>

                <div class="col-6 col-md-3">
                    <spring:message code="productStats.card.repeatRenters" var="lblRepeat"/>
                    <paw:stat-card label="${lblRepeat}"
                                   value="${stats.repeatRenters}"
                                   numeric="true"
                                   icon="bi-arrow-repeat"
                                   explanation="${explRepeat}"/>
                </div>

                <div class="col-6 col-md-3">
                    <spring:message code="productStats.card.reviewCount" var="lblReviewCount"/>
                    <paw:stat-card label="${lblReviewCount}"
                                   value="${stats.reviewCount}"
                                   numeric="true"
                                   icon="bi-chat-square-text"
                                   explanation="${explReviewCount}"/>
                </div>
            </div>
        </section>

        <%-- ============================ RENT STATUS DOUGHNUT ============================ --%>
        <section class="stats-section stats-reveal">
            <spring:message code="productStats.chart.rentStatus" var="doughnutTitle"/>
            <paw:h2 text="${doughnutTitle}" cssClass="mb-3"/>

            <c:choose>
                <c:when test="${stats.totalRents == 0}">
                    <div class="surface-card surface-card--empty p-4 text-center">
                        <i class="bi bi-pie-chart stats-empty__icon" aria-hidden="true"></i>
                        <paw:p text="${noDataText}" cssClass="text text-meta mb-0"/>
                    </div>
                </c:when>
                <c:otherwise>
                    <div class="surface-card p-4 doughnut-card">
                        <div class="doughnut-card__chart">
                            <%-- circumference = 2 * PI * 40 ≈ 251.33 (service uses radius 40) --%>
                            <svg class="doughnut-svg" viewBox="-10 -10 120 120"
                                 preserveAspectRatio="xMidYMid meet"
                                 role="img" aria-label="${doughnutTitle}">
                                <circle class="doughnut-svg__track" cx="50" cy="50" r="40" fill="none"/>
                                <c:forEach var="slice" items="${stats.rentStatusSlices}">
                                    <c:set var="sliceStatus" value="${fn:substringAfter(slice.cssClass, '--')}"/>
                                    <circle cx="50" cy="50" r="40"
                                            fill="none"
                                            class="doughnut-slice <c:out value='${slice.cssClass}'/>"
                                            data-status="<c:out value='${sliceStatus}'/>"
                                            stroke-dasharray="${slice.dashLength} ${251.33 - slice.dashLength}"
                                            stroke-dashoffset="${slice.dashOffset}"/>
                                </c:forEach>
                                <text class="doughnut-svg__total-value"
                                      x="50" y="50"
                                      text-anchor="middle"
                                      dominant-baseline="central"><c:out value="${stats.totalRents}"/></text>
                            </svg>
                        </div>

                        <ul class="doughnut-legend">
                            <c:forEach var="slice" items="${stats.rentStatusSlices}">
                                <c:set var="swatchClass" value="doughnut-legend__swatch"/>
                                <c:set var="sliceLabel"  value=""/>
                                <c:set var="sliceStatus" value="${fn:substringAfter(slice.cssClass, '--')}"/>
                                <c:choose>
                                    <c:when test="${slice.cssClass == 'doughnut-slice--active'}">
                                        <c:set var="swatchClass" value="doughnut-legend__swatch doughnut-legend__swatch--active"/>
                                        <spring:message code="productStats.doughnut.active" var="sliceLabel"/>
                                    </c:when>
                                    <c:when test="${slice.cssClass == 'doughnut-slice--finished'}">
                                        <c:set var="swatchClass" value="doughnut-legend__swatch doughnut-legend__swatch--finished"/>
                                        <spring:message code="productStats.doughnut.finished" var="sliceLabel"/>
                                    </c:when>
                                    <c:when test="${slice.cssClass == 'doughnut-slice--expired'}">
                                        <c:set var="swatchClass" value="doughnut-legend__swatch doughnut-legend__swatch--expired"/>
                                        <spring:message code="productStats.doughnut.expired" var="sliceLabel"/>
                                    </c:when>
                                    <c:when test="${slice.cssClass == 'doughnut-slice--rejected'}">
                                        <c:set var="swatchClass" value="doughnut-legend__swatch doughnut-legend__swatch--rejected"/>
                                        <spring:message code="productStats.doughnut.rejected" var="sliceLabel"/>
                                    </c:when>
                                </c:choose>
                                <li class="doughnut-legend__item text text-meta"
                                    data-status="<c:out value='${sliceStatus}'/>">
                                    <span class="${swatchClass}" aria-hidden="true"></span>
                                    <span class="doughnut-legend__label"><c:out value="${sliceLabel}"/></span>
                                    <span class="doughnut-legend__count">
                                        <c:out value="${slice.count}"/> (<fmt:formatNumber value="${slice.percent}" maxFractionDigits="2" minFractionDigits="2"/>%)
                                    </span>
                                </li>
                            </c:forEach>
                        </ul>
                    </div>
                </c:otherwise>
            </c:choose>
        </section>

        <%-- ============================ MONTHLY CHARTS (side-by-side on ≥ lg) ============================ --%>
        <div class="row g-3 stats-section stats-reveal">

            <%-- ---------- VIEWS OVER TIME ---------- --%>
            <div class="col-12 col-lg-6">
                <spring:message code="productStats.chart.viewsByMonth" var="viewsTitle"/>
                <paw:h2 text="${viewsTitle}" cssClass="mb-3"/>

                <c:choose>
                    <c:when test="${stats.totalViews == 0}">
                        <div class="surface-card surface-card--empty p-4 text-center">
                            <i class="bi bi-bar-chart-line stats-empty__icon" aria-hidden="true"></i>
                            <paw:p text="${noDataText}" cssClass="text text-meta mb-0"/>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <div class="surface-card p-3">
                            <svg class="stats-chart" viewBox="0 0 480 220"
                                 preserveAspectRatio="xMidYMid meet"
                                 role="img" aria-label="${viewsTitle}">
                                <line class="stats-chart__baseline" x1="0" y1="180" x2="480" y2="180"/>
                                <c:set var="barWidth"    value="30"/>
                                <c:set var="chartHeight" value="180"/>
                                <c:set var="idx"         value="0"/>
                                <c:forEach var="mv" items="${stats.viewsLast12Months}">
                                    <c:set var="x"          value="${idx * 40 + 5}"/>
                                    <c:set var="barH"       value="${mv.barHeightPercent * chartHeight / 100}"/>
                                    <c:set var="y"          value="${chartHeight - barH}"/>
                                    <c:set var="monthLabel" value="${fn:substring(mv.month.month, 0, 3)} ${mv.month.year}"/>
                                    <spring:message code="productStats.tooltip.month"
                                                    arguments="${monthLabel},${mv.value}" var="barTooltip"/>
                                    <rect class="stats-bar"
                                          x="${x}" y="${y}"
                                          width="${barWidth}" height="${barH}"
                                          tabindex="0"
                                          data-bs-toggle="tooltip"
                                          data-bs-placement="top"
                                          data-bs-trigger="hover focus"
                                          aria-label="${barTooltip}"
                                          title="${barTooltip}"/>
                                    <text x="${x + barWidth/2}" y="${chartHeight + 15}"
                                          text-anchor="middle">
                                        <c:out value="${fn:substring(mv.month.month, 0, 3)}"/>
                                    </text>
                                    <c:set var="idx" value="${idx + 1}"/>
                                </c:forEach>
                            </svg>
                        </div>
                    </c:otherwise>
                </c:choose>
            </div>

            <%-- ---------- REVENUE OVER TIME ---------- --%>
            <div class="col-12 col-lg-6">
                <spring:message code="productStats.chart.revenueByMonth" var="revTitle"/>
                <paw:h2 text="${revTitle}" cssClass="mb-3"/>

                <c:choose>
                    <c:when test="${stats.totalRevenue == 0}">
                        <div class="surface-card surface-card--empty p-4 text-center">
                            <i class="bi bi-currency-dollar stats-empty__icon" aria-hidden="true"></i>
                            <paw:p text="${noDataText}" cssClass="text text-meta mb-0"/>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <div class="surface-card p-3">
                            <svg class="stats-chart" viewBox="0 0 480 220"
                                 preserveAspectRatio="xMidYMid meet"
                                 role="img" aria-label="${revTitle}">
                                <line class="stats-chart__baseline" x1="0" y1="180" x2="480" y2="180"/>
                                <c:set var="barWidth"    value="30"/>
                                <c:set var="chartHeight" value="180"/>
                                <c:set var="idx"         value="0"/>
                                <c:forEach var="mv" items="${stats.revenueLast12Months}">
                                    <c:set var="x"           value="${idx * 40 + 5}"/>
                                    <c:set var="barH"        value="${mv.barHeightPercent * chartHeight / 100}"/>
                                    <c:set var="y"           value="${chartHeight - barH}"/>
                                    <c:set var="monthLabel"  value="${fn:substring(mv.month.month, 0, 3)} ${mv.month.year}"/>
                                    <fmt:formatNumber value="${mv.value}" maxFractionDigits="2" minFractionDigits="2" var="monthRevenueFormatted"/>
                                    <c:set var="tooltipValue" value="${stats.currency.symbol} ${monthRevenueFormatted}"/>
                                    <spring:message code="productStats.tooltip.month"
                                                    arguments="${monthLabel},${tooltipValue}" var="barTooltip"/>
                                    <rect class="stats-bar"
                                          x="${x}" y="${y}"
                                          width="${barWidth}" height="${barH}"
                                          tabindex="0"
                                          data-bs-toggle="tooltip"
                                          data-bs-placement="top"
                                          data-bs-trigger="hover focus"
                                          aria-label="${barTooltip}"
                                          title="${barTooltip}"/>
                                    <text x="${x + barWidth/2}" y="${chartHeight + 15}"
                                          text-anchor="middle">
                                        <c:out value="${fn:substring(mv.month.month, 0, 3)}"/>
                                    </text>
                                    <c:set var="idx" value="${idx + 1}"/>
                                </c:forEach>
                            </svg>
                        </div>
                    </c:otherwise>
                </c:choose>
            </div>
        </div>

        <%-- ============================ CALENDAR HEATMAP ============================ --%>
        <section class="stats-section stats-reveal">
            <spring:message code="productStats.heatmap.title" var="heatTitle"/>
            <paw:h2 text="${heatTitle}" cssClass="mb-3"/>

            <div class="calendar-heatmap">
                <c:forEach var="m" items="${months}">
                    <c:set var="cellClass"
                           value="${stats.monthsWithRentsThisYear.contains(m) ? 'calendar-cell calendar-cell--active text text-meta' : 'calendar-cell text text-meta'}"/>
                    <div class="${cellClass}" title="<c:out value='${m}'/>">
                        <span class="calendar-cell__label"><c:out value="${fn:substring(m, 0, 3)}"/></span>
                        <c:if test="${stats.monthsWithRentsThisYear.contains(m)}">
                            <i class="bi bi-check2 calendar-cell__check" aria-hidden="true"></i>
                        </c:if>
                    </div>
                </c:forEach>
            </div>
        </section>

        <%-- ============================ REVIEWS & LOYALTY FOOTER ============================ --%>
        <section class="stats-section stats-reveal">
            <spring:message code="productStats.section.reviews" var="reviewsTitle"/>
            <paw:h2 text="${reviewsTitle}" cssClass="mb-3"/>

            <div class="row g-3 stats-cards-grid">
                <div class="col-6 col-md-4">
                    <spring:message code="productStats.card.avgRating" var="lblAvgRating"/>
                    <c:set var="avgRatingDisplay">
                        <c:choose>
                            <c:when test="${not empty stats.averageRating}">
                                <fmt:formatNumber value="${stats.averageRating}" maxFractionDigits="2" minFractionDigits="2"/>
                            </c:when>
                            <c:otherwise><c:out value="${emptyVal}"/></c:otherwise>
                        </c:choose>
                    </c:set>
                    <paw:stat-card label="${lblAvgRating}"
                                   value="${avgRatingDisplay}"
                                   icon="bi-star-fill"
                                   explanation="${explAvgRating}"/>
                </div>

                <div class="col-6 col-md-4">
                    <paw:stat-card label="${lblReviewCount}"
                                   value="${stats.reviewCount}"
                                   numeric="true"
                                   icon="bi-chat-square-text"
                                   explanation="${explReviewCount}"/>
                </div>

                <div class="col-6 col-md-4">
                    <paw:stat-card label="${lblRepeat}"
                                   value="${stats.repeatRenters}"
                                   numeric="true"
                                   icon="bi-arrow-repeat"
                                   explanation="${explRepeat}"/>
                </div>
            </div>
        </section>

    </div>
</section>

<paw:footer></paw:footer>

<script defer>
    document.addEventListener('DOMContentLoaded', function () {
        if (!window.bootstrap || !window.bootstrap.Tooltip) return;
        document.querySelectorAll('.stat-card[data-bs-toggle="tooltip"]').forEach(function (el) {
            new window.bootstrap.Tooltip(el);
        });
        // SVG bars: container 'body' keeps the popup outside the SVG viewport so it doesn't get clipped
        document.querySelectorAll('.stats-bar[data-bs-toggle="tooltip"]').forEach(function (el) {
            new window.bootstrap.Tooltip(el, { container: 'body' });
        });
    });
</script>
</body>
</html>
