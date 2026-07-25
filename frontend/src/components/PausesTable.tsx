// PausesTable — ad-hoc for `ProductPausesPage` (`04 V3 §6`: "tabla simple
// (NUEVO ad-hoc PausesTable, no hay un tag de tabla en el catálogo)"). 1:1
// port of `pauses/manage.jsp`'s table markup (`table table-hover align-middle
// mb-0`): from/to columns + a delete button per row, or the empty-state text
// when there are no rows.
//
// Dates arrive pre-formatted (`fromDisplay`/`toDisplay`, `dd/MM/yyyy`) — this
// component never re-derives the format itself (`docs/views-and-jsp.md`
// "Formateo de fechas": presentation formatting is the caller's job, this is
// a pure display component).
import { Button } from './Button';
import { P } from './P';

export interface PauseRow {
  id: number;
  /** Pre-formatted `dd/MM/yyyy` display string. */
  fromDisplay: string;
  /** Pre-formatted `dd/MM/yyyy` display string. */
  toDisplay: string;
}

export interface PausesTableProps {
  pauses: PauseRow[];
  fromLabel: string;
  toLabel: string;
  deleteLabel: string;
  emptyLabel: string;
  onDelete: (id: number) => void;
  /** Disables (but keeps visible) the delete button of the row currently being deleted. */
  deletingId?: number | null;
}

/** Simple pauses table: from/to + per-row delete, or an empty-state message. */
export function PausesTable({
  pauses,
  fromLabel,
  toLabel,
  deleteLabel,
  emptyLabel,
  onDelete,
  deletingId,
}: PausesTableProps) {
  if (pauses.length === 0) {
    return <P text={emptyLabel} className="text-muted mb-0" />;
  }

  return (
    <table className="table table-hover align-middle mb-0">
      <thead>
        <tr>
          <th>{fromLabel}</th>
          <th>{toLabel}</th>
          <th />
        </tr>
      </thead>
      <tbody>
        {pauses.map((pause) => (
          <tr key={pause.id}>
            <td>{pause.fromDisplay}</td>
            <td>{pause.toDisplay}</td>
            <td className="text-end">
              <Button
                text={deleteLabel}
                variant="danger-soft"
                size="sm"
                disabled={deletingId === pause.id}
                onClick={() => onDelete(pause.id)}
              />
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}
