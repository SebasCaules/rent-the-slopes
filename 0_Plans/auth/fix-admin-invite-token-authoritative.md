# Fix — Admin invite: token-authoritative acceptance

> Tipo: Bug Fix · Tópico: `auth/` · Fecha: 2026-06-04

## Problema

El link de invitación a admin es `/register?email=X&token=Y`. El form de registro precarga
el **email en un campo editable**. La promoción a ADMIN se resuelve por
`findByEmail(emailTipeado)`, **no por el token**. Consecuencias:

1. Si el invitado **cambia el email** a uno nuevo `Z` antes de registrarse, `findByEmail(Z)`
   da vacío → se crea un **usuario común** y el token se descarta en silencio. La invitación
   se pierde.
2. El validador `@NewUser` (field-level sobre `email`) **no ve el token**, así que rechaza
   cualquier email de un stub `invited_as_admin` con el mensaje "revisá tu casilla" — lo que
   además bloquea/obsoletiza el link legítimo.

## Causa raíz

La cuenta a promover se determina por el **email tipeado** (editable) en lugar de por el
**token** (el único secreto; el email viaja público en el propio link).

## Solución — el token manda

1. **Service token-authoritative.** `registerOrLinkGuest`: si hay `adminInviteToken`, resolver
   la cuenta con `userDao.findByAdminInviteToken(token)` (ya existe en el contrato/JPA DAO) e
   ignorar el email. Validar estado (`invited_as_admin`, no expirado) y promover. Sin token,
   el camino por email queda igual, pero si el email matchea un stub `invited_as_admin` sin
   token → `InvalidAdminInviteTokenException` (defensa en profundidad; el validador lo agarra
   antes con mensaje amable).
2. **Email read-only en el flujo de invitación.** `register.jsp`: el input `email` se renderiza
   `readonly` cuando `${not empty registerForm.adminInviteToken}`. Se sigue enviando (pasa
   `@NotBlank/@Email`) pero no se puede editar. El server lo ignora igual (token manda).
3. **`@NewUser` token-aware.** Pasa de field-level a **class-level** sobre `RegisterForm`
   (mismo patrón que `@PasswordsMatch`): lee `email` + `adminInviteToken` vía `BeanWrapperImpl`,
   bind del error a `email` con `addPropertyNode`. Si hay token presente → no chequea unicidad
   (el camino por token valida server-side). Sin token → lógica actual intacta (cuenta real →
   "alreadyUsed"; stub invited-admin → "adminInvitePending"; guest stub / nuevo → ok).

## Por qué token-only no debilita seguridad

El email iba **siempre visible en el link** (`?email=X`) — nunca fue secreto. El token es el
único secreto, entregado solo a la casilla invitada. Resolver por token == mismo modelo que
los tokens de reset de password. Quien tiene el token, tenía el email igual.

## Archivos

- `webapp/.../tags/text-input.tag` — atributo `readonly` (boolean), espejo de `disabled`.
- `webapp/.../views/auth/register.jsp` — email `readonly` + hint cuando hay invitación.
- `webapp/.../validation/annotations/NewUser.java` — `@Target(TYPE)` + attrs `email()`/`adminInviteToken()`.
- `webapp/.../validation/validators/NewUserValidator.java` — class-level, token-aware (BeanWrapperImpl).
- `webapp/.../form/RegisterForm.java` — mover `@NewUser` del campo a la clase.
- `services/.../UserServiceImpl.java` — `registerOrLinkGuest` + nuevo `acceptAdminInviteByToken`; borrar `acceptAdminInvite` (email-based).
- `services/.../UserServiceImplTest.java` — actualizar 3 tests (findByEmail→findByAdminInviteToken) + 1 test nuevo (email tampered → igual promueve la cuenta del token).
- `webapp/.../i18n/messages*.properties` (es/en/fr) — hint `auth.register.email.invite.locked`.
- `docs/forms-and-validation.md` — actualizar la fila de `@NewUser` (class-level, token-aware).

## Tests (services)

- `...TokenMismatched...` → stub `findByAdminInviteToken("[WRONG]")` = empty → throw.
- `...TokenExpired...` → `findByAdminInviteToken(token)` = stub expirado → throw.
- `...TokenIsValidPromotesToAdmin...` → `findByAdminInviteToken(token)` = stub → ADMIN.
- **Nuevo** `...TokenValidIgnoresTamperedEmailPromotesTokenAccount...` → email distinto al del
  stub, `findByAdminInviteToken(token)` = stub → promueve la cuenta del token (prueba que el
  email se ignora).
- `...EmailIsAdminInviteStubAndNoToken...` → sin cambio (camino por email).

## No-objetivos

- No se elimina ningún token (se descartó en el análisis previo por escalada de privilegios).
- No se toca el flujo de verificación de email post-registro.
