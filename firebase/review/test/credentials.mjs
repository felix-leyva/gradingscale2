// The two kinds of file that a script can sign in with.
import { generateKeyPairSync } from 'node:crypto';

/** Made up: no token server knows them. */
export const LOGIN = { type: 'authorized_user', client_id: 'demo-client', client_secret: 'SECRET-CLIENT', refresh_token: 'SECRET-TOKEN' };
const { privateKey } = generateKeyPairSync('rsa', { modulusLength: 2048, privateKeyEncoding: { type: 'pkcs8', format: 'pem' }, publicKeyEncoding: { type: 'spki', format: 'pem' } });
export const KEY = { type: 'service_account', project_id: 'demo-x', client_email: 'a@demo-x.invalid', private_key: privateKey };
