import { describe, it, expect, beforeEach } from 'vitest';
import {
  getHistory, addHistoryEntry, removeHistoryEntry, clearHistory, HISTORY_KEY, HISTORY_LIMIT,
} from './history';

const design = (artifactId) => ({
  project: { artifactId, framework: 'QUARKUS' },
  interfaces: [{ id: 'ifc-1', type: 'REST', details: ['JSON'], operations: ['CRO'] }],
  backends: [{ id: 'bk-2', type: 'MOCK', detail: 'JSON' }],
  connections: { CRO: ['bk-2'] },
});

describe('generation history', () => {
  beforeEach(() => localStorage.clear());

  it('starts empty', () => {
    expect(getHistory()).toEqual([]);
  });

  it('records a generation with the design that produced it', () => {
    addHistoryEntry({ filename: 'orders.zip', ...design('orders') });

    const [entry] = getHistory();
    expect(entry.filename).toBe('orders.zip');
    expect(entry.design.project.artifactId).toBe('orders');
    expect(entry.design.interfaces[0].type).toBe('REST');
    expect(entry.design.connections).toEqual({ CRO: ['bk-2'] });
    expect(Date.parse(entry.at)).not.toBeNaN();
  });

  it('lists the newest generation first', () => {
    addHistoryEntry({ filename: 'first.zip', ...design('first') });
    addHistoryEntry({ filename: 'second.zip', ...design('second') });

    expect(getHistory().map(e => e.filename)).toEqual(['second.zip', 'first.zip']);
  });

  it('keeps at most HISTORY_LIMIT entries', () => {
    for (let i = 0; i < HISTORY_LIMIT + 5; i++) {
      addHistoryEntry({ filename: `svc-${i}.zip`, ...design(`svc-${i}`) });
    }

    const entries = getHistory();
    expect(entries).toHaveLength(HISTORY_LIMIT);
    expect(entries[0].filename).toBe(`svc-${HISTORY_LIMIT + 4}.zip`);
  });

  it('gives every entry a distinct id', () => {
    addHistoryEntry({ filename: 'a.zip', ...design('a') });
    addHistoryEntry({ filename: 'b.zip', ...design('b') });

    const ids = getHistory().map(e => e.id);
    expect(new Set(ids).size).toBe(2);
  });

  it('removes a single entry and leaves the rest', () => {
    addHistoryEntry({ filename: 'keep.zip', ...design('keep') });
    addHistoryEntry({ filename: 'drop.zip', ...design('drop') });
    const dropId = getHistory().find(e => e.filename === 'drop.zip').id;

    removeHistoryEntry(dropId);

    expect(getHistory().map(e => e.filename)).toEqual(['keep.zip']);
  });

  it('clears the whole list', () => {
    addHistoryEntry({ filename: 'a.zip', ...design('a') });
    clearHistory();
    expect(getHistory()).toEqual([]);
  });

  it('recovers from corrupt storage instead of throwing', () => {
    localStorage.setItem(HISTORY_KEY, '{not json');
    expect(getHistory()).toEqual([]);

    addHistoryEntry({ filename: 'fresh.zip', ...design('fresh') });
    expect(getHistory().map(e => e.filename)).toEqual(['fresh.zip']);
  });
});
