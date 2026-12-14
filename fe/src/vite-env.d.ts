/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** Base URL of every API call, including "/api". Empty means "/api" on the same domain. */
  readonly VITE_API_BASE_URL?: string
  /** Public Google OAuth Client ID. Empty hides "Đăng nhập bằng Google". Not a secret. */
  readonly VITE_GOOGLE_CLIENT_ID?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
