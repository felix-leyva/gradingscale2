# WasmJS Deployment Guide

This guide explains how to deploy the GradingScale WasmJS app to your Ubuntu server using Docker.

> **Warning: the web app now needs HTTPS (or `localhost`).**
> Over plain `http` it only shows "This browser cannot store your data here" and cannot be used.
> Data saved through an `http` address stays in that browser under that address: it does **not** move to the `https` address by itself.
> Check how your users open the app before you deploy this version.

## Prerequisites

- Ubuntu server with Docker and Docker Compose installed
- Nginx Proxy Manager configured
- Domain name (optional)
- Firebase project (for the online catalogue and accounts)

## Deployment Steps

### 1. Configure Firebase

The build has accounts, sync and sharing (`-Pgradingscale.accountFeatures=true`), so it needs both of these **before** it starts and is refused without them (`verifyWebAccounts`):

1. The web config, in the folder from which Gradle puts it into the build (a file added to the result later does not count):
   ```bash
   cp composeApp/src/jsMain/resources/firebase-config.js.template composeApp/src/wasmJsMain/resources/firebase-config.js
   ```
   Fill in the web config of the Firebase project that holds the accounts, `gradingscale-9380c`, and the `googleClientId` (see "Sign-in of the desktop and the Android app" below). The older project `gradingscale2` only hosts the web app: with its config nobody could sign in to their account.
2. The environment variable `GRADINGSCALE_SHARED_URL`, the address of the EU database. Set it for this command only, never in `local.properties` (root `AGENTS.md`). `GRADINGSCALE_BASE_URL`, the catalogue, comes from `local.properties` or a variable as before.

**Important**: Never commit `firebase-config.js` to version control!

A `firebase-config.js` copied from an earlier template calls `firebase.analytics()`: delete that line, or the script stops there.

### 2. Build the WasmJS Application

On your development machine:

```bash
# Build WasmJS distribution (official Kotlin approach)
./build-wasmjs.sh
```

This script simply runs:
```bash
./gradlew :composeApp:wasmJsBrowserDistribution -Pgradingscale.env=production -Pgradingscale.accountFeatures=true
```

The build will:
- Generate production-ready WasmJS artifacts in `composeApp/build/dist/wasmJs/productionExecutable/`
- Copy files to `docker/wasmjs-app/`
- Prepare everything for Docker deployment

Without `-Pgradingscale.env=production` Gradle refuses the build (#374). `environment.txt` in the result names its environment, and the Docker image is only built from a production one. A `wasmjs-app` folder made before that file existed is refused too: build it again.

**Reference:** [Kotlin WasmJS Documentation](https://kotlinlang.org/docs/wasm-get-started.html#generate-artifacts)

### 3. Transfer Files to Server

Copy the entire `docker/` directory to your Ubuntu server:

```bash
# Using rsync (recommended)
rsync -avz docker/ user@your-server:/path/to/gradingscale/docker/

# Or using scp
scp -r docker/ user@your-server:/path/to/gradingscale/
```

### 4. Deploy with Docker Compose

On your Ubuntu server:

```bash
cd /path/to/gradingscale/docker

# Create the external network if it doesn't exist
docker network create web

# Build and start the container
docker-compose up -d

# Check logs
docker-compose logs -f gradingscale-web
```

### 5. Configure Nginx Proxy Manager

In your Nginx Proxy Manager web interface:

1. Add a new Proxy Host
2. Details:
   - Domain Names: `gradingscale.yourdomain.com`
   - Scheme: `http`
   - Forward Hostname/IP: `gradingscale-wasmjs` (container name)
   - Forward Port: `80`
3. SSL:
   - Request a new SSL certificate with Let's Encrypt
   - Force SSL

### 6. Alternative: Direct Port Access

If you don't want to use Nginx Proxy Manager, the app is accessible at:
```
http://your-server-ip:8082
```

> **Warning:** the web app no longer works over this plain `http` address (except as `http://localhost:8082` on the server itself).
> It needs HTTPS (or `localhost`) and otherwise shows "This browser cannot store your data here".
> Data that users saved through an `http` address stays in their browser under that address and does **not** move to the `https` address by itself.
> Nothing is deleted: the previous version, served at that address again, would still show it.

## Firebase Hosting (`gradingscale2.web.app`)

The public web app is not served by Docker. Build it with the command of step 2 and publish `composeApp/build/dist/wasmJs/productionExecutable/` from a folder with your own `firebase.json` (it is not in this repository):

```bash
firebase deploy --only hosting --project gradingscale2
```

The site belongs to the project `gradingscale2`, while the `firebase-config.js` in it must be that of `gradingscale-9380c` (step 1).

Firebase Hosting does not read `nginx.conf`. The sign-in page of the desktop app is asked for as `/desktop-signin`, so `firebase.json` needs that line, before one which sends every address to `/index.html`:

```json
"rewrites": [
  { "source": "/desktop-signin", "destination": "/desktop-signin.html" },
  { "source": "**", "destination": "/index.html" }
]
```

After publishing, open each of these and check that it shows its own page and not the app:
- `/google-return.html`
- `/desktop-signin`
- `/delete-account.html`
- `/sharing-terms.html`
- `/student-data-terms.html`

Publish the web app before an Android or desktop build with accounts: both sign in through its pages.

From the first release with accounts on, always build the public site with `-Pgradingscale.accountFeatures=true`. Without it nothing refuses the build, and publishing it would take away `/google-return.html`, through which the Android app signs in, and the deletion page that Play links to.

## Updating the Application

To update the app with new changes:

```bash
# On development machine
./build-wasmjs.sh
rsync -avz docker/wasmjs-app/ user@your-server:/path/to/gradingscale/docker/wasmjs-app/

# On server
cd /path/to/gradingscale/docker
docker-compose restart gradingscale-web
```

`nginx.conf` is built into the image: after a change to it, copy `docker/` to the server and run `docker-compose up -d --build` instead of the restart.

## Troubleshooting

### Check container logs
```bash
docker logs gradingscale-wasmjs
```

### Verify WASM MIME type
```bash
curl -I http://localhost:8082/your-app.wasm
# Should show: Content-Type: application/wasm
```

### Container won't start
- Check if port 8082 is already in use
- Verify file permissions in wasmjs-app directory

### Firebase not working
- Check browser console for errors
- Ensure firebase-config.js is present and properly configured
- Verify your Firebase project allows your domain

## Sign-in (`/__/auth/`)

The web app's Google sign-in (only in a build with accounts) does not use `/__/auth/`. It asks Google itself, as the page of the desktop app does, and needs the two settings of the next section. `nginx.conf` still forwards `/__/auth/` to the Firebase project's pages, for the links in Firebase's emails (confirm an address, set a new password) when they lead to this domain.

- Firebase console → Authentication → Settings → Authorized domains: add the public domain of the web app.
- The redirect URIs which end in `/__/auth/handler` on Google's OAuth web client: no app of this version needs one, Android neither. Leave those which are there for apps built earlier.

nginx looks up `gradingscale-9380c.firebaseapp.com` when it starts, so the container needs DNS and will not start without it.

## Sign-in of the desktop and the Android app (`/desktop-signin`, `/google-return.html`)

The desktop app signs in with Google on a page of this site, which hands the sign-in back to the app on the teacher's computer. The page is part of the web build only with `-Pgradingscale.accountFeatures=true`, which the release commands of the web and Android pass (#225); without it `/desktop-signin` is a 404. The desktop app itself is still released without accounts (#161).

- The page reads `firebase-config.js`, which must be there. It asks Google itself, for the email address only, and does not use `/__/auth/`. This is also what the web app's own Google sign-in needs:
  1. `googleClientId` in `firebase-config.js`: the client id of Google's OAuth web client. Without it the page says "Sign-in is not set up on this website." and the web app has no Google button.
  2. That client's authorized redirect URIs: add `https://<domain>/google-return.html`. Google sends its answer there, so an older copy of that page must not stay on the server.
- The Android app opens Google's page in a browser tab and gets the answer through `/google-return.html` of this site, which opens the app again. So publish the site with accounts before an Android build which names it, and use the same OAuth client: the app takes it from `google-services.json`.
- If the web API key is restricted to websites, allow this site and the `authDomain`, where the links in Firebase's emails lead.
- The desktop and the Android build take the site's address from `GRADINGSCALE_WEB_APP_URL` (environment variable, or `local.properties`; `https://…`) in a production build, which refuses an address of this computer. A development build accepts only an address of this computer. Without it these apps show no Google button.

## Security Considerations

1. Always use HTTPS in production (handled by Nginx Proxy Manager). HTTPS (or localhost) is required: the app stores its data in browser storage that only exists on a secure origin (see the warning at the top; this includes the direct port access of step 6).
2. Keep Firebase credentials secure
3. Regular updates of base nginx image
4. Consider adding rate limiting in nginx configuration