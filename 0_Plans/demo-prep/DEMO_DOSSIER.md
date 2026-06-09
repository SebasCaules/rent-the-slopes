# DEMO DOSSIER — Rent The Slopes (PAW 2026A · Grupo 10)

> **Qué es esto:** el **respaldo técnico** para la demo, **feature por feature**, con énfasis en **Hibernate/JPA** y **Q&A anticipada del profe**. Este archivo es solo el **índice**; cada tema vive en su propio `.md` dentro de [`dossier/`](dossier/).
> **¿Buscás cómo dar la demo en vivo (orden, qué clickear, qué decir, transiciones)?** → **[GUION_DEMO.md](GUION_DEMO.md)**. Este dossier es lo que abrís cuando una pregunta se pone técnica.
> **Generado:** 2026-06-09 con Fable 5 · branch `main` · HEAD `bbe65de5`. Cada afirmación está verificada contra el código (`archivo:línea`).
> **Arquitectura (decir esto si preguntan):** la migración JDBC→JPA está **terminada**; los 17 DAOs vivos son **todos JPA/Hibernate** (`EntityManager`). No hablar de "qué falta migrar".

## 📑 Secciones

| # | Tema | Qué cubre |
|---|------|-----------|
| 🧩 | **[Parte A — Hibernate/JPA (transversal)](dossier/00-hibernate-jpa.md)** | **Leer primero.** Los 8 temas que el profe va a picar: LAZY por default, paginación 1+1, `@Transient`+hidratación, `getReference` vs `find`, `@Transactional`/OSIV/`@Async`, CTEs nativas, paréntesis en `WHERE`, `em.flush()` en tests. |
| 1 | **[Catálogo y búsqueda](dossier/01-catalogo-busqueda.md)** | Filtros + paginación + orden, rango de fechas, rango de precio por moneda, sort rating/precio total, búsqueda + preservación de estado. |
| 2 | **[Publicación y gestión de productos](dossier/02-productos.md)** | Publicar, editar, `POST .../status`, replicar (copia de BLOBs in-DB), detalle, `ProductStatus`, pausas, métodos de pago. |
| 3 | **[Ciclo de vida de la reserva (Rent)](dossier/03-rents.md)** | Crear con lock anti doble-reserva, máquina de estados, pagar/confirmar, vista de gestión, dashboard 1+1, crons idempotentes. |
| 4 | **[Reseñas y precios](dossier/04-resenas-precios.md)** | Ver reseñas (1+1 + 3ª query), enviar reseña, reply del provider, precio default/especiales (`EFFECTIVE_ORDER`), quote. |
| 5 | **[Favoritos, historial y pickup spots](dossier/05-favoritos-historial-pickup.md)** | Favoritos, historial (TOCTOU `REQUIRES_NEW`), pickup spots (soft-delete + `@IdClass`), muro de onboarding (`PAUSED_NO_PICKUP_SPOT`). |
| 6 | **[Autenticación y cuenta](dossier/06-auth-cuenta.md)** | Registro/verificación, login/logout/remember-me, reset, perfil (dirty checking), soft-delete recuperable, invite admin por token. |
| 7 | **[Admin y moderación](dossier/07-admin-moderacion.md)** | Panel de usuarios, reports (1+1 + lock bulk), `Report`, audit log, locations dinámicas, seguridad del área admin. |
| 8 | **[Estadísticas e infra](dossier/08-stats-infra.md)** | Stats (agregaciones SQL), imágenes (ACL), errores, i18n (`choice`), seguridad declarativa (CSRF off), logging. |
| 📂 | **[Archivos referenciados](dossier/archivos-referenciados.md)** | Índice clickeable de **cada** `.java`/`.sql`/`.jsp`/`.properties` nombrado, agrupado por módulo. |

## 🔎 Para la demo
- Empezá por **Parte A**: casi toda pregunta del profe sobre persistencia se contesta desde ahí.
- Cada sección cierra con **"Preguntas anticipadas → respuesta corta"**: listas para decir en voz alta.
- **Hallazgos abiertos relevantes** (de la meta-auditoría [`V7`](../audits/2daEntrega/V7/TODO_2daEntrega.md)) que conviene tener presentes por si preguntan: **S1** (`POST /products/{id}/status` sin whitelist), **N-02** (reservas rechazadas/expiradas bloquean fechas), **N-01** (ACL de imágenes decidida en el service). Marcados en las secciones 2, 3 y 8 con ⚠️.
