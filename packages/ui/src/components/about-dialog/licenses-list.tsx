import styles from "./about-dialog.module.css";

export type LicenseEntry = {
  name: string;
  version?: string;
  licenses: string;
  repository?: string;
};

export function LicensesList({ entries }: { entries: LicenseEntry[] }) {
  return (
    <ul className={styles.licenseList}>
      {entries.map((entry) => {
        const label = entry.version
          ? `${entry.name}@${entry.version}`
          : entry.name;
        return (
          <li key={label} className={styles.licenseItem}>
            <span className={styles.licenseName}>{label}</span>
            <span className={styles.licenseLabel}>{entry.licenses}</span>
            {entry.repository ? (
              <a
                className={styles.licenseSource}
                href={entry.repository}
                target="_blank"
                rel="noopener noreferrer"
              >
                Source
              </a>
            ) : null}
          </li>
        );
      })}
    </ul>
  );
}
