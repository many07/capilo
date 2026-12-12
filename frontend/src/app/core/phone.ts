// Dominican account phones (spec 003, research §9): 10 digits starting with 809, 829 or 849.

/** Returns the 10 digits, or null when the text is not a Dominican phone. */
export function normalizePhone(raw: string): string | null {
  let compact = raw.trim().replace(/[\s\-.()]/g, '');
  if (compact.startsWith('+1')) {
    compact = compact.slice(2);
  } else if (compact.length === 11 && compact.startsWith('1')) {
    compact = compact.slice(1);
  }
  return /^(809|829|849)\d{7}$/.test(compact) ? compact : null;
}

/** "8095551234" → "809-555-1234". */
export function formatPhone(phone: string): string {
  return /^\d{10}$/.test(phone)
    ? `${phone.slice(0, 3)}-${phone.slice(3, 6)}-${phone.slice(6)}`
    : phone;
}

export const INVALID_PHONE = 'Escribe un teléfono dominicano de 10 dígitos (809, 829 u 849).';
