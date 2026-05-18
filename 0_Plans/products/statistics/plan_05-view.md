# Phase 5 — View (JSP, CSS, tags, i18n, product-card link)

> Part of the per-product statistics feature. See the parent plan at
> [`0_Plans/products/plan_provider-statistics.md`](../plan_provider-statistics.md) for full context.
> **Prerequisites:** All previous phases (1–4).

---

## Goal

Build the complete frontend: CSS, a reusable tag, the stats JSP, the product-card dropdown link, and all i18n keys.

---

## 1. CSS — `stats.css`

**Location:** `webapp/src/main/webapp/css/stats.css`

Define:

```css
/* Stat cards */
.stat-card { ... }
.stat-card__icon { ... }
.stat-card__value { ... }
.stat-card__label { ... }
.stat-card__hint { ... }

/* SVG bar chart */
.stats-chart { ... }
.stats-bar { ... }
.stats-bar:hover { ... }

/* Doughnut */
.doughnut-slice--active    { stroke: var(--color-active,   #4e9af1); }
.doughnut-slice--accepted  { stroke: var(--color-accepted, #43c97e); }
.doughnut-slice--expired   { stroke: var(--color-expired,  #adb5bd); }
.doughnut-slice--rejected  { stroke: var(--color-rejected, #f87171); }

/* Calendar heatmap */
.calendar-heatmap { display: grid; grid-template-columns: repeat(12, 1fr); gap: 0.5rem; }
.calendar-cell { ... }
.calendar-cell--active { background-color: var(--color-accepted, #43c97e); }
```

Use the existing CSS colour variables from `colors.css` wherever possible.

### Register in `head.jsp`

**File:** `webapp/src/main/webapp/WEB-INF/views/layout/head.jsp`

Add after the `dashboard.css` `<link>` tag:

```jsp
<link rel="stylesheet" href="<c:url value='/css/stats.css'/>">
```

---

## 2. Tag — `stat-card.tag`

**Location:** `webapp/src/main/webapp/WEB-INF/tags/stat-card.tag`

```jsp
<%@ tag pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ attribute name="label" required="true" %>
<%@ attribute name="value" required="true" %>
<%@ attribute name="icon"  required="false" %>
<%@ attribute name="hint"  required="false" %>
<div class="stat-card">
    <c:if test="${not empty icon}">
        <div class="stat-card__icon"><i class="bi ${icon}"></i></div>
    </c:if>
    <div class="stat-card__value"><c:out value="${value}"/></div>
    <div class="stat-card__label"><c:out value="${label}"/></div>
    <c:if test="${not empty hint}">
        <div class="stat-card__hint"><c:out value="${hint}"/></div>
    </c:if>
</div>
```

---

## 3. JSP — `statistics/product.jsp`

**Location:** `webapp/src/main/webapp/WEB-INF/views/statistics/product.jsp`

Create the `statistics/` subdirectory if needed.

Structure (top to bottom):

### Header

```jsp
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<paw:navbar />

<spring:message code="productStats.title" var="pageTitle"/>
<paw:h1 text="${pageTitle}"/>
<spring:message code="productStats.subtitle.for" arguments="${stats.productTitle}" var="subtitle"/>
<paw:p text="${subtitle}"/>
```

### Big-number cards

```jsp
<spring:message code="productStats.empty.value" var="emptyVal"/>

<div class="row g-3">
    <div class="col-6 col-md-3">
        <spring:message code="productStats.card.totalRents" var="lbl"/>
        <paw:stat-card label="${lbl}" value="${stats.approvedRents}" icon="bi-bag-check"/>
    </div>
    <%-- repeat for revenue, totalViews, identifiedViewers, conversion, avgRating,
         reviewCount, avgDuration, repeatRenters.
         Use <c:choose> to render emptyVal when the value is null or 0. --%>
</div>
```

For nullable fields (`conversionRate`, `averageRating`, `averageRentDurationDays`):

```jsp
<paw:stat-card label="${lbl}"
               value="${not empty stats.conversionRate ? stats.conversionRate : emptyVal}"/>
```

For revenue (single currency per product lifetime):

```jsp
<div class="col-6 col-md-3">
    <spring:message code="productStats.card.revenue" var="lbl"/>
    <paw:stat-card label="${lbl}"
                   value="${stats.currency.symbol} ${stats.totalRevenue}"
                   icon="bi-currency-dollar"/>
</div>
```

### Rent status doughnut

```jsp
<spring:message code="productStats.chart.rentStatus" var="doughnutTitle"/>
<paw:h2 text="${doughnutTitle}"/>

<c:choose>
    <c:when test="${empty stats.rentStatusSlices}">
        <spring:message code="productStats.noData"/>
    </c:when>
    <c:otherwise>
        <%-- circumference = 2 * PI * 40 ≈ 251.33 --%>
        <svg width="200" height="200" viewBox="0 0 100 100">
            <c:forEach var="slice" items="${stats.rentStatusSlices}">
                <circle cx="50" cy="50" r="40"
                        fill="none"
                        stroke-width="20"
                        class="<c:out value='${slice.cssClass}'/>"
                        stroke-dasharray="<c:out value='${slice.dashLength}'/> 251.33"
                        stroke-dashoffset="<c:out value='${slice.dashOffset}'/>"/>
            </c:forEach>
        </svg>
        <%-- legend --%>
        <ul>
            <c:forEach var="slice" items="${stats.rentStatusSlices}">
                <li><c:out value="${slice.label}"/>: <c:out value="${slice.count}"/>
                    (<c:out value="${slice.percent}"/>%)</li>
            </c:forEach>
        </ul>
    </c:otherwise>
</c:choose>
```

### Views over time bar chart

```jsp
<spring:message code="productStats.chart.viewsByMonth" var="viewsTitle"/>
<paw:h2 text="${viewsTitle}"/>

<svg class="stats-chart" width="480" height="220" viewBox="0 0 480 220">
    <c:set var="barWidth" value="30"/>
    <c:set var="chartHeight" value="180"/>
    <c:set var="idx" value="0"/>
    <c:forEach var="mv" items="${stats.viewsLast12Months}">
        <c:set var="x" value="${idx * 40 + 5}"/>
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
            <c:out value="${mv.month.month}"/>
        </text>
        <c:set var="idx" value="${idx + 1}"/>
    </c:forEach>
</svg>
```

### Revenue over time bar chart

```jsp
<spring:message code="productStats.chart.revenueByMonth" var="revTitle"/>
<paw:h2 text="${revTitle}"/>

<c:choose>
    <c:when test="${empty stats.revenueLast12Months}">
        <spring:message code="productStats.noData"/>
    </c:when>
    <c:otherwise>
        <%-- single bar chart — one currency per product lifetime --%>
        <svg class="stats-chart" width="480" height="220" viewBox="0 0 480 220">
            <c:set var="barWidth"    value="30"/>
            <c:set var="chartHeight" value="180"/>
            <c:set var="idx"         value="0"/>
            <c:forEach var="mv" items="${stats.revenueLast12Months}">
                <c:set var="x"    value="${idx * 40 + 5}"/>
                <c:set var="barH" value="${mv.barHeightPercent * chartHeight / 100}"/>
                <c:set var="y"    value="${chartHeight - barH}"/>
                <g>
                    <title><spring:message code="productStats.tooltip.month"
                           arguments="${mv.month},${stats.currency.symbol} ${mv.value}"/></title>
                    <rect class="stats-bar" x="${x}" y="${y}"
                          width="${barWidth}" height="${barH}"/>
                </g>
                <text x="${x + barWidth/2}" y="${chartHeight + 15}"
                      text-anchor="middle" font-size="9">
                    <c:out value="${mv.month.month}"/>
                </text>
                <c:set var="idx" value="${idx + 1}"/>
            </c:forEach>
        </svg>
    </c:otherwise>
</c:choose>
```

### Calendar heatmap

```jsp
<spring:message code="productStats.heatmap.title" var="heatTitle"/>
<paw:h2 text="${heatTitle}"/>

<div class="calendar-heatmap">
    <%-- iterate Jan..Dec and highlight if month is in stats.monthsWithRentsThisYear --%>
    <c:forEach var="m" items="${months}">  <%-- pass months list from controller or use JSTL --%>
        <div class="calendar-cell ${stats.monthsWithRentsThisYear.contains(m) ? 'calendar-cell--active' : ''}">
            <c:out value="${m}"/>
        </div>
    </c:forEach>
</div>
```

> **Note for the controller (Phase 4 addendum):** add `mav.addObject("months", java.time.Month.values())` so the JSP can iterate all 12 months.

### Reviews & loyalty footer

```jsp
<paw:h2 text="..."/>
<spring:message code="productStats.card.avgRating" var="ratingLbl"/>
<paw:stat-card label="${ratingLbl}"
               value="${not empty stats.averageRating ? stats.averageRating : emptyVal}"
               icon="bi-star-fill"/>
<%-- reviewCount and repeatRenters similarly --%>
```

### Footer

```jsp
<paw:footer/>
```

---

## 4. Product card — add "Statistics" link

**File:** `webapp/src/main/webapp/WEB-INF/tags/product-card.tag`

At the top where other `spring:message` labels are declared, add:

```jsp
<spring:message code="productCard.stats" var="pcStatsText"/>
```

Inside the three-dots dropdown (the `<c:if test="${not empty editUrl}">` block), **between** the "View" item and the "Delete" item, add:

```jsp
<li>
    <c:url value="/products/${resolvedId}/stats" var="statsUrl"/>
    <a class="dropdown-item" href="${statsUrl}">
        <i class="bi bi-bar-chart me-2"></i><c:out value="${pcStatsText}"/>
    </a>
</li>
```

---

## 5. i18n keys

**Files:** `webapp/src/main/resources/i18n/messages.properties` and `messages_en.properties`

Add a `## Statistics` section to both files:

```properties
productCard.stats=Estadísticas
productStats.title=Estadísticas del producto
productStats.subtitle.for=Estadísticas para «{0}»
productStats.noData=Sin datos aún
productStats.empty.value=—
productStats.card.totalRents=Reservas completadas
productStats.card.revenue=Ingresos
productStats.card.totalViews=Vistas totales
productStats.card.identifiedViewers=Visitantes únicos
productStats.card.conversion=Tasa de conversión
productStats.card.avgRating=Calificación promedio
productStats.card.reviewCount=Reseñas
productStats.card.avgDuration=Duración promedio (días)
productStats.card.repeatRenters=Locatarios frecuentes
productStats.chart.rentStatus=Estado de reservas
productStats.chart.viewsByMonth=Vistas por mes
productStats.chart.revenueByMonth=Ingresos por mes
productStats.heatmap.title=Meses con reservas (año actual)
productStats.tooltip.month={0}: {1}
```

In `messages_en.properties` add the English equivalents.

---

## Verification

```bash
cd webapp && mvn jetty:run
```

Then manually verify:

1. Log in as a provider → `/my-listings` → three-dots dropdown → "Statistics" link appears.
2. Click it → `/products/{id}/stats` renders with header, stat cards, doughnut, bar charts, heatmap.
3. A product with no rents / views / reviews renders without errors — all cards show `—` or `0`.
4. Log in as a different user and visit `/products/{id}/stats` directly → 403 page.
5. Log out and visit `/products/{id}/stats` → redirect to `/login`.
6. View source: no viewer names, emails, or ids.
