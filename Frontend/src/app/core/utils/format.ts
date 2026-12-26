export function formatDate(value?: string | null, includeTime = true): string {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  const opts: Intl.DateTimeFormatOptions = includeTime
    ? { year: 'numeric', month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' }
    : { year: 'numeric', month: 'short', day: 'numeric' };
  return new Intl.DateTimeFormat('en-GB', opts).format(date);
}

export function formatMoney(amount?: number | null, currency = 'EUR'): string {
  if (amount === undefined || amount === null) return '—';
  const safeCurrency = (currency || 'EUR').toUpperCase();
  try {
    return new Intl.NumberFormat('en-GB', {
      style: 'currency',
      currency: safeCurrency,
      minimumFractionDigits: 2,
      maximumFractionDigits: 2
    }).format(Number(amount));
  } catch {
    return `${Number(amount).toFixed(2)} ${safeCurrency}`;
  }
}

export function statusBadgeClass(status?: string | null): string {
  const s = (status || '').toUpperCase();
  if (['ACTIVE', 'PUBLISHED', 'PUBLIE', 'SUCCESS', 'PAID', 'COMPLETED', 'ACCEPTED', 'APPROVED'].includes(s)) {
    return 'badge-success';
  }
  if (['PENDING', 'PENDING_PAYMENT', 'DRAFT', 'BROUILLON', 'REQUESTED', 'OPEN', 'PLANNED'].includes(s)) {
    return 'badge-warning';
  }
  if (['FAILED', 'REJECTED', 'CANCELLED', 'INACTIVE', 'DELETION_PENDING', 'ARCHIVED'].includes(s)) {
    return 'badge-danger';
  }
  if (['IN_PROGRESS', 'PARTIALLY_REFUNDED', 'REFUNDED'].includes(s)) {
    return 'badge-info';
  }
  return 'badge-neutral';
}

export function statusLabel(status?: string | null): string {
  if (!status) return '—';
  return status.replace(/_/g, ' ');
}

export function extractErrorMessage(err: unknown, fallback = 'Something went wrong. Please try again.'): string {
  const e = err as {
    status?: number;
    error?: { message?: string; detail?: string; error?: string; error_description?: string; errors?: Record<string, string> };
    message?: string;
  };
  if (e?.status === 0) {
    return 'Cannot reach the API Gateway. Make sure the backend services are running.';
  }
  if (e?.error?.message) return e.error.message;
  if (e?.error?.detail) return e.error.detail;
  if (e?.error?.error_description) return e.error.error_description;
  if (e?.error?.errors && typeof e.error.errors === 'object') {
    const first = Object.values(e.error.errors)[0];
    if (first) return String(first);
  }
  if (e?.status === 403) return 'You do not have permission to perform this action.';
  if (e?.status === 404) return 'The requested resource could not be found.';
  if (e?.error?.error) return e.error.error;
  if (e?.message && !e.message.startsWith('Http failure response')) return e.message;
  return fallback;
}

export function generateIdempotencyKey(prefix: string): string {
  const random =
    typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function'
      ? crypto.randomUUID().replace(/[^a-zA-Z0-9-]/g, '')
      : `${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
  return `${prefix}-${random}`.slice(0, 120);
}

export function toDateTimeLocalInput(value?: string | null): string {
  if (!value) return '';
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return value.slice(0, 16);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}
