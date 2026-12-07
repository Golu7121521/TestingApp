# Local Host Server

An Android app that runs a small HTTP API server directly on your phone.
You can call it from a browser, Termux, or any other app on the same device.

## Endpoints

- `GET /` : status page
- `GET /api/health` : returns `{"status":"ok","time":...}`
- `POST /api/echo` : returns the request body as `received`

Default port is `8080`. Use `http://localhost:8080` on the phone.

Example from Termux:

    curl http://localhost:8080/api/health

## Adding your own API

Edit the `route()` function in `app/src/main/java/com/localhost/server/LocalServer.kt`.

## Build

Every push to any branch automatically builds the arm64-v8a APK with GitHub Actions
and publishes it as a new GitHub Release (no manual workflow run needed).
No build artifacts are uploaded.

Note: the APK is signed with the debug key. If a new build fails to install over an
older one due to a signature mismatch, uninstall the old version first.
