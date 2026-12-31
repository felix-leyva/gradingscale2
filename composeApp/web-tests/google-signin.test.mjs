// Google's answer and the window it comes from (#279). Run: node --test composeApp/web-tests/
// google-answers.json has the cases which every implementation of these rules has to pass.
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';
import {
    WEB_STATE, encodeBase64Url, googleAddress, isEmailOnlyToken, nonceHashOf, readAnswer, readWebAnswer,
} from '../src/accountWebResources/google-signin-request.js';
import { askGoogle, handOver } from '../src/accountWebResources/google-signin.js';

const cases = JSON.parse(readFileSync(new URL('google-answers.json', import.meta.url), 'utf8'));
const { clientId, rawNonce, nonceHash } = cases;
const tokenWith = (claims) => `e30.${encodeBase64Url(new TextEncoder().encode(JSON.stringify(claims)))}.s`;

test('asks for the email and nothing else', () => {
    const returnAddress = 'http://localhost:8099/google-return.html';
    const address = new URL(googleAddress({ clientId, returnAddress, state: 'web.s', nonceHash }));

    assert.equal(address.origin + address.pathname, 'https://accounts.google.com/o/oauth2/v2/auth');
    assert.deepEqual(Object.fromEntries(address.searchParams), {
        client_id: clientId,
        redirect_uri: returnAddress,
        response_type: 'id_token',
        scope: 'openid email',
        state: 'web.s',
        nonce: nonceHash,
        prompt: 'select_account',
    });
    assert.ok(address.search.includes('redirect_uri=http%3A%2F%2Flocalhost%3A8099%2Fgoogle-return.html&'));
});

test('hashes the nonce as Firebase does', async () => assert.equal(await nonceHashOf(rawNonce), nonceHash));

test('takes only a token of this attempt which names nobody', () => {
    assert.deepEqual([...new Set(cases.tokens.map(({ isAccepted }) => isAccepted))], [true, false]);
    for (const { what, claims, isAccepted } of cases.tokens) {
        assert.equal(isEmailOnlyToken(tokenWith(claims), { clientId, nonceHash }), isAccepted, what);
    }
});

test('takes no token which it cannot read', () => {
    assert.ok(cases.unreadableTokens.length > 0);
    for (const { what, token } of cases.unreadableTokens) {
        assert.equal(isEmailOnlyToken(token, { clientId, nonceHash }), false, what);
    }
});

test('reads an answer only with a state and a token or an error', () => {
    assert.ok(cases.answers.length > 0);
    for (const { what, fragment, answer } of cases.answers) assert.deepEqual(readAnswer(fragment), answer, what);
});

test('hands only the answers of this site to its pages', () => {
    assert.deepEqual(readWebAnswer('#state=web.s&id_token=a.b.c'), { state: 'web.s', idToken: 'a.b.c' });
    assert.deepEqual(readWebAnswer('#state=web.s&error=x'), { state: 'web.s', error: 'x' });
    for (const state of ['app.s', 'web', 'webs', 'app.web.s', 'Web.s']) {
        assert.equal(readWebAnswer(`#state=${state}&id_token=a.b.c`), null, state);
    }
    assert.equal(readWebAnswer('#state=web.s'), null);
});

/** Time which passes only in the test. */
class FakeClock {
    time = 0;
    timers = new Set();
    now = () => this.time;
    every = (time, action) => this.#add({ at: this.time + time, action, again: time });
    after = (time, action) => this.#add({ at: this.time + time, action });

    #add(timer) {
        this.timers.add(timer);
        return () => this.timers.delete(timer);
    }

    pass(time) {
        const end = this.time + time;
        for (;;) {
            const next = [...this.timers].filter(({ at }) => at <= end).sort((a, b) => a.at - b.at)[0];
            if (!next) break;
            this.time = next.at;
            if (next.again) next.at += next.again; else this.timers.delete(next);
            next.action();
        }
        this.time = end;
    }
}

/** Every open channel hears the others, as pages and tabs of one site do. */
class FakeSite {
    channels = new Set();
    said = [];
    channel = () => {
        const channel = {
            postMessage: (data) => {
                assert.ok(this.channels.has(channel), 'a closed channel throws');
                this.said.push(data);
                for (const other of [...this.channels]) if (other !== channel) other.onmessage?.({ data });
            },
            close: () => this.channels.delete(channel),
        };
        this.channels.add(channel);
        return channel;
    };
    repliesTo = (state) => this.said.filter((data) => data?.taken === state).length;
}

/** One page with its window at Google's page. The attempt's promise is `outcome`: what it gave or the code it failed with. */
async function attempt({ site = new FakeSite(), clock = new FakeClock() } = {}) {
    const popup = { closed: false, close() { this.closed = true; }, location: { replace(address) { popup.address = new URL(address); } } };
    const page = { hasFocus: false };
    const outcome = askGoogle(clientId, {
        open: () => popup, channel: site.channel, clock, hasFocus: () => page.hasFocus,
    }).catch(({ code }) => code);
    while (!popup.address) await new Promise(setImmediate);
    const { state, nonce } = Object.fromEntries(popup.address.searchParams);
    const returnPage = site.channel();
    const idToken = tokenWith({ iss: 'https://accounts.google.com', aud: clientId, nonce, email: 'teacher@school.test' });
    return { site, clock, popup, page, outcome, state, nonce, returnPage, idToken };
}

const isWaiting = async (outcome) => await Promise.race([outcome, new Promise((done) => setImmediate(done, 'waiting'))]) === 'waiting';

test('opens the window before anything else and blames the browser when it does not open', async () => {
    let opened = 0;
    const seams = { channel: new FakeSite().channel, clock: new FakeClock(), hasFocus: () => false };
    const popup = { closed: false, close() {}, location: { replace() {} } };
    const outcome = askGoogle(clientId, { ...seams, open: () => { opened += 1; return popup; } });
    assert.equal(opened, 1);

    for (const open of [() => null, () => undefined, () => { throw new Error('blocked'); }]) {
        await assert.rejects(askGoogle(clientId, { ...seams, open }), { code: 'auth/popup-blocked' });
    }
    await assert.rejects(outcome, { code: 'auth/cancelled-popup-request' });
});

test('gives the token with the raw nonce whose hash Google has seen', async () => {
    const { outcome, state, nonce, returnPage, idToken, popup } = await attempt();
    assert.match(state, /^web\.[A-Za-z0-9_-]{43}$/);
    assert.ok(state.startsWith(WEB_STATE));
    assert.ok(popup.address.searchParams.get('redirect_uri').endsWith('/src/accountWebResources/google-return.html'));

    returnPage.postMessage({ state, idToken });

    const proof = await outcome;
    assert.equal(proof.idToken, idToken);
    assert.match(proof.rawNonce, /^[A-Za-z0-9_-]{43}$/);
    assert.equal(await nonceHashOf(proof.rawNonce), nonce);
});

test('every attempt has a state and a nonce of its own', async () => {
    const [first, second] = [await attempt(), await attempt()];

    assert.equal(new Set([first.state, second.state, first.nonce, second.nonce]).size, 4);
    second.returnPage.postMessage({ state: second.state, error: 'access_denied' });
});

test('leaves the answers of other attempts alone', async () => {
    const { outcome, state, returnPage, idToken, site } = await attempt();

    for (const other of [null, 'text', {}, { state: 'web.other', idToken }, { state: state.slice(0, -1), idToken }]) {
        returnPage.postMessage(other);
    }
    assert.ok(await isWaiting(outcome));
    assert.equal(site.said.filter((data) => data?.taken).length, 0);

    returnPage.postMessage({ state, idToken });
    assert.equal((await outcome).idToken, idToken);
});

test('names what Google and the teacher refused', async () => {
    const outcomeOf = async (answerOf) => {
        const { outcome, state, returnPage, nonce, site } = await attempt();
        returnPage.postMessage({ state, ...answerOf(nonce) });
        assert.equal(site.repliesTo(state), 1);
        return outcome;
    };
    const claims = { iss: 'https://accounts.google.com', aud: clientId };

    assert.equal(await outcomeOf(() => ({ error: 'access_denied' })), 'auth/user-cancelled');
    assert.equal(await outcomeOf(() => ({ error: 'invalid_request' })), 'auth/google-refused');
    assert.equal(await outcomeOf((nonce) => ({ idToken: tokenWith({ ...claims, nonce, picture: 'p' }) })), 'auth/google-token-refused');
    assert.equal(await outcomeOf(() => ({ idToken: tokenWith({ ...claims, nonce: nonceHash }) })), 'auth/google-token-refused');
});

test('takes an answer once and replies each time, until the return page has given up', async () => {
    const { outcome, state, returnPage, idToken, site, clock } = await attempt();

    returnPage.postMessage({ state, idToken });
    returnPage.postMessage({ state, error: 'access_denied' });
    clock.pass(9_999);
    returnPage.postMessage({ state, idToken });

    assert.equal(site.repliesTo(state), 3);
    assert.equal((await outcome).idToken, idToken);
    clock.pass(1);
    assert.deepEqual([...site.channels], [returnPage]);
    assert.equal(clock.timers.size, 0);
});

test('a window which only looks closed does not end the attempt', async () => {
    const { outcome, state, returnPage, idToken, popup, clock } = await attempt();

    popup.closed = true;
    clock.pass(60_000);
    assert.ok(await isWaiting(outcome));

    returnPage.postMessage({ state, idToken });
    assert.equal((await outcome).idToken, idToken);
});

test('a closed window ends the attempt after a second with the focus here', async () => {
    const { outcome, popup, page, clock, site, returnPage } = await attempt();
    page.hasFocus = true;
    clock.pass(5_000);
    popup.closed = true;
    clock.pass(1_000);
    // The second starts again when the focus goes away.
    page.hasFocus = false;
    clock.pass(250);
    page.hasFocus = true;
    clock.pass(1_000);
    assert.ok(await isWaiting(outcome));

    clock.pass(250);

    assert.equal(await outcome, 'auth/popup-closed-by-user');
    assert.deepEqual([...site.channels], [returnPage]);
    assert.equal(clock.timers.size, 0);
});

test('an answer within that second wins', async () => {
    const { outcome, state, returnPage, idToken, popup, page, clock } = await attempt();
    page.hasFocus = true;
    popup.closed = true;
    clock.pass(1_000);

    returnPage.postMessage({ state, idToken });
    clock.pass(5_000);

    assert.equal((await outcome).idToken, idToken);
});

test('a second click ends the first attempt and closes its window', async () => {
    const site = new FakeSite();
    const first = await attempt({ site });
    const second = await attempt({ site });

    assert.equal(await first.outcome, 'auth/cancelled-popup-request');
    assert.ok(first.popup.closed);
    assert.equal(first.clock.timers.size, 0);
    first.returnPage.postMessage({ state: first.state, idToken: first.idToken });
    assert.equal(site.repliesTo(first.state), 0);
    assert.ok(await isWaiting(second.outcome));

    second.returnPage.postMessage({ state: second.state, idToken: second.idToken });
    assert.equal((await second.outcome).idToken, second.idToken);
});

test('gives up after five minutes and closes the window', async () => {
    const { outcome, popup, clock, site, returnPage, state, idToken } = await attempt();
    clock.pass(5 * 60_000 - 1);
    assert.ok(await isWaiting(outcome));
    assert.ok(!popup.closed);

    clock.pass(1);

    assert.equal(await outcome, 'auth/popup-closed-by-user');
    assert.ok(popup.closed);
    returnPage.postMessage({ state, idToken });
    assert.equal(site.repliesTo(state), 0);
});

test('a window closed at once never goes to Google', async () => {
    const clock = new FakeClock();
    const visited = [];
    const popup = { closed: true, close() {}, location: { replace: (address) => visited.push(address) } };
    const outcome = askGoogle(clientId, { open: () => popup, channel: new FakeSite().channel, clock, hasFocus: () => true });
    await new Promise((done) => setTimeout(done, 20));
    clock.pass(1_250);

    await assert.rejects(outcome, { code: 'auth/popup-closed-by-user' });
    assert.deepEqual(visited, []);
});

test('a window which cannot go to Google ends the attempt and closes', async () => {
    const [site, clock] = [new FakeSite(), new FakeClock()];
    let isRefused = false;
    const replace = () => { isRefused = true; throw new Error('refused'); };
    const popup = { closed: false, close() { this.closed = true; }, location: { replace } };
    const outcome = askGoogle(clientId, { open: () => popup, channel: site.channel, clock, hasFocus: () => false })
        .catch(({ code }) => code);
    while (!isRefused) await new Promise(setImmediate);

    assert.ok(!await isWaiting(outcome));
    assert.equal(await outcome, 'auth/internal-error');
    assert.ok(popup.closed);
    assert.equal(site.channels.size + clock.timers.size, 0);
});

test('the return page repeats the answer until the page which asked has it', async () => {
    const [site, clock] = [new FakeSite(), new FakeClock()];
    const answer = { state: 'web.s', idToken: 'a.b.c' };
    const isTaken = handOver(answer, { channel: site.channel, clock });
    clock.pass(500);
    assert.deepEqual(site.said, [answer, answer, answer]);

    const asking = site.channel();
    asking.postMessage({ taken: 'web.other' });
    assert.ok(await isWaiting(isTaken));
    asking.postMessage({ taken: 'web.s' });

    assert.equal(await isTaken, true);
    assert.deepEqual([...site.channels], [asking]);
    assert.equal(clock.timers.size, 0);
});

test('the return page gives up after ten seconds', async () => {
    const [site, clock] = [new FakeSite(), new FakeClock()];
    const isTaken = handOver({ state: 'web.s', error: 'access_denied' }, { channel: site.channel, clock });
    clock.pass(9_999);
    assert.ok(await isWaiting(isTaken));

    clock.pass(1);

    assert.equal(await isTaken, false);
    assert.equal(site.channels.size + clock.timers.size, 0);
});

test('both sides together', async () => {
    const { outcome, state, idToken, site, clock } = await attempt();

    assert.equal(await handOver({ state, idToken }, { channel: site.channel, clock }), true);
    assert.equal((await outcome).idToken, idToken);
});

test('the web app finds the function on the window', async () => {
    globalThis.window = {};
    try {
        await import('../src/accountWebResources/google-signin-app.js');

        assert.deepEqual(globalThis.window.gradingScaleGoogle, { askGoogle });
    } finally {
        delete globalThis.window;
    }
});
