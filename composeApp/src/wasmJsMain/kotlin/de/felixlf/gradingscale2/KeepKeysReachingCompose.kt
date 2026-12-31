@file:OptIn(ExperimentalWasmJsInterop::class)

package de.felixlf.gradingscale2

import kotlin.js.ExperimentalWasmJsInterop

/**
 * A focused text field has the browser's focus through a hidden `<input>` beside the canvas, and keys get lost there:
 * - When the field loses or gives up the focus, Compose removes or only blurs the `<input>`. The browser's focus would
 *   fall to the page, where Compose hears no keys, so the canvas takes it. A removal is observed, because Firefox sends
 *   no `focusout` for it.
 * - Only keys on the canvas reach Compose's back handling, so Escape in a field would not close a dialog. It goes to the
 *   canvas instead.
 *
 * Call it once, from the content of the `ComposeViewport`: before that there may be no canvas to find.
 */
internal fun keepKeysReachingCompose(): Unit = js(
    """{
        const host = Array.from(document.body.querySelectorAll('*'))
            .find(element => element.shadowRoot && element.shadowRoot.querySelector('canvas'));
        if (!host) return;
        const root = host.shadowRoot;
        const canvas = () => root.querySelector('canvas');
        const isField = node => node.classList && node.classList.contains('compose-backing-field');
        const takeBackLostFocus = () => {
            if (!root.activeElement) canvas()?.focus({ preventScroll: true });
        };
        new MutationObserver(records => {
            if (records.some(record => Array.from(record.removedNodes).some(isField))) takeBackLostFocus();
        }).observe(root, { childList: true, subtree: true });
        root.addEventListener('focusout', event => {
            if (isField(event.target)) setTimeout(takeBackLostFocus);
        });
        root.addEventListener('keydown', event => {
            if (event.key !== 'Escape' || event.isComposing || event.keyCode === 229 || !isField(event.target)) return;
            const target = canvas();
            if (!target) return;
            event.stopPropagation();
            event.preventDefault();
            target.dispatchEvent(new KeyboardEvent('keydown', event));
        }, true);
    }""",
)
