import { describe, expect, it } from 'vitest';

import { parseLinkHeader } from './links';

describe('parseLinkHeader', () => {
  it('parses the contract example into a rel -> url map', () => {
    const header =
      '</api/products?page=1>; rel="first", </api/products?page=3>; rel="next", ' +
      '</api/products?page=1>; rel="prev", </api/products?page=9>; rel="last"';

    const result = parseLinkHeader(header);

    expect(result).toEqual({
      first: '/api/products?page=1',
      next: '/api/products?page=3',
      prev: '/api/products?page=1',
      last: '/api/products?page=9',
    });
  });

  it('returns an empty object when the header is undefined', () => {
    const result = parseLinkHeader(undefined);

    expect(result).toEqual({});
  });

  it('returns an empty object when the header is an empty string', () => {
    const result = parseLinkHeader('');

    expect(result).toEqual({});
  });

  it('tolerates variable spacing around ";" and "rel="', () => {
    const header = '<https://example.com/a>;rel="first",  <https://example.com/b>  ;   rel="next"';

    const result = parseLinkHeader(header);

    expect(result).toEqual({
      first: 'https://example.com/a',
      next: 'https://example.com/b',
    });
  });

  it('only includes rels present in the header', () => {
    const header = '</api/products?page=2>; rel="next"';

    const result = parseLinkHeader(header);

    expect(result).toEqual({ next: '/api/products?page=2' });
  });
});
