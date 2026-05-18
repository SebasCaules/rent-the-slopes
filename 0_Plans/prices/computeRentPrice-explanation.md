La función resuelve este problema: un producto puede tener múltiples filas de precio vigentes al mismo tiempo (un default + especiales con rangos de
  fechas), y el total de una reserva hay que calcularlo tramo a tramo porque el precio efectivo puede cambiar dentro del rango pedido.

  ---
  Ejemplo concreto
  
  Supongamos:

  ┌──────────┬──────────┬───────┬────────────┬───────────────────┐
  │ Price id │   Tipo   │ Monto │   Desde    │       Hasta       │
  ├──────────┼──────────┼───────┼────────────┼───────────────────┤
  │ 1        │ default  │ $100  │ 2020-01-01 │ NULL (indefinido) │
  ├──────────┼──────────┼───────┼────────────┼───────────────────┤
  │ 2        │ especial │ $150  │ 2026-06-10 │ 2026-06-20        │
  └──────────┴──────────┴───────┴────────────┴───────────────────┘

  El renter pide la reserva del 05 al 25 de junio. El total no es $100 × 21 ni $150 × 21. Es:

  - 05–09 jun (5 días) → aplica el default → $100 × 5 = $500
  - 10–20 jun (11 días) → aplica el especial → $150 × 11 = $1650
  - 21–25 jun (5 días) → aplica el default de nuevo → $100 × 5 = $500

  Total: $2650.

  ---
  Paso a paso del algoritmo

  final List<Price> prices = priceService.findOverlappingPrices(productId, from, to);

  Trae del DAO todas las filas de precio que se solapan con [from, to]. En el ejemplo: filas 1 y 2.

  ---

  final TreeSet<LocalDate> bpSet = new TreeSet<>();
  bpSet.add(from);             // 05 jun
  bpSet.add(to.plusDays(1));   // 26 jun  ← límite exclusivo del rango
  for (final Price p : prices) {
      if (p.getPriceFrom().isAfter(from) && !p.getPriceFrom().isAfter(to))
          bpSet.add(p.getPriceFrom());       // 10 jun (inicio del especial)
      if (p.getPriceTo() != null) {
          if (next.isAfter(from) && !next.isAfter(to.plusDays(1)))
              bpSet.add(next);               // 21 jun (día siguiente al fin del especial)
      }
  }   
  
  Construye los breakpoints: los puntos donde el precio efectivo podría cambiar. Solo agrega los que caen dentro del rango pedido. El resultado en bpSet: {05
   jun, 10 jun, 21 jun, 26 jun}.

  El TreeSet garantiza orden y sin duplicados. Se usa to.plusDays(1) como centinela de fin (límite exclusivo) para que el último segmento pueda calcularse
  con breakpoints[i+1].minusDays(1).

  ---
  final List<LocalDate> breakpoints = new ArrayList<>(bpSet);
  // [05 jun, 10 jun, 21 jun, 26 jun]

  ---
  for (int i = 0; i < breakpoints.size() - 1; i++) {
      final LocalDate segFrom = breakpoints.get(i);
      final LocalDate segTo   = breakpoints.get(i + 1).minusDays(1);

  Itera los intervalos entre breakpoints consecutivos:
  - i=0: segmento 05–09 jun
  - i=1: segmento 10–20 jun
  - i=2: segmento 21–25 jun

  ---

              .filter(p -> !segFrom.isBefore(p.getPriceFrom())
                        && (p.getPriceTo() == null || !segFrom.isAfter(p.getPriceTo())))
              .max(Price.EFFECTIVE_ORDER)
              .orElse(null);
   
  Para cada segmento, busca qué precio es efectivo en segFrom (cualquier día del segmento sirve como representante porque dentro del segmento el precio no
  cambia, eso lo garantizan los breakpoints). El filtro es: el precio debe haber comenzado en o antes de segFrom, y no haber terminado antes de segFrom.

  Price.EFFECTIVE_ORDER resuelve el desempate: el especial (isSpecial = true) gana al default; si hay dos especiales solapados para el mismo día, gana el
  insertado más recientemente.

  En el ejemplo:
  - Segmento 05–09: filtro retiene la fila 1 (default, sin priceTo, vigente) y la fila 2 no pasa (su priceFrom es el 10, posterior a segFrom=05). eff = fila 
  1 ($100).
  - Segmento 10–20: ambas filas pasan el filtro. EFFECTIVE_ORDER elige la fila 2 (especial gana). eff = fila 2 ($150).
  - Segmento 21–25: solo pasa la fila 1. eff = fila 1 ($100).

  ---
      if (eff == null) continue;
      final long days = ChronoUnit.DAYS.between(segFrom, segTo) + 1;
      total = total.add(eff.getAmount().multiply(BigDecimal.valueOf(days)));
      if (currency == null) currency = eff.getCurrency();

  Si no hay precio para ese segmento, se salta (no debería ocurrir por el invariante de dominio, pero es defensive). Si hay precio, calcula los días del
  segmento y acumula.

  ---
  if (currency == null) {
      throw new NoPriceForRentRangeException(productId, from, to);
  }
  return new RentPriceResult(total, currency);

  Si currency sigue null después de iterar todos los segmentos, ningún precio cubrió el rango pedido y se lanza la excepción. Si todo fue bien, retorna
  RentPriceResult(total=$2650, currency=ARS).

  ---
  Por qué se mueve de RentServiceImpl a ProductServiceImpl
  
  El algoritmo usa datos de la tabla prices, que pertenece al dominio de Product/Price. Hoy vive en RentServiceImpl solo porque necesitaba llamar a
  priceService, y ese acoplamiento es el que viola la arquitectura. Al moverlo, RentService queda con su responsabilidad limpia (orquestar el ciclo de vida
  de una reserva) y ProductService queda como el único que entiende de precios.

✻ Cogitated for 40s

────────────────────────────────────────────────────────────────────────────────────────────────────────

  ---
      if (eff == null) continue;
      final long days = ChronoUnit.DAYS.between(segFrom, segTo) + 1;
      total = total.add(eff.getAmount().multiply(BigDecimal.valueOf(days)));
      if (currency == null) currency = eff.getCurrency();

  Si no hay precio para ese segmento, se salta (no debería ocurrir por el invariante de dominio, pero es
   defensive). Si hay precio, calcula los días del segmento y acumula.

  ---
  if (currency == null) {
      throw new NoPriceForRentRangeException(productId, from, to);
  }
  return new RentPriceResult(total, currency);

  Si currency sigue null después de iterar todos los segmentos, ningún precio cubrió el rango pedido y
  se lanza la excepción. Si todo fue bien, retorna RentPriceResult(total=$2650, currency=ARS).

  ---
  Por qué se mueve de RentServiceImpl a ProductServiceImpl

  El algoritmo usa datos de la tabla prices, que pertenece al dominio de Product/Price. Hoy vive en
  RentServiceImpl solo porque necesitaba llamar a priceService, y ese acoplamiento es el que viola la
  arquitectura. Al moverlo, RentService queda con su responsabilidad limpia (orquestar el ciclo de vida
  de una reserva) y ProductService queda como el único que entiende de precios.
