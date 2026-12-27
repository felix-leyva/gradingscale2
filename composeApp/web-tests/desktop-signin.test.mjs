// The pure part of the web app's /desktop-signin page. Run: node --test composeApp/web-tests/
import assert from 'node:assert/strict';
import { test } from 'node:test';
import { callbackAddress, codeOf, readRequest, tokenOf } from '../src/accountWebResources/desktop-signin-request.js';

const request = { port: 50000, state: 'the-state_1', publicKey: 'the-key_2', isConfirmation: false };

test('reads port, state and key from the fragment', () => {
    assert.deepEqual(readRequest('#port=50000&state=the-state_1&key=the-key_2'), request);
    assert.equal(readRequest('#port=1024&state=s&key=k').port, 1024);
    assert.equal(readRequest('#port=65535&state=s&key=k').port, 65535);
});

test('only confirm=1 makes it a confirmation', () => {
    const base = '#port=50000&state=s&key=k';
    assert.equal(readRequest(`${base}&confirm=1`).isConfirmation, true);
    for (const other of ['', '&confirm=', '&confirm=0', '&confirm=true']) {
        assert.equal(readRequest(base + other).isConfirmation, false, other);
    }
});

test('a confirmation deletes the account which its own sign-in created, and only that', async () => {
    const signIn = async (isNewUser, isConfirmation, deletion = async () => {}) => {
        let deletions = 0;
        const user = { refreshToken: 'token', delete: () => { deletions += 1; return deletion(); } };
        const token = await tokenOf({ user, additionalUserInfo: { isNewUser } }, { isConfirmation });
        return [token, deletions];
    };
    assert.deepEqual(await signIn(true, true), ['token', 1]);
    assert.deepEqual(await signIn(false, true), ['token', 0]);
    assert.deepEqual(await signIn(true, false), ['token', 0]);
    assert.deepEqual(await signIn(true, true, () => Promise.reject(new Error('offline'))), ['token', 1]);
});

test('refuses everything else', () => {
    const fragments = [
        '', '#', '#state=s&key=k', '#port=50000&key=k', '#port=50000&state=s', '#port=50000&state=&key=k',
        '#port=80&state=s&key=k', '#port=1023&state=s&key=k', '#port=65536&state=s&key=k', '#port=999999&state=s&key=k',
        '#port=5000a&state=s&key=k', '#port=+5000&state=s&key=k', '#port=%205000&state=s&key=k',
        // Nothing of the fragment can name another host.
        '#port=50000@school.test&state=s&key=k', '#port=50000.school.test&state=s&key=k', '#port=0x1000&state=s&key=k',
        '#port=50000&state=a%2Fb&key=k', '#port=50000&state=s&key=a%20b',
    ];
    for (const fragment of fragments) assert.equal(readRequest(fragment), null, fragment);
});

// The same two vectors are in the app's HandOffKeyTest.
test('the code keeps a leading zero and reads the digest without a sign', async () => {
    assert.equal(await codeOf({ publicKey: 'key-15', state: 'state' }), '02 37');
    assert.equal(await codeOf({ publicKey: 'key-0', state: 'state' }), '53 98');
});

test('the callback goes to this computer and only the app can read its token', async () => {
    const pair = await crypto.subtle.generateKey(
        { name: 'RSA-OAEP', modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash: 'SHA-256' },
        true,
        ['encrypt', 'decrypt'],
    );
    const publicKey = Buffer.from(await crypto.subtle.exportKey('spki', pair.publicKey)).toString('base64url');
    const token = 'refresh-token-'.repeat(60);

    const address = new URL(await callbackAddress({ port: 50000, state: 'the-state', publicKey }, token));
    const answer = new URLSearchParams(address.hash.slice(1));

    assert.equal(`${address.origin}${address.pathname}${address.search}`, 'http://127.0.0.1:50000/callback');
    assert.deepEqual([...answer.keys()], ['state', 'key', 'iv', 'data']);
    assert.equal(answer.get('state'), 'the-state');
    assert.ok(!address.href.includes('refresh-token'));
    const bytes = (name) => Buffer.from(answer.get(name), 'base64url');
    const rawKey = await crypto.subtle.decrypt({ name: 'RSA-OAEP' }, pair.privateKey, bytes('key'));
    const tokenKey = await crypto.subtle.importKey('raw', rawKey, 'AES-GCM', false, ['decrypt']);
    const parameters = { name: 'AES-GCM', iv: bytes('iv'), additionalData: new TextEncoder().encode('the-state') };
    assert.equal(new TextDecoder().decode(await crypto.subtle.decrypt(parameters, tokenKey, bytes('data'))), token);
});
