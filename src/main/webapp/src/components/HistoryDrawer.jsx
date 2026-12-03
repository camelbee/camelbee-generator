import React from 'react';
import {
  Drawer, Box, Typography, List, ListItem, ListItemText, IconButton,
  Button, Chip, Divider, Tooltip,
} from '@mui/material';
import DeleteOutlineIcon from '@mui/icons-material/DeleteOutline';
import RestoreIcon from '@mui/icons-material/Restore';
import CloseIcon from '@mui/icons-material/Close';
import { useDesign } from '../store';
import { getHistory, removeHistoryEntry, clearHistory } from '../services/history';

/**
 * Right-hand panel listing the microservices generated from this browser.
 *
 * Purely client-side (localStorage): loading an entry puts its exact selection back on the
 * canvas, so a design can be tweaked and generated again instead of rebuilt by hand.
 */
export default function HistoryDrawer({ open, onClose }) {
  const { dispatch } = useDesign();
  const [entries, setEntries] = React.useState([]);

  // Read on open rather than on mount: another tab may have generated since.
  React.useEffect(() => {
    if (open) setEntries(getHistory());
  }, [open]);

  const handleLoad = (entry) => {
    dispatch({ type: 'LOAD_DESIGN', design: entry.design });
    dispatch({ type: 'SET_SUCCESS', message: `Loaded ${describe(entry)} onto the canvas.` });
    onClose();
  };

  const handleRemove = (id) => setEntries(removeHistoryEntry(id));

  const handleClear = () => setEntries(clearHistory());

  return (
    <Drawer anchor="right" open={open} onClose={onClose}>
      <Box sx={{ width: 380, display: 'flex', flexDirection: 'column', height: '100%' }}>
        <Box sx={{ display: 'flex', alignItems: 'center', px: 2, py: 1.5 }}>
          <Typography variant="subtitle1" sx={{ fontWeight: 600, flexGrow: 1 }}>
            Recent microservices
          </Typography>
          <IconButton size="small" onClick={onClose} aria-label="Close recent microservices">
            <CloseIcon fontSize="small" />
          </IconButton>
        </Box>
        <Divider />

        {entries.length === 0 ? (
          <Box sx={{ p: 3 }}>
            <Typography variant="body2" color="text.secondary">
              Nothing here yet. Microservices you generate are listed here so you can put the
              same selection back on the canvas later.
            </Typography>
          </Box>
        ) : (
          <List dense sx={{ flexGrow: 1, overflow: 'auto', py: 0 }}>
            {entries.map(entry => (
              <ListItem
                key={entry.id}
                divider
                alignItems="flex-start"
                secondaryAction={
                  <Box sx={{ display: 'flex', gap: 0.5 }}>
                    <Tooltip title="Load onto canvas">
                      <IconButton
                        edge="end"
                        size="small"
                        aria-label={`Load ${describe(entry)}`}
                        onClick={() => handleLoad(entry)}
                      >
                        <RestoreIcon fontSize="small" />
                      </IconButton>
                    </Tooltip>
                    <Tooltip title="Remove from list">
                      <IconButton
                        edge="end"
                        size="small"
                        aria-label={`Remove ${describe(entry)}`}
                        onClick={() => handleRemove(entry.id)}
                      >
                        <DeleteOutlineIcon fontSize="small" />
                      </IconButton>
                    </Tooltip>
                  </Box>
                }
              >
                <ListItemText
                  primary={
                    <Typography variant="body2" sx={{ fontWeight: 600, pr: 6 }}>
                      {describe(entry)}
                    </Typography>
                  }
                  secondaryTypographyProps={{ component: 'div' }}
                  secondary={
                    <>
                      <Typography variant="caption" color="text.secondary" component="div">
                        {formatWhen(entry.at)} · {entry.design?.project?.framework || 'QUARKUS'}
                      </Typography>
                      <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 0.5, mt: 0.5, pr: 6 }}>
                        {(entry.design?.interfaces || []).map(i => (
                          <Chip key={`i-${i.id}`} label={i.type} size="small" color="primary"
                            variant="outlined" sx={{ height: 20, fontSize: '0.65rem' }} />
                        ))}
                        {(entry.design?.backends || []).map(b => (
                          <Chip key={`b-${b.id}`} label={b.type} size="small" color="secondary"
                            variant="outlined" sx={{ height: 20, fontSize: '0.65rem' }} />
                        ))}
                      </Box>
                    </>
                  }
                />
              </ListItem>
            ))}
          </List>
        )}

        {entries.length > 0 && (
          <>
            <Divider />
            <Box sx={{ p: 1.5 }}>
              <Button size="small" onClick={handleClear} sx={{ textTransform: 'none' }}>
                Clear list
              </Button>
            </Box>
          </>
        )}
      </Box>
    </Drawer>
  );
}

function describe(entry) {
  return entry.design?.project?.artifactId || entry.filename || 'microservice';
}

function formatWhen(iso) {
  const at = new Date(iso);
  if (Number.isNaN(at.getTime())) return '';
  const minutes = Math.floor((Date.now() - at.getTime()) / 60000);
  if (minutes < 1) return 'just now';
  if (minutes < 60) return `${minutes}m ago`;
  if (minutes < 60 * 24) return `${Math.floor(minutes / 60)}h ago`;
  return at.toLocaleDateString();
}
