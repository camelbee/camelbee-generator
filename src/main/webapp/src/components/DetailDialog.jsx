import React, { useState, useEffect } from 'react';
import {
  Dialog, DialogTitle, DialogContent, DialogActions,
  Button, FormGroup, FormControlLabel, Checkbox,
  Radio, RadioGroup, Typography, Box, Alert, Chip,
} from '@mui/material';

export default function DetailDialog({ open, onClose, onSave, componentDef, currentDetails, isBackend }) {
  const [details, setDetails] = useState([]);
  const [backendExtras, setBackendExtras] = useState([]);

  const renderLabel = (label) => label;

  useEffect(() => {
    if (open && currentDetails) {
      if (isBackend) {
        const raw = currentDetails[0] || componentDef?.defaultDetail || '';
        const parts = raw.split('-');
        const main = parts[0] || componentDef?.defaultDetail || '';
        const extras = parts.slice(1);
        setDetails([main]);
        setBackendExtras(extras);
      } else {
        const fixed = (componentDef?.detailGroups || [])
          .filter(g => g.fixed)
          .flatMap(g => g.options.map(o => typeof o === 'object' ? o.value : o));
        const merged = [...new Set([...currentDetails, ...fixed])];
        setDetails(merged);
      }
    }
  }, [open, currentDetails, componentDef, isBackend]);

  if (!componentDef) return null;

  if (isBackend) {
    return (
      <Dialog open={open} onClose={onClose} maxWidth="xs" fullWidth>
        <DialogTitle>Configure {componentDef.name} Backend</DialogTitle>
        <DialogContent>
          {componentDef.contentType && (
            <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mb: 2, fontStyle: 'italic' }}>
              {componentDef.contentType}
            </Typography>
          )}
          {!componentDef.contentType && !componentDef.detailOptions?.length && (
            <Typography variant="body2" color="text.secondary" sx={{ fontStyle: 'italic' }}>
              No configuration needed.
            </Typography>
          )}
          {componentDef.detailOptions?.length > 0 && (
            <>
              <Typography variant="subtitle2" color="text.secondary">
                Detail
              </Typography>
              {componentDef.detailDescription && (
                <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mb: 1 }}>
                  {componentDef.detailDescription}
                </Typography>
              )}
              <RadioGroup
                value={details[0] || ''}
                onChange={(e) => setDetails([e.target.value])}
              >
                {componentDef.detailOptions.map(opt => {
                  const value = typeof opt === 'object' ? opt.value : opt;
                  const label = typeof opt === 'object' ? opt.label : opt;
                  return (
                    <FormControlLabel
                      key={value} value={value}
                      control={<Radio size="small" />}
                      label={renderLabel(label, value)}
                    />
                  );
                })}
              </RadioGroup>
              {componentDef.nativeIncompatibleDetails?.includes(details[0]) && (
                <Alert severity="warning" sx={{ mt: 2 }}>
                  {details[0]} is not supported in Quarkus native mode. Build as a JVM image, or pick INFINISPAN or CAFFEINE for native compatibility.
                </Alert>
              )}
            </>
          )}
          {componentDef.detailExtras?.map((extra, idx) => {
            const enabled = !extra.requiresDetail || details[0] === extra.requiresDetail;
            return (
              <Box key={idx} sx={{ mt: 2 }}>
                <Typography variant="subtitle2" color="text.secondary">
                  {extra.label}
                </Typography>
                {extra.description && (
                  <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mb: 0.5 }}>
                    {extra.description}
                  </Typography>
                )}
                <FormGroup>
                  {extra.options.map(opt => {
                    const value = typeof opt === 'object' ? opt.value : opt;
                    const label = typeof opt === 'object' ? opt.label : opt;
                    return (
                      <FormControlLabel
                        key={value}
                        control={
                          <Checkbox
                            size="small"
                            checked={enabled && backendExtras.includes(value)}
                            onChange={() => setBackendExtras(prev =>
                              prev.includes(value) ? prev.filter(v => v !== value) : [...prev, value]
                            )}
                            disabled={!enabled}
                          />
                        }
                        label={label}
                      />
                    );
                  })}
                </FormGroup>
              </Box>
            );
          })}
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose}>Cancel</Button>
          <Button
            onClick={() => {
              const main = details[0] || componentDef.defaultDetail;
              const activeExtras = (componentDef.detailExtras || []).flatMap(extra => {
                const enabled = !extra.requiresDetail || main === extra.requiresDetail;
                if (!enabled) return [];
                return extra.options
                  .map(o => typeof o === 'object' ? o.value : o)
                  .filter(v => backendExtras.includes(v));
              });
              const combined = activeExtras.length > 0 ? [main, ...activeExtras].join('-') : main;
              onSave(combined);
              onClose();
            }}
            variant="contained"
          >
            Save
          </Button>
        </DialogActions>
      </Dialog>
    );
  }

  const handleCheckbox = (option) => {
    setDetails(prev => {
      const next = prev.includes(option)
        ? prev.filter(d => d !== option)
        : [...prev, option];
      // Cascade-remove any dependent options whose required option is no longer selected.
      const dependents = (componentDef?.detailGroups || [])
        .filter(g => g.requiresOption && !next.includes(g.requiresOption))
        .flatMap(g => g.options.map(o => typeof o === 'object' ? o.value : o));
      return next.filter(d => !dependents.includes(d));
    });
  };

  const handleRadio = (groupOptions, value) => {
    setDetails(prev => {
      const filtered = prev.filter(d => !groupOptions.includes(d));
      return [...filtered, value];
    });
  };

  return (
    <Dialog open={open} onClose={onClose} maxWidth="xs" fullWidth>
      <DialogTitle>Configure {componentDef.name}</DialogTitle>
      <DialogContent>
        {componentDef.contentType && (
          <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mb: 2, fontStyle: 'italic' }}>
            {componentDef.contentType}
          </Typography>
        )}
        {componentDef.detailGroups?.filter(g => !g.fixed).map((group, idx) => {
          const groupEnabled = !group.requiresOption || details.includes(group.requiresOption);
          return (
          <Box key={idx} sx={{ mb: 2 }}>
            <Typography variant="subtitle2" color="text.secondary">
              {group.label}
            </Typography>
            {group.description && (
              <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mb: 0.5 }}>
                {group.description}
              </Typography>
            )}
            {group.type === 'checkbox' ? (
              <FormGroup row>
                {group.options.map(opt => {
                  const value = typeof opt === 'object' ? opt.value : opt;
                  const label = typeof opt === 'object' ? opt.label : opt;
                  return (
                    <FormControlLabel
                      key={value}
                      control={
                        <Checkbox
                          size="small"
                          checked={groupEnabled && details.includes(value)}
                          onChange={() => handleCheckbox(value)}
                          disabled={!groupEnabled}
                        />
                      }
                      label={renderLabel(label, value)}
                    />
                  );
                })}
              </FormGroup>
            ) : (
              <RadioGroup
                row
                value={group.options.map(o => typeof o === 'object' ? o.value : o).find(v => details.includes(v)) || ''}
                onChange={(e) => handleRadio(group.options.map(o => typeof o === 'object' ? o.value : o), e.target.value)}
              >
                {group.options.map(opt => {
                  const value = typeof opt === 'object' ? opt.value : opt;
                  const label = typeof opt === 'object' ? opt.label : opt;
                  return (
                    <FormControlLabel
                      key={value} value={value}
                      control={<Radio size="small" />}
                      label={renderLabel(label, value)}
                    />
                  );
                })}
              </RadioGroup>
            )}
          </Box>
          );
        })}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button onClick={() => { onSave(details); onClose(); }} variant="contained">
          Save
        </Button>
      </DialogActions>
    </Dialog>
  );
}
