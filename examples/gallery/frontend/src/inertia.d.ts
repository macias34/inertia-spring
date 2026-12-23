import '@inertiajs/core'

declare module '@inertiajs/core' {
  export interface InertiaConfig {
    sharedPageProps: {
      user: { name: string }
    }
    flashDataType: {
      message?: string
    }
  }
}
