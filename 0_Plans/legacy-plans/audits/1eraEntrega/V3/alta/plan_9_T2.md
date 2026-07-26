# [T2] 4 tests con 0 `Assertions.*` reales — ALTA

> Auditor: Claude Opus 4.7 (Forensic V3). Severidad: **ALTA**. Tiempo estimado: 0 min (mismo origen que T1).
> Dependencias: **plan_6_T1.md** — T2 se cierra automáticamente al cerrar T1.

---

## 1. ANÁLISIS DE FALLA

T2 es la cara complementaria de T1. Los 4 tests de `ProductImageServiceImplTest` no tienen ningún `Assertions.*` — su "Assert" depende exclusivamente de `Mockito.verify()`. Tests sin asserts pasan siempre — son ruido + falsa confianza.

`directives_1era-entrega.md` §6.5: *"No dejar tests sin `assert`. Un test sin asserts pasa siempre — es ruido + falsa confianza."*

---

## 2. CONTEXTO

Ver [plan_6_T1.md](plan_6_T1.md) sección 2 — código actual de los 4 tests.

---

## 3. OBJETIVOS

Que los 4 tests tengan al menos un `Assertions.*` real (no `Mockito.verify`).

---

## 4. PASOS

Ver [plan_6_T1.md](plan_6_T1.md) sección 4.3 — la reescritura de los 4 tests con `Assertions.assertEquals/assertTrue` sobre el `ProductImageSyncResult` retornado **resuelve T1 y T2 simultáneamente**.

---

## 5. VERIFICACIÓN

```bash
# Cada test tiene al menos 1 Assertions
grep -c 'Assertions\.' services/src/test/java/ar/edu/itba/paw/services/ProductImageServiceImplTest.java
# Esperado: >= 12 (3 asserts × 4 tests = 12)
```

---

## 6. RIESGOS

Mismo que T1.

---

## 7. DEFINICIÓN DE HECHO

- [ ] T1 cerrado (al cerrarse T1, T2 se cierra de cajón).
- [ ] `grep -c 'Assertions\.' .../ProductImageServiceImplTest.java >= 12`.
