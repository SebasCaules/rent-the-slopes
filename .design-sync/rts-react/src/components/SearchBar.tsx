import type { ChangeEventHandler, FormEventHandler, ReactNode } from 'react';
import { Button } from './Button';

export interface SearchBarProps {
  /** GET form action; the JSP defaulted it to the catalog URL — pass the target route here. */
  action?: string;
  /** Initial value of the search input. */
  searchValue?: string;
  /** Input placeholder, also used as its aria-label. */
  placeholder?: string;
  /** Submit button label. */
  buttonText?: string;
  onSubmit?: FormEventHandler<HTMLFormElement>;
  onChange?: ChangeEventHandler<HTMLInputElement>;
  /** Rendered before the input — the JSP used this slot for hidden fields preserving filter/page state. */
  children?: ReactNode;
}

/** Catalog search form: hidden-field slot, magnifier icon, `.search-bar__input` and a primary submit Button. */
export function SearchBar({
  action,
  searchValue,
  placeholder = 'Buscar equipo de ski, snowboard...',
  buttonText = 'Buscar',
  onSubmit,
  onChange,
  children,
}: SearchBarProps) {
  return (
    <form
      className="d-flex align-items-center gap-3 search-bar"
      role="search"
      method="get"
      action={action}
      onSubmit={onSubmit}
    >
      {children}

      <span className="search-bar__icon" aria-hidden="true">
        <i className="bi bi-search" />
      </span>

      <input
        className="search-bar__input border-0 bg-transparent"
        type="search"
        name="search"
        defaultValue={searchValue}
        placeholder={placeholder}
        aria-label={placeholder}
        onChange={onChange}
      />

      <Button text={buttonText} variant="primary" size="md" type="submit" />
    </form>
  );
}
