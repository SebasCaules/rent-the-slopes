/**
 * CalendarShared — pure utility functions shared by calendar.tag and
 * availability-calendar.tag. Loaded synchronously from head.jsp so it is
 * available before any tag inline script runs.
 */
(function () {
  "use strict";
  if (window.CalendarShared) { return; }

  window.CalendarShared = {

    // ---- Date parsing / formatting ----

    /** Parse an ISO-8601 date string (YYYY-MM-DD) → local-midnight Date or null. */
    parseIso: function (raw) {
      if (!raw) { return null; }
      var p = raw.split("-");
      if (p.length !== 3) { return null; }
      var d = new Date(Number(p[0]), Number(p[1]) - 1, Number(p[2]));
      return isNaN(d.getTime()) ? null : d;
    },

    /** Format a Date to YYYY-MM-DD. */
    fmtIso: function (d) {
      return d.getFullYear() + "-" +
             String(d.getMonth() + 1).padStart(2, "0") + "-" +
             String(d.getDate()).padStart(2, "0");
    },

    /** Strip the time component from a Date, returning a new local-midnight Date. */
    normalizeDate: function (d) {
      return new Date(d.getFullYear(), d.getMonth(), d.getDate());
    },

    // ---- Date comparison ----

    sameDay: function (a, b) {
      return !!(a && b && a.getTime() === b.getTime());
    },

    /** True when t is strictly between s and e (exclusive on both ends). */
    isBetween: function (t, s, e) {
      return !!(t && s && e && t.getTime() > s.getTime() && t.getTime() < e.getTime());
    },

    // ---- Range helpers ----

    /**
     * True if date falls inside any range in the array.
     * Each range must be {from: Date, to: Date}.
     */
    isInRange: function (date, ranges) {
      var t = date.getTime();
      for (var i = 0; i < ranges.length; i++) {
        if (t >= ranges[i].from.getTime() && t <= ranges[i].to.getTime()) { return true; }
      }
      return false;
    },

    /**
     * Parse a JSON array of {from, to} ISO strings into [{from: Date, to: Date}],
     * discarding any entry where either date is unparseable.
     */
    parseRanges: function (raw) {
      var list;
      try { list = JSON.parse(raw || "[]"); } catch (e) { list = []; }
      var self = this;
      return list.map(function (r) {
        return { from: self.parseIso(r.from), to: self.parseIso(r.to) };
      }).filter(function (r) { return r.from && r.to; });
    },

    /**
     * True if the half-open range [start, end] overlaps any entry in blockedRanges.
     * Used to reject a user's date selection that would span a blocked period.
     */
    rangeContainsBlocked: function (start, end, blockedRanges) {
      for (var i = 0; i < blockedRanges.length; i++) {
        var r = blockedRanges[i];
        if (r.from.getTime() <= end.getTime() && r.to.getTime() >= start.getTime()) { return true; }
      }
      return false;
    },

    // ---- Pricing ----

    /**
     * Parse pricing attributes from raw DOM values into a structured object.
     *
     * @param rawDefault     value of data-default-price (or data-avail-default-price)
     * @param rawSpecialJson value of data-special-prices (or data-avail-special-prices)
     * @param rawSymbol      value of data-currency-symbol (or data-avail-currency)
     * @returns {{defaultPrice: number|null, hasPricing: boolean,
     *            currencySymbol: string, specialPrices: Array}}
     */
    parsePricing: function (rawDefault, rawSpecialJson, rawSymbol) {
      var defaultPrice = (rawDefault !== null && rawDefault !== "") ? parseFloat(rawDefault) : null;
      var hasPricing   = defaultPrice !== null && !isNaN(defaultPrice);
      var compact      = { "AR$": "$", "US$": "U$", "EUR€": "€" };
      var symbol       = compact[rawSymbol || ""] || rawSymbol || "";
      var specials;
      try { specials = JSON.parse(rawSpecialJson || "[]"); } catch (e) { specials = []; }
      return {
        defaultPrice:   defaultPrice,
        hasPricing:     hasPricing,
        currencySymbol: symbol,
        specialPrices:  specials
      };
    },

    /**
     * Presentation-only lookup of the price label to show for a calendar day.
     *
     * This does NOT decide which price applies — that business rule ("special overrides
     * default", dedup, tombstone removal, precedence among edited prices) is owned by the
     * server (Price.EFFECTIVE_ORDER + ProductService.getActiveSpecialDtos). The `specialPrices`
     * passed in are the already-resolved, non-overlapping override segments; here we only render
     * the one covering the date (a containment check, like blocked/rented ranges), and otherwise
     * show the product's default price. Returns null when defaultPrice is null.
     */
    priceForDate: function (isoDate, specialPrices, defaultPrice) {
      for (var i = 0; i < specialPrices.length; i++) {
        var p = specialPrices[i];
        if (p.from <= isoDate && p.to >= isoDate) { return parseFloat(p.amount); }
      }
      return defaultPrice;
    },

    /**
     * Format a numeric price for display inside a calendar cell.
     * Values < 1000 are shown as integers; larger values are abbreviated with "k".
     */
    formatPriceLabel: function (amount) {
      if (amount < 1000) { return String(Math.round(amount)); }
      var k = amount / 1000;
      if (k >= 10) { return Math.round(k) + "k"; }
      var oneDecimal = Math.round(k * 10) / 10;
      return (oneDecimal % 1 === 0 ? String(oneDecimal) : oneDecimal.toFixed(1)) + "k";
    },

    // ---- DOM cell builders ----

    /** Append a .calendar-picker__day-number span to cell. */
    appendDayNumber: function (cell, day) {
      var span = document.createElement("span");
      span.className   = "calendar-picker__day-number";
      span.textContent = String(day);
      cell.appendChild(span);
    },

    /**
     * Append a .calendar-picker__day-price span to cell, and add the
     * --has-price modifier class. Does nothing if the computed price is
     * zero, NaN, or null (or if the cell is disabled).
     */
    appendPriceSpan: function (cell, isoDate, specialPrices, defaultPrice, currencySymbol) {
      var amount = this.priceForDate(isoDate, specialPrices, defaultPrice);
      if (amount === null || isNaN(amount) || amount <= 0) { return; }
      cell.classList.add("calendar-picker__day--has-price");
      var priceSpan = document.createElement("span");
      priceSpan.className = "calendar-picker__day-price";
      if (currencySymbol) {
        var currSpan = document.createElement("span");
        currSpan.className   = "calendar-picker__day-currency";
        currSpan.textContent = currencySymbol;
        priceSpan.appendChild(currSpan);
      }
      priceSpan.appendChild(document.createTextNode(this.formatPriceLabel(amount)));
      cell.appendChild(priceSpan);
    }
  };
}());
