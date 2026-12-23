export type SourceFile = {
  role: string
  path: string
  highlights: RegExp
}

export type Exhibit = {
  component: string
  path: string
  name: string
  title: string
  about: string
  controller: SourceFile
  page: SourceFile
  alsoRead?: SourceFile
}

export type Room = {
  name: string
  exhibits: Exhibit[]
}

const controller = (name: string, highlights: RegExp): SourceFile => ({
  role: 'Controller',
  path: `src/main/kotlin/…/pages/${name}.kt`,
  highlights,
})

const page = (name: string, highlights: RegExp): SourceFile => ({
  role: 'React page',
  path: `frontend/src/Pages/${name}.tsx`,
  highlights,
})

export const rooms: Room[] = [
  {
    name: 'Basics',
    exhibits: [
      {
        component: 'Basics',
        path: '/basics',
        name: 'Page from a controller',
        title: 'React pages without an API',
        about: 'The controller names a React page and gives it props: "Basics" is the file Pages/Basics.tsx. There is no API to design and no client to fetch with.',
        controller: controller('Basics', /Inertia\.render|put\(/),
        page: page('Basics', /latest/),
      },
      {
        component: 'Navigation',
        path: '/navigation/1',
        name: 'Links and shared props',
        title: 'Links that keep the tab alive',
        about: 'A link swaps the page without reloading the tab. The user is a shared prop: every page gets it and no controller mentions it.',
        controller: controller('Navigation', /InertiaShare|"user"/),
        page: page('Navigation', /\{ Link|<Link /),
        alsoRead: { role: 'Shared user', path: 'frontend/src/components/CurrentUser.tsx', highlights: /usePage\(/ },
      },
    ],
  },
  {
    name: 'Props',
    exhibits: [
      {
        component: 'PartialReload',
        path: '/partial-reload',
        name: 'Partial reload',
        title: 'Reload one prop',
        about: 'A page can ask for a single prop again. The other lazy props are not even computed on the server, and an always prop comes along with every answer.',
        controller: controller('PartialReload', /lazy|always/),
        page: page('PartialReload', /router/),
      },
      {
        component: 'OptionalProps',
        path: '/optional',
        name: 'Optional',
        title: 'Load it when someone asks',
        about: 'An optional prop is left out of the page until the page asks for it by name.',
        controller: controller('OptionalProps', /optional \{/),
        page: page('OptionalProps', /router|longest\?:/),
      },
      {
        component: 'DeferredProps',
        path: '/deferred',
        name: 'Deferred',
        title: 'Show the page now, load the rest after',
        about: 'The page appears at once and slow props follow in requests of their own. One of them always fails here, and only its own card notices.',
        controller: controller('DeferredProps', /deferred[ (]/),
        page: page('DeferredProps', /\{ Deferred|<\/?Deferred|data=|fallback=|rescue=/),
      },
      {
        component: 'AllNotes',
        path: '/infinite-scroll',
        name: 'Infinite scroll',
        title: 'Merge the next page into this one',
        about: 'Scroll the list. The server sends eight notes at a time and the client adds them to those it already holds.',
        controller: controller('AllNotes', /scroll\(/),
        page: page('AllNotes', /InfiniteScroll/),
      },
      {
        component: 'OnceProps',
        path: '/once/1',
        name: 'Once',
        title: 'Load it once and keep it',
        about: 'Three pages need the same slow list. The first one waits for it, the others find it already in the browser.',
        controller: controller('OnceProps', /once \{/),
        page: page('OnceProps', /topics/),
      },
    ],
  },
  {
    name: 'Forms',
    exhibits: [
      {
        component: 'NewNote',
        path: '/form',
        name: 'Errors and flash',
        title: 'A form with errors and a message',
        about: 'A failed @Valid sends the visitor back with the messages, and what they typed stays. After a save, the flash message shows once.',
        controller: controller('NewNote', /@field|@Valid|flash/),
        page: page('NewNote', /\{ Form|<\/?Form\b|errors/),
      },
      {
        component: 'LiveValidation',
        path: '/live-validation',
        name: 'Live validation',
        title: 'Validate while typing',
        about: 'The browser checks each field against the rules on the server as you type. The request stops before the body of the handler, so nothing is saved.',
        controller: controller('LiveValidation', /@Precognitive|@field/),
        page: page('LiveValidation', /\{ Form|<\/?Form\b|valid/),
      },
    ],
  },
  {
    name: 'Server',
    exhibits: [
      {
        component: 'ServerSideRendering',
        path: '/ssr',
        name: 'Server-side rendering',
        title: 'HTML before any JavaScript',
        about: 'A Node server renders the React page, so the first answer already holds the content. If Node is down, the browser renders the page as before.',
        controller: controller('ServerSideRendering', /inertiaWithoutSsr/),
        page: page('ServerSideRendering', /latest/),
        alsoRead: { role: 'Node server', path: 'frontend/src/ssr.tsx', highlights: /createServer|renderToString/ },
      },
    ],
  },
]

export const exhibits = rooms.flatMap((room) => room.exhibits)

export const roomOf = (exhibit: Exhibit) => rooms.find((room) => room.exhibits.includes(exhibit))

export const exhibitShownBy = (component: string) => exhibits.find((exhibit) => exhibit.component === component)
