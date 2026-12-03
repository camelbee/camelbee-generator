import React, { useRef, useState, useEffect, useCallback, useMemo } from 'react';
import {
  Box, Typography, Chip, IconButton, Menu, MenuItem,
  ListItemText, Tooltip, Card, CardContent, Paper,
} from '@mui/material';
import AddIcon from '@mui/icons-material/Add';
import DeleteIcon from '@mui/icons-material/Delete';
import SettingsIcon from '@mui/icons-material/Settings';
import { useDesign } from '../store';
import {
  INTERFACE_DEFS, BACKEND_DEFS, OPERATIONS,
} from '../data';
import DetailDialog from './DetailDialog';

const COLORS = {
  interface: '#4285F4',
  operation: '#4CAF50',
  backend: '#7B1FA2',
};

export default function DesignCanvas() {
  const { state, dispatch } = useDesign();
  const containerRef = useRef(null);
  const cardRefs = useRef(new Map());
  const [lines, setLines] = useState([]);
  const [hoveredLine, setHoveredLine] = useState(null); // { index, x, y } | null
  const hoverClearTimer = useRef(null);
  const [ifcMenuAnchor, setIfcMenuAnchor] = useState(null);
  const [bkMenuAnchor, setBkMenuAnchor] = useState(null);

  const setHoverNow = useCallback((value) => {
    if (hoverClearTimer.current) {
      clearTimeout(hoverClearTimer.current);
      hoverClearTimer.current = null;
    }
    setHoveredLine(value);
  }, []);

  const scheduleHoverClear = useCallback(() => {
    if (hoverClearTimer.current) clearTimeout(hoverClearTimer.current);
    hoverClearTimer.current = setTimeout(() => setHoveredLine(null), 150);
  }, []);
  const [detailDialog, setDetailDialog] = useState({
    open: false, component: null, def: null, isBackend: false,
  });

  // --- Connection lines ---
  const updateLines = useCallback(() => {
    if (!containerRef.current) return;
    const cr = containerRef.current.getBoundingClientRect();
    const newLines = [];

    const getPos = (id) => {
      const el = cardRefs.current.get(id);
      if (!el) return null;
      const r = el.getBoundingClientRect();
      return {
        cx: r.left + r.width / 2 - cr.left,
        top: r.top - cr.top,
        bottom: r.bottom - cr.top,
      };
    };

    for (const ifc of state.interfaces) {
      const src = getPos(ifc.id);
      if (!src) continue;
      for (const opId of ifc.operations) {
        const tgt = getPos(`op-${opId}`);
        if (!tgt) continue;
        newLines.push({
          x1: src.cx, y1: src.bottom,
          x2: tgt.cx, y2: tgt.top,
          color: COLORS.interface,
          kind: 'ifc-op', ifcId: ifc.id, opId,
        });
      }
    }

    for (const [opId, backendIds] of Object.entries(state.connections)) {
      const src = getPos(`op-${opId}`);
      if (!src) continue;
      for (const bId of backendIds) {
        const tgt = getPos(bId);
        if (!tgt) continue;
        newLines.push({
          x1: src.cx, y1: src.bottom,
          x2: tgt.cx, y2: tgt.top,
          color: COLORS.backend,
          kind: 'op-bk', opId, bkId: bId,
        });
      }
    }

    setLines(newLines);
  }, [state.interfaces, state.connections]);

  useEffect(() => {
    const timer = setTimeout(updateLines, 50);
    return () => clearTimeout(timer);
  }, [updateLines, state.interfaces, state.backends, state.connections]);

  useEffect(() => {
    const observer = new ResizeObserver(updateLines);
    if (containerRef.current) observer.observe(containerRef.current);
    window.addEventListener('scroll', updateLines, true);
    return () => {
      observer.disconnect();
      window.removeEventListener('scroll', updateLines, true);
    };
  }, [updateLines]);

  // --- Interaction ---
  const handleIfcClick = (ifc) => {
    if (state.selection?.type === 'interface' && state.selection.id === ifc.id) {
      dispatch({ type: 'CLEAR_SELECTION' });
    } else {
      dispatch({ type: 'SET_SELECTION', selection: { type: 'interface', id: ifc.id } });
    }
  };

  const handleOpClick = (opId) => {
    if (state.selection?.type === 'interface') {
      if (!selectedIfcDef?.availableOperations?.includes(opId)) return;
      const ifc = state.interfaces.find(i => i.id === state.selection.id);
      // First click on an unconnected op connects it (interface stays selected for rapid-add);
      // re-clicking an already-connected op transitions selection to the op for backend wiring.
      if (ifc?.operations.includes(opId)) {
        dispatch({ type: 'SET_SELECTION', selection: { type: 'operation', id: opId } });
      } else {
        dispatch({
          type: 'TOGGLE_INTERFACE_OPERATION',
          interfaceId: state.selection.id,
          operationId: opId,
        });
      }
    } else if (state.selection?.type === 'operation' && state.selection.id === opId) {
      dispatch({ type: 'CLEAR_SELECTION' });
    } else {
      dispatch({ type: 'SET_SELECTION', selection: { type: 'operation', id: opId } });
    }
  };

  const handleBkClick = (backend) => {
    if (state.selection?.type === 'operation') {
      const def = BACKEND_DEFS.find(d => d.name === backend.type);
      if (!def?.availableOperations?.includes(state.selection.id)) return;
      dispatch({
        type: 'TOGGLE_CONNECTION',
        operationId: state.selection.id,
        backendId: backend.id,
      });
    } else if (state.selection?.type === 'backend' && state.selection.id === backend.id) {
      dispatch({ type: 'CLEAR_SELECTION' });
    } else {
      dispatch({ type: 'SET_SELECTION', selection: { type: 'backend', id: backend.id } });
    }
  };

  const handleBgClick = (e) => {
    if (e.target === e.currentTarget) {
      dispatch({ type: 'CLEAR_SELECTION' });
    }
  };

  const handleLineDelete = (line) => {
    if (line.kind === 'ifc-op') {
      dispatch({ type: 'TOGGLE_INTERFACE_OPERATION', interfaceId: line.ifcId, operationId: line.opId });
    } else if (line.kind === 'op-bk') {
      dispatch({ type: 'TOGGLE_CONNECTION', operationId: line.opId, backendId: line.bkId });
    }
    setHoverNow(null);
  };

  // --- Computed ---
  const activeOps = useMemo(() => {
    const ops = new Set();
    state.interfaces.forEach(i => i.operations.forEach(o => ops.add(o)));
    return ops;
  }, [state.interfaces]);

  const selectedIfcDef = useMemo(() => {
    if (state.selection?.type !== 'interface') return null;
    const ifc = state.interfaces.find(i => i.id === state.selection.id);
    if (!ifc) return null;
    return INTERFACE_DEFS.find(d => d.name === ifc.type);
  }, [state.selection, state.interfaces]);

  const getOpHighlight = (opId) => {
    if (state.selection?.type === 'interface') {
      if (!selectedIfcDef?.availableOperations?.includes(opId)) return 'dimmed';
      const ifc = state.interfaces.find(i => i.id === state.selection.id);
      return ifc?.operations.includes(opId) ? 'connected' : 'available';
    }
    if (state.selection?.type === 'operation' && state.selection.id === opId) return 'selected';
    if (activeOps.has(opId)) return 'active';
    return 'default';
  };

  const getBkHighlight = (backend) => {
    if (state.selection?.type === 'operation') {
      const def = BACKEND_DEFS.find(d => d.name === backend.type);
      if (!def?.availableOperations?.includes(state.selection.id)) return 'dimmed';
      const connected = state.connections[state.selection.id]?.includes(backend.id);
      return connected ? 'connected' : 'available';
    }
    return 'default';
  };

  const setRef = (id) => (el) => {
    if (el) cardRefs.current.set(id, el);
    else cardRefs.current.delete(id);
  };

  // --- Add handlers ---
  const handleAddIfc = (def) => {
    dispatch({ type: 'ADD_INTERFACE', interfaceType: def.name, details: [...def.defaultDetails] });
    setIfcMenuAnchor(null);
  };

  const handleAddBk = (def) => {
    dispatch({ type: 'ADD_BACKEND', backendType: def.name, detail: def.defaultDetail });
    setBkMenuAnchor(null);
  };

  // --- Render helpers ---
  const opBorderColor = (h) => {
    switch (h) {
      case 'selected': return COLORS.operation;
      case 'connected': return COLORS.interface;
      case 'available': return `${COLORS.interface}88`;
      case 'active': return `${COLORS.operation}66`;
      default: return 'transparent';
    }
  };

  return (
    <Box
      ref={containerRef}
      onClick={handleBgClick}
      sx={{ position: 'relative', p: 3, minHeight: '100%' }}
    >
      {/* SVG Lines — kept above row content (zIndex > 1) so line hit areas aren't
          occluded by caption/header text. The <svg> stays pointer-events:none, so only
          the inner <g> strokes capture hover; everything else passes through to the cards. */}
      <svg
        style={{
          position: 'absolute', top: 0, left: 0, width: '100%', height: '100%',
          pointerEvents: 'none', zIndex: 3,
        }}
      >
        {lines.map((l, i) => {
          const midY = (l.y1 + l.y2) / 2;
          const d = `M ${l.x1} ${l.y1} C ${l.x1} ${midY}, ${l.x2} ${midY}, ${l.x2} ${l.y2}`;
          const isHovered = hoveredLine?.index === i;
          const captureHover = (e) => {
            const rect = containerRef.current?.getBoundingClientRect();
            if (!rect) return;
            setHoverNow({ index: i, x: e.clientX - rect.left, y: e.clientY - rect.top });
          };
          return (
            <g
              key={i}
              style={{ pointerEvents: 'auto', cursor: 'pointer' }}
              onMouseEnter={captureHover}
              onMouseLeave={scheduleHoverClear}
            >
              {/* Wide invisible hit area for easier hover */}
              <path d={d} stroke="transparent" strokeWidth={16} fill="none" />
              {/* Visible line */}
              <path
                d={d}
                stroke={l.color}
                strokeWidth={isHovered ? 3 : 2}
                fill="none"
                opacity={isHovered ? 1 : 0.5}
              />
            </g>
          );
        })}
      </svg>

      {/* Delete button floating at the cursor's entry point on the hovered connection */}
      {hoveredLine && lines[hoveredLine.index] && (
        <Tooltip title="Remove this connection" arrow>
          <IconButton
            size="small"
            onMouseEnter={() => setHoverNow(hoveredLine)}
            onMouseLeave={scheduleHoverClear}
            onClick={(e) => { e.stopPropagation(); handleLineDelete(lines[hoveredLine.index]); }}
            sx={{
              position: 'absolute',
              left: hoveredLine.x - 14, top: hoveredLine.y - 14,
              width: 28, height: 28,
              bgcolor: 'background.paper',
              border: 1, borderColor: '#d32f2f',
              color: '#d32f2f',
              zIndex: 5,
              '&:hover': { bgcolor: '#d32f2f', color: 'white' },
            }}
          >
            <DeleteIcon sx={{ fontSize: 16 }} />
          </IconButton>
        </Tooltip>
      )}

      {/* ===== INTERFACES ROW ===== */}
      <Box sx={{ mb: 5, position: 'relative', zIndex: 1 }}>
        <Box sx={{ display: 'flex', alignItems: 'center', mb: 1.5 }}>
          <Typography
            variant="overline"
            sx={{ color: COLORS.interface, fontWeight: 700, letterSpacing: 2 }}
          >
            Interfaces (Consumers)
          </Typography>
          <Tooltip title="Add Interface">
            <IconButton
              size="small"
              sx={{ ml: 1, color: COLORS.interface }}
              onClick={(e) => setIfcMenuAnchor(e.currentTarget)}
            >
              <AddIcon />
            </IconButton>
          </Tooltip>
        </Box>
        <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 1.5, minHeight: 60 }}>
          {state.interfaces.map(ifc => {
            const selected = state.selection?.type === 'interface' && state.selection.id === ifc.id;
            return (
              <Card
                key={ifc.id}
                ref={setRef(ifc.id)}
                onClick={(e) => { e.stopPropagation(); handleIfcClick(ifc); }}
                sx={{
                  minWidth: 130, cursor: 'pointer',
                  border: 2,
                  borderColor: selected ? COLORS.interface : 'transparent',
                  bgcolor: selected ? 'action.selected' : 'background.paper',
                  '&:hover': { borderColor: `${COLORS.interface}88` },
                  transition: 'all 0.2s',
                }}
              >
                <CardContent sx={{ p: 1.5, '&:last-child': { pb: 1.5 } }}>
                  <Box sx={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
                    <Typography variant="subtitle2" fontWeight={700}>{ifc.type}</Typography>
                    <Box sx={{ display: 'flex' }}>
                      <IconButton size="small" onClick={(e) => {
                        e.stopPropagation();
                        const def = INTERFACE_DEFS.find(d => d.name === ifc.type);
                        setDetailDialog({ open: true, component: ifc, def, isBackend: false });
                      }}>
                        <SettingsIcon sx={{ fontSize: 16 }} />
                      </IconButton>
                      <IconButton size="small" onClick={(e) => {
                        e.stopPropagation();
                        dispatch({ type: 'REMOVE_INTERFACE', id: ifc.id });
                      }}>
                        <DeleteIcon sx={{ fontSize: 16 }} />
                      </IconButton>
                    </Box>
                  </Box>
                  <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mt: 0.25 }}>
                    {ifc.details.length > 0 ? ifc.details.join(', ') : 'Click gear to configure'}
                  </Typography>
                  {ifc.operations.length > 0 && (
                    <Box sx={{ mt: 0.75, display: 'flex', flexWrap: 'wrap', gap: 0.5 }}>
                      {ifc.operations.map(op => {
                        const opDef = OPERATIONS.find(o => o.id === op);
                        return (
                          <Tooltip key={op} title={opDef ? `${op} — ${opDef.label}` : op} arrow>
                            <Chip
                              label={op} size="small" variant="outlined"
                              onDelete={(e) => {
                                e.stopPropagation();
                                dispatch({
                                  type: 'TOGGLE_INTERFACE_OPERATION',
                                  interfaceId: ifc.id,
                                  operationId: op,
                                });
                              }}
                              sx={{
                                height: 18, fontSize: '0.6rem', fontWeight: 600,
                                borderColor: COLORS.interface, color: COLORS.interface,
                                '& .MuiChip-deleteIcon': {
                                  fontSize: '0.75rem',
                                  color: COLORS.interface,
                                  '&:hover': { color: '#d32f2f' },
                                },
                              }}
                            />
                          </Tooltip>
                        );
                      })}
                    </Box>
                  )}
                </CardContent>
              </Card>
            );
          })}
          {state.interfaces.length === 0 && (
            <Typography variant="body2" color="text.secondary" sx={{ py: 2, fontStyle: 'italic' }}>
              Click + to add an interface (REST, SOAP, Kafka, ...)
            </Typography>
          )}
        </Box>
      </Box>

      {/* ===== OPERATIONS ROW ===== */}
      <Box sx={{ mb: 5, position: 'relative', zIndex: 1 }}>
        <Typography
          variant="overline"
          sx={{ color: COLORS.operation, fontWeight: 700, letterSpacing: 2, display: 'block' }}
        >
          Operations (Routes)
        </Typography>
        <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mb: 1.5 }}>
          Names use the default <em>Order</em> domain — they become
          {' '}<code style={{ fontSize: '0.85em' }}>{'Create<YourDomain>'}</code>,{' '}
          <code style={{ fontSize: '0.85em' }}>{'List<YourDomain>s'}</code>, etc. once you change the domain.
        </Typography>
        <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 1.5 }}>
          {OPERATIONS.map(op => {
            const h = getOpHighlight(op.id);
            return (
              <Tooltip key={op.id} title={`${op.id} — ${op.description}`} arrow>
                <Card
                  ref={setRef(`op-${op.id}`)}
                  onClick={(e) => { e.stopPropagation(); handleOpClick(op.id); }}
                  sx={{
                    minWidth: 120, cursor: 'pointer',
                    border: 2, borderColor: opBorderColor(h),
                    opacity: h === 'dimmed' ? 0.35 : 1,
                    '&:hover': { borderColor: h === 'dimmed' ? 'transparent' : `${COLORS.operation}88` },
                    transition: 'all 0.2s',
                  }}
                >
                  <CardContent sx={{ p: 1.25, '&:last-child': { pb: 1.25 }, textAlign: 'center' }}>
                    <Typography variant="subtitle2" fontWeight={700}>{op.label}</Typography>
                    <Typography variant="caption" color="text.secondary">{op.id}</Typography>
                  </CardContent>
                </Card>
              </Tooltip>
            );
          })}
        </Box>
      </Box>

      {/* ===== BACKENDS ROW ===== */}
      <Box sx={{ position: 'relative', zIndex: 1 }}>
        <Box sx={{ display: 'flex', alignItems: 'center', mb: 1.5 }}>
          <Typography
            variant="overline"
            sx={{ color: COLORS.backend, fontWeight: 700, letterSpacing: 2 }}
          >
            Backends (Producers)
          </Typography>
          <Tooltip title="Add Backend">
            <IconButton
              size="small"
              sx={{ ml: 1, color: COLORS.backend }}
              onClick={(e) => setBkMenuAnchor(e.currentTarget)}
            >
              <AddIcon />
            </IconButton>
          </Tooltip>
        </Box>
        <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 1.5, minHeight: 60 }}>
          {state.backends.map(bk => {
            const h = getBkHighlight(bk);
            return (
              <Card
                key={bk.id}
                ref={setRef(bk.id)}
                onClick={(e) => { e.stopPropagation(); handleBkClick(bk); }}
                sx={{
                  minWidth: 130, cursor: 'pointer',
                  border: 2,
                  borderColor: h === 'connected'
                    ? COLORS.backend
                    : h === 'available'
                    ? `${COLORS.backend}66`
                    : 'transparent',
                  opacity: h === 'dimmed' ? 0.35 : 1,
                  '&:hover': { borderColor: h === 'dimmed' ? 'transparent' : `${COLORS.backend}88` },
                  transition: 'all 0.2s',
                }}
              >
                <CardContent sx={{ p: 1.5, '&:last-child': { pb: 1.5 } }}>
                  <Box sx={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
                    <Typography variant="subtitle2" fontWeight={700}>{bk.type}</Typography>
                    <Box sx={{ display: 'flex' }}>
                      <IconButton size="small" onClick={(e) => {
                        e.stopPropagation();
                        const def = BACKEND_DEFS.find(d => d.name === bk.type);
                        setDetailDialog({ open: true, component: bk, def, isBackend: true });
                      }}>
                        <SettingsIcon sx={{ fontSize: 16 }} />
                      </IconButton>
                      <IconButton size="small" onClick={(e) => {
                        e.stopPropagation();
                        dispatch({ type: 'REMOVE_BACKEND', id: bk.id });
                      }}>
                        <DeleteIcon sx={{ fontSize: 16 }} />
                      </IconButton>
                    </Box>
                  </Box>
                  <Typography variant="caption" color="text.secondary">
                    {bk.detail || 'Click gear to configure'}
                  </Typography>
                </CardContent>
              </Card>
            );
          })}
          {state.backends.length === 0 && (
            <Typography variant="body2" color="text.secondary" sx={{ py: 2, fontStyle: 'italic' }}>
              Click + to add a backend (REST, SQL, Kafka, ...)
            </Typography>
          )}
        </Box>
      </Box>

      {/* Add Interface Menu */}
      <Menu
        anchorEl={ifcMenuAnchor}
        open={!!ifcMenuAnchor}
        onClose={() => setIfcMenuAnchor(null)}
        slotProps={{ paper: { sx: { maxHeight: 400 } } }}
      >
        {INTERFACE_DEFS
          .map(def => {
          const already = state.interfaces.some(x => x.type === def.name);
          return (
            <MenuItem
              key={def.name}
              onClick={() => !already && handleAddIfc(def)}
              disabled={already}
            >
              <ListItemText>{def.name}</ListItemText>
              <Typography variant="caption" color="text.secondary" sx={{ ml: 2 }}>
                {def.category}
              </Typography>
            </MenuItem>
          );
        })}
      </Menu>

      {/* Add Backend Menu */}
      <Menu
        anchorEl={bkMenuAnchor}
        open={!!bkMenuAnchor}
        onClose={() => setBkMenuAnchor(null)}
        slotProps={{ paper: { sx: { maxHeight: 400 } } }}
      >
        {BACKEND_DEFS
          .map(def => {
          const already = state.backends.some(x => x.type === def.name);
          return (
            <MenuItem
              key={def.name}
              onClick={() => !already && handleAddBk(def)}
              disabled={already}
            >
              <ListItemText>{def.name}</ListItemText>
              <Typography variant="caption" color="text.secondary" sx={{ ml: 2 }}>
                {def.category}
              </Typography>
            </MenuItem>
          );
        })}
      </Menu>

      {/* Detail Dialog */}
      <DetailDialog
        open={detailDialog.open}
        onClose={() => setDetailDialog({ open: false, component: null, def: null, isBackend: false })}
        onSave={(val) => {
          if (detailDialog.isBackend) {
            dispatch({ type: 'UPDATE_BACKEND', id: detailDialog.component.id, updates: { detail: val } });
          } else {
            dispatch({ type: 'UPDATE_INTERFACE', id: detailDialog.component.id, updates: { details: val } });
          }
        }}
        componentDef={detailDialog.def}
        currentDetails={
          detailDialog.isBackend
            ? [detailDialog.component?.detail]
            : detailDialog.component?.details
        }
        isBackend={detailDialog.isBackend}
      />

      {/* Selection hint */}
      {state.selection && (
        <Paper
          sx={{
            position: 'fixed', bottom: 16, left: '50%', transform: 'translateX(-50%)',
            px: 3, py: 1, zIndex: 10, bgcolor: 'background.paper',
          }}
          elevation={4}
        >
          <Typography variant="body2" fontWeight={500}>
            {state.selection.type === 'interface'
              ? 'Click operations to connect / disconnect from this interface'
              : state.selection.type === 'operation'
              ? 'Click backends to connect / disconnect from this operation'
              : 'Selected backend'}
          </Typography>
        </Paper>
      )}
    </Box>
  );
}
