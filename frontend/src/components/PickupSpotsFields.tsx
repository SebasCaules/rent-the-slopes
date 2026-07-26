// PickupSpotsFields — S-F1.0. Partición de `product-details-fields.tag` / el port
// `ProductDetailsFields.tsx` (`_ANEXO-reconciliacion-port.md` §3): la `<FormSection
// title="Puntos de retiro">` completa (líneas 582-721 del port) — catálogo de spots
// seleccionables del owner (checkbox tiles) + alta inline de spots nuevos con
// `TimeWheel`×2 (desde/hasta). El markup del `<template>`/__INDEX__ cloning de la JSP
// se reemplaza por el array `newSpots` controlado por el padre (igual patrón que
// `SpecialPricesEditor`).
import { Link } from 'react-router-dom';
import { Button } from './Button';
import { FormSection } from './FormSection';
import { TimeWheel } from './TimeWheel';

/** One spot of the owner's pickup-spot catalog (checkbox tiles). */
export interface CatalogPickupSpot {
  id: number | string;
  description: string;
  /** Preformatted schedule start (e.g. "09:00"). */
  availabilityFrom?: string;
  availabilityTo?: string;
}

/** One inline "new spot" row (the JSP's newSpots[i] binding). Times are "HH:mm". */
export interface NewPickupSpotRow {
  description?: string;
  availabilityFrom?: string;
  availabilityTo?: string;
}

/** Max chars of an inline new-spot description (maxlength=200 in the tag). */
const NEW_SPOT_DESCRIPTION_MAX_LENGTH = 200;

export interface PickupSpotsFieldsMessages {
  pickupSpotsSection: string;
  pickupSpotsIntro: string;
  pickupSpotsCatalogEyebrow: string;
  pickupSpotsOrAddNew: string;
  pickupSpotsNewSpotTag: string;
  pickupSpotsScheduleLabel: string;
  spotDescPlaceholder: string;
  pickupSpotsAddNew: string;
  pickupSpotsCatalogLink: string;
  pickupSpotsEmpty: string;
  spotDescLabel: string;
  spotFromLabel: string;
  spotToLabel: string;
  spotRemove: string;
}

const DEFAULT_MESSAGES: PickupSpotsFieldsMessages = {
  pickupSpotsSection: 'Puntos de retiro',
  pickupSpotsIntro:
    'Elegí dónde entregás y recibís el equipo. Seleccioná al menos uno de tu catálogo o sumá uno nuevo para esta publicación.',
  pickupSpotsCatalogEyebrow: 'Tu catálogo',
  pickupSpotsOrAddNew: 'o agregá uno nuevo',
  pickupSpotsNewSpotTag: 'Nuevo punto de retiro',
  pickupSpotsScheduleLabel: 'Horario de retiro',
  spotDescPlaceholder: 'Ej: Lobby del Hotel Catedral, Bariloche',
  pickupSpotsAddNew: 'Agregar un punto de retiro nuevo',
  pickupSpotsCatalogLink: 'Gestionar mi catálogo',
  pickupSpotsEmpty: 'Todavía no cargaste ningún punto de retiro.',
  spotDescLabel: 'Dirección',
  spotFromLabel: 'Desde',
  spotToLabel: 'Hasta',
  spotRemove: 'Eliminar',
};

export interface PickupSpotsFieldsProps {
  /** The owner's existing active spots; empty renders the empty state. */
  catalog?: CatalogPickupSpot[];
  selectedSpotIds?: Array<number | string>;
  onToggleSpot?: (id: number | string, checked: boolean) => void;
  /** Error bound to `selectedSpotIds` (`@AtLeastOnePickupSpot`, ErrorDto field). */
  selectedSpotIdsError?: string;
  /** Rows replace the JSP `<template>`/__INDEX__ cloning — the parent owns the array. */
  newSpots?: NewPickupSpotRow[];
  onNewSpotChange?: (index: number, row: NewPickupSpotRow) => void;
  onAddNewSpot?: () => void;
  onRemoveNewSpot?: (index: number) => void;
  /** Error bound to `newSpots` (`@ValidNewPickupSpotEntries`/`@UniquePickupSpotEntries`). */
  newSpotsError?: string;
  /**
   * Internal app route for the empty state's "Gestionar mi catálogo" link (tag:
   * /profile). When set, renders a React Router `<Link>` — takes precedence over
   * `profileHref` when both are set.
   */
  profileTo?: string;
  /** External (or legacy) URL for the "Gestionar mi catálogo" link. When set (and `profileTo` is not), renders a plain `<a>`. */
  profileHref?: string;
  /** Per-string overrides of the Spanish i18n defaults. */
  messages?: Partial<PickupSpotsFieldsMessages>;
}

/**
 * "Puntos de retiro" section of the publish/edit/replicate product form: owner's
 * pickup-spot catalog (>= 1 selectable) plus optional brand-new inline spots.
 */
export function PickupSpotsFields({
  catalog,
  selectedSpotIds,
  onToggleSpot,
  selectedSpotIdsError,
  newSpots,
  onNewSpotChange,
  onAddNewSpot,
  onRemoveNewSpot,
  newSpotsError,
  profileTo,
  profileHref,
  messages,
}: PickupSpotsFieldsProps) {
  const m: PickupSpotsFieldsMessages = { ...DEFAULT_MESSAGES, ...messages };
  const catalogSpots = catalog ?? [];
  const selectedIds = selectedSpotIds ?? [];
  const rows = newSpots ?? [];

  return (
    <FormSection title={m.pickupSpotsSection} description={m.pickupSpotsIntro}>
      <div className="pickup-spots">
        <div className="pickup-spots__block">
          <span className="pickup-spots__eyebrow">
            <i className="bi bi-collection" aria-hidden="true" /> {m.pickupSpotsCatalogEyebrow}
          </span>

          {catalogSpots.length === 0 ? (
            <div className="pickup-spots__empty">
              <i className="bi bi-geo-alt" aria-hidden="true" />
              <span>
                {m.pickupSpotsEmpty}{' '}
                {profileTo ? (
                  <Link to={profileTo}>{m.pickupSpotsCatalogLink}</Link>
                ) : (
                  <a href={profileHref ?? '#'}>{m.pickupSpotsCatalogLink}</a>
                )}
              </span>
            </div>
          ) : (
            <div className="pickup-spot-options">
              {catalogSpots.map((spot) => (
                <label className="pickup-spot-option" key={spot.id}>
                  <input
                    type="checkbox"
                    className="pickup-spot-option__check"
                    checked={selectedIds.includes(spot.id)}
                    onChange={(e) => onToggleSpot?.(spot.id, e.target.checked)}
                  />
                  <span className="pickup-spot-option__indicator" aria-hidden="true">
                    <i className="bi bi-check-lg" />
                  </span>
                  <span className="pickup-spot-option__body">
                    <span className="pickup-spot-option__name">
                      <i className="bi bi-geo-alt-fill pickup-spot-option__pin" aria-hidden="true" />
                      {spot.description}
                    </span>
                    <span className="pickup-spot-option__schedule">
                      <i className="bi bi-clock" aria-hidden="true" />
                      <span>
                        {/* i18n pattern "product.pickupSpots.schedule" = "{0} – {1}" */}
                        {`${spot.availabilityFrom ?? ''} – ${spot.availabilityTo ?? ''}`}
                      </span>
                    </span>
                  </span>
                </label>
              ))}
            </div>
          )}
          {selectedSpotIdsError && <p className="publish-field__error">{selectedSpotIdsError}</p>}
        </div>

        <div className="pickup-spots__divider">
          <span>{m.pickupSpotsOrAddNew}</span>
        </div>

        {/* Inline "add new spot" cards; rows come from the `newSpots` array prop
            (replaces the JSP template cloning + name renumbering). */}
        <div id="new-spots-section" className="pickup-spots__block">
          <div id="new-spots-list">
            {rows.map((ns, i) => (
              <div className="new-spot-row" key={i}>
                <header className="new-spot-row__head">
                  <span className="new-spot-row__tag">
                    <i className="bi bi-plus-circle" aria-hidden="true" /> {m.pickupSpotsNewSpotTag}
                  </span>
                  <button
                    type="button"
                    className="new-spot-remove"
                    aria-label={m.spotRemove}
                    title={m.spotRemove}
                    onClick={() => onRemoveNewSpot?.(i)}
                  >
                    <i className="bi bi-trash" aria-hidden="true" />
                  </button>
                </header>
                <div className="new-spot-row__field">
                  <label className="form-label publish-field__label">{m.spotDescLabel}</label>
                  <input
                    type="text"
                    maxLength={NEW_SPOT_DESCRIPTION_MAX_LENGTH}
                    placeholder={m.spotDescPlaceholder}
                    className="form-control publish-field__control new-spot-row__desc"
                    value={ns.description ?? ''}
                    onChange={(e) => onNewSpotChange?.(i, { ...ns, description: e.target.value })}
                  />
                </div>
                <div className="new-spot-row__field">
                  <span className="form-label publish-field__label">{m.pickupSpotsScheduleLabel}</span>
                  <div className="new-spot-row__times">
                    <div className="profile-time-range">
                      <div className="profile-time-range__group">
                        <span className="profile-time-range__caption">{m.spotFromLabel}</span>
                        <TimeWheel
                          value={ns.availabilityFrom ?? ''}
                          max={ns.availabilityTo || undefined}
                          onChange={(v) => onNewSpotChange?.(i, { ...ns, availabilityFrom: v })}
                        />
                      </div>
                      <div className="profile-time-range__divider" aria-hidden="true">
                        <span className="profile-time-range__caption">&nbsp;</span>
                        <span className="profile-time-range__arrow">→</span>
                      </div>
                      <div className="profile-time-range__group">
                        <span className="profile-time-range__caption">{m.spotToLabel}</span>
                        <TimeWheel
                          value={ns.availabilityTo ?? ''}
                          min={ns.availabilityFrom || undefined}
                          onChange={(v) => onNewSpotChange?.(i, { ...ns, availabilityTo: v })}
                        />
                      </div>
                    </div>
                  </div>
                </div>
              </div>
            ))}
          </div>
          {newSpotsError && <p className="publish-field__error">{newSpotsError}</p>}
          <div className="pickup-spots__actions">
            <Button
              id="new-spot-add"
              variant="outline"
              size="sm"
              iconClass="bi-plus-lg"
              text={m.pickupSpotsAddNew}
              className="publish-special-prices__add-btn"
              onClick={() => onAddNewSpot?.()}
            />
          </div>
        </div>
      </div>
    </FormSection>
  );
}
