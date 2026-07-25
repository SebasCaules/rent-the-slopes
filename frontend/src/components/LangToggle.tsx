import { useEffect, useId, useRef, useState } from 'react';
import { cx } from '../lib/cx';
// NOTE: `../i18n` is owned by a parallel worker (S-A / W0). If it doesn't
// exist yet when this file is type-checked, `tsc` will fail on this import —
// that's expected per the task brief; re-run `tsc` once the sibling worker
// has landed `src/i18n/index.ts` exporting `setLanguage`.
import i18n, { setLanguage } from '../i18n';

export type LangCode = 'es' | 'en' | 'fr';

/** Supported languages, hardcoded exactly as lang-toggle.tag hardcodes them (code, native name, flag). */
const LANGS: ReadonlyArray<{ code: LangCode; nativeName: string; flag: string }> = [
  { code: 'es', nativeName: 'Español', flag: '🇦🇷' },
  { code: 'en', nativeName: 'English', flag: '🇺🇸' },
  { code: 'fr', nativeName: 'Français', flag: '🇫🇷' },
];

/** Delay (ms) before committing a selection, letting the flag "picked" burst animation play — same as the tag. */
const PICK_ANIMATION_MS = 380;

export interface LangToggleProps {
  /** Currently active language; replaces the tag's client-side `lang` cookie read. */
  active?: LangCode;
  /** Called with the chosen code after the pick animation; replaces the tag's `?lang=` navigation. */
  onSelect?: (code: LangCode) => void;
  /** aria-label of the trigger (i18n `navbar.lang.toggle`). */
  toggleAriaLabel?: string;
}

/** Language switcher pill of the navbar: globe trigger + animated dropdown listing es/en/fr with emoji flags. */
export function LangToggle({
  active,
  onSelect,
  toggleAriaLabel = 'Idioma',
}: LangToggleProps) {
  const [open, setOpen] = useState(false);
  const [picked, setPicked] = useState<LangCode | null>(null);
  const rootRef = useRef<HTMLDivElement>(null);
  const btnRef = useRef<HTMLButtonElement>(null);
  const itemRefs = useRef<Array<HTMLButtonElement | null>>([]);
  const btnId = useId();

  // Sin prop `active`, el chip refleja el idioma real del runtime i18n (y se
  // mantiene sincronizado ante cambios disparados desde cualquier otro punto).
  const [runtimeLang, setRuntimeLang] = useState<string>(i18n.language);
  useEffect(() => {
    const onChange = (lng: string) => setRuntimeLang(lng);
    i18n.on('languageChanged', onChange);
    return () => i18n.off('languageChanged', onChange);
  }, []);

  const effective = active ?? runtimeLang?.slice(0, 2);
  const current = LANGS.some((l) => l.code === effective) ? (effective as LangCode) : LANGS[0].code;

  /* Focus the active option when the menu opens (mirrors the tag's open()). */
  useEffect(() => {
    if (!open) return;
    const activeIdx = LANGS.findIndex((l) => l.code === current);
    const target = itemRefs.current[activeIdx === -1 ? 0 : activeIdx];
    target?.focus();
  }, [open, current]);

  /* Close on outside click / Escape (mirrors the tag's document listeners). */
  useEffect(() => {
    if (!open) return;
    const onDocClick = (e: MouseEvent) => {
      if (rootRef.current && !rootRef.current.contains(e.target as Node)) setOpen(false);
    };
    const onDocKeydown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        setOpen(false);
        btnRef.current?.focus();
      }
    };
    document.addEventListener('click', onDocClick);
    document.addEventListener('keydown', onDocKeydown);
    return () => {
      document.removeEventListener('click', onDocClick);
      document.removeEventListener('keydown', onDocKeydown);
    };
  }, [open]);

  const pick = (code: LangCode) => {
    setPicked(code);
    window.setTimeout(() => {
      setPicked(null);
      setOpen(false);
      // Drives the actual i18next instance — replaces the tag's `?lang=` navigation.
      setLanguage(code);
      onSelect?.(code);
    }, PICK_ANIMATION_MS);
  };

  const onItemKeyDown = (e: React.KeyboardEvent<HTMLButtonElement>, idx: number) => {
    if (e.key === 'ArrowDown') {
      e.preventDefault();
      (itemRefs.current[idx + 1] ?? itemRefs.current[0])?.focus();
    } else if (e.key === 'ArrowUp') {
      e.preventDefault();
      (itemRefs.current[idx - 1] ?? itemRefs.current[LANGS.length - 1])?.focus();
    } else if (e.key === 'Home') {
      e.preventDefault();
      itemRefs.current[0]?.focus();
    } else if (e.key === 'End') {
      e.preventDefault();
      itemRefs.current[LANGS.length - 1]?.focus();
    }
  };

  return (
    <div ref={rootRef} className={cx('lang-toggle', open && 'lang-toggle--open')}>
      <button
        ref={btnRef}
        type="button"
        className="lang-toggle__trigger"
        id={btnId}
        aria-haspopup="listbox"
        aria-expanded={open}
        aria-label={toggleAriaLabel}
        onClick={(e) => {
          e.stopPropagation();
          setOpen((o) => !o);
        }}
      >
        <span className="lang-toggle__track">
          <i className="bi bi-globe2 lang-toggle__globe" aria-hidden="true" />
          <span className="lang-toggle__label">{current.toUpperCase()}</span>
          <i className="bi bi-chevron-down lang-toggle__chevron" aria-hidden="true" />
        </span>
      </button>

      <ul className="lang-menu" role="listbox" aria-labelledby={btnId} hidden={!open}>
        {LANGS.map((lang, idx) => {
          const selected = lang.code === current;
          return (
            <li key={lang.code}>
              <button
                ref={(el) => {
                  itemRefs.current[idx] = el;
                }}
                type="button"
                className={cx(
                  'lang-menu__item',
                  selected && 'lang-menu__item--active',
                  picked === lang.code && 'lang-menu__item--picked',
                )}
                role="option"
                aria-selected={selected}
                onClick={() => pick(lang.code)}
                onKeyDown={(e) => onItemKeyDown(e, idx)}
              >
                <span className="lang-menu__flag" aria-hidden="true">
                  {lang.flag}
                </span>
                <span className="lang-menu__code">{lang.code.toUpperCase()}</span>
                <span className="lang-menu__native">{lang.nativeName}</span>
                <i className="bi bi-check2 lang-menu__check" aria-hidden="true" />
              </button>
            </li>
          );
        })}
      </ul>
    </div>
  );
}
