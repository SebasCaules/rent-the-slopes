# GUION DE DEMO — Rent The Slopes (paso a paso, transiciones seamless)

> **Qué es esto:** el guion de escena para **mostrar el producto en vivo** — el orden de recorrido, qué clickear, qué decir y cómo encadenar cada sección con la siguiente sin baches. El respaldo técnico (cómo está implementado, Q&A del profe) vive en el [DEMO_DOSSIER](DEMO_DOSSIER.md); cuando una pregunta se ponga técnica, saltá a la sección que corresponda (mapa al final).
> **Idea central:** la demo NO es un tour de menús — es **una historia de un solo arco** (alguien descubre un producto → lo reserva → el dueño responde → se completa y se reseña), y recién después mostramos las herramientas de gestión y la plataforma. El secreto de la fluidez es **dejar cada pantalla en el estado que arma la siguiente**.
> **Duración objetivo:** ~18-20 min versión completa · ~7 min versión lightning (§7). Ajustar timeboxes según lo que pidan.

---

## 0. Preparación pre-demo (hacer ANTES, con la pantalla apagada para el público)

### 0.1 — Entorno
- [ ] App levantada: `cd webapp && mvn jetty:run` → `http://localhost:8080`. **Probar el flujo completo una vez antes** (la primera request compila JSPs y es lenta; que esa lentitud no pase en vivo).
- [ ] **Calentar las páginas pesadas** abriéndolas una vez: catálogo con filtros, un detalle, `/products/{id}/stats` (las CTEs de precio total y los charts tardan la primera vez).
- [ ] Notificaciones del SO en silencio, Slack/mail cerrados, pantalla en modo "no molestar".
- [ ] Zoom del navegador a ~110-125% (que se lea de lejos). Cursor grande si el proyector es chico.
- [ ] Elegir **un solo tema** (claro u oscuro) y quedarse ahí — no togglear dark mode en vivo salvo que sea un beat planeado.

### 0.2 — Cuentas y ventanas (clave para que no haya dead-air de logins)
Tener **tres sesiones ya logueadas en paralelo** (tres perfiles de navegador o tres ventanas: una normal + dos incógnito, o Chrome profiles). Etiquetá mentalmente:

| Ventana | Cuenta | Para qué |
|---|---|---|
| **A — Renter** | usuario verificado, sin productos | descubrir, reservar, pagar, reseñar, favoritos, historial |
| **B — Provider** | usuario con ≥1 publicación, **con pickup spot configurado y CBU cargado** | dashboard de reservas, aceptar/confirmar, publicar, stats, responder reseñas/reportes |
| **C — Admin** | cuenta `ROLE_ADMIN` (bootstrap) | moderación, reports, locations, usuarios, audit log |

> Mantené A y B **lado a lado** (split screen) para el ping-pong renter↔provider del Acto 3 — ahí está el momento más impactante y no querés perder tiempo cambiando de tab.

### 0.3 — Datos sembrados (para que cada beat tenga algo que mostrar, sin esperar)
Sembrar **antes** (vía la app o por psql — ver guía `reference_psql_insert_product`):
- [ ] El producto de la ventana B con: **foto, ≥1 precio default, un precio especial por rango, pickup spot activo, métodos de pago = ambos (efectivo + transferencia)** → así el detalle se ve completo y rico.
- [ ] Un producto con **2-3 reseñas ya cargadas** (con estrellas y una con foto) → para mostrar reputación sin tener que generar reviews en vivo.
- [ ] **Una reserva ya en estado intermedio** (ej. `PAYMENT_PENDING` con comprobante subido) entre A y B → atajo por si el flujo en vivo se cuelga: podés "confirmar pago" al instante.
- [ ] **Un reporte PENDING** sobre algún producto → para el Acto 7 (moderación) sin improvisar.
- [ ] Catálogo con suficientes productos para que **la paginación y los filtros tengan efecto visible** (≥15 productos activos, varios en la misma location/categoría).

### 0.4 — Gotchas que rompen la demo (chequear que NO pasen)
- ⚠️ **Muro de onboarding:** si la cuenta provider (B) no tiene pickup spot, la app la redirige a `/profile/pickup-spots/setup` y no la deja navegar. Confirmá que B ya tenga su pickup spot.
- ⚠️ **No se puede reservar lo propio** (`@NotSelfProvider`): reservá con A un producto de B, nunca con la misma cuenta.
- ⚠️ **Transferencia exige CBU del provider:** si vas a mostrar pago por transferencia, B tiene que tener CBU cargado.
- ⚠️ **Producto sin pickup spot activo no es reservable** → el producto a reservar tiene que tener su spot activo.

---

## 1. El arco narrativo (decilo en 1 frase al arrancar)
> *"Rent The Slopes es un marketplace de alquiler de equipo de nieve. Les voy a mostrar el ciclo completo: un usuario descubre un producto, lo reserva, el dueño gestiona la reserva, y se cierra con una reseña — y después, cómo el proveedor administra su catálogo y cómo la plataforma se modera."*

Eso le da al público un mapa: saben hacia dónde va todo y cada transición "tiene sentido".

---

## 2. Walkthrough paso a paso

> Formato de cada beat: **[Ventana] Ruta** · *qué mostrar* · 🗣️ *qué decir* · ➡️ *transición a lo siguiente* · ⏱️ tiempo · 🔧 *Q&A → dossier*.

### ACTO 1 — Descubrimiento (≈3 min)

**1.1 — Landing → Catálogo** · **[A] `/` → `/catalog`**
- Mostrar: la landing, después el catálogo poblado.
- 🗣️ *"Entro como cualquier visitante. Esto es el catálogo: solo se ven publicaciones activas."*
- ➡️ Sin cortar, pasá a filtrar.
- ⏱️ 20s

**1.2 — Filtros + búsqueda + paginación** · **[A] `/catalog`**
- Mostrar, en orden: escribir una búsqueda (ej. "ski"), aplicar **filtro de location/categoría**, después **rango de precio por moneda**, y por último **un rango de fechas**. Cambiá de página una vez.
- 🗣️ *"Filtro por ubicación, por precio en la moneda que quiera, y por las fechas en que lo necesito — esto último excluye lo que ya está reservado. Fíjense que al paginar o buscar de nuevo, no pierdo ninguno de los filtros: todo el estado vive en la URL."* (recargá una vez para probarlo si querés el guiño)
- ➡️ **Transición estrella:** con el **rango de fechas todavía aplicado**, clickeá un producto. → *"Y miren esto…"*
- ⏱️ 70s
- 🔧 *Catálogo/CTEs/escape de LIKE/clamp → [01-catalogo-busqueda](dossier/01-catalogo-busqueda.md)*

**1.3 — Detalle de producto** · **[A] `/products/{id}`**
- Mostrar: que **el rango de fechas del catálogo ya viene pre-cargado en el calendario** del detalle (feature de carry-over). Después: galería de imágenes, precio efectivo, el **precio especial** activándose al elegir fechas dentro de su rango, el **quote** (total calculado por el server), las **reseñas con estrellas** y la reputación.
- 🗣️ *"El rango que filtré se trasladó solo al calendario. El precio total lo calcula el servidor por tramos — si caigo en un precio especial, se aplica automáticamente. Y abajo, las reseñas reales de quienes lo alquilaron."*
- ➡️ → *"Me convenció. Lo reservo."*
- ⏱️ 70s
- 🔧 *Precios/quote/reseñas → [04-resenas-precios](dossier/04-resenas-precios.md); detalle → [02-productos](dossier/02-productos.md)*

### ACTO 2 — La reserva (≈2 min)

**2.1 — Reservar** · **[A] `POST /products/{id}/rent`**
- Mostrar: elegir fechas en el calendario, **elegir el punto de retiro (pickup spot)**, **elegir el método de pago** (efectivo o transferencia), confirmar.
- 🗣️ *"Elijo dónde retirarlo y cómo pago. Al confirmar, el sistema toma un lock para que dos personas no reserven las mismas fechas a la vez."* (mención técnica de 1 línea, sin profundizar)
- ➡️ Aparece la solicitud en estado **PENDING**. → *"Del otro lado, al proveedor le acaba de entrar esta solicitud. Vamos a su pantalla."* **Girá la cabeza a la ventana B (split screen).**
- ⏱️ 70s
- 🔧 *Lock/TOCTOU/snapshots → [03-rents](dossier/03-rents.md)*

### ACTO 3 — El proveedor responde (ping-pong A↔B, ≈3 min) — **el momento fuerte**

> Con A y B lado a lado, esto se ve como una conversación en tiempo real. Cero logins en el medio.

**3.1 — [B] Dashboard del proveedor** · **`/dashboard/my-products-rents`**
- Mostrar: la solicitud nueva en el tab de pendientes. Abrir la vista de gestión.
- 🗣️ *"Acá la ve el proveedor, con los datos del inquilino y el punto de retiro elegido."* → **Aceptar**.
- ➡️ Volvé a la ventana A.

**3.2 — [A] El renter paga** · **`/dashboard/my-rents`**
- Mostrar: la reserva ahora **aprobada**, pidiendo el pago. Subir el comprobante (transferencia) o confirmar efectivo.
- 🗣️ *"El inquilino sube el comprobante. La barra de progreso muestra en qué etapa está la reserva."*
- ➡️ Volvé a la ventana B.

**3.3 — [B] El proveedor confirma el pago** · **`/dashboard/my-products-rents`**
- Mostrar: el comprobante, **confirmar el pago**. La reserva pasa a confirmada / en curso.
- 🗣️ *"El proveedor verifica y confirma. Listo: reserva cerrada, equipo entregado."*
- ➡️ → *"Cuando termina el alquiler y se devuelve, viene lo último del ciclo: la reseña."*
- ⏱️ 3 min total
- 🔧 *Máquina de estados/pagos/dashboard → [03-rents](dossier/03-rents.md)*
- 🆘 *Si algo se traba acá, usá la reserva pre-sembrada en estado intermedio (§0.3) y seguí desde ahí sin que se note.*

### ACTO 4 — Post-alquiler: reputación (≈2 min)

**4.1 — [A] Reseñar** · **`/rents/{rentId}/review`**
- Mostrar: dejar estrellas + comentario + (opcional) una foto. Enviar.
- 🗣️ *"El inquilino reseña. Solo puede hacerlo quien completó una reserva — y una sola vez."*
- ➡️ Volvé a B.

**4.2 — [B] El proveedor responde la reseña** · **`/dashboard/...` / manage**
- Mostrar: la reseña recién creada, **responder** una vez.
- 🗣️ *"El proveedor puede responder públicamente, una sola vez. Eso construye la reputación que vimos en el detalle."*
- ➡️ → *"Hasta acá el ciclo de un alquiler. Ahora veamos cómo un proveedor administra su negocio."*
- ⏱️ 2 min
- 🔧 *Reseñas/reply → [04-resenas-precios](dossier/04-resenas-precios.md)*

### ACTO 5 — Gestión del proveedor (≈4 min)

**5.1 — Publicar** · **[B] `/publish`**
- Mostrar: el form — categoría/talle (el talle aparece/desaparece según categoría), descripción, **subir imágenes**, **precio default + un precio especial por rango**, **métodos de pago**, **punto de retiro**. Publicar.
- 🗣️ *"Para publicar pido lo mínimo: el dueño necesita tener un punto de retiro. Acá fijo precios fluctuantes — un precio base y precios especiales por temporada."*
- ➡️ → *"Y si tengo dos productos parecidos, no los cargo de cero…"*

**5.2 — Replicar** · **[B] `/products/{id}/replicate`**
- Mostrar: abrir replicar — el form viene **pre-poblado** (incluidas las imágenes y precios). Cambiar el título y publicar.
- 🗣️ *"Replico una publicación existente: copia todo, incluso las fotos, sin volver a subirlas."*
- ➡️ → *"También gestiono disponibilidad y veo cómo rinde."*

**5.3 — Pausas / disponibilidad** · **[B] `/products/{id}/pauses`**
- Mostrar: bloquear un rango de fechas (pausa programada). Mencionar pausar/reactivar/eliminar.
- 🗣️ *"Puedo bloquear fechas en que no está disponible; el catálogo y el calendario lo respetan."*
- ➡️ → *"Y las métricas…"*

**5.4 — Estadísticas** · **[B] `/products/{id}/stats`**
- Mostrar: el doughnut de estados de reservas, las barras mensuales de vistas/ingresos, el heatmap.
- 🗣️ *"Por publicación: reservas por estado, vistas e ingresos por mes. Todo agregado en la base, no calculado a mano."*
- ➡️ → *"Eso es el lado del proveedor. Cerremos con dos cosas: la cuenta del usuario, y la plataforma por dentro."*
- ⏱️ 4 min
- 🔧 *Publicar/replicar/pausas → [02-productos](dossier/02-productos.md); stats → [08-stats-infra](dossier/08-stats-infra.md)*

### ACTO 6 — Cuenta del usuario (≈1.5 min) — rápido, son features de soporte

**6.1 — Favoritos + historial** · **[A] `/favorites` y `/my-history`**
- Mostrar: marcar un favorito desde el catálogo → verlo en `/favorites`; abrir `/my-history` con los últimos vistos.
- 🗣️ *"El usuario guarda favoritos y tiene su historial de navegación."*

**6.2 — Perfil + baja recuperable** · **[A] `/profile`**
- Mostrar: editar un campo del perfil; mencionar la **baja de cuenta recuperable** (soft-delete) y que se puede reactivar.
- 🗣️ *"Puede editar su perfil y darse de baja — es una baja reversible: se puede reactivar."*
- ➡️ → *"Por último, lo que hace que un marketplace sea confiable: la moderación."*
- ⏱️ 1.5 min
- 🔧 *Favoritos/historial → [05](dossier/05-favoritos-historial-pickup.md); cuenta → [06-auth-cuenta](dossier/06-auth-cuenta.md)*

### ACTO 7 — La plataforma por dentro / Admin (≈3 min) — **cierre fuerte**

**7.1 — Reportes y moderación** · **[C] `/admin/reports`**
- Mostrar: el reporte PENDING sembrado. Abrir el detalle, **pedirle info al proveedor** (back-and-forth) o **resolver** (pausar/eliminar el producto). Mostrar que al resolver queda registrado.
- 🗣️ *"Un usuario reportó esta publicación. El admin investiga, puede pedirle explicación al proveedor, y resuelve. Si dos admins tocan el mismo producto a la vez, el sistema lo serializa."*
- ➡️ → *"Cada acción queda auditada."*

**7.2 — Audit log** · **[C] `/admin/actions`**
- Mostrar: el registro de acciones admin con filtros.
- 🗣️ *"Trazabilidad completa de quién hizo qué."*
- ➡️ → *"Y la gestión de usuarios y de ubicaciones."*

**7.3 — Usuarios + Locations** · **[C] `/admin/users` y `/admin/locations`**
- Mostrar (rápido): búsqueda de usuarios, desactivar/promover; aprobar una location pendiente (y mencionar que eso reactiva los productos que la esperaban).
- 🗣️ *"El admin puede moderar cuentas y aprobar nuevas ubicaciones que los usuarios solicitan."*
- ➡️ Cierre (§3).
- ⏱️ 3 min
- 🔧 *Moderación/reports/locations/audit → [07-admin-moderacion](dossier/07-admin-moderacion.md)*

---

## 3. Cierre (15s)
> *"Eso es Rent The Slopes de punta a punta: descubrir, reservar, gestionar y moderar. Atrás de cada pantalla hay decisiones de diseño que con gusto les cuento — tengo el detalle de implementación a mano."* → quedás abierto a Q&A técnica con el dossier listo.

---

## 4. Frases-puente (transiciones listas para copiar)
Tener estas memorizadas es lo que hace que no haya silencios incómodos:
- Catálogo → Detalle: *"…y miren cómo el rango de fechas que filtré me sigue al producto."*
- Detalle → Reserva: *"Me convenció, lo reservo."*
- Reserva → Provider: *"Del otro lado, al dueño le entró la solicitud — vamos a su pantalla."*
- Provider ↔ Renter (cada salto): *"Volvemos al inquilino…" / "Y de vuelta al proveedor…"*
- Pago confirmado → Reseña: *"Reserva cerrada. Cuando se devuelve, viene la reseña."*
- Reseña → Gestión: *"Ese es el ciclo de un alquiler; ahora, cómo el proveedor administra su negocio."*
- Gestión → Cuenta/Admin: *"Eso del lado del proveedor; cerremos con la cuenta del usuario y la plataforma por dentro."*

---

## 5. Si algo falla — recuperación sin que se note
- **Una página tarda/no carga:** seguí hablando del *qué* mientras carga ("mientras esto trae los datos agregados…"); no te quedes mirando el spinner en silencio.
- **El flujo de reserva se traba:** saltá a la **reserva pre-sembrada en estado intermedio** (§0.3) y continuá el ciclo desde ahí — el público no nota el salto.
- **Un dato no aparece:** tenés todo el catálogo sembrado; cambiá a otro producto/reserva que sí esté en el estado que querés mostrar.
- **Algo rompe del todo:** tené **una segunda pestaña ya en la pantalla siguiente** del guion como red de seguridad, y avanzá. Nunca debuguees en vivo.
- **Pregunta que no sabés en el momento:** *"Buena pregunta — está documentado, lo veo en un segundo"* y abrís la sección del dossier. Es legítimo y queda prolijo.

---

## 6. Qué NO hacer
- ❌ No saltar entre features sin transición ("ahora esto… ahora esto otro") — mata la narrativa.
- ❌ No loguearte/desloguearte en vivo: usá las 3 ventanas ya abiertas.
- ❌ No mostrar pantallas vacías (catálogo sin resultados, dashboard sin reservas) — por eso se siembra.
- ❌ No meterte en el código durante la demo del producto; el código es para el Q&A, con el dossier.
- ❌ No togglear settings (dark mode, idioma) salvo que sea un beat planeado y rápido.
- ❌ No abrir 8 pestañas y perderte; seguí el orden de los Actos.

---

## 7. Versión lightning (~7 min) — si te recortan el tiempo
Quedate con el **arco principal** y cortá gestión/cuenta/admin a lo mínimo:
1. **Catálogo con filtros + rango de fechas** (Acto 1.2) — 60s
2. **Detalle con carry-over + quote + reseñas** (Acto 1.3) — 60s
3. **Reservar** (Acto 2) — 45s
4. **Ping-pong aceptar → pagar → confirmar** (Acto 3, con la reserva pre-sembrada para ir rápido) — 2.5 min
5. **Reseña + reply** (Acto 4) — 45s
6. **1 cierre de plataforma:** un reporte resuelto en `/admin/reports` (Acto 7.1) — 60s
> Cortá: publish/replicate/pausas/stats, favoritos/historial/perfil, audit/users/locations. Mencionalos en una frase ("además hay gestión de catálogo con estadísticas, y un panel de administración completo") sin mostrarlos.

---

## 8. Mapa demo → dossier (para el Q&A)
| Si en este Acto preguntan "¿cómo está hecho?" | Abrí |
|---|---|
| Catálogo, filtros, paginación, búsqueda | [01-catalogo-busqueda](dossier/01-catalogo-busqueda.md) |
| Publicar/editar/replicar/pausas/estados de producto | [02-productos](dossier/02-productos.md) |
| Reserva, estados, pagos, dashboard, crons | [03-rents](dossier/03-rents.md) |
| Reseñas, reply, precios, quote | [04-resenas-precios](dossier/04-resenas-precios.md) |
| Favoritos, historial, pickup spots, onboarding | [05-favoritos-historial-pickup](dossier/05-favoritos-historial-pickup.md) |
| Registro, login, perfil, baja/reactivación, invite admin | [06-auth-cuenta](dossier/06-auth-cuenta.md) |
| Reportes, moderación, locations, audit, usuarios | [07-admin-moderacion](dossier/07-admin-moderacion.md) |
| Estadísticas, imágenes, errores, i18n, seguridad, logging | [08-stats-infra](dossier/08-stats-infra.md) |
| Cualquier "¿por qué LAZY / cómo paginan / qué es el lock?" | [00-hibernate-jpa](dossier/00-hibernate-jpa.md) (transversal) |
