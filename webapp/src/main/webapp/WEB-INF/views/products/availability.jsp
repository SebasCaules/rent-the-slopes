<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt"    uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="pawfn"  uri="http://itba.edu.ar/paw/functions" %>

<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <c:url var="publishCssUrl" value="/css/publish.css" />
    <link rel="stylesheet" href="${publishCssUrl}" />
    <title><spring:message code="availability.title"/> — Rent The Slopes</title>
</head>

<body class="page-bg">

<paw:navbar />

<section class="section-secondary section-secondary--compact">
    <div class="container">

        <spring:message code="availability.title"             var="pageTitle"/>
        <spring:message code="availability.rents.title"       var="rentsTitle"/>
        <spring:message code="availability.rents.empty"       var="rentsEmpty"/>
        <spring:message code="availability.rents.empty.month" var="rentsEmptyMonth"/>
        <spring:message code="availability.backToListings"    var="backLabel"/>
        <spring:message code="product.pauses.manage"          var="managePausesLabel"/>

        <c:url var="backUrl"   value="/my-listings"/>
        <c:url var="pausesUrl" value="/products/${product.id}/pauses?from=availability"/>

        <paw:page-header title="${pageTitle}"
                         backHref="${backUrl}"
                         backText="${backLabel}"
                         titleCssClass="publish-hero__title mb-0">
            <a href="${pausesUrl}" class="btn btn-custom btn-outline-custom btn-sm-custom">
                <i class="bi bi-pause-circle" aria-hidden="true"></i>
                <c:out value="${managePausesLabel}"/>
            </a>
        </paw:page-header>

        <c:if test="${product.paused}">
            <spring:message code="availability.paused.banner" var="pausedBanner"/>
            <div class="alert alert-warning d-flex align-items-center gap-2 mb-3" role="alert">
                <i class="bi bi-pause-circle-fill flex-shrink-0" aria-hidden="true"></i>
                <span><c:out value="${pausedBanner}"/></span>
            </div>
        </c:if>

        <%--
            Special-price rows are carried as a JSON string for the availability
            calendar tag. Each field is escaped with <c:out> instead of
            interpolating raw EL (${sp.priceFrom} / ${sp.amount}) into the
            literal: the values are controlled (LocalDate ISO + BigDecimal), but
            escaping keeps any value from ever reaching a <script> unescaped.
        --%>
        <c:set var="availSpecialPricesJson"><c:forEach var="sp" items="${product.effectiveSpecialPrices}" varStatus="loop"><c:choose><c:when test="${loop.first}">[</c:when><c:otherwise>,</c:otherwise></c:choose>{"from":"<c:out value='${sp.priceFrom}'/>","to":"<c:out value='${sp.priceTo}'/>","amount":"<c:out value='${sp.amount}'/>"}<c:if test="${loop.last}">]</c:if></c:forEach><c:if test="${empty product.effectiveSpecialPrices}">[]</c:if></c:set>

        <div class="row g-4 mt-2">

            <%-- Left: calendar --%>
            <div class="col-12 col-lg-8">
                <div class="surface-card p-4">
                    <spring:message code="currency.symbol.${product.effectivePrice.currency.slug}" var="availCurrencySym"/>
                    <paw:availability-calendar
                        id="availability-cal"
                        rentedRangesJson="${rentedRangesJson}"
                        pausedRangesJson="${pausedRangesJson}"
                        defaultPrice="${product.defaultPrice.amount}"
                        specialPricesJson="${availSpecialPricesJson}"
                        currencySymbol="${availCurrencySym}" />
                </div>
            </div>

            <%-- Right: rent list --%>
            <div class="col-12 col-lg-4">
                <div class="surface-card p-4 h-100">
                    <paw:h4 text="${rentsTitle}" cssClass="mb-3"/>
                    <c:choose>
                        <c:when test="${empty rents}">
                            <p class="text-muted mb-0"><c:out value="${rentsEmpty}"/></p>
                        </c:when>
                        <c:otherwise>
                            <ul class="list-unstyled avail-rent-list mb-0" id="avail-rent-list">
                                <c:forEach var="rent" items="${rents}">
                                    <c:url var="rentDetailUrl" value="/rents/${rent.id}"/>
                                    <li>
                                        <a href="${rentDetailUrl}"
                                           class="avail-rent-card text-decoration-none text-reset d-block"
                                           data-rent-from="${rent.block.blockFrom}"
                                           data-rent-to="${rent.block.blockTo}">
                                            <div class="avail-rent-card__header">
                                                <div class="avail-rent-card__info">
                                                    <div class="avail-rent-card__name">
                                                        <c:out value="${rent.renter.name}"/>
                                                        <c:out value=" "/>
                                                        <c:out value="${rent.renter.surname}"/>
                                                    </div>
                                                    <div class="avail-rent-card__dates">
                                                        <c:out value="${pawfn:fmtDate(rent.block.blockFrom)}"/>
                                                        &nbsp;&rarr;&nbsp;
                                                        <c:out value="${pawfn:fmtDate(rent.block.blockTo)}"/>
                                                    </div>
                                                </div>
                                                <div class="avail-rent-card__meta">
                                                    <c:if test="${not empty rent.totalPrice}">
                                                        <div class="avail-rent-card__price">
                                                            <spring:message code="currency.symbol.${rent.currency.slug}" var="availRentSym"/>
                                                            <c:out value="${availRentSym}"/>&#8239;<fmt:formatNumber value="${rent.totalPrice}" maxFractionDigits="2" minFractionDigits="0"/>
                                                        </div>
                                                    </c:if>
                                                    <paw:rent-status-badge status="${rent.status}"/>
                                                </div>
                                            </div>
                                        </a>
                                    </li>
                                </c:forEach>
                            </ul>
                            <p class="text-muted mt-3 mb-0 d-none" id="avail-month-empty">
                                <c:out value="${rentsEmptyMonth}"/>
                            </p>
                        </c:otherwise>
                    </c:choose>
                </div>
            </div>

        </div>
    </div>
</section>

<script>
(function () {
  "use strict";
  var CS      = window.CalendarShared;
  var list    = document.getElementById("avail-rent-list");
  var noMonth = document.getElementById("avail-month-empty");
  var calRoot = document.getElementById("availability-cal");

  // --- Shared highlight helpers ---

  function highlightCalendarCells(from, to) {
    if (!calRoot || !from || !to) { return; }
    calRoot.querySelectorAll(".avail-calendar__day-cell.avail-calendar__day--rented")
      .forEach(function (cell) {
        var d = CS.parseIso(cell.getAttribute("aria-label"));
        if (d && d.getTime() >= from.getTime() && d.getTime() <= to.getTime()) {
          cell.classList.add("avail-calendar__day-cell--highlighted");
        }
      });
  }

  function clearHighlights() {
    if (calRoot) {
      calRoot.querySelectorAll(".avail-calendar__day-cell--highlighted").forEach(function (cell) {
        cell.classList.remove("avail-calendar__day-cell--highlighted");
      });
    }
    if (list) {
      list.querySelectorAll(".avail-rent-card--highlighted").forEach(function (card) {
        card.classList.remove("avail-rent-card--highlighted");
      });
    }
  }

  // --- Dynamic filter: show only cards that overlap the visible calendar month ---
  document.addEventListener("availcal:monthchange", function (e) {
    var year  = e.detail.year;
    var month = e.detail.month;
    if (!list) { return; }

    var firstOfMonth = new Date(year, month, 1);
    var lastOfMonth  = new Date(year, month + 1, 0);
    var cards        = list.querySelectorAll(".avail-rent-card");
    var visible      = 0;

    cards.forEach(function (card) {
      var from     = CS.parseIso(card.getAttribute("data-rent-from"));
      var to       = CS.parseIso(card.getAttribute("data-rent-to"));
      var overlaps = from && to &&
                     from.getTime() <= lastOfMonth.getTime() &&
                     to.getTime()   >= firstOfMonth.getTime();
      // Toggle the <li> wrapper, not the <a>, so hidden cards don't keep a
      // ghost flex gap of 0.75rem each in the avail-rent-list flex column.
      var li = card.parentNode;
      if (overlaps) {
        li.classList.remove("d-none");
        visible++;
      } else {
        li.classList.add("d-none");
        card.classList.remove("avail-rent-card--highlighted");
      }
    });

    if (noMonth) {
      noMonth.classList.toggle("d-none", visible > 0);
    }
  });

  if (calRoot && list) {
    // --- Hover: calendar rented cell → highlight full rent range + matching card ---
    calRoot.addEventListener("mouseover", function (e) {
      var cell = e.target.closest(".avail-calendar__day-cell.avail-calendar__day--rented");
      if (!cell) { clearHighlights(); return; }
      var hovered = CS.parseIso(cell.getAttribute("aria-label"));
      if (!hovered) { clearHighlights(); return; }

      var from = null, to = null, matchedCard = null;
      list.querySelectorAll(".avail-rent-card").forEach(function (card) {
        if (card.parentNode.classList.contains("d-none")) { return; }
        var f = CS.parseIso(card.getAttribute("data-rent-from"));
        var t = CS.parseIso(card.getAttribute("data-rent-to"));
        if (f && t && hovered.getTime() >= f.getTime() && hovered.getTime() <= t.getTime()) {
          from = f; to = t; matchedCard = card;
        }
      });

      clearHighlights();
      if (matchedCard) {
        matchedCard.classList.add("avail-rent-card--highlighted");
        highlightCalendarCells(from, to);
      }
    });

    calRoot.addEventListener("mouseleave", clearHighlights);

    // --- Hover: rent card → highlight matching calendar cells + card itself ---
    list.querySelectorAll(".avail-rent-card").forEach(function (card) {
      card.addEventListener("mouseenter", function () {
        var from = CS.parseIso(card.getAttribute("data-rent-from"));
        var to   = CS.parseIso(card.getAttribute("data-rent-to"));
        clearHighlights();
        card.classList.add("avail-rent-card--highlighted");
        highlightCalendarCells(from, to);
      });
      card.addEventListener("mouseleave", clearHighlights);
    });
  }
}());
</script>

<paw:footer />

</body>
</html>
