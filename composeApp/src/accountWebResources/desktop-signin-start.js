// Runs before every other script of /desktop-signin.

// The address holds this attempt's state and key: keep them here only, out of the history.
window.desktopSignInFragment = location.hash;
history.replaceState(null, '', location.pathname + location.search);

// firebase-config.js is written for the app: it also starts analytics and an anonymous sign-in. This page wants the
// configuration only, so the file meets this stand-in, which the SDK replaces right after.
window.firebase = {
    initializeApp: (config) => { window.desktopSignInConfig = config; },
    analytics: () => ({}),
    auth: () => ({ signInAnonymously: () => Promise.resolve() }),
};
