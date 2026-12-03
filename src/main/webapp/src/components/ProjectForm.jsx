import React from 'react';
import {
  Box, TextField, MenuItem, Typography, Paper,
  FormGroup, FormControlLabel, Checkbox,
} from '@mui/material';
import { useDesign } from '../store';
import { FRAMEWORKS, CAMELBEE_VERSIONS, AI_TOOLS, PIPELINES, DEPLOYMENT_TARGETS } from '../data';

export default function ProjectForm() {
  const { state, dispatch } = useDesign();
  const { project } = state;
  const selectedVersion = CAMELBEE_VERSIONS.find(v => v.version === project.camelbeeVersion);

  const handleChange = (field) => (e) => {
    dispatch({ type: 'SET_PROJECT_FIELD', field, value: e.target.value });
  };

  const toggleInList = (field) => (value) => {
    const current = project[field] || [];
    const next = current.includes(value)
      ? current.filter(v => v !== value)
      : [...current, value];
    dispatch({ type: 'SET_PROJECT_FIELD', field, value: next });
  };

  const renderCheckboxGroup = (title, caption, options, field) => (
    <Box sx={{ mt: 2 }}>
      <Typography variant="subtitle2" color="text.secondary" gutterBottom>
        {title}
      </Typography>
      <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mb: 1 }}>
        {caption}
      </Typography>
      <FormGroup>
        {options.map(opt => (
          <FormControlLabel
            key={opt.value}
            control={
              <Checkbox
                size="small"
                checked={(project[field] || []).includes(opt.value)}
                onChange={() => toggleInList(field)(opt.value)}
              />
            }
            label={<Typography variant="body2">{opt.label}</Typography>}
            sx={{ my: -0.5 }}
          />
        ))}
      </FormGroup>
    </Box>
  );

  return (
    <Paper sx={{ p: 2, height: '100%', overflow: 'auto', borderRadius: 0 }}>
      <Typography variant="h6" gutterBottom sx={{ fontWeight: 600 }}>
        Project Settings
      </Typography>

      <TextField
        select fullWidth size="small" margin="dense"
        label="Framework"
        value={project.framework}
        onChange={handleChange('framework')}
      >
        {FRAMEWORKS.map(f => <MenuItem key={f} value={f}>{f}</MenuItem>)}
      </TextField>

      <TextField
        select fullWidth size="small" margin="dense"
        label="CamelBee Version"
        value={project.camelbeeVersion}
        onChange={handleChange('camelbeeVersion')}
        helperText={selectedVersion
          ? `Camel ${selectedVersion.camel} · Quarkus ${selectedVersion.quarkus} · Spring Boot ${selectedVersion.springBoot}`
          : undefined}
        SelectProps={{
          renderValue: (value) => (
            <Box component="span" sx={{ fontWeight: 600 }}>{value}</Box>
          ),
        }}
      >
        {CAMELBEE_VERSIONS.map(v => (
          <MenuItem key={v.version} value={v.version}>
            <Box sx={{ display: 'flex', alignItems: 'center', gap: 1, width: '100%' }}>
              <span style={{ fontWeight: 600 }}>{v.version}</span>
              <span style={{ fontSize: '0.75rem', color: '#888' }}>
                Camel {v.camel} · Quarkus {v.quarkus} · Spring Boot {v.springBoot}
              </span>
            </Box>
          </MenuItem>
        ))}
      </TextField>

      <TextField
        fullWidth size="small" margin="dense" label="Group ID" required
        value={project.groupId} onChange={handleChange('groupId')}
      />
      <TextField
        fullWidth size="small" margin="dense" label="Artifact ID" required
        value={project.artifactId} onChange={handleChange('artifactId')}
      />
      <TextField
        fullWidth size="small" margin="dense" label="Version"
        value={project.version} onChange={handleChange('version')}
      />
      <TextField
        fullWidth size="small" margin="dense" label="Package Name"
        value={project.packageName} onChange={handleChange('packageName')}
      />
      <TextField
        fullWidth size="small" margin="dense" label="Service Name"
        value={project.serviceName} onChange={handleChange('serviceName')}
      />

      {renderCheckboxGroup(
        'AI Assistants',
        'Ship integration files for the selected tools.',
        AI_TOOLS, 'aiTools')}

      {renderCheckboxGroup(
        'CI/CD Pipelines',
        'Ship a pipeline definition for the selected platforms.',
        PIPELINES, 'pipelines')}

      {renderCheckboxGroup(
        'Deployment',
        'Ship deployment manifests for the selected targets.',
        DEPLOYMENT_TARGETS, 'deployment')}

      <Box sx={{ mt: 3, p: 1.5, bgcolor: 'background.default', borderRadius: 1 }}>
        <Typography variant="caption" color="text.secondary" component="div" sx={{ lineHeight: 1.6 }}>
          1. Add interfaces and backends with +<br />
          2. Click an interface, then click operations<br />
          3. Click an operation, then click backends<br />
          4. Click Generate
        </Typography>
      </Box>
    </Paper>
  );
}
