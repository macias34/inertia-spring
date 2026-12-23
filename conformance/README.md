# conformance

Runs the official Inertia test suite against inertia-spring: the unchanged React Playwright specs of
[`inertiajs/inertia`](https://github.com/inertiajs/inertia) v3.11.0. Their specs drive a browser against a test server
written in Express (`tests/app/server.js`); this module is that server on Spring Boot, with every page built through
inertia-spring and its starter.

Needs JDK 25, Node 22 or later with `pnpm`, and a network for the first run.

```sh
conformance/scripts/run-specs.sh                              # every spec outside skipped-specs.txt, without SSR
conformance/scripts/run-specs.sh links.spec.ts pages.spec.ts  # selected files
SSR=true conformance/scripts/run-specs.sh ssr.spec.ts         # server-side rendering, on their two Node servers
```

The first run clones the tag into `conformance/build/inertia` and builds it; later runs reuse it.
`INERTIA_CHECKOUT=<path>` uses a checkout of your own and `INERTIA_REBUILD=1` builds it again. Arguments after the spec
files go to Playwright, for example `--reporter=html`. Run one at a time: the server takes port `13716`, an SSR run also
`13714` and `13719`.

## Result

React client, Chromium:

| Run | Tests | Passed | Skipped by the specs | Failed |
| --- | --- | --- | --- | --- |
| `run-specs.sh` | 1331 | 1306 | 24 | 1 |
| `SSR=true run-specs.sh ssr.spec.ts` | 29 | 27 | 2 | 0 |

`skipped-specs.txt` leaves out four files: live props and broadcasting, which inertia-spring does not have, and the
specs of the Svelte adapter.

## Specs that do not pass

**`nested-props.spec.ts:32` fails on purpose.** It reloads a page with `except: ['auth.notifications']` and expects
`auth.token` to keep its old value. Express drops the whole `auth` prop, so the client keeps the old token. Laravel
drops only `auth.notifications` and sends the rest of `auth`, the new token included. inertia-spring does what Laravel
does.

**`deferred-props-cancellation.spec.ts:103` passes on some runs only.** It depends on whether the browser cancels a
request in time, not on the answer of the server. In 20 runs each, it passed 14 times here and 9 times on their own
Express server, with the same message when it failed.

## Where the server differs from Express

- **Once props** expire to the millisecond, as on Express. Laravel rounds to whole seconds, which the specs cannot meet
  every time.
- **`/history/version/:n`** shows a different asset version on each page and never checks it, as on Express.
  inertia-spring has one version per app, so the server answers with the client's own version while it is checked and
  sets the shown one for the render.
- **`/deferred-props/with-partial-reload`** waits before it answers a partial reload. Express answers it as a full visit
  and loads the deferred props in a second request; inertia-spring sends them in the same answer, as Laravel does, and
  without the wait the loading indicator the spec looks for would be gone too soon.
- **Precognition.** The routes of `/precognition/*` validate with Bean Validation and `Inertia.validate`, with Express's
  messages. `with-all-errors` and `headers` throw `InertiaValidationException` themselves: Bean Validation keeps no
  order between several messages of one field, and in `headers` a request header decides the rule.
  `dynamic-array-inputs` is a `@Precognitive` controller method with `@Valid @RequestBody`, so it takes JSON only.
- **SSR.** Express picks one of its two SSR servers per route. An app has one gateway, so this server's own gateway
  sends each request to the one its route marks.

## The server

`ConformanceRoutes.kt` joins the routes, one file in `routes/` per group of Express routes. They read the query and the
body as Express does, from the raw request, so Spring's own parameter parsing stays out of the way; `application.yaml`
says why for each setting it changes. `ConformanceBeans.kt` replaces three beans of the starter: the root view (the HTML
of the test app), the SSR gateway and the config with the asset version and the page URL.
