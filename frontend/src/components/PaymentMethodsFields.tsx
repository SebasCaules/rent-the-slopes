// PaymentMethodsFields — S-F1.0. Partición de `product-details-fields.tag` / el port
// `ProductDetailsFields.tsx` (`_ANEXO-reconciliacion-port.md` §3): la `<FormSection
// title="Métodos de pago">` completa (líneas 518-580 del port) — dos checkboxes-tile
// (efectivo/transferencia) + hint de CBU. Reglas de negocio (al menos uno seleccionado,
// transferencia requiere CBU cargado) se validan server-side
// (`@ValidProductPaymentMethods`); este componente solo pinta los errores que llegan
// por prop (patrón ErrorDto field `acceptsCash` / `acceptsBankTransfer`).
import { FormSection } from './FormSection';

export interface PaymentMethodsFieldsMessages {
  paymentSection: string;
  paymentIntro: string;
  paymentCashLabel: string;
  paymentCashDesc: string;
  paymentTransferLabel: string;
  paymentTransferDesc: string;
  paymentCbuHint: string;
  paymentCbuLink: string;
}

const DEFAULT_MESSAGES: PaymentMethodsFieldsMessages = {
  paymentSection: 'Métodos de pago',
  paymentIntro: 'Elegí cómo aceptás que te paguen por esta publicación. Tenés que ofrecer al menos uno.',
  paymentCashLabel: 'Efectivo',
  paymentCashDesc: 'Te paga en persona al retirar el equipo.',
  paymentTransferLabel: 'Transferencia bancaria',
  paymentTransferDesc: 'Transfiere a tu CBU y adjunta el comprobante.',
  paymentCbuHint: 'Para aceptar transferencias necesitás tener un CBU cargado en',
  paymentCbuLink: 'tu perfil',
};

export interface PaymentMethodsFieldsProps {
  acceptsCash?: boolean;
  acceptsBankTransfer?: boolean;
  onAcceptsCashChange?: (checked: boolean) => void;
  onAcceptsBankTransferChange?: (checked: boolean) => void;
  /** Error bound to `acceptsCash` (ErrorDto field). */
  acceptsCashError?: string;
  /** Error bound to `acceptsBankTransfer` (ErrorDto field) — also carries "missing CBU". */
  acceptsBankTransferError?: string;
  /** Destination of the CBU hint's "tu perfil" link (tag: /profile). */
  profileHref?: string;
  /** Per-string overrides of the Spanish i18n defaults. */
  messages?: Partial<PaymentMethodsFieldsMessages>;
}

/**
 * "Métodos de pago" section of the publish/edit/replicate product form: cash / bank
 * transfer selector tiles, `product-details-fields.tag`'s `.publish-payment` block.
 */
export function PaymentMethodsFields({
  acceptsCash,
  acceptsBankTransfer,
  onAcceptsCashChange,
  onAcceptsBankTransferChange,
  acceptsCashError,
  acceptsBankTransferError,
  profileHref,
  messages,
}: PaymentMethodsFieldsProps) {
  const m: PaymentMethodsFieldsMessages = { ...DEFAULT_MESSAGES, ...messages };

  return (
    <FormSection title={m.paymentSection} description={m.paymentIntro}>
      <div className="publish-payment">
        <div className="payment-method-options">
          <label className="payment-method-option">
            <input
              type="checkbox"
              id="pay-cash"
              className="payment-method-option__check"
              checked={acceptsCash ?? false}
              onChange={(e) => onAcceptsCashChange?.(e.target.checked)}
            />
            <span className="payment-method-option__indicator" aria-hidden="true">
              <i className="bi bi-check-lg" />
            </span>
            <span className="payment-method-option__body">
              <span className="payment-method-option__name">
                <i className="bi bi-cash-coin payment-method-option__glyph" aria-hidden="true" />
                {m.paymentCashLabel}
              </span>
              <span className="payment-method-option__desc">{m.paymentCashDesc}</span>
            </span>
          </label>
          <label className="payment-method-option">
            <input
              type="checkbox"
              id="pay-transfer"
              className="payment-method-option__check"
              checked={acceptsBankTransfer ?? false}
              onChange={(e) => onAcceptsBankTransferChange?.(e.target.checked)}
            />
            <span className="payment-method-option__indicator" aria-hidden="true">
              <i className="bi bi-check-lg" />
            </span>
            <span className="payment-method-option__body">
              <span className="payment-method-option__name">
                <i className="bi bi-bank payment-method-option__glyph" aria-hidden="true" />
                {m.paymentTransferLabel}
              </span>
              <span className="payment-method-option__desc">{m.paymentTransferDesc}</span>
            </span>
          </label>
        </div>
        {acceptsCashError && <p className="publish-field__error">{acceptsCashError}</p>}
        {acceptsBankTransferError && <p className="publish-field__error">{acceptsBankTransferError}</p>}

        <p className="publish-field__hint">
          <i className="bi bi-info-circle" aria-hidden="true" />
          {m.paymentCbuHint} <a href={profileHref ?? '#'}>{m.paymentCbuLink}</a>
        </p>
      </div>
    </FormSection>
  );
}
