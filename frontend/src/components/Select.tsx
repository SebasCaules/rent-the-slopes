// Select — port §3 (`ola 0`). Copiado 1:1 desde
// `.design-sync/rts-react/src/components/Select.tsx`. Sin props de link (D-b no aplica);
// `requiredSrLabel` mantiene su default en español como fallback de prop (D-a: la
// pantalla que lo use pasa `t('form.required.sr')`, el componente no llama
// `useTranslation`); estado interno ya por instancia (D-h ya garantizado por el port).
import { useState } from 'react';
import type { ChangeEvent, ChangeEventHandler } from 'react';
import { cx } from '../lib/cx';

export interface SelectOption {
  value: string;
  /** Already-resolved display label (the JSP's msgKeyPrefix/optionMsgPrefix i18n modes collapse to this). */
  label: string;
}

export interface SelectProps {
  id: string;
  /** Visible field label. */
  label: string;
  options: SelectOption[];
  /** When set, renders a first `<option value="">` with this text. */
  placeholder?: string;
  /** Controlled value; when omitted the select keeps internal state. */
  value?: string;
  onChange?: ChangeEventHandler<HTMLSelectElement>;
  disabled?: boolean;
  /** Adds the asterisk plus screen-reader-only "(obligatorio)" text. */
  required?: boolean;
  /** Validation message; renders `.publish-field__error` and adds `--error` to the control. */
  error?: string;
  /** Extra class on the `.publish-field` wrapper (tag attribute `cssClass`). */
  className?: string;
  /** Extra class on the `<select>` itself (tag attribute `selectCssClass`). */
  selectClassName?: string;
  /** SR-only suffix for required fields; default = i18n `form.required.sr`. */
  requiredSrLabel?: string;
}

/** Canonical select of the design system: `.publish-field` label + `.publish-select` wrapper with the chevron icon overlay. */
export function Select({
  id,
  label,
  options,
  placeholder,
  value,
  onChange,
  disabled,
  required,
  error,
  className,
  selectClassName,
  requiredSrLabel = '(obligatorio)',
}: SelectProps) {
  const isControlled = value !== undefined;
  const [innerValue, setInnerValue] = useState('');
  const currentValue = isControlled ? value : innerValue;

  const controlClass = cx(
    'form-select publish-field__control',
    selectClassName,
    error && 'publish-field__control--error',
  );

  const handleChange = (e: ChangeEvent<HTMLSelectElement>) => {
    if (!isControlled) setInnerValue(e.target.value);
    onChange?.(e);
  };

  return (
    <div className={cx('publish-field', className)}>
      <label className="form-label publish-field__label" htmlFor={id}>
        {label}
        {required && (
          <>
            <span className="publish-field__required" aria-hidden="true">
              *
            </span>
            <span className="visually-hidden">{requiredSrLabel}</span>
          </>
        )}
      </label>

      <div className="publish-select">
        <select
          id={id}
          className={controlClass}
          disabled={disabled}
          value={currentValue}
          onChange={handleChange}
        >
          {placeholder !== undefined && <option value="">{placeholder}</option>}
          {options.map((opt) => (
            <option key={opt.value} value={opt.value}>
              {opt.label}
            </option>
          ))}
        </select>

        {/* Must stay the immediate sibling of the <select>: the CSS targets
            `.publish-field__control.form-select:hover + .publish-select__icon`. */}
        <span className="publish-select__icon" aria-hidden="true">
          <i className="bi bi-chevron-down" />
        </span>
      </div>

      {error && <p className="publish-field__error">{error}</p>}
    </div>
  );
}
