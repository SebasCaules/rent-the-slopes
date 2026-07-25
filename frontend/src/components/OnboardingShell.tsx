// OnboardingShell — S-F0.7 (`04 V2 §7`, `05 §S-F0.7`: "components/OnboardingShell.tsx
// (crear)"). Two-column layout for onboarding "wall" screens: a dark aside with the
// "why" pitch (step badge, emblem icon, title, intro, benefit bullets) and a form
// panel (title, subtitle, optional missing-fields chips banner, then the caller's
// form as `children`, then an optional `footer` slot such as a logout link).
//
// Extracted from `profile/pickup-spot-setup.jsp`'s markup (`.onboarding-shell` /
// `.onboarding-card` / `.onboarding-aside` / `.onboarding-form-panel`, styled by
// `src/styles/rts/onboarding.css`) so a second onboarding wall (if one is ever added)
// reuses this shell instead of re-inlining the layout. Today only
// `/onboarding/pickup-spot` (`routes/onboarding/PickupSpotOnboardingPage.tsx`) uses it.
import type { ReactNode } from 'react';
import { H1 } from './H1';
import { H2 } from './H2';

export interface OnboardingShellMissing {
  /** Leading label for the chips row, e.g. "Te falta completar:". */
  label: string;
  /** Already-localized chip texts (one per missing field/prerequisite). */
  chips: string[];
}

export interface OnboardingShellProps {
  /** Step badge text, e.g. "Paso 1 de 1". */
  step: string;
  /** Bootstrap Icons class for the aside emblem (without the leading `bi` token). Defaults to a pin icon. */
  emblemIconClass?: string;
  title: string;
  intro: string;
  /** Bulleted "why" list rendered with a check icon each. */
  benefits: string[];
  formTitle: string;
  formSubtitle: string;
  /** Optional "missing fields" chips banner, rendered above `children`. Omitted (or an empty `chips`) renders nothing. */
  missing?: OnboardingShellMissing;
  /** The form (and any inline errors) for the form panel. */
  children: ReactNode;
  /** Rendered below `children` inside the form panel — e.g. a "log out" link. */
  footer?: ReactNode;
}

/** Two-column onboarding wall layout — dark aside "why" panel + form panel. */
export function OnboardingShell({
  step,
  emblemIconClass = 'bi-geo-alt-fill',
  title,
  intro,
  benefits,
  formTitle,
  formSubtitle,
  missing,
  children,
  footer,
}: OnboardingShellProps) {
  return (
    <main className="onboarding-shell">
      <div className="onboarding-card">
        <aside className="onboarding-aside">
          <span className="onboarding-aside__peaks" aria-hidden="true" />

          <div className="onboarding-aside__content">
            <div className="onboarding-aside__top">
              <span className="onboarding-step">
                <span className="onboarding-step__dot" aria-hidden="true" />
                {step}
              </span>
              <span className="onboarding-emblem" aria-hidden="true">
                <i className={`bi ${emblemIconClass}`} />
              </span>
            </div>

            <div className="onboarding-aside__head">
              <H1 text={title} className="onboarding-aside__title" />
              {/* <p> plano a propósito (no <P/>): text-body colisiona con
                  text-body de Bootstrap sobre este panel oscuro. */}
              <p className="onboarding-aside__intro">{intro}</p>
            </div>

            <ul className="onboarding-benefits">
              {benefits.map((benefit) => (
                <li key={benefit} className="onboarding-benefits__item">
                  <span className="onboarding-benefits__icon" aria-hidden="true">
                    <i className="bi bi-check-lg" />
                  </span>
                  <span>{benefit}</span>
                </li>
              ))}
            </ul>
          </div>
        </aside>

        <section className="onboarding-form-panel">
          <div className="onboarding-form-panel__inner">
            <div className="onboarding-form-head">
              <H2 text={formTitle} className="onboarding-form-title" />
              <p className="onboarding-form-sub">{formSubtitle}</p>
            </div>

            {missing && missing.chips.length > 0 && (
              <div className="onboarding-missing" role="status">
                <span className="onboarding-missing__label">
                  <i className="bi bi-exclamation-circle" aria-hidden="true" />
                  {missing.label}
                </span>
                {missing.chips.map((chip) => (
                  <span key={chip} className="onboarding-missing__chip">
                    {chip}
                  </span>
                ))}
              </div>
            )}

            {children}

            {footer && <div className="onboarding-logout">{footer}</div>}
          </div>
        </section>
      </div>
    </main>
  );
}
