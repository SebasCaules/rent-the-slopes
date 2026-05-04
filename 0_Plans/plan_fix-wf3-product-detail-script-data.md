# Plan: fix product detail script data

## Goal
Fix WF2/WF3 by moving `productCanonicalUrl`, `productDefaultAmount`, and `currencySymbol` out of JavaScript string interpolation in `products/detail.jsp` and into escaped HTML `data-*` attributes.

## Steps
1. Add the JSTL functions taglib needed for `fn:escapeXml`.
2. Render product navigation and price data in hidden DOM elements using escaped `data-*` attributes.
3. Update the inline scripts to read those values from `dataset` instead of JSP EL inside JavaScript.
4. Run a focused build/test check for the webapp module.
