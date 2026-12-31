// The texts of the web app's own pages, in the languages of the app. No DOM here, so that Node can test it.
// Each export with an entry per language is one page. A button or menu entry of the app that a text names is the exact
// app string (core/ui, composeResources). {email} is where the page puts the address.

const LANGUAGES = ['en', 'de', 'es'];

/** The first of the browser's languages (navigator.languages) that the pages have, else English. */
export function languageOf(preferredLanguages) {
    const primaryTags = (preferredLanguages ?? []).map((tag) => tag.toLowerCase().split('-')[0]);
    return primaryTags.find((tag) => LANGUAGES.includes(tag)) ?? 'en';
}

/** The sign-in page of the computer app (/desktop-signin). */
export const signInTexts = {
    en: {
        documentTitle: 'Sign in to the computer app - GradingScale',
        title: 'Sign in to the computer app?',
        titleConfirm: 'Confirm it is you in the computer app?',
        titleOpenFromApp: 'Open this page from the app',
        loading: 'Loading…',
        openFromApp: 'To sign in, start in the app on your computer and choose “Continue with Google” there.',
        signIn: 'Sign in with Google, then check that the app on this computer shows the same code.',
        signInConfirm: 'Sign in with the Google account you use in the app, then check that the app shows the same code.',
        signedInAs: 'You are signed in here as {email}. Go on only if the app on this computer shows the same code.',
        wrongAccount: '{email} is not the account you use in the app. Sign in with that one.',
        yourAccount: 'your Google account',
        codeLabel: 'Code',
        google: 'Continue with Google',
        yes: 'Yes, sign in to the app',
        yesConfirm: 'Yes, confirm in the app',
        otherAccount: 'Use another account',
        note: 'Did not start this from the app? Close this page; nothing happens. This page does not keep you signed in.',
        noteSignedIn: 'Did not start this from the app? Close this page; nothing happens. This page does not keep you '
            + 'signed in. If the next page cannot be reached, the app has stopped waiting: start again there.',
        notSetUp: 'Sign-in is not set up on this website.',
        notLoaded: 'Sign-in could not be loaded. Check your internet connection and start again in the app.',
        popupBlocked: 'The sign-in window did not open. Try again. If it still does not open, allow pop-ups for this page.',
        accountExists: 'There is already an account for this email with another way to sign in. Use that way in the app.',
        offline: 'No internet connection. Check it and try again.',
        userDisabled: 'This account has been disabled.',
        unexpected: 'Something went wrong. Try again.',
        unexpectedStartAgain: 'Something went wrong. Start again in the app.',
    },
    de: {
        documentTitle: 'In der Computer-App anmelden - GradingScale',
        title: 'In der Computer-App anmelden?',
        titleConfirm: 'In der Computer-App bestätigen, dass Sie es sind?',
        titleOpenFromApp: 'Öffnen Sie diese Seite aus der App',
        loading: 'Wird geladen…',
        openFromApp: 'Starten Sie zum Anmelden in der App auf Ihrem Computer und wählen Sie dort „Weiter mit Google“.',
        signIn: 'Melden Sie sich mit Google an und prüfen Sie dann, ob die App auf diesem Computer denselben Code zeigt.',
        signInConfirm: 'Melden Sie sich mit dem Google-Konto an, das Sie in der App verwenden, und prüfen Sie dann, ob '
            + 'die App denselben Code zeigt.',
        signedInAs: 'Hier ist {email} angemeldet. Machen Sie nur weiter, wenn die App auf diesem Computer denselben '
            + 'Code zeigt.',
        wrongAccount: '{email} ist nicht das Konto, das Sie in der App verwenden. Melden Sie sich mit dem Konto aus der '
            + 'App an.',
        yourAccount: 'Ihr Google-Konto',
        codeLabel: 'Code',
        google: 'Weiter mit Google',
        yes: 'Ja, in der App anmelden',
        yesConfirm: 'Ja, in der App bestätigen',
        otherAccount: 'Anderes Konto verwenden',
        note: 'Sie haben das nicht in der App gestartet? Schließen Sie diese Seite, dann passiert nichts. Diese Seite '
            + 'hält Sie nicht angemeldet.',
        noteSignedIn: 'Sie haben das nicht in der App gestartet? Schließen Sie diese Seite, dann passiert nichts. Diese '
            + 'Seite hält Sie nicht angemeldet. Falls die nächste Seite nicht erreichbar ist, wartet die App nicht mehr: '
            + 'Starten Sie dort erneut.',
        notSetUp: 'Die Anmeldung ist auf dieser Website nicht eingerichtet.',
        notLoaded: 'Die Anmeldung konnte nicht geladen werden. Prüfen Sie Ihre Internetverbindung und starten Sie erneut '
            + 'in der App.',
        popupBlocked: 'Das Anmeldefenster wurde nicht geöffnet. Versuchen Sie es erneut. Wenn es sich weiterhin nicht '
            + 'öffnet, erlauben Sie Pop-ups für diese Seite.',
        accountExists: 'Für diese E-Mail-Adresse gibt es bereits ein Konto mit einem anderen Anmeldeweg. Nutzen Sie '
            + 'diesen Weg in der App.',
        offline: 'Keine Internetverbindung. Prüfen Sie sie und versuchen Sie es erneut.',
        userDisabled: 'Dieses Konto wurde deaktiviert.',
        unexpected: 'Etwas ist schiefgelaufen. Versuchen Sie es erneut.',
        unexpectedStartAgain: 'Etwas ist schiefgelaufen. Starten Sie erneut in der App.',
    },
    es: {
        documentTitle: 'Iniciar sesión en la app del ordenador - GradingScale',
        title: '¿Iniciar sesión en la app del ordenador?',
        titleConfirm: '¿Confirmar en la app del ordenador que eres tú?',
        titleOpenFromApp: 'Abre esta página desde la app',
        loading: 'Cargando…',
        openFromApp: 'Para iniciar sesión, empieza en la app de tu ordenador y elige allí “Continuar con Google”.',
        signIn: 'Inicia sesión con Google y comprueba después que la app de este ordenador muestra el mismo código.',
        signInConfirm: 'Inicia sesión con la cuenta de Google que usas en la app y comprueba después que la app muestra '
            + 'el mismo código.',
        signedInAs: 'Aquí has iniciado sesión con {email}. Continúa solo si la app de este ordenador muestra el mismo '
            + 'código.',
        wrongAccount: 'Esta no es la cuenta que usas en la app: {email}. Inicia sesión con la de la app.',
        yourAccount: 'tu cuenta de Google',
        codeLabel: 'Código',
        google: 'Continuar con Google',
        yes: 'Sí, iniciar sesión en la app',
        yesConfirm: 'Sí, confirmar en la app',
        otherAccount: 'Usar otra cuenta',
        note: '¿No lo has empezado desde la app? Cierra esta página y no pasará nada. Esta página no mantiene tu sesión '
            + 'iniciada.',
        noteSignedIn: '¿No lo has empezado desde la app? Cierra esta página y no pasará nada. Esta página no mantiene tu '
            + 'sesión iniciada. Si no se puede abrir la página siguiente, la app ha dejado de esperar: vuelve a empezar '
            + 'allí.',
        notSetUp: 'El inicio de sesión no está configurado en este sitio web.',
        notLoaded: 'No se pudo cargar el inicio de sesión. Comprueba tu conexión a internet y vuelve a empezar en la app.',
        popupBlocked: 'No se abrió la ventana de inicio de sesión. Inténtalo de nuevo. Si sigue sin abrirse, permite las '
            + 'ventanas emergentes en esta página.',
        accountExists: 'Ya hay una cuenta para este correo con otra forma de iniciar sesión. Usa esa forma en la app.',
        offline: 'No hay conexión a internet. Compruébala e inténtalo de nuevo.',
        userDisabled: 'Esta cuenta se ha desactivado.',
        unexpected: 'Algo ha salido mal. Inténtalo de nuevo.',
        unexpectedStartAgain: 'Algo ha salido mal. Vuelve a empezar en la app.',
    },
};

/**
 * The page to which Google sends its answer (/google-return.html). It does not name who asked, as any page may have, but
 * for the Android app, whose answer it can only pass on by opening it.
 */
export const returnTexts = {
    en: {
        documentTitle: 'Sign in with Google - GradingScale',
        oneMoment: 'One moment…',
        appDoesNotOpen: 'If the app does not open by itself, tap the button.',
        toApp: 'Back to GradingScale',
        canClose: 'You can close this window.',
        ended: 'This sign-in has ended. Close this window and start again.',
    },
    de: {
        documentTitle: 'Mit Google anmelden - GradingScale',
        oneMoment: 'Einen Moment…',
        appDoesNotOpen: 'Wenn sich die App nicht von selbst öffnet, tippen Sie auf die Schaltfläche.',
        toApp: 'Zurück zu GradingScale',
        canClose: 'Sie können dieses Fenster schließen.',
        ended: 'Diese Anmeldung ist nicht mehr gültig. Schließen Sie dieses Fenster und starten Sie erneut.',
    },
    es: {
        documentTitle: 'Iniciar sesión con Google - GradingScale',
        oneMoment: 'Un momento…',
        appDoesNotOpen: 'Si la app no se abre sola, toca el botón.',
        toApp: 'Volver a GradingScale',
        canClose: 'Ya puedes cerrar esta ventana.',
        ended: 'Este inicio de sesión ya no es válido. Cierra esta ventana y vuelve a empezar.',
    },
};
