// The access token of the service account the function runs as. A plain request, so that no Google library is needed.
const TOKEN_URL = 'http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/token';
const TIME_LIMIT_MS = 5_000;

export async function metadataToken({ fetch = globalThis.fetch } = {}) {
  const response = await fetch(TOKEN_URL, {
    headers: { 'Metadata-Flavor': 'Google' },
    signal: AbortSignal.timeout(TIME_LIMIT_MS),
  });
  if (!response.ok) throw new Error(`The metadata server answered ${response.status} instead of a token`);
  return (await response.json()).access_token;
}
