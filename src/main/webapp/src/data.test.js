import { describe, it, expect } from 'vitest';
import {
  OPERATIONS,
  INTERFACE_DEFS,
  BACKEND_DEFS,
  AI_TOOLS,
  AI_TOOL_VALUES,
  serializeAiTools,
  PIPELINES,
  PIPELINE_VALUES,
  serializePipelines,
  DEPLOYMENT_TARGETS,
  DEPLOYMENT_VALUES,
  serializeDeployment,
  FRAMEWORKS,
  CAMELBEE_VERSIONS,
} from './data';

describe('serializeAiTools', () => {
  it('returns "none" for an empty or nullish selection', () => {
    expect(serializeAiTools([])).toBe('none');
    expect(serializeAiTools(null)).toBe('none');
    expect(serializeAiTools(undefined)).toBe('none');
  });

  it('returns "all" when every tool is selected', () => {
    expect(serializeAiTools([...AI_TOOL_VALUES])).toBe('all');
  });

  it('joins a partial selection with commas', () => {
    expect(serializeAiTools(['claude', 'cursor'])).toBe('claude,cursor');
  });
});

describe('serializePipelines', () => {
  it('returns "none" for an empty or nullish selection', () => {
    expect(serializePipelines([])).toBe('none');
    expect(serializePipelines(null)).toBe('none');
    expect(serializePipelines(undefined)).toBe('none');
  });

  it('returns "all" when every pipeline is selected', () => {
    expect(serializePipelines([...PIPELINE_VALUES])).toBe('all');
  });

  it('joins a partial selection with commas', () => {
    expect(serializePipelines(['github', 'gitlab'])).toBe('github,gitlab');
  });

  it('only offers pipelines the archetype understands', () => {
    expect(PIPELINE_VALUES).toEqual(['github', 'gitlab', 'jenkins', 'azure']);
  });
});

describe('serializeDeployment', () => {
  it('returns "none" for an empty or nullish selection', () => {
    expect(serializeDeployment([])).toBe('none');
    expect(serializeDeployment(null)).toBe('none');
    expect(serializeDeployment(undefined)).toBe('none');
  });

  it('names the single target rather than collapsing it to "all"', () => {
    expect(serializeDeployment(['kubernetes'])).toBe('kubernetes');
  });

  it('only offers deployment targets the archetype understands', () => {
    expect(DEPLOYMENT_VALUES).toEqual(['kubernetes']);
    expect(DEPLOYMENT_TARGETS).toHaveLength(1);
  });
});

describe('archetype catalog', () => {
  const backend = (name) => BACKEND_DEFS.find((d) => d.name === name);
  const iface = (name) => INTERFACE_DEFS.find((d) => d.name === name);

  it('offers FTP and SFTP interfaces without LSO/GEO', () => {
    for (const name of ['FTP', 'SFTP']) {
      expect(iface(name)?.availableOperations).toEqual(['CRO', 'CRB', 'REO', 'UPO', 'DEO']);
    }
  });

  it('drops CRB from every file-transfer backend', () => {
    for (const name of ['FILE', 'FTP', 'SFTP']) {
      expect(backend(name)?.availableOperations).toEqual(['CRO', 'REO', 'UPO', 'DEO']);
    }
  });

  it('restricts the LangChain4j agent backend to CRO', () => {
    const agent = backend('LANGCHAIN4JAGENT');
    expect(agent?.availableOperations).toEqual(['CRO']);
    expect(agent?.detailOptions).toEqual(['OPENAI', 'ANTHROPIC', 'MISTRALAI', 'OLLAMA']);
  });

  it('offers every vector store on the embedding backend', () => {
    const embedding = backend('LANGCHAIN4JEMBEDDING');
    expect(embedding?.detailOptions).toEqual(expect.arrayContaining(['QDRANT', 'WEAVIATE', 'PGVECTOR', 'INMEMORY']));
    expect(embedding?.defaultDetail).toBe('INMEMORY');
    expect(embedding?.availableOperations).toHaveLength(7);
  });

  it('offers 4.2.0 as the newest camelbee version', () => {
    expect(CAMELBEE_VERSIONS[0].version).toBe('4.2.0');
  });
});

describe('full catalogue', () => {
  it('offers every interface and backend, with no plan gating', () => {
    expect(INTERFACE_DEFS).toHaveLength(21);
    expect(BACKEND_DEFS).toHaveLength(23);
    for (const def of [...INTERFACE_DEFS, ...BACKEND_DEFS]) {
      expect(def.tier).toBeUndefined();
      expect(def.proDetails).toBeUndefined();
    }
  });
});

describe('static catalog data', () => {
  it('exposes the 7 CRUD operations with unique ids', () => {
    expect(OPERATIONS).toHaveLength(7);
    const ids = OPERATIONS.map((o) => o.id);
    expect(new Set(ids).size).toBe(ids.length);
    expect(ids).toEqual(expect.arrayContaining(['LSO', 'CRO', 'GEO', 'DEO']));
  });

  it('derives AI_TOOL_VALUES from AI_TOOLS', () => {
    expect(AI_TOOL_VALUES).toEqual(AI_TOOLS.map((t) => t.value));
    expect(AI_TOOL_VALUES).toContain('claude');
  });

  it('gives every interface a name and at least one available operation', () => {
    for (const def of INTERFACE_DEFS) {
      expect(def.name).toBeTruthy();
      expect(def.availableOperations.length).toBeGreaterThan(0);
    }
  });

  it('gives every backend a name and a default detail', () => {
    for (const def of BACKEND_DEFS) {
      expect(def.name).toBeTruthy();
      expect(def.defaultDetail).toBeTruthy();
      expect(def.availableOperations.length).toBeGreaterThan(0);
    }
  });

  it('exposes the supported frameworks and at least one camelbee version', () => {
    expect(FRAMEWORKS).toEqual(['QUARKUS', 'SPRINGBOOT']);
    expect(CAMELBEE_VERSIONS.length).toBeGreaterThan(0);
    expect(CAMELBEE_VERSIONS[0]).toHaveProperty('version');
  });
});
