import React from 'react';
import {
  AppBar, Toolbar, Typography, Box, Button, Alert,
  LinearProgress, Snackbar, IconButton, Tooltip,
} from '@mui/material';
import RocketLaunchIcon from '@mui/icons-material/RocketLaunch';
import GitHubIcon from '@mui/icons-material/GitHub';
import ProjectForm from './components/ProjectForm';
import DesignCanvas from './components/DesignCanvas';
import HistoryDrawer from './components/HistoryDrawer';
import { useDesign } from './store';
import HistoryIcon from '@mui/icons-material/History';
import { generateProject } from './services/api';
import { addHistoryEntry } from './services/history';
import {
  OPERATIONS,
  serializeAiTools, serializePipelines, serializeDeployment, GITHUB_URL,
} from './data';

export default function App() {
  const { state, dispatch } = useDesign();

  const [historyOpen, setHistoryOpen] = React.useState(false);

  const validate = () => {
    if (!state.project.groupId?.trim()) return 'Group ID is required';
    if (!state.project.artifactId?.trim()) return 'Artifact ID is required';
    if (state.interfaces.length === 0) return 'Add at least one interface.';
    if (state.backends.length === 0) return 'Add at least one backend.';

    for (const ifc of state.interfaces) {
      if (ifc.operations.length === 0)
        return `Interface "${ifc.type}" has no operations connected.`;
    }

    const connectedBackendIds = new Set(Object.values(state.connections).flat());
    for (const bk of state.backends) {
      if (!connectedBackendIds.has(bk.id))
        return `Backend "${bk.type}" is not connected to any operation.`;
    }

    const opsFromInterfaces = new Set(state.interfaces.flatMap(i => i.operations));
    const opsFromBackends = new Set(
      Object.entries(state.connections)
        .filter(([, ids]) => ids.length > 0)
        .map(([op]) => op)
    );

    for (const op of opsFromInterfaces) {
      if (!opsFromBackends.has(op)) {
        const label = OPERATIONS.find(o => o.id === op)?.label || op;
        return `Operation "${label} (${op})" is connected to an interface but has no backend.`;
      }
    }

    for (const op of opsFromBackends) {
      if (!opsFromInterfaces.has(op)) {
        const label = OPERATIONS.find(o => o.id === op)?.label || op;
        return `Operation "${label} (${op})" is connected to a backend but has no interface.`;
      }
    }

    return null;
  };

  const handleGenerate = async () => {
    const error = validate();
    if (error) {
      dispatch({ type: 'SET_ERROR', error });
      return;
    }

    dispatch({ type: 'SET_GENERATING', value: true });

    try {
      const connectedInterfaces = state.interfaces.filter(i => i.operations.length > 0);

      const connectedBackendIds = new Set();
      Object.values(state.connections).flat().forEach(id => connectedBackendIds.add(id));
      const connectedBackends = state.backends.filter(b => connectedBackendIds.has(b.id));

      const backendOps = {};
      for (const [opId, backendIds] of Object.entries(state.connections)) {
        for (const bId of backendIds) {
          if (!backendOps[bId]) backendOps[bId] = [];
          backendOps[bId].push(opId);
        }
      }

      const {
        aiTools: aiToolsList,
        pipelines: pipelinesList,
        deployment: deploymentList,
        ...projectFields
      } = state.project;

      const request = {
        ...projectFields,
        aiTools: serializeAiTools(aiToolsList),
        pipelines: serializePipelines(pipelinesList),
        deployment: serializeDeployment(deploymentList),
        interfaces: connectedInterfaces.map(i => i.type).join(','),
        interfacesDetails: connectedInterfaces.map(i => i.details.join('-')).join(','),
        interfacesOperations: connectedInterfaces.map(i => i.operations.join('-')).join(','),
        backends: connectedBackends.map(b => b.type).join(','),
        backendsDetails: connectedBackends.map(b => b.detail).join(','),
        backendsOperations: connectedBackends.map(b =>
          (backendOps[b.id] || []).join('-').replace(/CRB/g, 'CRO')
        ).join(','),
      };

      const filename = await generateProject(request);
      dispatch({ type: 'SET_SUCCESS', message: `Downloaded: ${filename}` });

      // Keep the selection that produced this download so it can be put back on the canvas
      // later from the Recent panel (client-side only).
      addHistoryEntry({
        filename,
        project: state.project,
        interfaces: state.interfaces,
        backends: state.backends,
        connections: state.connections,
      });

    } catch (e) {
      dispatch({ type: 'SET_ERROR', error: e.message });
    }
  };

  return (
    <Box sx={{ display: 'flex', flexDirection: 'column', height: '100vh' }}>
      <AppBar position="static" color="default" elevation={0} sx={{ bgcolor: 'background.paper' }}>
        <Toolbar>
          <Typography
            variant="h6"
            sx={{ fontWeight: 700, color: '#DAA520', letterSpacing: 1, mr: 1 }}
          >
            CAMEL BEE
          </Typography>
          <Typography
            variant="h6"
            sx={{ flexGrow: 1, fontWeight: 600, color: 'primary.main' }}
          >
            GENERATOR
          </Typography>
          <Tooltip title="CamelBee on GitHub">
            <IconButton
              size="small"
              aria-label="CamelBee on GitHub"
              href={GITHUB_URL}
              target="_blank"
              rel="noopener"
              sx={{ mr: 1 }}
            >
              <GitHubIcon fontSize="small" />
            </IconButton>
          </Tooltip>
          <Tooltip title="Recent microservices">
            <IconButton
              size="small"
              aria-label="Recent microservices"
              onClick={() => setHistoryOpen(true)}
              sx={{ mr: 1.5 }}
            >
              <HistoryIcon fontSize="small" />
            </IconButton>
          </Tooltip>
          <Button
            variant="contained"
            size="large"
            startIcon={<RocketLaunchIcon />}
            onClick={handleGenerate}
            disabled={state.generating}
            sx={{ fontWeight: 600, px: 3, mr: 2 }}
          >
            {state.generating ? 'Generating...' : 'Generate Microservice'}
          </Button>
        </Toolbar>
        {state.generating && <LinearProgress color="primary" />}
      </AppBar>

      <HistoryDrawer open={historyOpen} onClose={() => setHistoryOpen(false)} />

      <Box sx={{ display: 'flex', flex: 1, overflow: 'hidden' }}>
        <Box sx={{ width: 280, flexShrink: 0, borderRight: 1, borderColor: 'divider' }}>
          <ProjectForm />
        </Box>
        <Box sx={{ flex: 1, overflow: 'auto' }}>
          <DesignCanvas />
        </Box>
      </Box>

      <Snackbar
        open={!!state.error}
        autoHideDuration={6000}
        onClose={() => dispatch({ type: 'SET_ERROR', error: null })}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'center' }}
      >
        <Alert
          severity="error"
          variant="filled"
          onClose={() => dispatch({ type: 'SET_ERROR', error: null })}
        >
          {state.error}
        </Alert>
      </Snackbar>

      <Snackbar
        open={!!state.success}
        autoHideDuration={4000}
        onClose={() => dispatch({ type: 'SET_SUCCESS', message: null })}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'center' }}
      >
        <Alert
          severity="success"
          variant="filled"
          onClose={() => dispatch({ type: 'SET_SUCCESS', message: null })}
        >
          {state.success}
        </Alert>
      </Snackbar>

    </Box>
  );
}
