// InviteAdminForm — NUEVO ad-hoc (S-F0.9, `04 V5 §1`). Reusa `TextInput` para el campo
// de email por consistencia visual del design system, aunque la JSP original usa un
// `<form:input>` crudo dentro de `.admin-toolbar` — divergencia deliberada de la JSP,
// no del design system (ver nota del spec). Valida formato de email client-side antes
// de habilitar el submit; el POST-first / cadena a PATCH vive en `useInviteAdmin`
// (`api/queries/adminUsers.ts`, D-18) — este componente solo dispara la mutation y
// notifica el resultado con `useToast` (DS-15: el JSP emitía un `rts-flash` para
// esto, no un párrafo inline): 'created'/'promoted' → success, 'already' (email que
// ya pertenece a un admin, `users.jsp:67`) → info, igual que el legacy.
import { useState } from 'react';
import type { FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { isHttpStatus, extractFieldError } from '../api/errors';
import { TextInput } from './TextInput';
import { Button } from './Button';
import { useToast } from './ToastProvider';
import { useInviteAdmin } from '../api/queries/adminUsers';

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export function InviteAdminForm() {
  const { t } = useTranslation('adminUsers');
  const { show: showToast } = useToast();
  const inviteAdmin = useInviteAdmin();

  const [email, setEmail] = useState('');
  const [touched, setTouched] = useState(false);
  const [fieldError, setFieldError] = useState<string | null>(null);

  const trimmedEmail = email.trim();
  const isValidFormat = EMAIL_PATTERN.test(trimmedEmail);
  const showFormatError = touched && trimmedEmail.length > 0 && !isValidFormat;

  async function handleSubmit(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    setTouched(true);
    setFieldError(null);

    if (!trimmedEmail || !isValidFormat) {
      return;
    }

    try {
      const mode = await inviteAdmin.mutateAsync(trimmedEmail);
      if (mode === 'already') {
        showToast(t('invite.flashAlready', { email: trimmedEmail }), 'info');
      } else {
        showToast(
          t(mode === 'promoted' ? 'invite.flashPromoted' : 'invite.flashInvited', { email: trimmedEmail }),
          'success',
        );
      }
      setEmail('');
      setTouched(false);
    } catch (error) {
      if (isHttpStatus(error, 400)) {
        setFieldError(extractFieldError(error, 'email') ?? null);
        return;
      }
      throw error;
    }
  }

  return (
    <section className="admin-panel" aria-labelledby="adminUsersInviteTitle">
      <header className="admin-panel__header">
        <div className="admin-panel__heading">
          <span className="admin-panel__icon" aria-hidden="true">
            <i className="bi bi-envelope-plus" />
          </span>
          <div className="admin-panel__title-wrap">
            <h2 id="adminUsersInviteTitle" className="admin-panel__title">
              {t('invite.panelTitle')}
            </h2>
            <p className="admin-panel__subtitle">{t('invite.panelSubtitle')}</p>
          </div>
        </div>
      </header>
      <div className="admin-panel__body admin-panel__body--padded">
        <form onSubmit={handleSubmit} noValidate aria-label={t('invite.panelTitle')}>
          <TextInput
            id="invite-admin-email"
            label={t('invite.placeholder')}
            type="email"
            value={email}
            onChange={(event) => {
              setEmail(event.target.value);
              setTouched(true);
              setFieldError(null);
            }}
            maxLength={255}
            charCount={false}
            autoComplete="off"
            error={fieldError ?? (showFormatError ? t('invite.formatError') : undefined)}
          />
          <Button
            type="submit"
            text={t('invite.button')}
            variant="primary"
            disabled={inviteAdmin.isPending || !trimmedEmail || !isValidFormat}
          />
        </form>
      </div>
    </section>
  );
}
