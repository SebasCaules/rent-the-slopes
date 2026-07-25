import { afterAll, afterEach, beforeAll, describe, expect, it } from 'vitest';
import { setupServer } from 'msw/node';
import { handlers, resetMockData } from './handlers';
import { paginationHeaders, products, reportConversations } from './fixtures';

const server = setupServer(...handlers);

beforeAll(() => server.listen({ onUnhandledRequest: 'error' }));
afterEach(() => {
  server.resetHandlers();
  resetMockData();
});
afterAll(() => server.close());

describe('msw fixtures smoke', () => {
  it('paginationHeaders omits prev on page 1 and next on the last page', () => {
    const first = paginationHeaders('/api/products?location=BARILOCHE', 1, 3, 25);
    expect(first.Link).toContain('rel="first"');
    expect(first.Link).not.toContain('rel="prev"');
    expect(first.Link).toContain('rel="next"');
    expect(first['X-Total-Count']).toBe('25');

    const last = paginationHeaders('/api/products?location=BARILOCHE', 3, 3, 25);
    expect(last.Link).toContain('rel="prev"');
    expect(last.Link).not.toContain('rel="next"');
    expect(last.Link).toContain('rel="last"');
  });

  it('GET /products returns a paginated array with Link/X-Total-Count headers', async () => {
    const res = await fetch('http://localhost:8080/api/products');
    expect(res.status).toBe(200);
    expect(res.headers.get('X-Total-Count')).toBe(String(products.length - 1)); // one PAUSED excluded
    expect(res.headers.get('Link')).toContain('rel="first"');
    const body = await res.json();
    expect(Array.isArray(body)).toBe(true);
  });

  it('GET /products/:id returns 200 and 404 for unknown id', async () => {
    const ok = await fetch('http://localhost:8080/api/products/101');
    expect(ok.status).toBe(200);
    const okBody = await ok.json();
    expect(okBody.id).toBe(101);

    const missing = await fetch('http://localhost:8080/api/products/999999');
    expect(missing.status).toBe(404);
  });

  it('POST /products returns 201 with Location and no body', async () => {
    const res = await fetch('http://localhost:8080/api/products', { method: 'POST' });
    expect(res.status).toBe(201);
    expect(res.headers.get('Location')).toMatch(/\/api\/products\/\d+/);
    const text = await res.text();
    expect(text).toBe('');
  });

  it('PATCH /products/:id returns 200 with the merged entity', async () => {
    const res = await fetch('http://localhost:8080/api/products/101', {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ title: 'Nuevo título' }),
    });
    expect(res.status).toBe(200);
    const body = await res.json();
    expect(body.title).toBe('Nuevo título');
  });

  it('DELETE /products/:id returns 204', async () => {
    const res = await fetch('http://localhost:8080/api/products/101', { method: 'DELETE' });
    expect(res.status).toBe(204);
  });

  it('POST /auth rotates access/refresh tokens on every call', async () => {
    const basic = `Basic ${btoa('renter@example.com:secret')}`;
    const res1 = await fetch('http://localhost:8080/api/auth', {
      method: 'POST',
      headers: { Authorization: basic },
    });
    const res2 = await fetch('http://localhost:8080/api/auth', {
      method: 'POST',
      headers: { Authorization: `Bearer ${res1.headers.get('X-Refresh-Token')}` },
    });
    expect(res1.status).toBe(200);
    expect(res2.status).toBe(200);
    expect(res1.headers.get('X-Access-Token')).toBeTruthy();
    expect(res1.headers.get('X-Access-Token')).not.toBe(res2.headers.get('X-Access-Token'));
    expect(res1.headers.get('X-Refresh-Token')).not.toBe(res2.headers.get('X-Refresh-Token'));
  });

  it('DELETE /auth (logout) returns 204', async () => {
    const res = await fetch('http://localhost:8080/api/auth', { method: 'DELETE' });
    expect(res.status).toBe(204);
  });

  it('GET /reports/:id/conversation returns the seeded exchange for report 2', async () => {
    const res = await fetch('http://localhost:8080/api/reports/2/conversation');
    expect(res.status).toBe(200);
    const body = await res.json();
    expect(body).toHaveLength(reportConversations[2].length);
    expect(body[0].author).toBe('ADMIN');
    expect(body[1].author).toBe('PROVIDER');
  });

  it('resetMockData restores the seeded product after a PATCH', async () => {
    await fetch('http://localhost:8080/api/products/101', {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ title: 'Mutated' }),
    });
    resetMockData();
    const res = await fetch('http://localhost:8080/api/products/101');
    const body = await res.json();
    expect(body.title).toBe(products.find((p) => p.id === 101)?.title);
  });
});
