/**
 * Calls the generator's REST API and downloads the returned ZIP.
 *
 * @param {object} projectData the ProjectRequest (see openapi/generator-api.yaml)
 * @returns {Promise<string>} the downloaded file name
 */
export async function generateProject(projectData) {
  const response = await fetch('api/project/generate', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(projectData),
  });

  if (!response.ok) {
    const error = await response.json().catch(() => ({ message: 'Generation failed' }));
    throw new Error(error.message || `HTTP ${response.status}`);
  }

  const blob = await response.blob();
  const contentDisposition = response.headers.get('Content-Disposition');
  let filename = `${projectData.artifactId}.zip`;
  if (contentDisposition) {
    const match = contentDisposition.match(/filename="?(.+?)"?$/);
    if (match) filename = match[1];
  }

  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  URL.revokeObjectURL(url);

  return filename;
}
