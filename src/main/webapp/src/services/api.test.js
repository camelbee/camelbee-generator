import { describe, it, expect, afterEach, vi } from 'vitest';
import { generateProject } from './api';

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('generateProject', () => {
  it('posts the request, downloads the zip, and returns the filename', async () => {
    const fetchMock = vi.fn().mockResolvedValue({
      ok: true,
      status: 200,
      blob: async () => new Blob(['zip-bytes']),
      headers: { get: (h) => (h === 'Content-Disposition' ? 'attachment; filename="orders.zip"' : null) },
    });
    vi.stubGlobal('fetch', fetchMock);
    // jsdom's URL has no object-URL helpers; add them without clobbering the
    // URL constructor itself.
    URL.createObjectURL = vi.fn(() => 'blob:x');
    URL.revokeObjectURL = vi.fn();

    const filename = await generateProject({ artifactId: 'orders' });

    expect(filename).toBe('orders.zip');
    expect(fetchMock).toHaveBeenCalledTimes(1);
    const [url, opts] = fetchMock.mock.calls[0];
    expect(url).toBe('api/project/generate');
    expect(opts.method).toBe('POST');
    expect(JSON.parse(opts.body)).toEqual({ artifactId: 'orders' });
    expect(opts.headers.Authorization).toBeUndefined();
  });

  it('falls back to <artifactId>.zip when there is no Content-Disposition header', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
      ok: true,
      status: 200,
      blob: async () => new Blob(['zip-bytes']),
      headers: { get: () => null },
    }));
    URL.createObjectURL = vi.fn(() => 'blob:x');
    URL.revokeObjectURL = vi.fn();

    await expect(generateProject({ artifactId: 'orders' })).resolves.toBe('orders.zip');
  });

  it('throws the server error message when the response is not ok', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
      ok: false,
      status: 400,
      json: async () => ({ code: 'ERROR-VALIDATION-003', message: 'groupId is required' }),
      headers: { get: () => null },
    }));

    await expect(generateProject({ artifactId: 'orders' })).rejects.toThrow('groupId is required');
  });
});
