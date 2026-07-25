// TextInput — port §3 (`ola 0`). Copiado 1:1 desde `.design-sync/rts-react/src/components/TextInput.tsx`.
// Sin default hardcodeado que deba perderse (D-a): los strings en español (
// passwordShowLabel/HideLabel, ruleMinLabel/ruleMatchLabel) quedan como fallback de prop — las
// pantallas pasan `t('...')` (D-a, `_ANEXO-reconciliacion-port.md §2`). Sin props de link (D-b no aplica).
// El contador de caracteres (maxLength -> chip is-near-limit/is-at-limit) replica char-counter.js tal
// cual el port ya lo traía — no hizo falta agregarlo.
//
// S-01 (`0_Plans/design-sync/plan_hallazgos-app-desde-design-sync.md`): "*(obligatorio)" vivía
// DENTRO del <label>, así que ambos textos contaban para el "label content" que usa
// `getByLabelText`/los lectores de pantalla — dando "Título*(obligatorio)" en vez de "Título".
// dom-testing-library computa ese contenido leyendo `textContent` recursivo del <label> (ver
// `@testing-library/dom/dist/label-helpers.js:getTextContent`), que NO respeta `aria-hidden`: un
// <span aria-hidden> anidado adentro del label igual se concatena. La única forma real de que
// `getByLabelText('Título')` (exacto) vuelva a matchear es sacar el marcador del subárbol del
// <label> por completo. Fix: el asterisco pasa a ser HERMANO del <label> (mismo `.publish-field__required`
// de siempre, mismo look) dentro de una fila flex nueva (`.publish-field__label-row`, en
// `publish.css`) que los mantiene en la misma línea; el estado "requerido" para asistive tech se
// comunica una sola vez, de forma nativa y no verbosa, con `aria-required` en el control real (ya no
// hace falta un sufijo sr-only leído dos veces). `requiredSrLabel` se mantiene en la interfaz solo
// por compatibilidad de tipos con los callers existentes (RegisterPage, ReactivateAccountPage,
// RequestLocationPage) que todavía lo pasan — ya no se renderiza.
import { useState } from 'react';
import type { ChangeEvent, ChangeEventHandler, ReactNode } from 'react';
import { cx } from '../lib/cx';

/** Min length enforced by the live password checklist (data-rule-min="8" in text-input.tag). */
const PASSWORD_MIN_LENGTH = 8;

export interface TextInputProps {
  id: string;
  /** Visible field label. */
  label: string;
  /** Controlled value; when omitted the field keeps internal state (counter/rules still update). */
  value?: string;
  onChange?: ChangeEventHandler<HTMLInputElement | HTMLTextAreaElement>;
  /** Validation message; renders `.publish-field__error` and adds `--error` to the control. */
  error?: string;
  placeholder?: string;
  /** HTML input type (ignored when `textarea`); default "text". "password" activates the toggle variant. */
  type?: string;
  /** Textarea rows; default 5 (same as text-input.tag). */
  rows?: number;
  /** Renders a `<textarea>` instead of an `<input>`. */
  textarea?: boolean;
  /** Adds the visual asterisk (aria-hidden) and `aria-required` on the underlying control. */
  required?: boolean;
  disabled?: boolean;
  readOnly?: boolean;
  /** Extra class on the `.publish-field` wrapper (tag attribute `cssClass`). */
  className?: string;
  /** Extra class on the control itself (tag attribute `inputCssClass`). */
  inputClassName?: string;
  step?: string;
  min?: string;
  autoComplete?: string;
  /** Shows the live password-rules checklist (min-length rule). Password variant only. */
  passwordRules?: boolean;
  /** Value of the other password field to match; adds the "match" rule to the checklist. */
  matchValue?: string;
  maxLength?: number;
  /** Default true when `maxLength` is set; pass false to keep the cap but hide the counter chip. */
  charCount?: boolean;
  /**
   * @deprecated No longer rendered (S-01): the sr-only suffix used to live inside the `<label>`
   * and broke its accessible name. Required state is now conveyed via `aria-required` on the
   * control. Kept optional in the interface only so existing callers that still pass it keep
   * compiling; passing it is a no-op.
   */
  requiredSrLabel?: string;
  /** aria-label of the eye toggle while hidden; default = i18n `form.password.show`. */
  passwordShowLabel?: string;
  /** aria-label of the eye toggle while visible; default = i18n `form.password.hide`. */
  passwordHideLabel?: string;
  /** Min-length rule text; default = i18n `form.password.rules.min`. */
  ruleMinLabel?: string;
  /** Match rule text; default = i18n `form.password.rules.match`. */
  ruleMatchLabel?: string;
}

/** Canonical form field of the design system (`.publish-field`): plain input, char-counter input, textarea or password with eye toggle + live rules checklist. */
export function TextInput({
  id,
  label,
  value,
  onChange,
  error,
  placeholder,
  type = 'text',
  rows = 5,
  textarea,
  required,
  disabled,
  readOnly,
  className,
  inputClassName,
  step,
  min,
  autoComplete,
  passwordRules,
  matchValue,
  maxLength,
  charCount,
  passwordShowLabel = 'Mostrar contraseña',
  passwordHideLabel = 'Ocultar contraseña',
  ruleMinLabel = 'Al menos 8 caracteres',
  ruleMatchLabel = 'Las contraseñas coinciden',
}: TextInputProps) {
  const isControlled = value !== undefined;
  const [innerValue, setInnerValue] = useState('');
  const currentValue = isControlled ? value : innerValue;

  const [passwordVisible, setPasswordVisible] = useState(false);
  const [rulesRevealed, setRulesRevealed] = useState(currentValue.length > 0);

  const fieldType = textarea ? 'text' : type;
  // A char counter renders whenever maxLength is set; charCount={false} keeps the cap
  // but suppresses the counter chip (same rule as text-input.tag).
  const showCharCount = maxLength != null && charCount !== false;

  const controlClass = cx(
    'form-control publish-field__control',
    inputClassName,
    error && 'publish-field__control--error',
  );

  const handleChange = (e: ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => {
    if (!isControlled) setInnerValue(e.target.value);
    if (fieldType === 'password') setRulesRevealed(true);
    onChange?.(e);
  };

  // Counter state classes live on the char-wrap (mirrors char-counter.js exactly).
  const ratio = maxLength != null && maxLength > 0 ? currentValue.length / maxLength : 0;
  const wrapStateClass = cx(
    ratio >= 0.85 && ratio < 1 && 'is-near-limit',
    ratio >= 1 && 'is-at-limit',
    currentValue.length === 0 && 'is-empty',
  );

  const counterChip =
    maxLength != null ? (
      <span className="publish-field__char-count" aria-live="polite">
        <span>{currentValue.length}</span>/<span>{maxLength}</span>
      </span>
    ) : null;

  const ruleItem = (met: boolean, text: string): ReactNode => (
    <li className={cx('publish-field__password-rule', met && 'publish-field__password-rule--met')}>
      <i className={cx('bi', met ? 'bi-check-circle-fill' : 'bi-circle')} aria-hidden="true" />
      <span>{text}</span>
    </li>
  );

  let control: ReactNode;
  if (textarea) {
    const textareaEl = (
      <textarea
        id={id}
        className={controlClass}
        rows={rows}
        maxLength={maxLength}
        placeholder={placeholder}
        disabled={disabled}
        aria-required={required || undefined}
        value={currentValue}
        onChange={handleChange}
        data-char-input={showCharCount ? 'true' : undefined}
      />
    );
    control = showCharCount ? (
      <div className={cx('publish-field__char-wrap', wrapStateClass)} data-char-wrap="">
        {textareaEl}
        {counterChip}
      </div>
    ) : (
      textareaEl
    );
  } else if (fieldType === 'password') {
    const minMet = currentValue.length >= PASSWORD_MIN_LENGTH;
    const matchMet = currentValue.length > 0 && currentValue === matchValue;
    control = (
      <>
        <div className="publish-field__password">
          <input
            type={passwordVisible ? 'text' : 'password'}
            id={id}
            className={cx(controlClass, 'publish-field__control--password')}
            placeholder={placeholder}
            disabled={disabled}
            maxLength={maxLength}
            autoComplete={autoComplete}
            aria-required={required || undefined}
            value={currentValue}
            onChange={handleChange}
            onFocus={() => setRulesRevealed(true)}
          />
          <button
            type="button"
            className="publish-field__password-toggle"
            aria-label={passwordVisible ? passwordHideLabel : passwordShowLabel}
            aria-pressed={passwordVisible}
            tabIndex={-1}
            onClick={() => setPasswordVisible((v) => !v)}
          >
            <i className={cx('bi', passwordVisible ? 'bi-eye-slash' : 'bi-eye')} aria-hidden="true" />
          </button>
        </div>
        {(passwordRules || matchValue !== undefined) && (
          <ul
            className={cx(
              'publish-field__password-rules',
              rulesRevealed && 'publish-field__password-rules--visible',
            )}
          >
            {passwordRules && ruleItem(minMet, ruleMinLabel)}
            {matchValue !== undefined && ruleItem(matchMet, ruleMatchLabel)}
          </ul>
        )}
      </>
    );
  } else {
    const inputEl = (withCounter: boolean) => (
      <input
        id={id}
        type={fieldType}
        className={controlClass}
        placeholder={placeholder}
        disabled={disabled}
        readOnly={readOnly}
        step={step}
        min={min}
        maxLength={maxLength}
        autoComplete={autoComplete}
        aria-required={required || undefined}
        value={currentValue}
        onChange={handleChange}
        data-char-input={withCounter ? 'true' : undefined}
      />
    );
    if (showCharCount && fieldType !== 'number') {
      control = (
        <div
          className={cx('publish-field__char-wrap publish-field__char-wrap--inline', wrapStateClass)}
          data-char-wrap=""
        >
          {inputEl(true)}
          {counterChip}
        </div>
      );
    } else if (maxLength != null && fieldType === 'text') {
      // Faithful to the tag: a text input with maxLength still renders a (non-inline)
      // counter wrap even when charCount={false} suppressed the inline branch.
      control = (
        <div className={cx('publish-field__char-wrap', wrapStateClass)} data-char-wrap="">
          {inputEl(true)}
          {counterChip}
        </div>
      );
    } else {
      control = inputEl(false);
    }
  }

  return (
    <div className={cx('publish-field', className)}>
      <div className="publish-field__label-row">
        <label className="form-label publish-field__label" htmlFor={id}>
          {label}
        </label>
        {required && (
          <span className="publish-field__required" aria-hidden="true">
            *
          </span>
        )}
      </div>
      {control}
      {error && <p className="publish-field__error">{error}</p>}
    </div>
  );
}
