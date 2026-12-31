// Google sends the teacher back here. The page hands the answer to the page which asked and closes.
// A classic script, because it runs before a module and its imports: the address carries the token and has to go first.
const fragment = location.hash;
history.replaceState(null, '', location.pathname);

const element = (id) => document.getElementById(id);
const say = (text) => { element('message').textContent = text; };

async function showTexts() {
    const { languageOf, returnTexts } = await import('./page-texts.js');
    const language = languageOf(navigator.languages);
    const texts = returnTexts[language];
    document.documentElement.lang = language;
    document.title = texts.documentTitle;
    say(texts.oneMoment);
    return texts;
}

async function isHandedOver() {
    const [{ readWebAnswer }, { handOver }] =
        await Promise.all([import('./google-signin-request.js'), import('./google-signin.js')]);
    const answer = readWebAnswer(fragment);
    return answer !== null && handOver(answer);
}

async function start() {
    // At once, and neither waits for the other: without its texts the page still hands the answer over.
    const loadingTexts = showTexts().catch(() => null);
    const isTaken = await isHandedOver().catch(() => false);
    if (isTaken) window.close();
    // Seen only if the browser does not let the page close its own window.
    const texts = await loadingTexts;
    if (texts) say(isTaken ? texts.canClose : texts.ended);
    else element('without-texts').hidden = false;
}

start();
