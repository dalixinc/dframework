// The Outlook bar, like DOutlookBar: a header for each group, one group open at a time with its items as large
// icons over their captions. The headers up to the open one sit at the top, the rest at the bottom.
//
// Keyboard: Tab moves between headers and items; Up and Down move between the open group's items; Enter or Space
// opens a group or chooses an item.

import { useRef, type KeyboardEvent } from 'react';
import type { BarGroup, BarItem } from './bar';

export interface OutlookBarProps {
  groups: BarGroup[];
  /** The title of the open group. */
  openGroup: string;
  /** The chosen item's id, or null. */
  selected: string | null;
  onOpenGroup: (title: string) => void;
  onSelect: (item: BarItem) => void;
  /** Where each item's icon is, and the size to draw it. */
  iconUrl: (item: BarItem) => string;
  iconSize: number;
  /** For a second bar on the page, such as an applet's. */
  label?: string;
}

export function OutlookBar(props: OutlookBarProps) {
  const { groups, openGroup, selected, onOpenGroup, onSelect, iconUrl, iconSize } = props;
  const open = Math.max(0, groups.findIndex((group) => group.title === openGroup));
  const items = useRef<HTMLDivElement>(null);

  /** Up and Down move between the items, as Tab does. */
  const onItemsKey = (e: KeyboardEvent<HTMLDivElement>) => {
    if (e.key !== 'ArrowDown' && e.key !== 'ArrowUp') {
      return;
    }
    const buttons = Array.from(items.current?.querySelectorAll<HTMLButtonElement>('button') ?? []);
    const at = buttons.indexOf(document.activeElement as HTMLButtonElement);
    const next = buttons[at + (e.key === 'ArrowDown' ? 1 : -1)];
    if (next) {
      next.focus();
      e.preventDefault();
    }
  };

  const header = (group: BarGroup) => (
    <button
      key={group.title}
      type="button"
      className="bar-header"
      aria-expanded={group === groups[open]}
      onClick={() => onOpenGroup(group.title)}
    >
      {group.title}
    </button>
  );

  return (
    <nav className="outlook-bar" aria-label={props.label ?? 'Outlook bar'}>
      {groups.slice(0, open + 1).map(header)}
      <div className="bar-items" ref={items} onKeyDown={onItemsKey} role="group" aria-label={groups[open]?.title}>
        {groups[open]?.items.map((item) => (
          <button
            key={item.id}
            type="button"
            className={item.id === selected ? 'bar-item selected' : 'bar-item'}
            aria-current={item.id === selected ? 'page' : undefined}
            onClick={() => onSelect(item)}
          >
            <img src={iconUrl(item)} width={iconSize} height={iconSize} alt="" draggable={false} />
            <span className="bar-caption">{item.title}</span>
          </button>
        ))}
      </div>
      {groups.slice(open + 1).map(header)}
    </nav>
  );
}
