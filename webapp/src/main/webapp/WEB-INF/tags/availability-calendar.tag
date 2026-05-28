<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%-- Required --%>
<%@ attribute name="id"                required="true"  type="java.lang.String" rtexprvalue="true" %>

<%-- Read-only overlay ranges (provider availability view) --%>
<%@ attribute name="rentedRangesJson"  required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="pausedRangesJson"  required="false" type="java.lang.String" rtexprvalue="true" %>

<%-- Interactive (booking) mode — presence of startName enables it --%>
<%@ attribute name="startName"         required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="endName"           required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="blockedRangesJson" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="defaultPrice"      required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="specialPricesJson" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="currencySymbol"    required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="minDate"           required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="startValue"        required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="endValue"          required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="cssClass"          required="false" type="java.lang.String" rtexprvalue="true" %>

<spring:message code="calendar.months"                    var="calMonths" />
<spring:message code="calendar.days"                      var="calDays" />
<spring:message code="calendar.prevMonth"                 var="calPrevMonth" />
<spring:message code="calendar.nextMonth"                 var="calNextMonth" />
<spring:message code="availability.calendar.legend.rented"    var="legendRented" />
<spring:message code="availability.calendar.legend.paused"    var="legendPaused" />
<spring:message code="availability.calendar.legend.available" var="legendAvailable" />

<c:set var="safeId"           value="${fn:escapeXml(id)}" />
<c:set var="calDaysArr"       value="${fn:split(calDays, ',')}" />

<c:set var="resolvedRented"   value="${not empty rentedRangesJson   ? rentedRangesJson   : '[]'}" />
<c:set var="resolvedPaused"   value="${not empty pausedRangesJson   ? pausedRangesJson   : '[]'}" />
<c:set var="resolvedBlocked"  value="${not empty blockedRangesJson  ? blockedRangesJson  : '[]'}" />
<c:set var="resolvedDefPrice" value="${not empty defaultPrice       ? defaultPrice       : ''}" />
<c:set var="resolvedSpecial"  value="${not empty specialPricesJson  ? specialPricesJson  : '[]'}" />
<c:set var="resolvedCurrency" value="${not empty currencySymbol     ? currencySymbol     : ''}" />
<c:set var="resolvedMin"      value="${not empty minDate            ? minDate            : ''}" />
<c:set var="resolvedStartVal" value="${not empty startValue         ? startValue         : ''}" />
<c:set var="resolvedEndVal"   value="${not empty endValue           ? endValue           : ''}" />

<c:set var="wrapperClass" value="avail-calendar" />
<c:if test="${not empty defaultPrice}">
    <c:set var="wrapperClass" value="${wrapperClass} calendar-picker--with-prices" />
</c:if>
<c:if test="${not empty cssClass}">
    <c:set var="wrapperClass" value="${wrapperClass} ${cssClass}" />
</c:if>

<%--
  data-calendar-picker is always present so detail.jsp's price-hook script
  (document.querySelector('[data-calendar-picker]')) can find this element.
  initAll() sets data-calendar-ready so CalendarPicker does not double-init it.
--%>
<div class="${wrapperClass}"
     id="${safeId}"
     data-calendar-picker
     data-avail-interactive="${not empty startName}"
     data-avail-rented="${fn:escapeXml(resolvedRented)}"
     data-avail-paused="${fn:escapeXml(resolvedPaused)}"
     data-avail-months="${fn:escapeXml(calMonths)}"
     data-avail-blocked="${fn:escapeXml(resolvedBlocked)}"
     data-avail-default-price="${fn:escapeXml(resolvedDefPrice)}"
     data-avail-special-prices="${fn:escapeXml(resolvedSpecial)}"
     data-avail-currency="${fn:escapeXml(resolvedCurrency)}"
     data-avail-min="${fn:escapeXml(resolvedMin)}">

    <div class="avail-calendar__header d-flex align-items-center justify-content-between mb-2">
        <button type="button" class="btn btn-sm btn-outline-secondary avail-calendar__prev"
                aria-label="${fn:escapeXml(calPrevMonth)}">
            <i class="bi bi-chevron-left"></i>
        </button>
        <span class="avail-calendar__month-label fw-semibold"></span>
        <button type="button" class="btn btn-sm btn-outline-secondary avail-calendar__next"
                aria-label="${fn:escapeXml(calNextMonth)}">
            <i class="bi bi-chevron-right"></i>
        </button>
    </div>

    <div class="avail-calendar__weekdays d-grid text-center mb-1" aria-hidden="true">
        <span><c:out value="${calDaysArr[0]}"/></span>
        <span><c:out value="${calDaysArr[1]}"/></span>
        <span><c:out value="${calDaysArr[2]}"/></span>
        <span><c:out value="${calDaysArr[3]}"/></span>
        <span><c:out value="${calDaysArr[4]}"/></span>
        <span><c:out value="${calDaysArr[5]}"/></span>
        <span><c:out value="${calDaysArr[6]}"/></span>
    </div>

    <%-- Single month grid. calendar-picker__grid brings its gap CSS. --%>
    <div class="avail-calendar__grid calendar-picker__grid d-grid"
         data-avail-month-offset="0" role="grid"></div>

    <%-- Hidden form inputs — only in interactive (booking) mode --%>
    <c:if test="${not empty startName}">
        <input type="hidden" class="calendar-picker__start-value"
               name="${fn:escapeXml(startName)}" value="${fn:escapeXml(resolvedStartVal)}" />
        <input type="hidden" class="calendar-picker__end-value"
               name="${fn:escapeXml(endName)}" value="${fn:escapeXml(resolvedEndVal)}" />
    </c:if>

    <%-- Legend — read-only mode only; interactive mode has no rented/paused overlay --%>
    <c:if test="${empty startName}">
        <div class="avail-calendar__legend d-flex flex-wrap gap-3 mt-3">
            <span>
                <span class="avail-calendar__swatch avail-calendar__swatch--available me-1"></span>
                <c:out value="${legendAvailable}"/>
            </span>
            <span>
                <span class="avail-calendar__swatch avail-calendar__swatch--rented me-1"></span>
                <c:out value="${legendRented}"/>
            </span>
            <span>
                <span class="avail-calendar__swatch avail-calendar__swatch--paused me-1"></span>
                <c:out value="${legendPaused}"/>
            </span>
        </div>
    </c:if>
</div>

<script>
(function () {
  "use strict";
  if (window.__availCalendarInit) { return; }
  window.__availCalendarInit = true;

  var CS = window.CalendarShared; // alias

  // ---- Constructor ----

  function parseRentedRanges(raw) {
    try {
      var arr = JSON.parse(raw || "[]");
      return arr.map(function (r) {
        return {
          from:   CS.parseIso(r.from),
          to:     CS.parseIso(r.to),
          renter: r.renter || ""
        };
      }).filter(function (r) { return r.from && r.to; });
    } catch (e) { return []; }
  }

  function renterForDate(date, rentedRanges) {
    for (var i = 0; i < rentedRanges.length; i++) {
      var r = rentedRanges[i];
      if (date.getTime() >= r.from.getTime() && date.getTime() <= r.to.getTime()) {
        return r.renter;
      }
    }
    return "";
  }

  function AvailCalendar(root) {
    this.root            = root;
    this.interactive     = root.getAttribute("data-avail-interactive") === "true";
    this.monthLabel      = root.querySelector(".avail-calendar__month-label");
    this.grid            = root.querySelector("[data-avail-month-offset='0']");
    this.rentedRanges    = parseRentedRanges(root.getAttribute("data-avail-rented"));
    this.pausedRanges    = CS.parseRanges(root.getAttribute("data-avail-paused"));
    this.monthNames   = (root.getAttribute("data-avail-months") || "").split(",");

    // Price data — shared between interactive and read-only modes
    var pricing         = CS.parsePricing(root.getAttribute("data-avail-default-price"),
                                          root.getAttribute("data-avail-special-prices"),
                                          root.getAttribute("data-avail-currency") || "");
    this.defaultPrice   = pricing.defaultPrice;
    this.hasPricing     = pricing.hasPricing;
    this.currencySymbol = pricing.currencySymbol;
    this.specialPrices  = pricing.specialPrices;

    // Interactive-only state (safe defaults for read-only)
    this.startDate     = null;
    this.endDate       = null;
    this.hoverDate     = null;
    this.blockedRanges = [];
    this.minDate       = null;
    this.startField    = null;
    this.endField      = null;

    if (this.interactive) {
      this.startField    = root.querySelector(".calendar-picker__start-value");
      this.endField      = root.querySelector(".calendar-picker__end-value");
      this.blockedRanges = CS.parseRanges(root.getAttribute("data-avail-blocked"));
      this.minDate       = CS.parseIso(root.getAttribute("data-avail-min"));
      this.startDate     = CS.parseIso(this.startField ? this.startField.value : "");
      this.endDate       = CS.parseIso(this.endField   ? this.endField.value   : "");

      var self = this;
      this.grid.addEventListener("mouseover", function (e) {
        var day = e.target.closest("[data-avail-date]");
        if (!day || !self.startDate || self.endDate) { return; }
        var d = CS.parseIso(day.getAttribute("data-avail-date"));
        if (!d || self.isDisabledDate(d) || d.getTime() <= self.startDate.getTime()) {
          if (self.hoverDate) { self.hoverDate = null; self.render(); }
          return;
        }
        if (!self.hoverDate || self.hoverDate.getTime() !== d.getTime()) {
          self.hoverDate = d;
          self.render();
        }
      });

      this.grid.addEventListener("mouseleave", function () {
        if (self.hoverDate && !self.endDate) { self.hoverDate = null; self.render(); }
      });
    }

    var now = new Date();
    this.viewYear  = now.getFullYear();
    this.viewMonth = now.getMonth();

    root.querySelector(".avail-calendar__prev").addEventListener("click", this.prev.bind(this));
    root.querySelector(".avail-calendar__next").addEventListener("click", this.next.bind(this));

    this.render();
  }

  // ---- Date validation (interactive mode) ----

  AvailCalendar.prototype.isBlockedDate = function (date) {
    return CS.isInRange(date, this.blockedRanges);
  };

  AvailCalendar.prototype.isDisabledDate = function (date) {
    if (!this.interactive) { return false; }
    var today = CS.normalizeDate(new Date());
    if (date.getTime() < today.getTime()) { return true; }
    if (this.minDate && date.getTime() < this.minDate.getTime()) { return true; }
    return this.isBlockedDate(date);
  };

  AvailCalendar.prototype.rangeContainsBlocked = function (start, end) {
    return CS.rangeContainsBlocked(start, end, this.blockedRanges);
  };

  // ---- Selection ----

  AvailCalendar.prototype.selectDate = function (date) {
    if (!this.interactive || !date || this.isDisabledDate(date)) { return; }
    if (!this.startDate) {
      this.startDate = date;
      this.endDate   = null;
      this.hoverDate = null;
    } else if (!this.endDate) {
      if (date.getTime() <= this.startDate.getTime()) {
        this.startDate = date;
        this.hoverDate = null;
      } else if (this.rangeContainsBlocked(this.startDate, date)) {
        this.startDate = date;
        this.hoverDate = null;
      } else {
        this.endDate   = date;
        this.hoverDate = null;
      }
    } else {
      this.startDate = date;
      this.endDate   = null;
      this.hoverDate = null;
    }
    this.updateFieldValues();
    this.render();
  };

  // ---- Field sync ----

  AvailCalendar.prototype.updateFieldValues = function () {
    if (!this.interactive) { return; }
    if (this.startField) { this.startField.value = this.startDate ? CS.fmtIso(this.startDate) : ""; }
    if (this.endField)   { this.endField.value   = this.endDate   ? CS.fmtIso(this.endDate)   : ""; }
    try {
      this.root.dispatchEvent(new CustomEvent("calendar:change", {
        bubbles: true,
        detail: {
          from: this.startField ? this.startField.value : "",
          to:   this.endField   ? this.endField.value   : ""
        }
      }));
    } catch (e) { /* IE11 */ }
  };

  AvailCalendar.prototype.setDates = function (startIso, endIso) {
    if (!this.interactive) { return; }
    this.startDate = CS.parseIso(startIso);
    this.endDate   = CS.parseIso(endIso);
    if (this.startDate && this.endDate && this.endDate.getTime() < this.startDate.getTime()) {
      this.endDate = null;
    }
    if (this.startDate) {
      this.viewYear  = this.startDate.getFullYear();
      this.viewMonth = this.startDate.getMonth();
    }
    this.hoverDate = null;
    this.updateFieldValues();
    this.render();
  };

  // ---- Navigation ----

  AvailCalendar.prototype.prev = function () {
    this.viewMonth--;
    if (this.viewMonth < 0) { this.viewMonth = 11; this.viewYear--; }
    this.render();
  };

  AvailCalendar.prototype.next = function () {
    this.viewMonth++;
    if (this.viewMonth > 11) { this.viewMonth = 0; this.viewYear++; }
    this.render();
  };

  // ---- Render ----

  AvailCalendar.prototype.render = function () {
    this.monthLabel.textContent =
      (this.monthNames[this.viewMonth] || String(this.viewMonth + 1)) + " " + this.viewYear;
    this.renderMonth(this.grid, this.viewYear, this.viewMonth);
    try {
      this.root.dispatchEvent(new CustomEvent("availcal:monthchange", {
        bubbles: true,
        detail: { year: this.viewYear, month: this.viewMonth }
      }));
    } catch (e) {}
  };

  AvailCalendar.prototype.renderMonth = function (grid, year, month) {
    var self  = this;
    var today = CS.normalizeDate(new Date());
    grid.innerHTML = "";

    var firstDay    = new Date(year, month, 1);
    var daysInMonth = new Date(year, month + 1, 0).getDate();
    var leadingDays = (firstDay.getDay() + 6) % 7;

    // Hover-preview range (interactive only)
    var previewStart = null;
    var previewEnd   = null;
    if (this.interactive && this.startDate && !this.endDate &&
        this.hoverDate && this.hoverDate.getTime() > this.startDate.getTime()) {
      previewStart = this.startDate;
      previewEnd   = this.hoverDate;
    }
    var activeEnd = this.interactive ? (this.endDate || previewEnd) : null;
    var hasRange  = !!(this.interactive && this.startDate && activeEnd &&
                       activeEnd.getTime() > this.startDate.getTime());

    // Leading empty cells
    for (var e = 0; e < leadingDays; e++) {
      var empty = document.createElement("span");
      empty.setAttribute("aria-hidden", "true");
      if (this.interactive) { empty.className = "calendar-picker__day--empty"; }
      grid.appendChild(empty);
    }

    // Day cells
    for (var day = 1; day <= daysInMonth; day++) {
      var date    = new Date(year, month, day);
      var isoDate = CS.fmtIso(date);
      var cell;

      if (this.interactive) {
        // --- Interactive (booking) cell — reuses calendar.css .calendar-picker__day styles ---
        cell = document.createElement("button");
        cell.type      = "button";
        cell.className = "calendar-picker__day";
        cell.setAttribute("data-avail-date", isoDate);

        var isDisabled = self.isDisabledDate(date);
        if (isDisabled) {
          cell.disabled = true;
        } else {
          cell.addEventListener("click", (function (d) {
            return function () { self.selectDate(d); };
          })(date));
        }

        // Range selection classes
        var isStart      = CS.sameDay(date, self.startDate);
        var isEnd        = CS.sameDay(date, self.endDate);
        var isPreviewEnd = !!(previewEnd && CS.sameDay(date, previewEnd));

        if (isStart || isEnd) {
          cell.classList.add("calendar-picker__day--selected");
        } else if (CS.isBetween(date, self.startDate, self.endDate)) {
          cell.classList.add("calendar-picker__day--in-range");
        } else if (CS.isBetween(date, previewStart, previewEnd)) {
          cell.classList.add("calendar-picker__day--in-range-preview");
        }

        if (isStart) {
          cell.classList.add(hasRange ? "calendar-picker__day--range-start"
                                      : "calendar-picker__day--range-single");
        }
        if ((isEnd || isPreviewEnd) && hasRange) { cell.classList.add("calendar-picker__day--range-end"); }
        if (isPreviewEnd) { cell.classList.add("calendar-picker__day--hover-end"); }

        CS.appendDayNumber(cell, day);
        if (self.hasPricing && !isDisabled) {
          CS.appendPriceSpan(cell, isoDate, self.specialPrices, self.defaultPrice, self.currencySymbol);
        }

      } else {
        // --- Read-only (provider availability) cell ---
        cell = document.createElement("div");
        cell.className = "avail-calendar__day-cell";
        cell.setAttribute("role", "gridcell");
        cell.setAttribute("aria-label", isoDate);

        CS.appendDayNumber(cell, day);
        if (self.hasPricing) {
          CS.appendPriceSpan(cell, isoDate, self.specialPrices, self.defaultPrice, self.currencySymbol);
        }
      }

      // Rented / paused overlay with connected-pill classes
      var prevDate   = new Date(year, month, day - 1);
      var nextDate   = new Date(year, month, day + 1);
      var dayOfWeek  = (date.getDay() + 6) % 7; // 0=Mon 6=Sun

      if (CS.isInRange(date, this.rentedRanges)) {
        cell.classList.add("avail-calendar__day--rented");
        var prevRented = day > 1 && CS.isInRange(prevDate, this.rentedRanges);
        var nextRented = day < daysInMonth && CS.isInRange(nextDate, this.rentedRanges);
        if (!prevRented || dayOfWeek === 0) { cell.classList.add("avail-calendar__day--range-start"); }
        if (!nextRented || dayOfWeek === 6) { cell.classList.add("avail-calendar__day--range-end"); }
        var renter = renterForDate(date, this.rentedRanges);
        if (renter) { cell.setAttribute("data-avail-renter", renter); }
      } else if (CS.isInRange(date, this.pausedRanges)) {
        cell.classList.add("avail-calendar__day--paused");
        var prevPaused = day > 1 && CS.isInRange(prevDate, this.pausedRanges);
        var nextPaused = day < daysInMonth && CS.isInRange(nextDate, this.pausedRanges);
        if (!prevPaused || dayOfWeek === 0) { cell.classList.add("avail-calendar__day--range-start"); }
        if (!nextPaused || dayOfWeek === 6) { cell.classList.add("avail-calendar__day--range-end"); }
      }

      // Past days dimmed (read-only only — interactive uses button[disabled])
      if (!this.interactive && date.getTime() < today.getTime()) {
        cell.classList.add("avail-calendar__day--past");
      }

      grid.appendChild(cell);
    }
  };

  // ---- Bootstrap ----

  function initAll() {
    document.querySelectorAll(".avail-calendar").forEach(function (el) {
      if (!el.dataset.availReady) {
        new AvailCalendar(el);
        el.dataset.availReady    = "true";
        el.dataset.calendarReady = "true"; // prevents CalendarPicker from double-initialising
      }
    });
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", initAll);
  } else {
    initAll();
  }
}());
</script>
