import React, { createContext, useContext, useReducer } from 'react';

const DesignContext = createContext();

const initialState = {
  project: {
    framework: 'QUARKUS',
    camelbeeVersion: '4.2.0',
    groupId: 'com.example',
    artifactId: 'my-service',
    version: '1.0-SNAPSHOT',
    packageName: 'com.example.myservice',
    serviceName: 'myService',
    aiTools: ['claude', 'cursor', 'codex', 'opencode', 'copilot'],
    pipelines: [],
    deployment: [],
  },
  interfaces: [],
  backends: [],
  connections: {},
  selection: null,
  generating: false,
  progress: 0,
  error: null,
  success: null,
};

let nextId = 1;

// The design is kept in sessionStorage so it survives a page reload.
const DESIGN_STORAGE_KEY = 'camelbee-design';

// Only the design itself is persisted. Transient UI state (selection, errors, generating)
// is re-derived on load and must not be restored.
function persistableState(state) {
  const { project, interfaces, backends, connections } = state;
  return { project, interfaces, backends, connections };
}

// Highest numeric suffix across `ifc-N` / `bk-N` ids in a design.
function highestNodeId(interfaces, backends) {
  return [...interfaces, ...backends]
    .map(item => parseInt(String(item?.id ?? '').split('-')[1], 10))
    .filter(Number.isFinite)
    .reduce((max, n) => Math.max(max, n), 0);
}

function restoreState(fallback) {
  try {
    const raw = sessionStorage.getItem(DESIGN_STORAGE_KEY);
    if (!raw) return fallback;
    const saved = JSON.parse(raw);
    if (!saved || typeof saved !== 'object') return fallback;

    const interfaces = Array.isArray(saved.interfaces) ? saved.interfaces : [];
    const backends = Array.isArray(saved.backends) ? saved.backends : [];

    // Ids come from a module-level counter that restarts at 1 on every page load, so it
    // has to be moved past anything restored — otherwise the next card added reuses an
    // id that is still on the canvas and the two are treated as the same node.
    nextId = highestNodeId(interfaces, backends) + 1;

    return {
      ...fallback,
      project: { ...fallback.project, ...(saved.project || {}) },
      interfaces,
      backends,
      connections: saved.connections || {},
    };
  } catch (e) {
    // Corrupt or unavailable storage (private mode, quota) — start from a clean design.
    return fallback;
  }
}

function reducer(state, action) {
  switch (action.type) {
    case 'SET_PROJECT_FIELD':
      return { ...state, project: { ...state.project, [action.field]: action.value } };

    case 'ADD_INTERFACE': {
      const id = `ifc-${nextId++}`;
      return {
        ...state,
        interfaces: [...state.interfaces, {
          id,
          type: action.interfaceType,
          details: action.details || [],
          operations: [],
        }],
      };
    }

    case 'REMOVE_INTERFACE':
      return {
        ...state,
        interfaces: state.interfaces.filter(i => i.id !== action.id),
        selection: state.selection?.id === action.id ? null : state.selection,
      };

    case 'UPDATE_INTERFACE':
      return {
        ...state,
        interfaces: state.interfaces.map(i =>
          i.id === action.id ? { ...i, ...action.updates } : i
        ),
      };

    case 'TOGGLE_INTERFACE_OPERATION': {
      return {
        ...state,
        interfaces: state.interfaces.map(i => {
          if (i.id !== action.interfaceId) return i;
          const ops = i.operations.includes(action.operationId)
            ? i.operations.filter(o => o !== action.operationId)
            : [...i.operations, action.operationId];
          return { ...i, operations: ops };
        }),
      };
    }

    case 'ADD_BACKEND': {
      const id = `bk-${nextId++}`;
      return {
        ...state,
        backends: [...state.backends, {
          id,
          type: action.backendType,
          detail: action.detail || '',
        }],
      };
    }

    case 'REMOVE_BACKEND': {
      const newConnections = { ...state.connections };
      for (const op of Object.keys(newConnections)) {
        newConnections[op] = newConnections[op].filter(bId => bId !== action.id);
        if (newConnections[op].length === 0) delete newConnections[op];
      }
      return {
        ...state,
        backends: state.backends.filter(b => b.id !== action.id),
        connections: newConnections,
        selection: state.selection?.id === action.id ? null : state.selection,
      };
    }

    case 'UPDATE_BACKEND':
      return {
        ...state,
        backends: state.backends.map(b =>
          b.id === action.id ? { ...b, ...action.updates } : b
        ),
      };

    case 'TOGGLE_CONNECTION': {
      const { operationId, backendId } = action;
      const current = state.connections[operationId] || [];
      const updated = current.includes(backendId)
        ? current.filter(id => id !== backendId)
        : [...current, backendId];
      const newConnections = { ...state.connections };
      if (updated.length === 0) {
        delete newConnections[operationId];
      } else {
        newConnections[operationId] = updated;
      }
      return { ...state, connections: newConnections };
    }

    // Replaces the whole design with a saved one (history panel).
    case 'LOAD_DESIGN': {
      const design = action.design || {};
      const interfaces = Array.isArray(design.interfaces) ? design.interfaces : [];
      const backends = Array.isArray(design.backends) ? design.backends : [];
      // Same collision guard as restoreState: ids in a loaded design were handed out by an
      // earlier page load's counter, so move ours past them.
      nextId = Math.max(nextId, highestNodeId(interfaces, backends) + 1);
      return {
        ...state,
        project: { ...state.project, ...(design.project || {}) },
        interfaces,
        backends,
        connections: design.connections || {},
        selection: null,
      };
    }

    case 'SET_SELECTION':
      return { ...state, selection: action.selection };

    case 'CLEAR_SELECTION':
      return { ...state, selection: null };

    case 'SET_GENERATING':
      return { ...state, generating: action.value, progress: 0, error: null, success: null };

    case 'SET_PROGRESS':
      return { ...state, progress: action.value };

    case 'SET_ERROR':
      return { ...state, error: action.error, generating: false };

    case 'SET_SUCCESS':
      return { ...state, success: action.message, generating: false };

    default:
      return state;
  }
}

export function DesignProvider({ children }) {
  const [state, dispatch] = useReducer(reducer, initialState, restoreState);

  React.useEffect(() => {
    try {
      sessionStorage.setItem(DESIGN_STORAGE_KEY, JSON.stringify(persistableState(state)));
    } catch (e) {
      // Storage unavailable — the design simply won't survive a reload.
    }
  }, [state.project, state.interfaces, state.backends, state.connections]);

  return (
    <DesignContext.Provider value={{ state, dispatch }}>
      {children}
    </DesignContext.Provider>
  );
}

export function useDesign() {
  return useContext(DesignContext);
}
