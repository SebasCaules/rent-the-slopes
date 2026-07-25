// FilterCheckbox — port §3 (ola 1). Adaptado del port (`.design-sync/rts-react/src/components/FilterCheckbox.tsx`)
// sin cambios: no tiene props de link ni default de texto hardcodeado (`text` es requerido, sin
// fallback), es un wrapper delgado sobre `.form-check` con id auto-derivado de `name`+`value`.
import type { ChangeEventHandler } from 'react';
import { cx } from '../lib/cx';

export interface FilterCheckboxProps {
  /** Visible label text (e.g. "Esquís"). */
  text: string;
  /** Form field name grouping checkboxes of the same filter (e.g. "category"). */
  name: string;
  /** Value submitted when checked (e.g. "skis"). */
  value: string;
  checked?: boolean;
  disabled?: boolean;
  className?: string;
  onChange?: ChangeEventHandler<HTMLInputElement>;
}

/** Filter checkbox over Bootstrap `.form-check`; the input id is auto-derived from name + value so the label toggles it. */
export function FilterCheckbox({
  text,
  name,
  value,
  checked,
  disabled,
  className,
  onChange,
}: FilterCheckboxProps) {
  // Same id generation as the tag: name + "-" + value with spaces replaced by dashes.
  const inputId = `${name}-${value.split(' ').join('-')}`;

  return (
    <div className={cx('form-check', className)}>
      <input
        className="form-check-input"
        type="checkbox"
        id={inputId}
        name={name}
        value={value}
        defaultChecked={checked}
        disabled={disabled}
        onChange={onChange}
      />

      <label className="form-check-label" htmlFor={inputId}>
        {text}
      </label>
    </div>
  );
}
