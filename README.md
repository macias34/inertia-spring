# inertia-spring

React pages straight from Spring MVC controllers. A controller names a page component and gives it props, and the page
gets them as its arguments. There is no REST API to design and no client code to fetch with.

inertia-spring is the server side of [Inertia.js](https://inertiajs.com) v3 for Spring Boot, written in Kotlin. It is a
port of [inertia-laravel](https://github.com/inertiajs/inertia-laravel) and not an official Inertia project. The browser
side is Inertia's own client, unchanged.

![The gallery: a page with deferred props, its code and the requests it sent](docs/gallery.png)

**[Try the gallery online](https://gallery-609591844514.europe-west1.run.app).** It sleeps when nobody uses it, so the
first page can take some seconds.

The [gallery](examples/gallery/README.md) has ten pages, one per feature. Each page shows a working example, its
controller, its React page, and a log of the requests: the headers they sent and what the server ran. To start it on your
computer you need JDK 25 and Node 22.12 or later:

```sh
examples/gallery/scripts/start.sh
```

Then open http://localhost:8080.

The project is a proof of concept, built with an AI agent (Claude Code) for SoftwareMill's "Vibe Kwartał".

**Contents:** [How it works](#how-it-works) · [Quick start](#quick-start) · [Pages and props](#pages-and-props) ·
[Forms](#forms) · [Live validation](#live-validation) · [Server-side rendering](#server-side-rendering) ·
[Vite](#vite-and-the-asset-version) · [Redirects, history and the rest](#redirects-history-and-the-rest) ·
[Configuration](#configuration) · [Modules](#modules-and-requirements) · [Limits](#limits) · [Tests](#tests) ·
[License](#license)

## How it works

1. The first visit is a normal page load. The controller answers HTML, with the name of the page component and its props
   inside.
2. A click on an Inertia `<Link>` asks the same address with an `X-Inertia` header. The same controller now answers JSON:

   ```json
   {"component":"Home","props":{"errors":{},"name":"Ada"},"url":"/?name=Ada","version":"…","sharedProps":["errors"]}
   ```

3. The client finds the component by its name and swaps the page. The tab does not reload.

The controller does not see the difference. It calls `Inertia.render` in both cases.

## Quick start

The app has a Kotlin side and a `frontend` folder next to it. The name in `Inertia.render("Home")` is the path of a file
in `frontend/src/Pages`, without `.tsx`:

```text
demo/
├── settings.gradle.kts
├── build.gradle.kts
├── src/main/
│   ├── kotlin/demo/DemoApplication.kt
│   ├── kotlin/demo/HomeController.kt          Inertia.render("Home")
│   └── resources/templates/inertia.html       the HTML around every page
└── frontend/                                       │
    ├── vite.config.ts                              │
    └── src/                                        ▼
        ├── main.tsx                           looks for "Home" in Pages/
        └── Pages/Home.tsx                     gets the props of the controller
```

`Inertia.render("Notes/Index")` would show `frontend/src/Pages/Notes/Index.tsx`. The rule itself is the `resolve`
function in `main.tsx`, so an app can change it.

### 1. Install the library

The library is not on Maven Central. Run this in this repository to put it into your local Maven repository:

```sh
./gradlew publishToMavenLocal
```

### 2. The Kotlin side

`settings.gradle.kts`

```kotlin
rootProject.name = "demo"
```

`build.gradle.kts`

```kotlin
plugins {
    kotlin("jvm") version "2.4.21"
    kotlin("plugin.spring") version "2.4.21"
    id("org.springframework.boot") version "4.2.0"
}

repositories {
    mavenLocal {
        content { includeGroup("io.github.macias34") }
    }
    mavenCentral()
}

kotlin {
    jvmToolchain(25)
}

dependencies {
    implementation("io.github.macias34:inertia-spring-boot-starter:0.1.0-SNAPSHOT")
}

// Puts the built frontend on the classpath, at static/build.
sourceSets.main {
    resources.srcDir("frontend/dist")
}
```

The starter brings Spring Web MVC, Bean Validation and Jackson with it.

`src/main/kotlin/demo/DemoApplication.kt`

```kotlin
package demo

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class DemoApplication

fun main(args: Array<String>) {
    runApplication<DemoApplication>(*args)
}
```

`src/main/kotlin/demo/HomeController.kt`

```kotlin
package demo

import io.github.macias34.inertia.Inertia
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam

@Controller
class HomeController {
    @GetMapping("/")
    fun home(@RequestParam(defaultValue = "world") name: String) = Inertia.render("Home") {
        put(key = "name", value = name)
    }
}
```

`src/main/resources/templates/inertia.html`

```html
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Demo</title>
  @inertiaHead
</head>
<body>
  @inertia
</body>
</html>
```

`@inertiaHead` stands for the script and style tags, `@inertia` for the page. The starter has a template like this one,
so you need the file only to change something.

### 3. The React side

```sh
mkdir -p frontend/src/Pages && cd frontend
npm init -y && npm pkg set type=module
npm install @inertiajs/react@3 react@19 react-dom@19
npm install --save-dev vite@8 @vitejs/plugin-react@6
```

`frontend/vite.config.ts`

```ts
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

export default defineConfig({
  base: '/build/',
  plugins: [react()],
  server: { port: 5173, strictPort: true, origin: 'http://localhost:5173' },
  build: {
    outDir: 'dist/static/build',
    manifest: true,
    rolldownOptions: { input: 'src/main.tsx' },
  },
})
```

`frontend/src/main.tsx`

```tsx
import { createInertiaApp } from '@inertiajs/react'
import type { ComponentType } from 'react'

const pages = import.meta.glob<{ default: ComponentType }>('./Pages/**/*.tsx')

createInertiaApp({
  resolve: async (name) => {
    const page = await pages[`./Pages/${name}.tsx`]()
    return page.default
  },
})
```

`frontend/src/Pages/Home.tsx`

```tsx
import { Link } from '@inertiajs/react'

export default function Home({ name }: { name: string }) {
  return (
    <main>
      <h1>Hello, {name}</h1>
      <Link href="/?name=Ada">Say hello to Ada</Link>
    </main>
  )
}
```

### 4. Run it

From the `demo` folder, build the frontend and start the app. `gradlew` is the Gradle wrapper of your project; one from
[start.spring.io](https://start.spring.io) has it.

```sh
(cd frontend && npx vite build)
./gradlew bootRun
```

Open http://localhost:8080 and click the link. The heading changes and the tab does not reload.

While you work on the frontend, let Vite serve it instead. Changes then show up at once. In two terminals:

```sh
cd frontend && npx vite
```

```sh
./gradlew bootRun --args='--inertia.vite.dev-server-url=http://localhost:5173'
```

## Pages and props

`put` decides what the page gets. A plain value is ready before the render. Wrap it in a function to decide when it
loads:

| In the controller | First visit | Reload that asks for other props | Use it for |
| --- | --- | --- | --- |
| `put(key, value)` | sent | not sent, but already loaded | values you have anyway |
| `lazy { }` | sent | not loaded | a query |
| `always { }` | sent | sent | what must be fresh in every answer |
| `optional { }` | not loaded | not loaded | what the page asks for by name |
| `deferred { }` | loaded in a second request, after the page shows | not loaded | slow queries |
| `once { }` | sent | not loaded | lists that every page needs and that rarely change |

The controller:

```kotlin
@GetMapping("/notes")
fun index() = Inertia.render("Notes/Index") {
    put(key = "latest", value = lazy { notes.latest() })
    put(key = "count", value = lazy { notes.count() })
    put(key = "serverTime", value = always { LocalTime.now() })
    put(key = "longest", value = optional { notes.longest() })
}
```

The page asks for one prop again, or for an optional one the first time:

```tsx
import { router } from '@inertiajs/react'

router.reload({ only: ['count'] })
router.reload({ only: ['longest'] })
```

The first call runs `count` on the server, and `serverTime` because it is an `always` prop. `latest` does not run and keeps
its value in the browser.

The address stays the same: the client names the props in the `X-Inertia-Partial-Data` header, the answer holds only
them, and the client puts them over the props it already has. The component always gets the full set.

Other shapes of a page:

- `Inertia.render(component = "NotFound", status = HttpStatus.NOT_FOUND)` sets the status.
- `put(key = "author", value = props { put(key = "name", value = "Ada") })` nests props. Each nested prop can be lazy,
  deferred and so on, and the page can ask for it as `author.name`.

### Deferred props

```kotlin
@GetMapping("/dashboard")
fun dashboard() = Inertia.render("Dashboard") {
    put(key = "statistics", value = deferred { notes.statistics() })
    put(key = "forecast", value = deferred(group = "weather") { weather.forecast() }.rescue())
}
```

```tsx
import { Deferred } from '@inertiajs/react'

export default function Dashboard({ statistics, forecast }: { statistics?: string; forecast?: string }) {
  return (
    <>
      <Deferred data="statistics" fallback="Counting…">
        {statistics}
      </Deferred>
      <Deferred data="forecast" fallback="Loading…" rescue="No forecast today.">
        {forecast}
      </Deferred>
    </>
  )
}
```

Props of one group come in one request, and each group has a request of its own. `rescue()` keeps a failure in its place:
the server logs it, the page shows `rescue`, and the other props arrive.

### Merged props and infinite scroll

A reload replaces a prop. A merged prop is added to what the page already holds:

```kotlin
@GetMapping("/feed")
fun feed(@RequestParam(defaultValue = "1") page: Int) = Inertia.render("Feed") {
    put(key = "events", value = merge { notes.page(page) })
    put(key = "messages", value = merge { notes.page(page) }.prepend().matchOn("id"))
    put(key = "settings", value = deepMerge { mapOf("theme" to mapOf("dark" to true)) })
}
```

`matchOn("id")` replaces an item that is already there instead of adding it twice. `appendAt("data")` and
`prependAt("data")` merge a list inside the prop.

`scroll` is a merged prop that also tells the client which page comes next. The list sits in `data`:

```kotlin
@GetMapping("/all")
fun all(@RequestParam(defaultValue = "1") page: Int) = Inertia.render("All") {
    val position = ScrollMetadata(
        pageName = "page",
        previousPage = if (page > 1) page - 1 else null,
        nextPage = if (notes.hasPageAfter(page)) page + 1 else null,
        currentPage = page,
    )
    put(key = "notes", value = scroll(value = mapOf("data" to notes.page(page)), metadata = position))
}
```

```tsx
import { InfiniteScroll } from '@inertiajs/react'

type Note = { id: number; title: string }

export default function All({ notes }: { notes: { data: Note[] } }) {
  return (
    <InfiniteScroll data="notes">
      {notes.data.map((note) => (
        <p key={note.id}>{note.title}</p>
      ))}
    </InfiniteScroll>
  )
}
```

### Once props

The client keeps a once prop while the visitor moves between pages that have it, and the server does not load it again:

```kotlin
@GetMapping("/once")
fun once() = Inertia.render("Once") {
    put(key = "topics", value = once { notes.topics() })
    put(key = "rates", value = once { notes.rates() }.onceKey("exchange-rates").expiresIn(1.hours))
}
```

`onceKey` lets two pages share a value under different prop names. `fresh()` sends the value although the client holds
one.

### Shared props

Every page gets the props of the `InertiaShare` beans:

```kotlin
@Configuration
class SharedProps {
    @Bean
    fun userOnEveryPage(users: Users) = InertiaShare { request ->
        put(key = "user", value = lazy { users.named(request.remoteUser) })
    }
}
```

`Inertia.share { put(key = "banner", value = "Maintenance tonight") }` shares props with the page of the current request
only.

## Forms

Bean Validation checks the form and a redirect ends it, as in any Spring MVC app:

```kotlin
data class NoteForm(
    @field:NotBlank(message = "Give the note a title.")
    val title: String,
    val body: String,
)

@Controller
class NewNote(private val notes: Notes) {
    @GetMapping("/new")
    fun show() = Inertia.render("Notes/New")

    @PostMapping("/new")
    fun save(@Valid @RequestBody form: NoteForm): String {
        notes.save(title = form.title, body = form.body)
        Inertia.flash(key = "message", value = "Note saved")
        return "redirect:/new"
    }
}
```

```tsx
import { Form, usePage } from '@inertiajs/react'

export default function New() {
  const { flash } = usePage()

  return (
    <Form action="/new" method="post" resetOnSuccess>
      {({ errors }) => (
        <>
          <p>{flash.message as string}</p>
          <input name="title" /> {errors.title}
          <input name="body" />
          <button>Save</button>
        </>
      )}
    </Form>
  )
}
```

- **Errors.** When `@Valid` fails on an Inertia visit, the server answers `303` back to the form, with the messages in the
  `errors` prop. What the visitor typed stays, because it lives in the browser. Any other client still gets Spring's `400`.
- **Messages** come from the annotation or from the app's `MessageSource`, in the language of the request.
- **Your own rules.** Throw `InertiaValidationException(mapOf("title" to listOf("This title is taken.")))`.
- **Flash.** `Inertia.flash` shows a value on the next page once, as `usePage().flash`. It travels in Spring's `FlashMap`.

## Live validation

`@Precognitive` lets the page validate a field while the visitor types, with the rules of the server
([Precognition](https://laravel.com/docs/precognition)). The request runs the validation of the handler and stops before
its body, so nothing is saved:

```kotlin
data class Invitation(
    @field:Size(min = 3, message = "Use at least 3 letters.")
    val name: String,
)

@Controller
class Invitations {
    @Precognitive
    @PostMapping("/invitations")
    fun invite(@Valid @RequestBody invitation: Invitation): String {
        Inertia.flash(key = "message", value = "Invited ${invitation.name}")
        return "redirect:/invitations"
    }
}
```

```tsx
import { Form } from '@inertiajs/react'

export default function Invite() {
  return (
    <Form action="/invitations" method="post">
      {({ errors, validate }) => (
        <>
          <input name="name" onChange={() => validate('name')} /> {errors.name}
          <button>Invite</button>
        </>
      )}
    </Form>
  )
}
```

The answer is `204` when the field is fine and `422` with the errors when it is not.

- The controller class and its methods must be open, because `@Precognitive` works through a Spring proxy. The Kotlin
  plugin `plugin.spring` opens them.
- Do not put `@Validated` on such a controller: the app refuses to start and says why. Spring MVC checks the constraints
  of `@RequestParam` and the like without it.
- `Inertia.validate(form)` does the same inside a handler. Use it in `router { }` functions, which have no annotations.

## Server-side rendering

A Node process can render the first HTML, so the page has its content before any JavaScript runs. Add an entry for it:

`frontend/src/ssr.tsx`

```tsx
import { createInertiaApp } from '@inertiajs/react'
import createServer from '@inertiajs/react/server'
import type { ComponentType } from 'react'
import { renderToString } from 'react-dom/server'

const pages = import.meta.glob<{ default: ComponentType }>('./Pages/**/*.tsx', { eager: true })

createServer((page) =>
  createInertiaApp({
    page,
    render: renderToString,
    resolve: (name) => pages[`./Pages/${name}.tsx`].default,
    setup: ({ App, props }) => <App {...props} />,
  }),
)
```

Build it and start it next to the app. It listens on port 13714:

```sh
cd frontend
npx vite build --ssr src/ssr.tsx --outDir dist-ssr
node dist-ssr/ssr.js
```

`src/main/resources/application.yaml`

```yaml
inertia:
  ssr:
    enabled: true
```

When Node is down, slow or fails, the app logs it and the browser renders the page as before. A route can opt out:

```kotlin
@GetMapping("/map")
fun map(request: HttpServletRequest): ResponseEntity<ByteArray> {
    request.inertiaWithoutSsr()
    return Inertia.render("Map")
}
```

## Vite and the asset version

The starter reads Vite's manifest from the classpath and writes the script, preload and style tags of the entry into the
page. With `inertia.vite.dev-server-url` the tags point to the Vite dev server instead, with hot reload for React.

The hash of the manifest is the asset version. A tab that still runs the old frontend after a deploy gets `409` on its
next link, and the client loads the whole page again with the new files.

## Redirects, history and the rest

```kotlin
@PostMapping("/checkout")
fun checkout() = Inertia.location("https://payments.example.com")

@PostMapping("/archive")
fun archive() = Inertia.back()

@GetMapping("/account")
fun account(request: HttpServletRequest): ResponseEntity<ByteArray> {
    request.inertiaEncryptHistory()
    return Inertia.render("Account")
}

@PostMapping("/sign-out")
fun signOut(request: HttpServletRequest): String {
    request.inertiaClearHistory()
    return "redirect:/"
}
```

- `Inertia.location` leaves the app: the client loads the address as a normal page.
- `Inertia.back` returns to the page the visitor came from, only within this site.
- `inertiaEncryptHistory` encrypts the props of the page in the browser's history. `inertiaClearHistory` makes the
  encrypted pages unreadable, for example after signing out.
- `inertiaPreserveBigIntegers` sends integers beyond 2^53-1 so that JavaScript reads them exactly, as `BigInt`.
- `inertiaPreserveFragment` keeps the `#fragment` of the address across a redirect.

Functional routes use the same functions on the `ServerRequest`:

```kotlin
@Bean
fun pages(notes: Notes) = router {
    GET("/latest") { request ->
        request.inertia("Notes/Latest") {
            put(key = "latest", value = notes.latest())
        }
    }
}
```

## Configuration

Everything has a default. An app with the folders of the quick start needs no configuration.

| Property | Default | What it does |
| --- | --- | --- |
| `inertia.root-view` | `classpath:/templates/inertia.html` | the HTML around every page |
| `inertia.encrypt-history` | `false` | encrypts the browser history of every page |
| `inertia.all-errors` | `false` | sends every message of a field, not only the first |
| `inertia.store-previous-url` | `false` | makes Inertia visits count as the previous page for `Inertia.back()` |
| `inertia.preserve-big-integers` | `false` | sends integers beyond 2^53-1 so that the client reads them as `BigInt` |
| `inertia.ssr.enabled` | `false` | renders the first HTML on the Node server |
| `inertia.ssr.url` | `http://127.0.0.1:13714` | the Node server |
| `inertia.ssr.hot-url` | none | a Vite dev server with `@inertiajs/vite` that renders instead of the Node server |
| `inertia.ssr.timeout` | `5s` | the longest wait for the Node server, its whole answer included |
| `inertia.ssr.throw-on-error` | `false` | throws `SsrException` instead of rendering in the browser |
| `inertia.vite.dev-server-url` | none | the Vite dev server; the tags then come from it |
| `inertia.vite.manifest` | `classpath:/static/build/.vite/manifest.json` | the manifest of the Vite build |
| `inertia.vite.base` | `/build/` | Vite's `base`: the address of the built files |
| `inertia.vite.entry` | `src/main.tsx` | the entry whose tags go into the page |
| `inertia.vite.react-refresh` | `true` | hot reload for React with the dev server; set `false` for Vue and Svelte |

A bean of the app replaces the one of the starter: `RootView`, `InertiaConfig`, `SsrGateway` or `Vite`.

## Modules and requirements

| Module | What it is |
| --- | --- |
| `inertia-spring` | the protocol for Spring MVC, without Spring Boot |
| `inertia-spring-vite` | the tags and the hash of a Vite build, without Spring |
| `inertia-spring-boot-starter` | both of them, configured from `inertia.*` |
| [`conformance`](conformance/README.md) | the official Inertia test suite, run against this library |
| [`examples/gallery`](examples/gallery/README.md) | the example app |

It needs Java 25, Spring Boot 4.2 with Spring MVC, and version 3 of an Inertia client. This repository tests it with
React. Vue and Svelte use the same protocol, but nobody has tried them here.

## Limits

Left out, because this is a proof of concept:

- live props and broadcasting,
- old input (`withInput()` in Laravel); a form keeps its input in the browser,
- a Java API; the props use Kotlin lambdas and reified types,
- WebFlux,
- hints for `inertia.*` in the IDE,
- a release on Maven Central.

Good to know:

- Set `server.servlet.session.tracking-modes: cookie`. Without it, Tomcat writes `;jsessionid=…` into the address of the
  first redirect that carries a flash message.
- The `Inertia` object finds the request through the thread that runs the handler. In a `suspend` function or on another
  thread, call the functions of the request itself: `request.inertia(…)`, `request.inertiaFlash(…)`.
- Behind a proxy that ends TLS, set `server.forward-headers-strategy`. Otherwise `Inertia.back()` does not recognise the
  site's own address.
- A flash message lives in the HTTP session. With Spring Session, two requests of one visitor at the same moment can lose
  one.

## Tests

```sh
./gradlew check                              # the tests of every module, detekt and Spotless
examples/gallery/scripts/e2e.sh              # the gallery in a real browser
conformance/scripts/run-specs.sh             # the official Inertia suite
SSR=true conformance/scripts/run-specs.sh ssr.spec.ts
```

The first command needs only JDK 25. The others also need Node, the last two `pnpm` as well.

| What | Result |
| --- | --- |
| Unit and integration tests | 892 passed |
| The gallery in Chromium | 21 passed |
| Official Playwright suite of Inertia 3.11.0, React client | 1306 passed, 24 skipped by the suite, 1 failed |
| The same suite with server-side rendering | 27 passed, 2 skipped by the suite |

The one failure is on purpose. When a page reloads everything except `auth.notifications`, the test server of Inertia
leaves out the whole `auth` prop. This library leaves out only `auth.notifications`, as Laravel does. The
[conformance README](conformance/README.md) has the details, and the specs that are left out.

## License

[MIT](LICENSE). The code is ported in part from inertia-laravel, Laravel's Go framework and the test server of Inertia,
all under the MIT License; [NOTICE](NOTICE) has their notices.
