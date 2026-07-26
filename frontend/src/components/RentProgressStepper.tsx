// RentProgressStepper — NUEVO (S-F2.3, `04 V4 §3`, `05 §S-F2.3`). Barra de progreso de 6 nodos
// de `/rents/:rentId`, **display-only** (a diferencia de `rent-manage.jsp:317-500`, que la hace
// clickeable para navegar a paneles de pasos ya completados — esa navegación queda fuera de
// alcance de esta tarea; `RentActionPanel` ya muestra el estado/acción del paso ACTUAL, que es
// el 90% del valor de la barra).
//
// Mapeo 1:1 con el plan `0_Plans/legacy-plans/rents/plan_rent-lifecycle-stage-rename.md` (6 nodos: Solicitud
// -> Aceptada -> Pago -> En alquiler -> Devolución -> Finalizada), la versión YA vigente en
// `manage.jsp` (`view.progressNodes`/`view.progressConnectors`, 6/5). `RENT_PROGRESS_BY_STATUS`
// es un `Record<RentStatus, ...>` exhaustivo — reproduce `RentServiceImpl.computeProgressBar`
// client-side como presentación pura (decisión `04 V4` open_questions #2: los nodos son 100%
// derivables de `rentStatus`, no necesitan viajar en el DTO).
//
// Markup/clases 1:1 con `webapp/src/main/webapp/css/dashboard.css` (`.rent-progress`,
// `.rent-progress__step--{done|active|error|future}`, `.rent-progress__node`,
// `.rent-progress__label`, `.rent-progress__connector[--done]`) — sin el modifier
// `--selectable`/`is-selected` ni `role="tab"` (no interactivo acá).
import { cx } from '../lib/cx';
import type { RentStatus } from '../lib/domain';

export type RentProgressNodeState = 'done' | 'active' | 'future' | 'error';

interface RentProgressPlan {
  /** Tone of each of the 6 nodes, in order. */
  nodes: readonly RentProgressNodeState[];
  /** Whether each of the 5 connectors (between consecutive nodes) is "done", in order. */
  connectors: readonly boolean[];
}

const STEP_COUNT = 6;

function plan(nodes: RentProgressNodeState[], doneThrough: number): RentProgressPlan {
  return {
    nodes,
    connectors: Array.from({ length: STEP_COUNT - 1 }, (_, i) => i < doneThrough),
  };
}

/**
 * `Record<RentStatus, RentProgressPlan>` exhaustivo (`04 V4` mapping table): un `RentStatus`
 * nuevo sin entrada acá es un error de compilación, no un nodo que calla en silencio.
 */
const RENT_PROGRESS_BY_STATUS: Record<RentStatus, RentProgressPlan> = {
  PENDING: plan(['active', 'future', 'future', 'future', 'future', 'future'], 0),
  APPROVED: plan(['done', 'active', 'future', 'future', 'future', 'future'], 1),
  PAYMENT_PENDING: plan(['done', 'done', 'active', 'future', 'future', 'future'], 2),
  PAYMENT_ACCEPTED: plan(['done', 'done', 'done', 'active', 'future', 'future'], 3),
  RETURN_PENDING: plan(['done', 'done', 'done', 'done', 'active', 'future'], 4),
  RETURNED: plan(['done', 'done', 'done', 'done', 'done', 'done'], 5),
  REJECTED: plan(['done', 'error', 'future', 'future', 'future', 'future'], 1),
  CANCELLED: plan(['done', 'done', 'error', 'future', 'future', 'future'], 2),
  PAYMENT_CANCELLED: plan(['done', 'done', 'done', 'error', 'future', 'future'], 3),
  EXPIRED: plan(['done', 'done', 'done', 'error', 'future', 'future'], 3),
  PAYMENT_ACCEPTANCE_EXPIRED: plan(['done', 'done', 'done', 'error', 'future', 'future'], 3),
  RETURN_LATE: plan(['done', 'done', 'done', 'done', 'error', 'future'], 4),
};

export interface RentProgressStepperProps {
  status: RentStatus;
  /** The 6 step labels (Solicitud/Aceptada/.../Finalizada), already i18n-resolved, in order. */
  stepLabels: readonly [string, string, string, string, string, string];
  /** Nav `aria-label`; default = i18n `manage.step.select.aria` Spanish fallback. */
  ariaLabel?: string;
  className?: string;
}

/** Read-only 6-node vertical progress bar for `/rents/:rentId` (done/active/error/future per node, done connectors between them). */
export function RentProgressStepper({
  status,
  stepLabels,
  ariaLabel = 'Historial de la reserva',
  className,
}: RentProgressStepperProps) {
  const { nodes, connectors } = RENT_PROGRESS_BY_STATUS[status];

  return (
    <nav className={cx('rent-progress', className)} aria-label={ariaLabel}>
      {nodes.map((state, index) => (
        <div key={index}>
          <div className={cx('rent-progress__step', `rent-progress__step--${state}`)}>
            <span className="rent-progress__node">
              {state === 'done' ? (
                <i className="bi bi-check-lg" aria-hidden="true" />
              ) : state === 'error' ? (
                <i className="bi bi-x-lg" aria-hidden="true" />
              ) : (
                index + 1
              )}
            </span>
            <span className="rent-progress__label">{stepLabels[index]}</span>
          </div>
          {index < connectors.length ? (
            <div
              className={cx(
                'rent-progress__connector',
                connectors[index] && 'rent-progress__connector--done',
              )}
            />
          ) : null}
        </div>
      ))}
    </nav>
  );
}
