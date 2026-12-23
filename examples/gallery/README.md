# Gallery

Ten pages, one for each feature of inertia-spring. Each page has a working example. Next to it you see its controller,
its React page and a log of its requests: why each one was sent, with which headers, and what the server ran for it.

The notes come from an H2 database in memory, through Spring Data JPA, so a restart brings the first forty back.

## Start it

You need JDK 25 and Node 22.12 or later, and ports 8080 and 13714 free. From the root of the repository:

```sh
examples/gallery/scripts/start.sh
```

Open http://localhost:8080. The script builds the frontend and starts two processes: the Spring app, and a Node server
that renders the first HTML of a page. `Ctrl+C` stops both. The keys `J` and `K` move between the pages.

## The pages

| Page | Address | What to look at |
| --- | --- | --- |
| Page from a controller | `/basics` | the same address answers HTML to a browser and JSON to a link |
| Links and shared props | `/navigation/1` | links keep the tab alive; the signed-in user comes with every page |
| Partial reload | `/partial-reload` | one prop loads again, the others do not run |
| Optional | `/optional` | a prop that loads only when the page asks for it |
| Deferred | `/deferred` | slow props follow the page; one always fails, and only its card notices |
| Infinite scroll | `/infinite-scroll` | the next notes join those already there |
| Once | `/once/1` | a slow list that loads on the first of three pages only |
| Errors and flash | `/form` | Bean Validation messages, then a message that shows once |
| Live validation | `/live-validation` | the server checks a field while you type and saves nothing |
| Server-side rendering | `/ssr` | the first HTML with Node and without it |

## Where things are

`Inertia.render("DeferredProps")` shows the file `Pages/DeferredProps.tsx`. The controller has the same name:

```text
examples/gallery/
├── src/main/kotlin/io/github/macias34/gallery/
│   ├── pages/DeferredProps.kt       a controller for each page
│   ├── notes/                       the entity, the repository and the queries
│   └── server/                      the log of what the server ran
├── src/main/resources/application.yaml
└── frontend/
    ├── src/Pages/DeferredProps.tsx  a React page for each controller
    ├── src/components/              the parts the pages share, and the layout
    ├── src/main.tsx                 starts Inertia in the browser
    ├── src/ssr.tsx                  starts Inertia on Node
    └── e2e/                         the browser tests
```

The log needs no change to Inertia. The app writes the headers of the request and each query into the standard `Server-Timing`
response header, and the page reads it with the browser's `PerformanceObserver`.

## Change it

With the Vite dev server a change in the frontend shows up at once. Use two terminals, both at the root of the
repository:

```sh
cd examples/gallery/frontend && npm ci && npm run dev
```

```sh
VITE_DEV_SERVER_URL=http://localhost:5173 ./gradlew :examples:gallery:bootRun
```

Without `INERTIA_SSR=true` the browser renders every page, so `/ssr` shows two empty answers in this mode.

## Test it

```sh
examples/gallery/scripts/e2e.sh
```

It starts the gallery as above, runs the Playwright tests in Chromium and stops the gallery. The first run downloads
the browser. To test a gallery that already runs somewhere, set `GALLERY_URL` and run `npx playwright test` in
`frontend`.

## Host it

One Docker image holds the app and the Node server. Build it from the root of the repository:

```sh
docker build -f examples/gallery/Dockerfile -t gallery .
docker run --rm --memory 1g -p 8080:8080 gallery
```

The app listens on `PORT`, which is 8080 unless you set it, and it trusts the forwarded headers of the proxy in front.

- Run one instance only: the database and the sessions live in its memory.
- Everyone sees the notes that visitors add. The app deletes them every 15 minutes and keeps the forty sample notes; set
  `GALLERY_VISITORNOTES_DELETEDEVERY` to change that, for example to `5m`.
