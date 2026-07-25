/**
 * Parses an HTTP `Link` response header (RFC 8288) into a map of rel -> url.
 *
 * Example:
 *   parseLinkHeader('</api/products?page=1>; rel="first", </api/products?page=3>; rel="next"')
 *   // => { first: '/api/products?page=1', next: '/api/products?page=3' }
 *
 * Only the rels present in the header are included in the result. An
 * undefined or empty header returns an empty object.
 */
export function parseLinkHeader(h: string | undefined): Record<string, string> {
  const result: Record<string, string> = {};
  if (!h) {
    return result;
  }

  const linkPattern = /<([^>]+)>\s*;\s*rel="([^"]+)"/g;
  for (const match of h.matchAll(linkPattern)) {
    const [, url, rel] = match;
    result[rel] = url;
  }

  return result;
}
