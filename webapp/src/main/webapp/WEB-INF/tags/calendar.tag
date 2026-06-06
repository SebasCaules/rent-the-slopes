<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ attribute name="id"           required="true"  type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="label"        required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="startName"    required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="endName"      required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="placeholder"  required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="min"          required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="max"          required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="startValue"   required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="endValue"     required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="cssClass"     required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="blockedRanges" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="rentedRangesJson" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="defaultPrice"      required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="specialPricesJson" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="currencySymbol"    required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="allowPast"         required="false" type="java.lang.Boolean" rtexprvalue="true" %>
<%@ attribute name="allowFuture"       required="false" type="java.lang.Boolean" rtexprvalue="true" %>
<%@ attribute name="allowSameDay"      required="false" type="java.lang.Boolean" rtexprvalue="true" %>
<%@ attribute name="genericBlocked"    required="false" type="java.lang.Boolean" rtexprvalue="true" %>

<spring:message code="calendar.label"              var="defaultLabel"/>
<spring:message code="calendar.placeholder"        var="defaultPlaceholder"/>
<spring:message code="calendar.ariaLabel"          var="calAriaLabel"/>
<spring:message code="calendar.prevYear"           var="calPrevYear"/>
<spring:message code="calendar.nextYear"           var="calNextYear"/>
<spring:message code="calendar.prevMonth"          var="calPrevMonth"/>
<spring:message code="calendar.nextMonth"          var="calNextMonth"/>
<spring:message code="calendar.clear"              var="calClear"/>
<spring:message code="calendar.months"             var="calMonths"/>
<spring:message code="calendar.days"               var="calDays"/>
<spring:message code="calendar.msg.cleared"        var="calMsgCleared"/>
<spring:message code="calendar.msg.startSelected"  var="calMsgStartSelected"/>
<spring:message code="calendar.msg.startUpdated"   var="calMsgStartUpdated"/>
<spring:message code="calendar.msg.rangeUnavailable" var="calMsgRangeUnavailable"/>
<spring:message code="calendar.msg.rangeSelected"  var="calMsgRangeSelected"/>
<spring:message code="calendar.legend.pause"       var="calLegendPause"/>
<spring:message code="calendar.legend.rented"      var="calLegendRented"/>
<spring:message code="calendar.legend.blocked"     var="calLegendBlocked"/>

<c:set var="calDaysArr" value="${fn:split(calDays, ',')}" />

<c:set var="safeId"               value="${fn:escapeXml(id)}" />
<c:set var="resolvedLabel"        value="${not empty label        ? label        : defaultLabel}" />
<c:set var="resolvedPlaceholder"  value="${not empty placeholder  ? placeholder  : defaultPlaceholder}" />
<c:set var="resolvedStartName"    value="${not empty startName    ? startName    : 'startDate'}" />
<c:set var="resolvedEndName"      value="${not empty endName      ? endName      : 'endDate'}" />
<c:set var="resolvedBlockedRanges" value="${not empty blockedRanges ? blockedRanges : '[]'}" />
<c:set var="resolvedRentedRanges"  value="${not empty rentedRangesJson ? rentedRangesJson : '[]'}" />
<c:set var="resolvedSpecialPrices" value="${not empty specialPricesJson ? specialPricesJson : '[]'}" />
<c:set var="resolvedDefaultPrice"  value="${not empty defaultPrice ? defaultPrice : ''}" />
<c:set var="resolvedCurrency"      value="${not empty currencySymbol ? currencySymbol : ''}" />
<c:set var="wrapperClass"         value="calendar-picker" />
<c:if test="${not empty cssClass}">
    <c:set var="wrapperClass" value="${wrapperClass} ${cssClass}" />
</c:if>

<div
    class="${wrapperClass}"
    data-calendar-picker
    data-min="${fn:escapeXml(min)}"
    data-max="${fn:escapeXml(max)}"
    data-allow-past="${allowPast eq true ? 'true' : 'false'}"
    data-allow-future="${allowFuture eq false ? 'false' : 'true'}"
    data-allow-same-day="${allowSameDay eq true ? 'true' : 'false'}"
    data-generic-blocked="${genericBlocked eq true ? 'true' : 'false'}"
    data-blocked-ranges="${fn:escapeXml(resolvedBlockedRanges)}"
    data-rented-ranges="${fn:escapeXml(resolvedRentedRanges)}"
    data-special-prices="${fn:escapeXml(resolvedSpecialPrices)}"
    data-default-price="${fn:escapeXml(resolvedDefaultPrice)}"
    data-currency-symbol="${fn:escapeXml(resolvedCurrency)}"
    data-months="${fn:escapeXml(calMonths)}"
    data-msg-cleared="${fn:escapeXml(calMsgCleared)}"
    data-msg-start-selected="${fn:escapeXml(calMsgStartSelected)}"
    data-msg-start-updated="${fn:escapeXml(calMsgStartUpdated)}"
    data-msg-range-unavailable="${fn:escapeXml(calMsgRangeUnavailable)}"
    data-msg-range-selected="${fn:escapeXml(calMsgRangeSelected)}">

    <label for="${safeId}" class="form-label publish-field__label">
        <c:out value="${resolvedLabel}" />
    </label>

    <div class="calendar-picker__control">
        <input
            id="${safeId}"
            type="text"
            class="form-control calendar-picker__input publish-field__control"
            placeholder="${fn:escapeXml(resolvedPlaceholder)}"
            readonly="readonly"
            aria-haspopup="dialog"
            aria-expanded="false"
            aria-controls="${safeId}-popover" />
        <span class="calendar-picker__control-icon" aria-hidden="true">
            <i class="bi bi-calendar3"></i>
        </span>
    </div>

    <input type="hidden" class="calendar-picker__start-value"
           name="${fn:escapeXml(resolvedStartName)}"
           value="${fn:escapeXml(startValue)}" />
    <input type="hidden" class="calendar-picker__end-value"
           name="${fn:escapeXml(resolvedEndName)}"
           value="${fn:escapeXml(endValue)}" />

    <div
        id="${safeId}-popover"
        class="calendar-picker__popover surface-card"
        role="dialog"
        aria-label="${fn:escapeXml(calAriaLabel)}"
        aria-hidden="true">

        <div class="calendar-picker__header">
            <div class="calendar-picker__year-row">
                <button type="button" class="calendar-picker__nav" data-calendar-nav="prev-year" aria-label="${fn:escapeXml(calPrevYear)}">
                    <i class="bi bi-chevron-left"></i>
                </button>
                <div class="calendar-picker__year" data-calendar-year></div>
                <button type="button" class="calendar-picker__nav" data-calendar-nav="next-year" aria-label="${fn:escapeXml(calNextYear)}">
                    <i class="bi bi-chevron-right"></i>
                </button>
            </div>
        </div>

        <div class="calendar-picker__months">
            <div class="calendar-picker__month-panel">
                <div class="calendar-picker__month-header">
                    <button type="button" class="calendar-picker__nav" data-calendar-nav="prev" aria-label="${fn:escapeXml(calPrevMonth)}">
                        <i class="bi bi-chevron-left"></i>
                    </button>
                    <div class="calendar-picker__month" data-calendar-month></div>
                    <button type="button" class="calendar-picker__nav calendar-picker__nav--single-next" data-calendar-nav="next" aria-label="${fn:escapeXml(calNextMonth)}">
                        <i class="bi bi-chevron-right"></i>
                    </button>
                </div>
                <div class="calendar-picker__weekdays" aria-hidden="true">
                    <span><c:out value="${calDaysArr[0]}"/></span><span><c:out value="${calDaysArr[1]}"/></span><span><c:out value="${calDaysArr[2]}"/></span>
                    <span><c:out value="${calDaysArr[3]}"/></span><span><c:out value="${calDaysArr[4]}"/></span><span><c:out value="${calDaysArr[5]}"/></span><span><c:out value="${calDaysArr[6]}"/></span>
                </div>
                <div class="calendar-picker__grid" role="grid" data-calendar-grid></div>
            </div>

            <div class="calendar-picker__month-panel">
                <div class="calendar-picker__month-header">
                    <div class="calendar-picker__month" data-calendar-month></div>
                    <button type="button" class="calendar-picker__nav" data-calendar-nav="next" aria-label="${fn:escapeXml(calNextMonth)}">
                        <i class="bi bi-chevron-right"></i>
                    </button>
                </div>
                <div class="calendar-picker__weekdays" aria-hidden="true">
                    <span><c:out value="${calDaysArr[0]}"/></span><span><c:out value="${calDaysArr[1]}"/></span><span><c:out value="${calDaysArr[2]}"/></span>
                    <span><c:out value="${calDaysArr[3]}"/></span><span><c:out value="${calDaysArr[4]}"/></span><span><c:out value="${calDaysArr[5]}"/></span><span><c:out value="${calDaysArr[6]}"/></span>
                </div>
                <div class="calendar-picker__grid" role="grid" data-calendar-grid></div>
            </div>
        </div>

        <div class="calendar-picker__legend" data-calendar-legend hidden>
            <c:choose>
                <c:when test="${genericBlocked eq true}">
                    <span class="calendar-picker__legend-item">
                        <span class="calendar-picker__legend-swatch calendar-picker__legend-swatch--blocked" aria-hidden="true"></span>
                        <c:out value="${calLegendBlocked}"/>
                    </span>
                </c:when>
                <c:otherwise>
                    <span class="calendar-picker__legend-item">
                        <span class="calendar-picker__legend-swatch calendar-picker__legend-swatch--rented" aria-hidden="true"></span>
                        <c:out value="${calLegendRented}"/>
                    </span>
                    <span class="calendar-picker__legend-item">
                        <span class="calendar-picker__legend-swatch calendar-picker__legend-swatch--pause" aria-hidden="true"></span>
                        <c:out value="${calLegendPause}"/>
                    </span>
                </c:otherwise>
            </c:choose>
        </div>

        <div class="calendar-picker__footer">
            <button type="button" class="calendar-picker__clear" data-calendar-clear><c:out value="${calClear}"/></button>
        </div>

        <p id="${safeId}-status" class="calendar-picker__status visually-hidden" aria-live="polite"></p>
    </div>
</div>

<script>
(function () {
  "use strict";

  if (window.__calendarPickerBootstrapped) { return; }
  window.__calendarPickerBootstrapped = true;

  var CS = window.CalendarShared; // alias

  // ---- Display helpers (calendar-picker specific, not shared) ----

  function formatDisplayDate(date) {
    return String(date.getDate()).padStart(2, "0") + "/" +
           String(date.getMonth() + 1).padStart(2, "0") + "/" +
           String(date.getFullYear());
  }

  function monthName(monthNames, date) {
    return monthNames[date.getMonth()] || String(date.getMonth() + 1);
  }

  // ---- Constructor ----

  function CalendarPicker(root) {
    this.root        = root;
    this.input       = root.querySelector(".calendar-picker__input");
    this.startField  = root.querySelector(".calendar-picker__start-value");
    this.endField    = root.querySelector(".calendar-picker__end-value");
    this.popover     = root.querySelector(".calendar-picker__popover");
    this.yearLabel   = root.querySelector("[data-calendar-year]");
    this.monthLabels = root.querySelectorAll("[data-calendar-month]");
    this.grids       = root.querySelectorAll("[data-calendar-grid]");
    this.clearButton = root.querySelector("[data-calendar-clear]");
    this.status      = root.querySelector(".calendar-picker__status");
    this.minDate     = CS.parseIso(root.getAttribute("data-min"));
    this.maxDate     = CS.parseIso(root.getAttribute("data-max"));
    this.allowPast      = root.getAttribute("data-allow-past") === "true";
    this.allowFuture    = root.getAttribute("data-allow-future") !== "false";
    this.allowSameDay   = root.getAttribute("data-allow-same-day") === "true";
    this.genericBlocked = root.getAttribute("data-generic-blocked") === "true";
    this.monthNames     = (root.getAttribute("data-months") || "").split(",");

    this.msgCleared          = root.getAttribute("data-msg-cleared")           || "";
    this.msgStartSelected    = root.getAttribute("data-msg-start-selected")    || "";
    this.msgStartUpdated     = root.getAttribute("data-msg-start-updated")     || "";
    this.msgRangeUnavailable = root.getAttribute("data-msg-range-unavailable") || "";
    this.msgRangeSelected    = root.getAttribute("data-msg-range-selected")    || "";

    this.blockedRanges = CS.parseRanges(root.getAttribute("data-blocked-ranges"));
    this.rentedRanges  = CS.parseRanges(root.getAttribute("data-rented-ranges"));

    this.legend = root.querySelector("[data-calendar-legend]");
    if (this.legend && (this.rentedRanges.length > 0 || this.blockedRanges.length > 0)) {
      this.legend.hidden = false;
    }

    var pricing         = CS.parsePricing(root.getAttribute("data-default-price"),
                                          root.getAttribute("data-special-prices"),
                                          root.getAttribute("data-currency-symbol") || "");
    this.defaultPrice   = pricing.defaultPrice;
    this.hasPricing     = pricing.hasPricing;
    this.currencySymbol = pricing.currencySymbol;
    this.specialPrices  = pricing.specialPrices;

    if (this.hasPricing) {
      root.classList.add("calendar-picker--with-prices");
      this.popover.classList.add("calendar-picker--with-prices");
    }

    this.startDate = CS.parseIso(this.startField.value);
    this.endDate   = CS.parseIso(this.endField.value);
    this.hoverDate = null;

    if (this.startDate && this.endDate && this.endDate.getTime() < this.startDate.getTime()) {
      this.endDate = null;
    }

    this.viewDate = CS.normalizeDate(this.startDate || new Date());
    this.viewDate.setDate(1);

    this.bindEvents();
    this.updateFieldValues();
    this.render();
  }

  // ---- Popover ----

  CalendarPicker.prototype.openPopover = function () {
    this.root.classList.add("calendar-picker--open");
    this.popover.setAttribute("aria-hidden", "false");
    this.input.setAttribute("aria-expanded", "true");
    if (!this._portalParent) {
      this._portalParent = this.popover.parentNode;
      this._portalNextSibling = this.popover.nextSibling;
      document.body.appendChild(this.popover);
    }
    this._repositionPopover();
    var self = this;
    if (!this._scrollHandler) {
      this._scrollHandler = function () { self._repositionPopover(); };
      window.addEventListener('scroll', this._scrollHandler, { passive: true });
    }
  };

  CalendarPicker.prototype._repositionPopover = function () {
    var rect = this.root.getBoundingClientRect();
    this.popover.style.position = 'fixed';
    this.popover.style.top = (rect.bottom + 9) + 'px';
    this.popover.style.left = rect.left + 'px';
    this.popover.style.zIndex = '9000';
    this.popover.style.display = 'block';
  };

  CalendarPicker.prototype.closePopover = function () {
    this.hoverDate = null;
    this.root.classList.remove("calendar-picker--open");
    this.popover.setAttribute("aria-hidden", "true");
    this.input.setAttribute("aria-expanded", "false");
    if (this._portalParent) {
      this._portalParent.insertBefore(this.popover, this._portalNextSibling || null);
      this._portalParent = null;
      this._portalNextSibling = null;
    }
    this.popover.style.position = '';
    this.popover.style.top = '';
    this.popover.style.left = '';
    this.popover.style.zIndex = '';
    this.popover.style.display = '';
    if (this._scrollHandler) {
      window.removeEventListener('scroll', this._scrollHandler);
      this._scrollHandler = null;
    }
  };

  CalendarPicker.prototype.togglePopover = function () {
    if (this.root.classList.contains("calendar-picker--open")) {
      this.closePopover();
    } else {
      this.openPopover();
    }
  };

  CalendarPicker.prototype.announce = function (message) {
    if (this.status) { this.status.textContent = message; }
  };

  // ---- Events ----

  CalendarPicker.prototype.bindEvents = function () {
    var self = this;

    this.input.addEventListener("click", function () { self.togglePopover(); });
    this.input.addEventListener("keydown", function (e) {
      if (e.key === "Enter" || e.key === " " || e.key === "ArrowDown") {
        e.preventDefault();
        self.openPopover();
      }
    });

    this.popover.addEventListener("click", function (e) {
      e.stopPropagation();
      var action = e.target.closest("[data-calendar-nav]");
      if (action) {
        var nav = action.getAttribute("data-calendar-nav");
        if (nav === "prev")        { self.changeMonth(-1); }
        else if (nav === "next")   { self.changeMonth(1);  }
        else if (nav === "prev-year") { self.changeYear(-1); }
        else                       { self.changeYear(1);   }
        return;
      }
      var dayBtn = e.target.closest(".calendar-picker__day");
      if (dayBtn && dayBtn.dataset.date) { self.selectDate(CS.parseIso(dayBtn.dataset.date)); }
    });

    this.popover.addEventListener("mouseover", function (e) {
      var dayBtn = e.target.closest(".calendar-picker__day");
      if (!dayBtn || !dayBtn.dataset.date || !self.startDate || self.endDate) { return; }
      var hd = CS.parseIso(dayBtn.dataset.date);
      if (!hd || self.isDisabled(hd) || hd.getTime() <= self.startDate.getTime()) {
        if (self.hoverDate) { self.hoverDate = null; self.render(); }
        return;
      }
      if (!self.hoverDate || self.hoverDate.getTime() !== hd.getTime()) {
        self.hoverDate = hd;
        self.render();
      }
    });

    this.grids.forEach(function (grid) {
      grid.addEventListener("mouseleave", function () {
        if (self.hoverDate && !self.endDate) { self.hoverDate = null; self.render(); }
      });
    });

    this.popover.addEventListener("keydown", function (e) {
      if (e.key === "Escape") { e.preventDefault(); self.closePopover(); self.input.focus(); }
    });

    this.clearButton.addEventListener("click", function () {
      self.startDate = null;
      self.endDate = null;
      self.updateFieldValues();
      self.render();
      self.announce(self.msgCleared);
      self.closePopover();
    });

    document.addEventListener("click", function (event) {
      if (!self.root.contains(event.target) && !self.popover.contains(event.target)) {
        self.closePopover();
      }
    });
  };

  // ---- Navigation ----

  CalendarPicker.prototype.changeMonth = function (diff) {
    this.viewDate = new Date(this.viewDate.getFullYear(), this.viewDate.getMonth() + diff, 1);
    this.render();
  };

  CalendarPicker.prototype.changeYear = function (diff) {
    this.viewDate = new Date(this.viewDate.getFullYear() + diff, this.viewDate.getMonth(), 1);
    this.render();
  };

  // ---- Date validation ----

  CalendarPicker.prototype.isBlocked = function (date) {
    return CS.isInRange(date, this.blockedRanges);
  };

  CalendarPicker.prototype.rangeContainsBlocked = function (start, end) {
    return CS.rangeContainsBlocked(start, end, this.blockedRanges);
  };

  CalendarPicker.prototype.isDisabled = function (date) {
    var today = CS.normalizeDate(new Date());
    if (!this.allowPast && date.getTime() < today.getTime()) { return true; }
    if (!this.allowFuture && date.getTime() > today.getTime()) { return true; }
    if (this.minDate && date.getTime() < this.minDate.getTime()) { return true; }
    if (this.maxDate && date.getTime() > this.maxDate.getTime()) { return true; }
    return this.isBlocked(date);
  };

  // ---- Selection ----

  CalendarPicker.prototype.selectDate = function (date) {
    if (!date || this.isDisabled(date)) { return; }
    if (!this.startDate) {
      this.startDate = date;
      this.endDate   = null;
      this.hoverDate = null;
      this.announce(this.msgStartSelected);
      this.openPopover();
    } else if (!this.endDate) {
      if (this.allowSameDay && date.getTime() === this.startDate.getTime()) {
        this.endDate   = date;
        this.hoverDate = null;
        this.announce(this.msgRangeSelected);
        this.closePopover();
      } else if (date.getTime() <= this.startDate.getTime()) {
        this.startDate = date;
        this.hoverDate = null;
        this.announce(this.msgStartUpdated);
        this.openPopover();
      } else if (this.rangeContainsBlocked(this.startDate, date)) {
        this.startDate = date;
        this.hoverDate = null;
        this.announce(this.msgRangeUnavailable);
        this.openPopover();
      } else {
        this.endDate   = date;
        this.hoverDate = null;
        this.announce(this.msgRangeSelected);
        this.closePopover();
      }
    } else {
      this.startDate = date;
      this.endDate   = null;
      this.hoverDate = null;
      this.announce(this.msgStartSelected);
      this.openPopover();
    }
    this.updateFieldValues();
    this.render();
  };

  // ---- Field sync ----

  CalendarPicker.prototype.updateFieldValues = function () {
    this.startField.value = this.startDate ? CS.fmtIso(this.startDate) : "";
    this.endField.value   = this.endDate   ? CS.fmtIso(this.endDate)   : "";

    if (this.startDate && this.endDate) {
      this.input.value = formatDisplayDate(this.startDate) + " - " + formatDisplayDate(this.endDate);
    } else if (this.startDate) {
      this.input.value = formatDisplayDate(this.startDate) + " - ...";
    } else {
      this.input.value = "";
    }

    try {
      this.root.dispatchEvent(new CustomEvent("calendar:change", {
        bubbles: true,
        detail: { from: this.startField.value, to: this.endField.value }
      }));
    } catch (e) {
      var ev = document.createEvent("CustomEvent");
      ev.initCustomEvent("calendar:change", true, false,
        { from: this.startField.value, to: this.endField.value });
      this.root.dispatchEvent(ev);
    }
  };

  CalendarPicker.prototype.setBlockedRanges = function (ranges) {
    this.blockedRanges = (ranges || []).map(function (r) {
      return { from: CS.parseIso(r.from), to: CS.parseIso(r.to) };
    }).filter(function (r) { return r.from && r.to; });
    this.render();
  };

  CalendarPicker.prototype.setDates = function (startIso, endIso) {
    this.startDate = CS.parseIso(startIso);
    this.endDate   = CS.parseIso(endIso);
    if (this.startDate && this.endDate && this.endDate.getTime() < this.startDate.getTime()) {
      this.endDate = null;
    }
    this.viewDate = CS.normalizeDate(this.startDate || new Date());
    this.viewDate.setDate(1);
    this.hoverDate = null;
    this.updateFieldValues();
    this.render();
  };

  // ---- Render ----

  CalendarPicker.prototype.render = function () {
    this.yearLabel.textContent = String(this.viewDate.getFullYear());
    for (var i = 0; i < this.grids.length; i++) {
      var md = new Date(this.viewDate.getFullYear(), this.viewDate.getMonth() + i, 1);
      this.renderMonthIntoGrid(md, this.grids[i], this.monthLabels[i]);
    }
  };

  CalendarPicker.prototype.renderMonthIntoGrid = function (monthDate, grid, monthLabel) {
    monthLabel.textContent = monthName(this.monthNames, monthDate);
    grid.innerHTML = "";

    var firstDay      = new Date(monthDate.getFullYear(), monthDate.getMonth(), 1);
    var daysInMonth   = new Date(monthDate.getFullYear(), monthDate.getMonth() + 1, 0).getDate();
    var leadingEmpty  = (firstDay.getDay() + 6) % 7;
    var today         = CS.normalizeDate(new Date());
    var self          = this;

    var previewStart = null;
    var previewEnd   = null;
    if (this.startDate && !this.endDate && this.hoverDate &&
        this.hoverDate.getTime() > this.startDate.getTime()) {
      previewStart = this.startDate;
      previewEnd   = this.hoverDate;
    }
    var activeEnd  = this.endDate || previewEnd;
    var hasRange   = !!(this.startDate && activeEnd && activeEnd.getTime() > this.startDate.getTime());

    for (var e = 0; e < leadingEmpty; e++) {
      var empty = document.createElement("span");
      empty.className = "calendar-picker__day--empty";
      empty.setAttribute("aria-hidden", "true");
      grid.appendChild(empty);
    }

    for (var day = 1; day <= daysInMonth; day++) {
      var date     = new Date(monthDate.getFullYear(), monthDate.getMonth(), day);
      var isoDate  = CS.fmtIso(date);
      var disabled = self.isDisabled(date);
      var isStart  = CS.sameDay(date, self.startDate);
      var isEnd    = CS.sameDay(date, self.endDate);
      var isPvwEnd = !!(previewEnd && CS.sameDay(date, previewEnd));

      var btn = document.createElement("button");
      btn.type      = "button";
      btn.className = "calendar-picker__day";
      btn.dataset.date = isoDate;

      CS.appendDayNumber(btn, day);

      if (self.hasPricing && !disabled) {
        CS.appendPriceSpan(btn, isoDate, self.specialPrices, self.defaultPrice, self.currencySymbol);
      }

      if (CS.sameDay(date, today)) { btn.classList.add("calendar-picker__day--today"); }

      if (isStart || isEnd) {
        btn.classList.add("calendar-picker__day--selected");
      } else if (CS.isBetween(date, self.startDate, self.endDate)) {
        btn.classList.add("calendar-picker__day--in-range");
      } else if (CS.isBetween(date, previewStart, previewEnd)) {
        btn.classList.add("calendar-picker__day--in-range-preview");
      }

      if (isPvwEnd) { btn.classList.add("calendar-picker__day--hover-end"); }

      if (isStart) {
        btn.classList.add(hasRange ? "calendar-picker__day--range-start"
                                   : "calendar-picker__day--range-single");
      }
      if ((isEnd || isPvwEnd) && hasRange) { btn.classList.add("calendar-picker__day--range-end"); }

      // Blocked-day overlay. In generic (public) mode the viewer is not the owner, so we must NOT
      // disclose pause-vs-reservation: any blocked day gets a single neutral "blocked" overlay.
      // In owner mode, existing scheduled pauses win over rented (pause precedence).
      var isBlockedRange = self.blockedRanges.length > 0 && CS.isInRange(date, self.blockedRanges);
      if (self.genericBlocked) {
        if (isBlockedRange || (self.rentedRanges.length > 0 && CS.isInRange(date, self.rentedRanges))) {
          btn.classList.add("calendar-picker__day--blocked-overlay");
        }
      } else if (isBlockedRange) {
        btn.classList.add("calendar-picker__day--pause-overlay");
      } else if (self.rentedRanges.length > 0 && CS.isInRange(date, self.rentedRanges)) {
        btn.classList.add("calendar-picker__day--rented-overlay");
      }

      if (disabled) { btn.disabled = true; }

      grid.appendChild(btn);
    }
  };

  // ---- Bootstrap ----

  function initializeCalendarPickers() {
    document.querySelectorAll("[data-calendar-picker]").forEach(function (picker) {
      if (!picker.dataset.calendarReady) {
        picker._calendarInstance = new CalendarPicker(picker);
        picker.dataset.calendarReady = "true";
      }
    });
  }

  window.initializeCalendarPickers = initializeCalendarPickers;

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", initializeCalendarPickers);
  } else {
    initializeCalendarPickers();
  }
}());
</script>
