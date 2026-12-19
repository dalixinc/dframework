// The breadcrumb trail, like DBreadcrumbBar: "DFramework › Showcase › Icons". Every crumb but the last is a link.

export interface Crumb {
  label: string;
  /** What following the crumb does; the last crumb has none. */
  go?: () => void;
}

export function Breadcrumbs({ crumbs }: { crumbs: Crumb[] }) {
  return (
    <nav className="breadcrumbs" aria-label="Breadcrumbs">
      {crumbs.map((crumb, i) => {
        const last = i === crumbs.length - 1;
        return (
          <span key={`${i}-${crumb.label}`} className="crumb">
            {last || !crumb.go
              ? <span className={last ? 'crumb-here' : undefined} aria-current={last ? 'page' : undefined}>{crumb.label}</span>
              : <button type="button" className="crumb-link" onClick={crumb.go}>{crumb.label}</button>}
            {!last && <span className="crumb-separator" aria-hidden="true">›</span>}
          </span>
        );
      })}
    </nav>
  );
}
