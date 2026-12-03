// Client-side history of generated microservices.
//
// Kept in localStorage, not sessionStorage: the point is to still be there tomorrow, and in
// another tab. Nothing is sent anywhere — this is purely a convenience so a design can be
// picked up again later.
export const HISTORY_KEY = 'camelbee-history';

// Enough to cover "what did I build this week" without letting localStorage grow unbounded.
export const HISTORY_LIMIT = 10;

function read() {
  try {
    const raw = localStorage.getItem(HISTORY_KEY);
    const parsed = raw ? JSON.parse(raw) : [];
    return Array.isArray(parsed) ? parsed : [];
  } catch (e) {
    // Corrupt or unavailable storage (private mode, quota) — behave as if empty.
    return [];
  }
}

function write(entries) {
  try {
    localStorage.setItem(HISTORY_KEY, JSON.stringify(entries));
  } catch (e) {
    // Storage unavailable — history is a convenience, never a hard failure.
  }
  return entries;
}

export function getHistory() {
  return read();
}

/**
 * Record a generated microservice, newest first.
 *
 * The full design is stored alongside the summary so an entry can be loaded back onto the
 * canvas — that is the whole point of the list, not just the record that it happened.
 */
export function addHistoryEntry({ filename, project, interfaces, backends, connections }) {
  const entry = {
    id: `gen-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
    at: new Date().toISOString(),
    filename,
    design: { project, interfaces, backends, connections },
  };
  return write([entry, ...read()].slice(0, HISTORY_LIMIT));
}

export function removeHistoryEntry(id) {
  return write(read().filter(entry => entry.id !== id));
}

export function clearHistory() {
  return write([]);
}
