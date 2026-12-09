export function formatMoney(value: number | undefined | null, unit: string): string {
  if (value === undefined || value === null) return '—';
  if (unit === 'USD/share') {
    return '$' + value.toFixed(2);
  }
  const abs = Math.abs(value);
  const sign = value < 0 ? '-' : '';
  if (abs >= 1_000_000_000) {
    return `${sign}$${(abs / 1_000_000_000).toFixed(2)}B`;
  }
  if (abs >= 1_000_000) {
    return `${sign}$${(abs / 1_000_000).toFixed(1)}M`;
  }
  return `${sign}$${abs.toLocaleString()}`;
}
