// Google sends the teacher back here. The page hands the answer to the page which asked and closes.
// A classic script, because it runs before a module and its imports: the address carries the token and has to go first.
const fragment = location.hash;
history.replaceState(null, '', location.pathname);

const say = (text) => { document.getElementById('message').textContent = text; };

async function isHandedOver() {
    const [{ readWebAnswer }, { handOver }] =
        await Promise.all([import('./google-signin-request.js'), import('./google-signin.js')]);
    const answer = readWebAnswer(fragment);
    return answer !== null && handOver(answer);
}

isHandedOver().catch(() => false).then((isTaken) => {
    // Seen only if the browser does not let the page close its own window.
    say(isTaken ? 'You can close this window.' : 'This sign-in has ended. Close this window and start again.');
    if (isTaken) window.close();
});
