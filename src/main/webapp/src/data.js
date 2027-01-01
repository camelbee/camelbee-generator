export const OPERATIONS = [
  { id: 'LSO', label: 'List', description: 'List all resources with pagination' },
  { id: 'CRO', label: 'Create', description: 'Create a single resource' },
  { id: 'CRB', label: 'BatchCreate', description: 'Create multiple resources in one call' },
  { id: 'GEO', label: 'Get', description: 'Get a resource by ID' },
  { id: 'REO', label: 'Replace', description: 'Replace a resource (full, like HTTP PUT)' },
  { id: 'UPO', label: 'Update', description: 'Update a resource (partial, like HTTP PATCH)' },
  { id: 'DEO', label: 'Delete', description: 'Delete a resource' },
];

const DATA_FORMATS = ['AVRO', 'JSON', 'PROTO', 'XML'];
const CSV_FORMATS = ['CSVJ', 'CSVX', 'CSVP', 'CSVA'];
const DATABASES = ['POSTGRESQL', 'MARIADB', 'ORACLE', 'MSSQL', 'DB2', 'MYSQL'];
const CACHE_OPTIONS = ['REDIS', 'VALKEY', 'INFINISPAN', 'CAFFEINE'];
const CACHE_NATIVE_INCOMPATIBLE = ['REDIS', 'VALKEY'];
const AGENT_PROVIDERS = ['OPENAI', 'ANTHROPIC', 'MISTRALAI', 'OLLAMA'];
const VECTOR_STORES = ['QDRANT', 'WEAVIATE', 'PGVECTOR', 'INMEMORY'];
const ALL_OPS = ['LSO', 'CRO', 'CRB', 'GEO', 'REO', 'UPO', 'DEO'];
const NO_LIST_GET_OPS = ['CRO', 'CRB', 'REO', 'UPO', 'DEO'];
// File-transfer producers (FILE/FTP/SFTP) have no native batch write, so no CRB either.
const NO_LIST_GET_BATCH_OPS = ['CRO', 'REO', 'UPO', 'DEO'];
const CRO_ONLY = ['CRO'];

const AUTH_DESC = (proto) => `Protect this ${proto} endpoint with OAuth2 (Keycloak). Leave unchecked for an open endpoint.`;

export const INTERFACE_DEFS = [
  {
    name: 'REST', category: 'API',
    detailGroups: [
      { label: 'Auth', type: 'checkbox', description: AUTH_DESC('REST'),
        options: [{ value: 'OAUTH_K', label: 'Enable OAuth2 / Keycloak' }] },
      { label: 'Format', type: 'checkbox',
        description: 'Serialization for REST request/response bodies. Pick one or more — clients choose per call via Content-Type / Accept headers.',
        options: DATA_FORMATS },
    ],
    defaultDetails: ['JSON'],
    availableOperations: ALL_OPS,
  },
  {
    name: 'SOAP', category: 'API',
    contentType: 'Content Type: XML (WSDL-based)',
    detailGroups: [
      { label: 'Format', type: 'checkbox', options: ['SOAP'], fixed: true },
    ],
    defaultDetails: ['SOAP'],
    availableOperations: ALL_OPS,
  },
  {
    name: 'GRAPHQL', category: 'API',
    contentType: 'Content Type: JSON',
    detailGroups: [
      { label: 'Auth', type: 'checkbox', description: AUTH_DESC('GraphQL'),
        options: [{ value: 'OAUTH_K', label: 'Enable OAuth2 / Keycloak' }] },
      { label: 'Format', type: 'checkbox', options: ['GRAPHQL'], fixed: true },
    ],
    defaultDetails: ['GRAPHQL'],
    availableOperations: ALL_OPS,
  },
  {
    name: 'GRPC', category: 'API',
    contentType: 'Content Type: Protobuf',
    detailGroups: [
      { label: 'Format', type: 'checkbox', options: ['GRPC'], fixed: true },
    ],
    defaultDetails: ['GRPC'],
    availableOperations: ALL_OPS,
  },
  {
    name: 'MCP', category: 'API',
    contentType: 'Content Type: JSON-RPC — hosts an MCP server that AI tools call. (To have this service call OUT to someone else\'s MCP server, use the LANGCHAIN4JAGENT backend\'s MCP Tools option instead.)',
    detailGroups: [
      { label: 'Auth', type: 'checkbox', description: AUTH_DESC('MCP'),
        options: [{ value: 'OAUTH_K', label: 'Enable OAuth2 / Keycloak' }] },
      { label: 'Format', type: 'checkbox', options: ['MCP'], fixed: true },
    ],
    defaultDetails: ['MCP'],
    availableOperations: ALL_OPS,
  },
  {
    name: 'WEBSOCKET', category: 'API',
    detailGroups: [
      { label: 'Auth', type: 'checkbox', description: AUTH_DESC('WebSocket'),
        options: [{ value: 'OAUTH_K', label: 'Enable OAuth2 / Keycloak' }] },
      { label: 'Format', type: 'radio',
        description: 'Payload format for WebSocket messages. WebSockets carry a single format per connection — pick one.',
        options: DATA_FORMATS },
    ],
    defaultDetails: ['JSON'],
    availableOperations: ALL_OPS,
  },
  {
    name: 'FILE', category: 'Messaging',
    detailGroups: [
      { label: 'Format', type: 'checkbox',
        description: 'Content format of files polled from the input directory. Pick one or more — each non-CSV format becomes its own route. CSVJ/CSVX/CSVP/CSVA are CSV-envelope formats: each file is a CSV whose rows carry a contentType column and a payload column holding a Base64-encoded body (CSVJ=JSON, CSVX=XML, CSVP=Proto, CSVA=Avro).',
        options: [...DATA_FORMATS, ...CSV_FORMATS] },
    ],
    defaultDetails: ['JSON'],
    availableOperations: NO_LIST_GET_OPS,
  },
  {
    name: 'FTP', category: 'Messaging',
    detailGroups: [
      { label: 'Format', type: 'checkbox',
        description: 'Content format of files polled from the remote FTP directory. Pick one or more — each non-CSV format becomes its own route. CSVJ/CSVX/CSVP/CSVA are CSV-envelope formats: each file is a CSV whose rows carry a contentType column and a payload column holding a Base64-encoded body (CSVJ=JSON, CSVX=XML, CSVP=Proto, CSVA=Avro).',
        options: [...DATA_FORMATS, ...CSV_FORMATS] },
    ],
    defaultDetails: ['JSON'],
    availableOperations: NO_LIST_GET_OPS,
  },
  {
    name: 'SFTP', category: 'Messaging',
    detailGroups: [
      { label: 'Format', type: 'checkbox',
        description: 'Content format of files polled from the remote SFTP directory. Pick one or more — each non-CSV format becomes its own route. CSVJ/CSVX/CSVP/CSVA are CSV-envelope formats: each file is a CSV whose rows carry a contentType column and a payload column holding a Base64-encoded body (CSVJ=JSON, CSVX=XML, CSVP=Proto, CSVA=Avro).',
        options: [...DATA_FORMATS, ...CSV_FORMATS] },
    ],
    defaultDetails: ['JSON'],
    availableOperations: NO_LIST_GET_OPS,
  },
  {
    name: 'JMS', category: 'Messaging',
    detailGroups: [
      { label: 'Format', type: 'checkbox',
        description: 'Payload format of JMS messages consumed from the queue. Pick one or more.',
        options: DATA_FORMATS },
    ],
    defaultDetails: ['JSON'],
    availableOperations: NO_LIST_GET_OPS,
  },
  {
    name: 'AMQP', category: 'Messaging',
    detailGroups: [
      { label: 'Format', type: 'checkbox',
        description: 'Payload format of AMQP messages consumed from the broker. Pick one or more.',
        options: DATA_FORMATS },
    ],
    defaultDetails: ['JSON'],
    availableOperations: NO_LIST_GET_OPS,
  },
  {
    name: 'KAFKA', category: 'Messaging',
    detailGroups: [
      { label: 'Format', type: 'checkbox',
        description: 'Payload format of Kafka records consumed from the topic. Pick one or more.',
        options: DATA_FORMATS },
      { label: 'Schema Registry', type: 'checkbox',
        description: 'Use Apicurio Schema Registry for AVRO schema management. Available only when AVRO is selected.',
        options: [{ value: 'SCHEMAREGISTRY', label: 'Enable Apicurio Schema Registry' }],
        requiresOption: 'AVRO' },
    ],
    defaultDetails: ['JSON'],
    availableOperations: NO_LIST_GET_OPS,
  },
  {
    name: 'MQTT', category: 'Messaging',
    detailGroups: [
      { label: 'Format', type: 'checkbox',
        description: 'Payload format of MQTT messages consumed from the topic. Pick one or more.',
        options: DATA_FORMATS },
    ],
    defaultDetails: ['JSON'],
    availableOperations: NO_LIST_GET_OPS,
  },
  {
    name: 'RABBITMQ', category: 'Messaging',
    detailGroups: [
      { label: 'Format', type: 'checkbox',
        description: 'Payload format of RabbitMQ messages consumed from the queue. Pick one or more.',
        options: DATA_FORMATS },
    ],
    defaultDetails: ['JSON'],
    availableOperations: NO_LIST_GET_OPS,
  },
  {
    name: 'SQL', category: 'Database',
    detailGroups: [
      { label: 'JDBC Vendor', type: 'radio',
        description: 'Database engine this SQL consumer polls.',
        options: DATABASES },
      { label: 'Format', type: 'checkbox',
        description: 'The consumer polls an event row with a contentType column and a payload column; this format is how payload is serialized (JSON/XML text, or raw Proto/Avro bytes — stored binary, not Base64). Pick one or more.',
        options: DATA_FORMATS },
    ],
    defaultDetails: ['POSTGRESQL', 'JSON'],
    availableOperations: NO_LIST_GET_OPS,
  },
  {
    name: 'JPA', category: 'Database',
    detailGroups: [
      { label: 'JDBC Vendor', type: 'radio',
        description: 'Database engine this JPA consumer polls.',
        options: DATABASES },
      { label: 'Format', type: 'checkbox',
        description: 'The consumer polls an event entity with a contentType field and a payload field; this format is how payload is serialized (JSON/XML text, or raw Proto/Avro bytes — stored binary, not Base64). Pick one or more.',
        options: DATA_FORMATS },
    ],
    defaultDetails: ['POSTGRESQL', 'JSON'],
    availableOperations: NO_LIST_GET_OPS,
  },
  {
    name: 'CASSANDRA', category: 'Database',
    detailGroups: [
      { label: 'Format', type: 'checkbox',
        description: 'The consumer polls a Cassandra row with a contentType column and a payload column; this format is how payload is serialized (JSON/XML text, or raw Proto/Avro bytes — stored binary, not Base64). Pick one or more.',
        options: DATA_FORMATS },
    ],
    defaultDetails: ['JSON'],
    availableOperations: NO_LIST_GET_OPS,
  },
  {
    name: 'MONGODB', category: 'Database',
    detailGroups: [
      { label: 'Format', type: 'checkbox',
        description: 'The consumer polls a MongoDB document with a contentType field and a payload field; this format is how payload is serialized (JSON/XML text, or raw Proto/Avro bytes — stored binary, not Base64). Pick one or more.',
        options: DATA_FORMATS },
    ],
    defaultDetails: ['JSON'],
    availableOperations: NO_LIST_GET_OPS,
  },
  {
    name: 'AWSSQS', category: 'AWS',
    detailGroups: [
      { label: 'Format', type: 'checkbox',
        description: 'Message body format consumed from the SQS queue. Pick one or more.',
        options: ['JSON', 'XML'] },
    ],
    defaultDetails: ['JSON'],
    availableOperations: NO_LIST_GET_OPS,
  },
  {
    name: 'AWSDYNAMODB', category: 'AWS',
    detailGroups: [
      { label: 'Format', type: 'checkbox',
        description: 'The consumer scans items with a contentType attribute and a payload attribute; this format is how payload is serialized (JSON/XML text, or raw Proto/Avro bytes in a binary attribute). Pick one or more.',
        options: DATA_FORMATS },
    ],
    defaultDetails: ['JSON'],
    availableOperations: NO_LIST_GET_OPS,
  },
  {
    name: 'AWSS3', category: 'AWS',
    detailGroups: [
      { label: 'Format', type: 'checkbox',
        description: 'Content format of objects read from the S3 bucket. Pick one or more. CSVJ/CSVX/CSVP/CSVA are CSV-envelope formats: each object is a CSV file whose rows carry a contentType column and a payload column holding a Base64-encoded body (CSVJ=JSON, CSVX=XML, CSVP=Proto, CSVA=Avro).',
        options: [...DATA_FORMATS, ...CSV_FORMATS] },
    ],
    defaultDetails: ['JSON'],
    availableOperations: NO_LIST_GET_OPS,
  },
];

export const BACKEND_DEFS = [
  { name: 'REST', category: 'API', detailOptions: DATA_FORMATS, defaultDetail: 'JSON',
    detailDescription: 'Request/response format sent to the REST backend.',
    availableOperations: ALL_OPS },
  { name: 'SOAP', category: 'API', contentType: 'Content Type: XML (WSDL-based)',
    detailOptions: [], defaultDetail: 'SOAP', availableOperations: ALL_OPS },
  { name: 'GRPC', category: 'API', contentType: 'Content Type: Protobuf',
    detailOptions: [], defaultDetail: 'GRPC', availableOperations: ALL_OPS },
  { name: 'MOCK', category: 'Testing', detailOptions: [], defaultDetail: 'MOCK',
    availableOperations: ALL_OPS },
  { name: 'FILE', category: 'Messaging', detailOptions: DATA_FORMATS, defaultDetail: 'JSON',
    detailDescription: 'Content format of files written to the output directory.',
    availableOperations: NO_LIST_GET_BATCH_OPS },
  { name: 'FTP', category: 'Messaging', detailOptions: DATA_FORMATS, defaultDetail: 'JSON',
    detailDescription: 'Content format of files uploaded to the remote FTP directory.',
    availableOperations: NO_LIST_GET_BATCH_OPS },
  { name: 'SFTP', category: 'Messaging', detailOptions: DATA_FORMATS, defaultDetail: 'JSON',
    detailDescription: 'Content format of files uploaded to the remote SFTP directory.',
    availableOperations: NO_LIST_GET_BATCH_OPS },
  { name: 'JMS', category: 'Messaging', detailOptions: DATA_FORMATS, defaultDetail: 'AVRO',
    detailDescription: 'Payload format of JMS messages published to the queue.',
    availableOperations: NO_LIST_GET_OPS },
  { name: 'AMQP', category: 'Messaging', detailOptions: DATA_FORMATS, defaultDetail: 'XML',
    detailDescription: 'Payload format of AMQP messages published to the broker.',
    availableOperations: NO_LIST_GET_OPS },
  { name: 'KAFKA', category: 'Messaging', detailOptions: DATA_FORMATS, defaultDetail: 'PROTO',
    detailDescription: 'Payload format of Kafka records published to the topic.',
    detailExtras: [{
      label: 'Schema Registry',
      description: 'Use Apicurio Schema Registry for AVRO schema management. Available only when AVRO is selected.',
      options: [{ value: 'SCHEMAREGISTRY', label: 'Enable Apicurio Schema Registry' }],
      requiresDetail: 'AVRO',
    }],
    availableOperations: NO_LIST_GET_OPS },
  { name: 'MQTT', category: 'Messaging', detailOptions: DATA_FORMATS, defaultDetail: 'JSON',
    detailDescription: 'Payload format of MQTT messages published to the topic.',
    availableOperations: NO_LIST_GET_OPS },
  { name: 'RABBITMQ', category: 'Messaging', detailOptions: DATA_FORMATS, defaultDetail: 'JSON',
    detailDescription: 'Payload format of RabbitMQ messages published to the queue.',
    availableOperations: NO_LIST_GET_OPS },
  { name: 'SQL', category: 'Database', detailOptions: DATABASES, defaultDetail: 'POSTGRESQL',
    detailDescription: 'Database engine this SQL producer writes to.',
    availableOperations: ALL_OPS },
  { name: 'JPA', category: 'Database', detailOptions: DATABASES, defaultDetail: 'POSTGRESQL',
    detailDescription: 'Database engine this JPA producer persists to.',
    availableOperations: ALL_OPS },
  { name: 'CASSANDRA', category: 'Database', contentType: 'Native: CQL',
    detailOptions: [], defaultDetail: 'CASSANDRA', availableOperations: ALL_OPS },
  { name: 'MONGODB', category: 'Database', contentType: 'Native: BSON',
    detailOptions: [], defaultDetail: 'MONGODB', availableOperations: ALL_OPS },
  { name: 'AWSSQS', category: 'AWS', detailOptions: ['JSON', 'XML'], defaultDetail: 'JSON',
    detailDescription: 'Message body format sent to SQS.',
    availableOperations: NO_LIST_GET_OPS },
  { name: 'AWSDYNAMODB', category: 'AWS', contentType: 'Native: DynamoDB API',
    detailOptions: [], defaultDetail: 'AWSDYNAMODB', availableOperations: ALL_OPS },
  { name: 'AWSS3', category: 'AWS', detailOptions: DATA_FORMATS, defaultDetail: 'JSON',
    detailDescription: 'Content format of objects written to the S3 bucket.',
    availableOperations: NO_LIST_GET_OPS },
  { name: 'AWSSNS', category: 'AWS', detailOptions: ['JSON', 'XML'], defaultDetail: 'JSON',
    detailDescription: 'Message body format published to the SNS topic.',
    availableOperations: NO_LIST_GET_OPS },
  {
    name: 'CACHE', category: 'Cache',
    detailOptions: CACHE_OPTIONS,
    defaultDetail: 'CAFFEINE',
    detailDescription: 'Cache implementation. REDIS and VALKEY require a JVM build — INFINISPAN and CAFFEINE also work in Quarkus native mode.',
    availableOperations: NO_LIST_GET_OPS,
    nativeIncompatibleDetails: CACHE_NATIVE_INCOMPATIBLE,
  },
  {
    name: 'LANGCHAIN4JAGENT', category: 'AI',
    detailOptions: AGENT_PROVIDERS,
    defaultDetail: 'OPENAI',
    detailDescription: 'LLM provider the agent calls. You supply the API key at runtime; OLLAMA runs locally.',
    detailExtras: [{
      label: 'MCP Tools',
      description: 'Lets the agent call OUT to a remote MCP server and use its tools while reasoning. '
        + 'This is the opposite direction from the MCP interface, which makes this service a server that AI tools '
        + 'call — the two are unrelated and can be combined. Adds an mcpServer URL to the agent endpoint and a '
        + 'stubbed MCP server to the integration and black-box tests.',
      options: [{ value: 'MCP', label: 'Enable MCP tool access' }],
    }],
    availableOperations: CRO_ONLY,
  },
  {
    name: 'LANGCHAIN4JEMBEDDING', category: 'AI',
    detailOptions: VECTOR_STORES,
    defaultDetail: 'INMEMORY',
    detailDescription: 'Vector store backing the embeddings. INMEMORY needs no infrastructure and PGVECTOR is a Postgres extension; QDRANT and WEAVIATE are dedicated vector databases and each add their own container to the generated test suites.',
    availableOperations: ALL_OPS,
  },
];

export const AI_TOOLS = [
  { value: 'claude', label: 'Claude Code' },
  { value: 'cursor', label: 'Cursor' },
  { value: 'codex', label: 'Codex' },
  { value: 'opencode', label: 'OpenCode' },
  { value: 'copilot', label: 'GitHub Copilot' },
];

export const AI_TOOL_VALUES = AI_TOOLS.map(t => t.value);

export function serializeAiTools(selected) {
  if (!selected || selected.length === 0) return 'none';
  if (selected.length === AI_TOOL_VALUES.length) return 'all';
  return selected.join(',');
}

export const PIPELINES = [
  { value: 'github', label: 'GitHub Actions' },
  { value: 'gitlab', label: 'GitLab CI' },
  { value: 'jenkins', label: 'Jenkins' },
  { value: 'azure', label: 'Azure Pipelines' },
];

export const PIPELINE_VALUES = PIPELINES.map(p => p.value);

export function serializePipelines(selected) {
  if (!selected || selected.length === 0) return 'none';
  if (selected.length === PIPELINE_VALUES.length) return 'all';
  return selected.join(',');
}

export const DEPLOYMENT_TARGETS = [
  { value: 'kubernetes', label: 'Kubernetes manifests' },
];

export const DEPLOYMENT_VALUES = DEPLOYMENT_TARGETS.map(d => d.value);

export function serializeDeployment(selected) {
  if (!selected || selected.length === 0) return 'none';
  // 'all' only becomes meaningful once there is more than one target to select.
  if (DEPLOYMENT_TARGETS.length > 1 && selected.length === DEPLOYMENT_VALUES.length) return 'all';
  return selected.join(',');
}

export const GITHUB_URL = 'https://github.com/camelbee';

export const FRAMEWORKS = ['QUARKUS', 'SPRINGBOOT'];
export const CAMELBEE_VERSIONS = [
  {
    version: '5.0.0',
    camel: '4.24.0',
    quarkus: '4.0.2.1',
    springBoot: '4.2.1',
  },
];
