# Bani For All for the web

The web app is a progressive web app (PWA) for reading and searching Gurbani on iPhone and other browsers. It includes the Android app's 30 banis, first-letter search, Ang lookup, bookmarks, paath tracker, and Simran Maala.

## Build and preview

From the repository root, run these commands with Python 3.11 or newer.

```sh
python3 web/build.py
python3 -m http.server 8765 --bind 127.0.0.1 --directory web/dist
```

Open [the local preview](http://localhost:8765/). The build uses the Android app's committed Gurbani SQLite database, Shabad OS pin, font, sounds and artwork. After a database update, rerun the web build to generate the matching corpus and offline cache version. The generated `web/dist/` directory is ignored by Git.

## Host and install

Serve the contents of `web/dist/` on an HTTPS static host. To use GitHub Pages from this repository, configure a Pages workflow that runs `python3 web/build.py` and uploads `web/dist/` as the Pages artifact. The app supports a repository path prefix. See [GitHub's Pages workflow guide](https://docs.github.com/en/pages/getting-started-with-github-pages/using-custom-workflows-with-github-pages).

On iPhone, open the deployed URL in Safari. From Share, choose **Add to Home Screen**, turn on **Open as Web App** when offered, and tap **Add**. Launch the Home Screen icon and choose **Settings → Download for offline use** to save the full library. Bookmarks, paath progress and settings are stored on the device.

The web app uses the project's [MIT license](../LICENSE). See [Credits](src/NOTICE.md) for the upstream materials and third-party licenses.
