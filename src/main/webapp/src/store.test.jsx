import { describe, it, expect, beforeEach } from 'vitest';
import { act, renderHook } from '@testing-library/react';
import { DesignProvider, useDesign } from './store';

// Drives the reducer through its public surface (the context hook), since the
// reducer itself is not exported.
function setup() {
  return renderHook(() => useDesign(), { wrapper: DesignProvider });
}

describe('design store', () => {
  // The store now persists the design to sessionStorage, so each test needs a clean slate —
  // otherwise a provider mounted in one test restores what the previous test built.
  beforeEach(() => sessionStorage.clear());

  it('starts with sensible defaults', () => {
    const { result } = setup();
    expect(result.current.state.project.framework).toBe('QUARKUS');
    expect(result.current.state.interfaces).toEqual([]);
    expect(result.current.state.backends).toEqual([]);
    expect(result.current.state.connections).toEqual({});
    expect(result.current.state.project.camelbeeVersion).toBe('4.2.0');
  });

  it('restores a persisted design when the provider remounts', () => {
    const { result: first } = setup();
    act(() => first.current.dispatch({ type: 'ADD_INTERFACE', interfaceType: 'REST', details: ['JSON'] }));
    act(() => first.current.dispatch({ type: 'SET_PROJECT_FIELD', field: 'artifactId', value: 'orders' }));
    const originalId = first.current.state.interfaces[0].id;

    // A page reload must leave the design on the canvas.
    const { result: remounted } = setup();
    expect(remounted.current.state.interfaces).toHaveLength(1);
    expect(remounted.current.state.interfaces[0].type).toBe('REST');
    expect(remounted.current.state.project.artifactId).toBe('orders');

    // Ids handed out after a restore must not collide with the restored ones.
    act(() => remounted.current.dispatch({ type: 'ADD_INTERFACE', interfaceType: 'KAFKA', details: [] }));
    const ids = remounted.current.state.interfaces.map(i => i.id);
    expect(new Set(ids).size).toBe(2);
    expect(ids).toContain(originalId);
  });

  it('starts clean when nothing is persisted', () => {
    const { result } = setup();
    expect(result.current.state.interfaces).toEqual([]);
    expect(result.current.state.backends).toEqual([]);
  });

  it('loads a saved design over the current one', () => {
    const { result } = setup();
    act(() => result.current.dispatch({ type: 'ADD_INTERFACE', interfaceType: 'KAFKA', details: [] }));

    act(() => result.current.dispatch({
      type: 'LOAD_DESIGN',
      design: {
        project: { artifactId: 'from-history' },
        interfaces: [{ id: 'ifc-7', type: 'REST', details: ['JSON'], operations: ['CRO'] }],
        backends: [{ id: 'bk-8', type: 'MOCK', detail: 'JSON' }],
        connections: { CRO: ['bk-8'] },
      },
    }));

    expect(result.current.state.interfaces).toHaveLength(1);
    expect(result.current.state.interfaces[0].type).toBe('REST');
    expect(result.current.state.backends[0].type).toBe('MOCK');
    expect(result.current.state.connections).toEqual({ CRO: ['bk-8'] });
    expect(result.current.state.project.artifactId).toBe('from-history');
    // Fields the loaded design does not carry keep their current value.
    expect(result.current.state.project.framework).toBe('QUARKUS');

    // A node added after loading must not collide with the loaded ids.
    act(() => result.current.dispatch({ type: 'ADD_BACKEND', backendType: 'SQL', detail: 'POSTGRESQL' }));
    const ids = result.current.state.backends.map(b => b.id);
    expect(new Set(ids).size).toBe(2);
  });

  it('updates a project field', () => {
    const { result } = setup();
    act(() => result.current.dispatch({ type: 'SET_PROJECT_FIELD', field: 'artifactId', value: 'orders' }));
    expect(result.current.state.project.artifactId).toBe('orders');
  });

  it('adds an interface with empty operations and toggles operations', () => {
    const { result } = setup();
    act(() => result.current.dispatch({ type: 'ADD_INTERFACE', interfaceType: 'REST', details: ['JSON'] }));
    const ifc = result.current.state.interfaces[0];
    expect(ifc.type).toBe('REST');
    expect(ifc.id).toMatch(/^ifc-/);
    expect(ifc.operations).toEqual([]);

    act(() => result.current.dispatch({ type: 'TOGGLE_INTERFACE_OPERATION', interfaceId: ifc.id, operationId: 'CRO' }));
    expect(result.current.state.interfaces[0].operations).toEqual(['CRO']);

    act(() => result.current.dispatch({ type: 'TOGGLE_INTERFACE_OPERATION', interfaceId: ifc.id, operationId: 'CRO' }));
    expect(result.current.state.interfaces[0].operations).toEqual([]);
  });

  it('toggles a connection and removes the operation key when it empties', () => {
    const { result } = setup();
    act(() => result.current.dispatch({ type: 'ADD_BACKEND', backendType: 'REST', detail: 'JSON' }));
    const backendId = result.current.state.backends[0].id;

    act(() => result.current.dispatch({ type: 'TOGGLE_CONNECTION', operationId: 'CRO', backendId }));
    expect(result.current.state.connections.CRO).toEqual([backendId]);

    act(() => result.current.dispatch({ type: 'TOGGLE_CONNECTION', operationId: 'CRO', backendId }));
    expect(result.current.state.connections.CRO).toBeUndefined();
  });

  it('removing a backend cascades and clears its connections', () => {
    const { result } = setup();
    act(() => result.current.dispatch({ type: 'ADD_BACKEND', backendType: 'REST', detail: 'JSON' }));
    const backendId = result.current.state.backends[0].id;
    act(() => result.current.dispatch({ type: 'TOGGLE_CONNECTION', operationId: 'CRO', backendId }));
    act(() => result.current.dispatch({ type: 'REMOVE_BACKEND', id: backendId }));

    expect(result.current.state.backends).toEqual([]);
    expect(result.current.state.connections.CRO).toBeUndefined();
  });

  it('SET_GENERATING clears prior error/success, and SET_ERROR stops generating', () => {
    const { result } = setup();
    act(() => result.current.dispatch({ type: 'SET_SUCCESS', message: 'done' }));
    act(() => result.current.dispatch({ type: 'SET_GENERATING', value: true }));
    expect(result.current.state.generating).toBe(true);
    expect(result.current.state.success).toBeNull();
    expect(result.current.state.error).toBeNull();

    act(() => result.current.dispatch({ type: 'SET_ERROR', error: 'boom' }));
    expect(result.current.state.error).toBe('boom');
    expect(result.current.state.generating).toBe(false);
  });
});
