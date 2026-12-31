// Google's sign-in for the web app: Kotlin cannot import a module, so it finds the function here (AccountJs.kt).
import { askGoogle } from './google-signin.js';

window.gradingScaleGoogle = { askGoogle };
