import { ThemeToggle } from 'rts-design-system';

/*
 * One cell on purpose. The toggle's dark look is driven entirely by
 * `:root[data-theme="dark"]` rules (navbar.css), not by the `checked` prop —
 * so a "dark" cell would be pixel-identical here. Flipping the real
 * `data-theme` would repaint every card on the sheet.
 * Controlled only: an uncontrolled toggle mutates the page theme on click.
 */
export const Interruptor = () => <ThemeToggle checked={false} onToggle={() => {}} />;
